// İlerleme belgesinin kullanıcının kendi Google Drive'ıyla eşitlenmesi ve eski sunucu hesabından geçiş (solvato-ios
// docs/ozellikler/veri-kullanici-hesabinda.md). Birleştirme kuralları `Sync`'te; burası sırayı yürütür: oku, birleştir,
// değişmediyse yaz, değiştiyse baştan. iOS karşılığı Logic/CloudSync.swift (oradaki iCloud dalları Android'de yok). Depo
// DriveStore.kt; uygulamada account/AccountService kullanır; senaryolar CloudSyncTest'te.
package com.solvato.core

sealed class CloudError(message: String) : Exception(message) {
    /** İnternet yok ya da servis meşgul: sonra yeniden denenir */
    class Offline : CloudError("offline")
    /** İzin verilmedi ya da geri alındı */
    class Denied : CloudError("denied")
    /** Google Drive'da yer yok */
    class Full : CloudError("full")
    /** Okuduktan sonra başka cihaz yazdı: yeniden oku ve birleştir */
    class Conflict : CloudError("conflict")
    /** Buluttaki ilerleme silinmiş (öteki cihazda "Hesabı sil" ya da Google ayarlarından) */
    class Gone : CloudError("gone")
    /** Beklenmeyen yanıt, ya da belgeyi daha yeni bir Solfado yazmış (üzerine yazılmaz) */
    class Failed : CloudError("failed")
    class Cancelled : CloudError("cancelled")
}

/** Buluttan okunan belge. `doc` null: dosya yok. `revision`: yazarken "arada değişti mi" karşılaştırması için. */
data class CloudFile(val doc: SyncDocument? = null, val id: String? = null, val revision: String? = null)

interface CloudStore {
    suspend fun read(): CloudFile
    /** `over` okunduğundan beri değişmediyse yazar; değiştiyse `CloudError.Conflict` */
    suspend fun write(doc: SyncDocument, over: CloudFile)
    suspend fun delete()
}

/** Telefondaki taraf (uygulamada `ModelHost`) */
interface SyncHost {
    val syncLocal: SyncLocal
    val syncState: SyncState?
    /** Son eşitlenen belgenin telefondaki kopyası */
    val syncedDocument: SyncDocument?
    fun commit(local: SyncLocal, state: SyncState, doc: SyncDocument)
}

/** Eski sunucudaki hesabın durumu (geçiş) */
sealed class ServerCopy {
    /** Hesap duruyor; belge hiç yazılmadıysa null */
    data class Document(val doc: SyncDocument?) : ServerCopy()
    /** Hesap yok: önce öteki cihaz geçti ya da 60 gün doldu */
    data object Gone : ServerCopy()
}

object CloudSync {
    /** Çakışmada en çok deneme */
    const val attempts = 3
    /** Eski sunucudan geçişte, öteki cihazların bilinen toplamının buluttaki payı (ayrı ayrı payları artık bilinmiyorsa) */
    const val legacyDevice = "onceki"

    /** Olağan eşitleme */
    suspend fun sync(store: CloudStore, host: SyncHost, now: () -> Long) {
        run(store, host, now) { file, _, _ ->
            // Daha önce eşitlenmişken dosya yoksa ilerleme silinmiş demektir: geri yazılmaz
            if (file.doc == null && host.syncedDocument != null) throw CloudError.Gone()
            file.doc
        }
    }

    /**
     * Eski sunucu hesabından geçiş: sunucudaki ve buluttaki belge birleşir, telefondakiyle eşitlenir, buluta yazılır ve
     * geri okunup doğrulanır. Hata verirse hiçbir şey silinmez, sonra yeniden denenir.
     */
    suspend fun migrate(store: CloudStore, host: SyncHost, server: ServerCopy, now: () -> Long) {
        val written = run(store, host, now) base@{ file, state, local ->
            val known = joined(file.doc, (server as? ServerCopy.Document)?.doc)
            val synced = state.baseline != Sync.emptyStats
            if (known == null) {
                if (!synced) return@base null
                return@base SyncDocument().also {
                    it.epoch = state.epoch
                    it.devices[legacyDevice] = state.baseline
                }
            }
            // Bu cihazın payı "önceki"nin içinde de sayılmış: oradan düşülür
            val old = known.devices[legacyDevice]
            if (known.devices[state.deviceId] == null && known.epoch == state.epoch && old != null && synced) {
                known.devices[legacyDevice] = Sync.subtract(old, Sync.subtract(local.stats, state.baseline))
            }
            known
        }
        val doc = store.read().doc
        val ok = doc != null && doc.epoch >= written.epoch &&
            (doc.epoch > written.epoch || written.devices.keys.all { doc.devices[it] != null })
        if (!ok) throw CloudError.Offline()
    }

    /** İki belgenin birleşimi: aynı cihazın payında buluttaki, ayarlarda en son değiştirilen */
    internal fun joined(cloud: SyncDocument?, server: SyncDocument?): SyncDocument? {
        if (server == null) return cloud?.copy()
        val out = cloud?.copy() ?: return server.copy()
        if (server.epoch > out.epoch) {
            out.epoch = server.epoch
            out.devices = server.devices.copy()
        } else if (server.epoch == out.epoch) {
            // Sunucuda cihazların gerçek payları var: "önceki" toplamına gerek kalmaz
            out.devices[legacyDevice] = null
            for ((k, v) in server.devices.entries) if (out.devices[k] == null) out.devices[k] = v
        }
        for ((k, v) in server.settings.entries) {
            val mine = out.settings[k]
            if (mine == null) {
                out.settings[k] = v
            } else if (k == "joinedAt") {
                val a = mine.value.string ?: ""
                val b = v.value.string ?: ""
                if (b.isNotEmpty() && (a.isEmpty() || compareStrings(b, a) < 0)) out.settings[k] = v
            } else if (v.at > mine.at) {
                out.settings[k] = v
            }
        }
        val theirs = server.theme
        val mine = out.theme
        if (theirs != null && (mine == null || theirs.at > mine.at)) out.theme = theirs
        for ((k, v) in server.daily.entries) if (out.daily[k] == null) out.daily[k] = v
        return out
    }

    private suspend fun run(
        store: CloudStore, host: SyncHost, now: () -> Long, base: (CloudFile, SyncState, SyncLocal) -> SyncDocument?,
    ): SyncDocument {
        var conflicts = 0
        repeat(8) {
            val file = store.read()
            // Oturum bu arada kapandıysa durulur
            val state = host.syncState ?: throw CloudError.Cancelled()
            val local = host.syncLocal
            val out = Sync.merge(local, state, base(file, state, local), now())
            // Belge aynıysa yazılmaz
            if (file.doc?.json?.sameValue(out.upload.json) != true) {
                try {
                    store.write(out.upload, file)
                } catch (e: CloudError.Conflict) {
                    conflicts += 1
                    if (conflicts >= attempts) throw CloudError.Offline()
                    return@repeat
                }
            }
            // Yazarken telefonda tur bittiyse ya da ayar değiştiyse sonuç telefona yazılmaz, yeni hâliyle yeniden
            if (host.syncState != state || host.syncLocal != local) return@repeat
            host.commit(out.local, out.state, out.upload)
            return out.upload
        }
        throw CloudError.Offline()
    }
}

/** Uygulamanın modeli eşitlemenin telefondaki tarafı olarak (iOS'ta `AppModel` uzantısı) */
class ModelHost(private val model: AppModel) : SyncHost {
    /** İstatistik ve ayarlar kopyalanır: ağ beklenirken biten tur eski hâliyle karşılaştırılabilsin */
    override val syncLocal: SyncLocal get() = model.syncLocal.let { it.copy(stats = it.stats.copy(), settings = it.settings.copy()) }
    override val syncState: SyncState? get() = model.persistence.loadSyncState()
    override val syncedDocument: SyncDocument? get() = model.persistence.loadSyncDocument()
    override fun commit(local: SyncLocal, state: SyncState, doc: SyncDocument) {
        model.applySynced(local)
        model.persistence.save(state)
        model.persistence.save(doc)
    }
}
