// Hesap servisi (iOS Account/AccountService.swift; solvato-ios docs/ozellikler/hesap.md, veri-kullanici-hesabinda.md):
// giriş, çıkış, silme, eşitleme ve eski sunucu hesabından geçiş. İlerleme kullanıcının kendi Google Drive'ında. Kurallar
// core'da (Sync, CloudSync, AccountText); burası yalnız akışı yürütür. Uygulama nesnesi kurar, ekranlar LocalAccount'tan
// okur. Hesap kapalıyken hiçbir şey yapmaz. Eşitleme: açılışta, tur ya da ders bitince, ayar değişince (kısa beklemeyle),
// arka plana geçerken ve öne gelince. Hata kullanıcıyı durdurmaz; Ayarlar › Hesap'ta küçük not görünür.
package com.solvato.app.account

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.solvato.core.AccountAPI
import com.solvato.core.AccountAction
import com.solvato.core.AccountConfig
import com.solvato.core.AccountProvider
import com.solvato.core.AccountRecord
import com.solvato.core.AccountText
import com.solvato.core.AnalyticsEvent
import com.solvato.core.AppModel
import com.solvato.core.CloudError
import com.solvato.core.CloudHTTP
import com.solvato.core.CloudStore
import com.solvato.core.CloudSync
import com.solvato.core.DayClock
import com.solvato.core.DriveStore
import com.solvato.core.GoogleAccess
import com.solvato.core.ModelHost
import com.solvato.core.Persistence
import com.solvato.core.ServerCopy
import com.solvato.core.Sync
import com.solvato.core.SyncDocument
import com.solvato.core.SyncState
import com.solvato.core.SyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Ekranların hesap servisi; verilmemişse (ekran testleri) hesap kapalı sayılır */
val LocalAccount = staticCompositionLocalOf<AccountService?> { null }

class AccountService(
    private val sessions: SessionBox?,
    /** Google; null ise (ekran testleri) giriş ve eşitleme olmaz */
    private val google: GoogleGate? = null,
    private val http: CloudHTTP = CloudNetwork::send,
    /** Ekran testlerinde karşılama ve hesap grubu görünsün diye açılabilir; ağ yine çağrılmaz */
    val enabled: Boolean = AccountConfig.enabled,
) {
    /** Giriş akışının sonucu (giriş sayfası buna göre ilerler) */
    sealed class Outcome {
        /** Var olan hesaba girildi (Drive'da Solfado ilerlemesi var) */
        object SignedIn : Outcome()
        /** Yeni hesap açıldı */
        object Created : Outcome()
        /** Drive'da ilerleme yok: yaş sorulur, sonra `create` */
        data class NeedsAge(val pending: Pending) : Outcome()
        /** Drive izni verilmedi */
        object DriveDenied : Outcome()
        object Cancelled : Outcome()
        object Offline : Outcome()
        object Failed : Outcome()
    }

    /** Yaş sorusu beklerken: hesap kaydı ve Google'ın verdiği ilk ad (öneri); yalnız bellekte */
    data class Pending(val record: AccountRecord, val name: String?)

    var record by mutableStateOf<AccountRecord?>(null)
        private set
    var status by mutableStateOf(SyncStatus.synced)
        private set
    /** Giriş sırasında Google penceresi ya da Drive bekleniyor */
    var busy by mutableStateOf(false)
        private set
    /** Eski sürümden gelen hesap: ilerlemenin taşınması için izin sorulacak (AppRoot gösterir) */
    var askMove by mutableStateOf(false)
        private set
    /** Yeni hesap açılınca Google'dan gelen ilk ad: tanıtımdaki "Adın" kutusuna bir kez önerilir (yalnız bellekte) */
    private var suggestedName: String? = null

    fun takeSuggestedName(): String? = suggestedName.also { suggestedName = null }

    val isSignedIn: Boolean get() = record != null
    /** Ayarlar › Hesap'taki küçük not (eşitleme sürmüyorsa) */
    val problem: String?
        get() = AccountText.problem(status, persistence?.loadSyncState()?.lastSyncAt ?: 0, model?.now?.clock ?: DayClock())

    private var model: AppModel? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var debounce: Job? = null
    /** Eşitleme koşuyor / koşarken yeni istek geldi */
    private var syncing = false
    private var again = false
    private var triedFinish = false

    private val server: AccountServer? get() = AccountConfig.serverBase?.let { AccountServer(it, http) }
    private val store: CloudStore? get() = google?.let { DriveStore(http, it) }
    private val persistence: Persistence? get() = model?.persistence

    /** Uygulama açıldı: kayıt okunur; hesaplıysa eşitlenir */
    fun attach(m: AppModel) {
        if (model != null || !enabled) return
        model = m
        record = m.persistence.loadAccount()
        m.onChange = { c -> changed(c) }
        if (record != null) scope.launch { sync() }
    }

    // MARK: Giriş
    /** Son giriş hatasının kısa kodu; mesajda gösterilir (AccountText.failed(code)) */
    var lastErrorCode: String? = null
        private set

    suspend fun signIn(activity: Context): Outcome {
        val google = google ?: return Outcome.Failed
        val store = store
        if (busy || store == null) return Outcome.Failed
        busy = true
        try {
            lastErrorCode = null
            GoogleSignIn.lastCode = null
            val name = google.signIn(activity)
            // Bundan sonraki hata Drive'ın
            GoogleSignIn.lastCode = "drive"
            val pending = Pending(AccountRecord(AccountProvider.google), name)
            if (store.read().doc == null) return Outcome.NeedsAge(pending)
            begin(pending, existing = true)
            return Outcome.SignedIn
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            lastErrorCode = GoogleSignIn.lastCode
            return outcome(e)
        } finally {
            busy = false
        }
    }

    /** Yaş sorusu geçti: hesap açılır (doğum yılı hiçbir yere yazılmaz) */
    suspend fun create(p: Pending): Outcome {
        if (busy || model == null) return Outcome.Failed
        busy = true
        try {
            suggestedName = p.name
            begin(p, existing = false)
            return Outcome.Created
        } finally {
            busy = false
        }
    }

    private fun outcome(e: Exception): Outcome = when (e) {
        is AccountError.Cancelled -> Outcome.Cancelled
        is AccountError.Offline, is CloudError.Offline -> Outcome.Offline
        is CloudError.Denied -> Outcome.DriveDenied
        else -> Outcome.Failed
    }

    /**
     * Hesaba girildi. Yeni hesap: telefondaki ilerleme hesaba taşınır. Var olan hesap: telefondaki Misafir ilerlemesi
     * silinir, hesaptaki gelir (Ceren, 29 Kasım: birleştirilmez).
     */
    private suspend fun begin(p: Pending, existing: Boolean) {
        val model = model ?: return
        model.track(AnalyticsEvent.Account(if (existing) AccountAction.signin else AccountAction.created))
        record = p.record
        model.persistence.save(p.record)
        // Oturum kendiliğinden kapanmıştı (izin geri alınmış) ve aynı hesaba dönülüyor: cihaz kimliği ve taban korunur
        if (!existing || model.persistence.loadSyncState() == null) {
            val st = SyncState(UUID.randomUUID().toString().uppercase())
            Sync.noteChanges(st, model.settings, model.themeMode, nowMs())
            // Telefondaki ayarlar hesaptakinden eski sayılır (var olan hesabın ayarları gelir)
            if (existing) {
                for (k in st.settingsAt.keys) st.settingsAt[k] = 0L
                model.discardGuestProgress()
            }
            model.persistence.save(st)
            model.persistence.save(null as SyncDocument?)
        }
        sync()
    }

    // MARK: Çıkış ve silme
    /**
     * Ayarlar › Çıkış yap: önce son değişiklikler gönderilir, sonra telefon boşalır ve tanıtım baştan başlar.
     * Gönderilemeyen ilerleme varsa çıkış yapılmaz ve nedeni döner.
     */
    suspend fun signOut(): String? {
        sync()
        if (!isSignedIn) return null
        if (status != SyncStatus.synced || record?.cloud != true || persistence?.loadSyncState()?.pending == true) {
            return AccountText.signOutBlocked(status)
        }
        model?.track(AnalyticsEvent.Account(AccountAction.signout))
        endSession(wipe = true)
        google?.forget()
        return null
    }

    /**
     * Ayarlar › Hesabı sil: Drive'daki ilerleme (varsa eski sunucudaki de) silinir, Google izni geri alınır, telefon boşalır
     * ve karşılamaya döner. Olmadıysa nedeni döner.
     */
    suspend fun deleteAccount(): String? {
        val google = google ?: return AccountText.deleteFailed
        if (busy || !isSignedIn) return AccountText.deleteFailed
        busy = true
        try {
            // Süren eşitleme biter: silinen belge geri yazılmasın
            while (syncing) delay(100)
            syncing = true
            debounce?.cancel()
            deleteServerCopy(AccountAPI.Path.account)
            try {
                store?.delete()
                GoogleAccess.revoke(google.accessToken(false), http)
            } catch (e: CloudError.Denied) {
                // İzin zaten kaldırılmış: Google ilerlemeyi de sildi
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return AccountText.deleteFailed
        } finally {
            syncing = false
            busy = false
        }
        model?.track(AnalyticsEvent.Account(AccountAction.deleted))
        endSession(wipe = true)
        google.forget()
        return null
    }

    /**
     * Oturum biter. `wipe`: telefondaki bütün kayıtlar silinir (çıkış, silme); değilse ilerleme Misafir olarak kalır.
     * `keepSync`: eşitleme kaydı (cihaz kimliği, taban) aynı hesaba dönüş için saklanır.
     */
    private fun endSession(wipe: Boolean, keepSync: Boolean = false) {
        debounce?.cancel()
        sessions?.write(null)
        record = null
        status = SyncStatus.synced
        askMove = false
        if (wipe) {
            model?.wipeForSignOut()
        } else {
            if (!keepSync) {
                persistence?.save(null as SyncState?)
                persistence?.save(null as SyncDocument?)
            }
            persistence?.save(null as AccountRecord?)
        }
    }

    // MARK: Eşitleme
    private fun nowMs(): Long = System.currentTimeMillis()

    /** Telefondaki veri değişti: değişiklik damgalanır, kısa bir beklemeden sonra eşitlenir */
    private fun changed(c: AppModel.Change) {
        val model = model ?: return
        if (!isSignedIn) return
        val st = persistence?.loadSyncState() ?: return
        when (c) {
            AppModel.Change.settings -> Sync.noteChanges(st, model.settings, model.themeMode, nowMs())
            AppModel.Change.theme -> Sync.noteThemeChange(st, nowMs())
            AppModel.Change.stats -> st.pending = true
            AppModel.Change.reset -> {
                // İlerlemeyi sıfırla: hesaptaki ilerleme de (yeni dönem)
                st.epoch += 1
                st.baseline = Sync.emptyStats
                st.pending = true
            }
        }
        persistence?.save(st)
        debounce?.cancel()
        val wait = if (c == AppModel.Change.stats || c == AppModel.Change.reset) 300L else 2000L
        debounce = scope.launch {
            delay(wait)
            sync()
        }
    }

    /** Arka plana geçerken bekleyen değişiklik hemen gönderilir */
    fun flush() {
        if (!isSignedIn || persistence?.loadSyncState()?.pending != true) return
        debounce?.cancel()
        scope.launch { sync() }
    }

    /** Öne gelince */
    fun resume() {
        if (isSignedIn) scope.launch { sync() }
    }

    /** Drive'daki belgeyi al, birleştir, telefona yaz, gönder. Aynı anda tek eşitleme; koşarken istek gelirse bir tur daha */
    suspend fun sync() {
        if (syncing) {
            again = true
            while (syncing) delay(100)
            return
        }
        syncing = true
        try {
            do {
                again = false
                runSync()
            } while (again && isSignedIn)
        } finally {
            syncing = false
        }
    }

    private suspend fun runSync() {
        val model = model ?: return
        val record = record ?: return
        val store = store ?: return
        try {
            if (record.cloud) {
                CloudSync.sync(store, ModelHost(model), ::nowMs)
                status = SyncStatus.synced
                // Geçişten kalan sunucu kaydı (varsa) silinir; olmazsa sonraki açılışta yeniden denenir
                finishMove()
            } else {
                move(store, model, record)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudError.Gone) {
            // İlerleme başka cihazdan silinmiş: telefon Misafir olarak kalır, geri yazılmaz
            endSession(wipe = false)
        } catch (e: CloudError.Denied) {
            // Google izni geri alınmış: aynı hesaba dönülürse cihaz payı korunur
            endSession(wipe = false, keepSync = true)
        } catch (e: CloudError.Full) {
            status = SyncStatus.full
        } catch (e: CloudError.Cancelled) {
            // Oturum bu arada kapandı
        } catch (e: Exception) {
            status = SyncStatus.offline
        }
    }

    // MARK: Eski sunucu hesabından geçiş (60 gün)
    /**
     * Sunucudaki belge bir kez okunur, Drive'a yazılıp doğrulanır, sonra sunucudaki hesap silinir. Yarıda kalırsa sonraki
     * açılışta yeniden denenir; hiçbir adımda telefondaki ilerleme silinmez.
     */
    private suspend fun move(store: CloudStore, model: AppModel, old: AccountRecord) {
        try {
            google?.accessToken(false)
        } catch (e: CloudError.Denied) {
            // Drive izni yok: sorulur (turun ortasında, Google penceresi açıkken ve "Şimdi değil"den sonraki günlerde değil)
            status = SyncStatus.needsMove
            if (!busy && !model.nav.current.isFullScreen && old.asksMove(nowMs())) askMove = true
            return
        }
        val copy = serverCopy()
        CloudSync.migrate(store, ModelHost(model), copy, ::nowMs)
        val r = old.copy(cloud = true)
        record = r
        model.persistence.save(r)
        status = SyncStatus.synced
        if (copy == ServerCopy.Gone) sessions?.write(null)
        finishMove()
    }

    /** İlerleme buluta geçti: sunucudaki eski kayıt silinir (açılış başına bir deneme) */
    private suspend fun finishMove() {
        if (triedFinish) return
        triedFinish = true
        try {
            deleteServerCopy(AccountAPI.Path.moved)
        } catch (e: AccountError) {
            // Sonraki açılışta yeniden denenir
        } catch (e: CloudError) {
            // Sonraki açılışta yeniden denenir
        }
    }

    /** Ayarlar › Hesap › Google izni ver: pencere yeniden açılır */
    fun openMove() {
        askMove = true
    }

    /** "Devam et" → Google penceresi. İzin verilmezse "Şimdi değil" gibi: hesap açık, ilerleme telefonda kalır. */
    fun allowMove(activity: Context) {
        askMove = false
        val google = google ?: return
        if (busy || record?.cloud != false) return
        busy = true
        scope.launch {
            try {
                google.signIn(activity)
                sync()
            } catch (e: AccountError.Cancelled) {
                postponeMove()
            } catch (e: CloudError.Denied) {
                postponeMove()
            } catch (e: AccountError) {
                // Bağlantı sorunu: sonraki eşitlemede yeniden sorulur
            } catch (e: CloudError) {
                // Bağlantı sorunu: sonraki eşitlemede yeniden sorulur
            } finally {
                busy = false
            }
        }
    }

    /** "Şimdi değil": hesap açık kalır, ilerleme telefonda durur, birkaç gün sonra yeniden sorulur (AccountRecord.asksMove) */
    fun postponeMove() {
        askMove = false
        val r = record?.takeIf { !it.cloud }?.copy(moveAskedAt = nowMs()) ?: return
        record = r
        persistence?.save(r)
    }

    private suspend fun serverCopy(): ServerCopy {
        val server = server ?: return ServerCopy.Gone
        val token = sessions?.read() ?: return ServerCopy.Gone
        return try {
            val r = AccountAPI.syncResponse(server.send("GET", AccountAPI.Path.sync, token)) ?: throw CloudError.Failed()
            ServerCopy.Document(r.doc)
        } catch (e: AccountError.Unauthorized) {
            ServerCopy.Gone
        } catch (e: AccountError.Missing) {
            ServerCopy.Gone
        }
    }

    /** Sunucudaki eski kayıt silinir (yoksa bir şey yapmaz) */
    private suspend fun deleteServerCopy(path: String) {
        val server = server ?: return
        val token = sessions?.read() ?: return
        try {
            server.send("DELETE", path, token)
        } catch (e: AccountError.Unauthorized) {
            // Zaten yok
        } catch (e: AccountError.Missing) {
            // Yol yok: sunucu ya henüz güncellenmedi (kayıt duruyor, sonra yeniden denenir) ya da 60 gün doldu (her şey silindi)
            if (serverCopy() != ServerCopy.Gone) throw e
        }
        sessions.write(null)
    }
}
