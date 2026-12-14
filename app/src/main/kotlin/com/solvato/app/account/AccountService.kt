// Hesap servisi (iOS Account/AccountService.swift; hesap.md): oturum durumu, giriş / hesap açma / çıkış / silme ve
// eşitleme. Kurallar core'da (Sync, AccountAPI, AccountText); burası yalnız akışı yürütür. Uygulama nesnesi kurar,
// ekranlar LocalAccount'tan okur. Hesap kapalıyken (AccountConfig.enabled false) hiçbir şey yapmaz. Eşitleme:
// açılışta, tur ya da ders bitince, ayar değişince (kısa beklemeyle), arka plana geçerken ve öne gelince. Hata
// kullanıcıyı durdurmaz; durum "Çevrimdışı" olur.
package com.solvato.app.account

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.solvato.core.AccountAPI
import com.solvato.core.AccountAction
import com.solvato.core.AccountConfig
import com.solvato.core.AccountName
import com.solvato.core.AccountProvider
import com.solvato.core.AccountRecord
import com.solvato.core.AnalyticsEvent
import com.solvato.core.AppModel
import com.solvato.core.Persistence
import com.solvato.core.Sync
import com.solvato.core.SyncState
import com.solvato.core.SyncStatus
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
    private val sessions: SessionStore?,
    /** Ekran testlerinde karşılama ve hesap grubu görünsün diye açılabilir; ağ yine çağrılmaz (oturum yok) */
    val enabled: Boolean = AccountConfig.enabled,
) {
    /** Giriş akışının sonucu (giriş sayfası buna göre ilerler) */
    sealed class Outcome {
        /** Var olan hesaba girildi */
        object SignedIn : Outcome()
        /** Yeni hesap açıldı */
        object Created : Outcome()
        /** Bu kimlikle hesap yok: yaş sorulur, sonra `create` */
        data class NeedsAge(val pending: Pending) : Outcome()
        object Cancelled : Outcome()
        object Offline : Outcome()
        object Failed : Outcome()
    }

    /** Hesap açmak için bekleyen bilet (sunucu henüz hiçbir şey saklamadı) ve Google'ın verdiği ilk ad (öneri) */
    data class Pending(val ticket: String, val provider: AccountProvider, val name: String?)

    var record by mutableStateOf<AccountRecord?>(null)
        private set
    var status by mutableStateOf(SyncStatus.synced)
        private set
    /** Giriş sırasında Google penceresi ya da sunucu bekleniyor */
    var busy by mutableStateOf(false)
        private set
    /** Yeni hesap açılınca Google'dan gelen ilk ad: tanıtımdaki "Adın" kutusuna bir kez önerilir (yalnız bellekte) */
    private var suggestedName: String? = null

    fun takeSuggestedName(): String? = suggestedName.also { suggestedName = null }

    val isSignedIn: Boolean get() = record != null

    private var model: AppModel? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var debounce: Job? = null
    /** Eşitleme koşuyor / koşarken yeni istek geldi / gönderilirken telefonda değişiklik oldu */
    private var syncing = false
    private var again = false
    private var dirty = false

    private val server: AccountServer? get() = if (enabled) AccountConfig.serverBase?.let { AccountServer(it) } else null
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
        val server = server ?: return Outcome.Failed
        val clientId = AccountConfig.googleWebClientId ?: return Outcome.Failed
        if (busy) return Outcome.Failed
        busy = true
        try {
            lastErrorCode = null
            val c = try {
                GoogleSignIn.run(activity, clientId)
            } catch (e: AccountError) {
                lastErrorCode = GoogleSignIn.lastCode
                throw e
            }
            // Bundan sonraki hata sunucunun (kimlik belgesi reddedildi ya da sunucu cevap vermedi)
            lastErrorCode = "sunucu"
            val res = server.send("POST", AccountAPI.Path.google, AccountAPI.googleBody(c.idToken))
            return when (val r = AccountAPI.authResult(res)) {
                is AccountAPI.AuthResult.Session -> {
                    begin(r.token, AccountRecord(AccountProvider.google), existing = true)
                    Outcome.SignedIn
                }
                is AccountAPI.AuthResult.NewAccount ->
                    Outcome.NeedsAge(Pending(r.ticket, AccountProvider.google, r.name ?: AccountName.suggestion(c.givenName)))
                null -> Outcome.Failed
            }
        } catch (e: AccountError) {
            return outcome(e)
        } catch (e: Exception) {
            return Outcome.Failed
        } finally {
            busy = false
        }
    }

    /** Yaş sorusu geçti: hesap açılır (doğum yılı gönderilmez) */
    suspend fun create(p: Pending): Outcome {
        val server = server ?: return Outcome.Failed
        if (busy) return Outcome.Failed
        busy = true
        try {
            val res = server.send("POST", AccountAPI.Path.account, AccountAPI.createBody(p.ticket))
            val r = AccountAPI.authResult(res) as? AccountAPI.AuthResult.Session ?: return Outcome.Failed
            suggestedName = p.name
            begin(r.token, AccountRecord(p.provider), existing = false)
            return Outcome.Created
        } catch (e: AccountError) {
            return outcome(e)
        } catch (e: Exception) {
            return Outcome.Failed
        } finally {
            busy = false
        }
    }

    private fun outcome(e: AccountError): Outcome = when (e) {
        AccountError.Cancelled -> Outcome.Cancelled
        AccountError.Offline -> Outcome.Offline
        else -> Outcome.Failed
    }

    /**
     * Oturum açıldı. Yeni hesap: telefondaki ilerleme hesaba taşınır. Var olan hesap: telefondaki Misafir ilerlemesi
     * silinir, hesaptaki gelir (Ceren, 29 Kasım: birleştirilmez).
     */
    private suspend fun begin(token: String, record: AccountRecord, existing: Boolean) {
        val model = model ?: return
        sessions?.write(token)
        model.track(AnalyticsEvent.Account(if (existing) AccountAction.signin else AccountAction.created))
        this.record = record
        model.persistence.save(record)
        // Oturum kendiliğinden kapanmıştı ve aynı hesaba dönülüyor: cihaz kimliği ve taban korunur
        if (!existing || model.persistence.loadSyncState() == null) {
            val st = SyncState(UUID.randomUUID().toString().uppercase())
            Sync.noteChanges(st, model.settings, model.themeMode, nowMs())
            // Telefondaki ayarlar hesaptakinden eski sayılır (var olan hesabın ayarları gelir)
            if (existing) {
                for (k in st.settingsAt.keys) st.settingsAt[k] = 0L
                model.discardGuestProgress()
            }
            model.persistence.save(st)
        }
        sync()
    }

    // MARK: Çıkış ve silme
    /**
     * Ayarlar › Çıkış yap: önce son değişiklikler gönderilir, sonra telefon boşalır ve tanıtım baştan başlar.
     * Gönderilemeyen ilerleme varsa çıkış yapılmaz (false).
     */
    suspend fun signOut(): Boolean {
        sync()
        if (status != SyncStatus.synced || persistence?.loadSyncState()?.pending == true) return false
        model?.track(AnalyticsEvent.Account(AccountAction.signout))
        endSession(wipe = true)
        return true
    }

    /** Ayarlar › Hesabı sil: sunucudaki her şey silinir; telefon Misafir olarak kalır */
    suspend fun deleteAccount(): Boolean {
        val server = server ?: return false
        val token = sessions?.read() ?: return false
        busy = true
        try {
            server.send("DELETE", AccountAPI.Path.account, token = token)
        } catch (e: AccountError.Unauthorized) {
            // Hesap zaten yok
        } catch (e: Exception) {
            return false
        } finally {
            busy = false
        }
        model?.track(AnalyticsEvent.Account(AccountAction.deleted))
        endSession(wipe = false, keepSync = false)
        return true
    }

    /** Oturum biter. `wipe`: telefondaki bütün kayıtlar silinir (çıkış); değilse ilerleme Misafir olarak kalır */
    private fun endSession(wipe: Boolean, keepSync: Boolean = false) {
        debounce?.cancel()
        sessions?.write(null)
        record = null
        status = SyncStatus.synced
        if (wipe) {
            model?.wipeForSignOut()
        } else {
            if (!keepSync) persistence?.save(null as SyncState?)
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
        dirty = true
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

    /** Hesaptaki belgeyi al, birleştir, telefona yaz, gönder. Aynı anda tek eşitleme; koşarken istek gelirse bir tur daha */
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
        val server = server ?: return
        val model = model ?: return
        val token = sessions?.read() ?: return
        try {
            var remote = AccountAPI.syncResponse(server.send("GET", AccountAPI.Path.sync, token = token))
            repeat(5) {
                val r = remote ?: throw AccountError.Failed
                val st = persistence?.loadSyncState() ?: throw AccountError.Failed
                dirty = false
                val local = model.syncLocal
                val out = Sync.merge(local, st, r.doc, nowMs())
                try {
                    server.send("PUT", AccountAPI.Path.sync, AccountAPI.syncBody(r.version, out.upload), token)
                } catch (e: AccountError.Conflict) {
                    // Başka cihaz araya girdi: güncel belgeyle yeniden
                    remote = AccountAPI.syncResponse(e.json)
                    return@repeat
                }
                // Gönderilirken telefonda bir şey değiştiyse sonuç yazılmaz: yeni belgeyle yeniden birleştirilir
                if (dirty || model.syncLocal != local) {
                    remote = AccountAPI.SyncResponse(r.version + 1, out.upload)
                    return@repeat
                }
                model.applySynced(out.local)
                persistence?.save(out.state)
                status = SyncStatus.synced
                return
            }
            status = SyncStatus.offline
        } catch (e: AccountError.Unauthorized) {
            // Oturum geçersiz: telefon Misafir olarak kalır; aynı hesaba dönülürse cihaz payı korunur
            endSession(wipe = false, keepSync = true)
        } catch (e: Exception) {
            status = SyncStatus.offline
        }
    }
}
