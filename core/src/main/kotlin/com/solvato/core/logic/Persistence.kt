// Kalıcı depolama: ayarlar, istatistikler, tema, günün meydan okuması kayıtları, "yan çevir" ipucu, son açılan ders,
// hesap ve eşitleme kaydı, analitik kaydı, gizlilik onayı. iOS karşılığı Logic/Persistence.swift: anahtar adları ve
// içerik biçimi aynı (adlar değişmez). Her anahtar bir dosya; atomik yazılır. Android'de klasör uygulamanın iç deposu
// (yalnız uygulama okur); son açılan ders yedeğe girmeyen klasörde (Context.noBackupFilesDir).
package com.solvato.core

import java.io.File

/** Anahtar → metin deposu (web localStorage gibi) */
interface KeyValueStore {
    fun read(key: String): String?
    /** null siler */
    fun write(key: String, value: String?)
}

/** Bellekte depo (testler ve önizleme) */
class MemoryStore(initial: Map<String, String> = emptyMap()) : KeyValueStore {
    private val values = initial.toMutableMap()
    @Synchronized override fun read(key: String): String? = values[key]
    @Synchronized override fun write(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}

/** Dosya tabanlı depo: her anahtar bir dosya, atomik yazılır (önce geçici dosya, sonra yeniden adlandırma) */
class FileStore(
    val directory: File,
    /** Yedeğe girmeyen anahtarlar bu klasörde */
    val noBackupDirectory: File = File(directory, "NoBackup"),
    val noBackupKeys: Set<String> = setOf(Persistence.lastLessonKey),
) : KeyValueStore {
    init {
        directory.mkdirs()
        noBackupDirectory.mkdirs()
    }

    fun file(key: String): File = File(if (key in noBackupKeys) noBackupDirectory else directory, key)

    override fun read(key: String): String? = runCatching { file(key).readText(Charsets.UTF_8) }.getOrNull()

    @Synchronized override fun write(key: String, value: String?) {
        val f = file(key)
        if (value == null) {
            f.delete()
            return
        }
        runCatching {
            val tmp = File(f.parentFile, ".${f.name}.tmp")
            tmp.writeText(value, Charsets.UTF_8)
            if (!tmp.renameTo(f)) {
                f.delete()
                tmp.renameTo(f)
            }
        }
    }
}

/** Uygulamanın kalıcı verileri, web'deki anahtar adları ve biçimleriyle */
class Persistence(val store: KeyValueStore) {
    // Ayarlar (pianote_settings_v1)
    /** Kayıt yoksa ya da bozuksa varsayılanlar; eksik alanlar varsayılanla tamamlanır */
    fun loadSettings(): Settings = JSON.parseOrNull(store.read(Settings.storageKey))?.let { Settings.from(it) } ?: Settings()

    fun save(s: Settings) = store.write(Settings.storageKey, s.json.serialized)

    // İstatistikler (notausta_stats_v1)
    fun loadStats(): AppStats = JSON.parseOrNull(store.read(AppStats.storageKey))?.let { AppStats.from(it) } ?: AppStats()

    fun save(s: AppStats) = store.write(AppStats.storageKey, s.json.serialized)

    /** Ayarlar › İlerlemeyi sıfırla: istatistikler sıfırlanır. Ayarlar ve günün meydan okuması kayıtları kalır. */
    fun resetProgress() {
        val s = AppStats()
        s.history = emptyList()
        s.dailyAccuracy = OrderedMap()
        save(s)
    }

    // Tema (pianote_theme_v1)
    fun loadTheme(): ThemeMode = ThemeMode.stored(store.read(ThemeMode.storageKey))
    fun save(t: ThemeMode) = store.write(ThemeMode.storageKey, t.rawValue)

    // Günün meydan okuması (notalik-daily)
    fun loadDaily(): Map<String, DailyRecord> {
        val o = JSON.parseOrNull(store.read(Games.dailyStorageKey))?.obj ?: return emptyMap()
        val out = LinkedHashMap<String, DailyRecord>()
        for ((k, v) in o.entries) {
            val date = v["date"]?.string ?: continue
            val c = v["correct"]?.int ?: continue
            val sec = v["sec"]?.int ?: continue
            out[k] = DailyRecord(date, c, sec, v["marks"]?.string ?: "")
        }
        return out
    }

    /** Yalnız ilk deneme kaydedilir */
    fun saveDaily(rec: DailyRecord) {
        val o = JSON.parseOrNull(store.read(Games.dailyStorageKey))?.obj ?: OrderedMap()
        if (o[rec.date] != null) return
        o[rec.date] = rec.json
        store.write(Games.dailyStorageKey, JSON.Obj(o).serialized)
    }

    /** Eşitlemeden gelen bütün meydan okuma kayıtları (gün sırasıyla) */
    fun saveAllDaily(records: Map<String, DailyRecord>) {
        val o = OrderedMap(records.keys.sortedWith(::compareStrings).map { it to records[it]!!.json })
        store.write(Games.dailyStorageKey, JSON.Obj(o).serialized)
    }

    fun dailyStreak(now: Now): Int = Games.dailyStreak(loadDaily().keys, now)

    // Oynanan meydan okumalar (solvato_played_challenges_v1): konu, seviye ve tohum; eşitlenmez, bu telefonun
    private fun playedId(c: GameCategory, level: Int, seed: Int) = "${c.rawValue}-$level-$seed"
    private fun playedChallenges(): List<String> = store.read(playedChallengesKey)?.split("\n")?.filter { it.isNotEmpty() } ?: emptyList()
    fun hasPlayedChallenge(c: GameCategory, level: Int, seed: Int): Boolean = playedId(c, level, seed) in playedChallenges()
    fun markChallengePlayed(c: GameCategory, level: Int, seed: Int) {
        if (hasPlayedChallenge(c, level, seed)) return
        store.write(playedChallengesKey, (playedChallenges() + playedId(c, level, seed)).takeLast(playedLimit).joinToString("\n"))
    }

    // "Yan çevir" ipucu (notalik_rotate_hint_v1): kaç kez gösterildi, 99 = bir daha gösterme
    fun rotateHintCount(): Int = store.read(rotateHintKey)?.toIntOrNull() ?: 0
    fun bumpRotateHint(done: Boolean = false) = store.write(rotateHintKey, (if (done) 99 else rotateHintCount() + 1).toString())

    // Çalışma'da son açılan ders (solvato_last_lesson_v1, yedeğe girmez)
    fun lastLesson(): String? = store.read(lastLessonKey)
    fun setLastLesson(id: String) = store.write(lastLessonKey, id)

    // Hesap
    fun loadSyncState(): SyncState? = JSON.parseOrNull(store.read(SyncState.storageKey))?.let { SyncState.from(it) }
    fun save(s: SyncState?) = store.write(SyncState.storageKey, s?.json?.serialized)
    /** Son eşitlenen belgenin kopyası (`solvato_sync_doc_v1`): dosya sonradan yoksa silindiği buradan anlaşılır */
    fun loadSyncDocument(): SyncDocument? = JSON.parseOrNull(store.read(syncDocumentKey))?.let { SyncDocument.from(it) }
    fun save(d: SyncDocument?) = store.write(syncDocumentKey, d?.json?.serialized)
    fun loadAccount(): AccountRecord? = JSON.parseOrNull(store.read(AccountRecord.storageKey))?.let { AccountRecord.from(it) }
    fun save(a: AccountRecord?) = store.write(AccountRecord.storageKey, a?.json?.serialized)

    // Kullanım sayımları (solvato_analytics_v1). Çıkışta silinmez: anahtar hesaptan bağımsız. Kaydın yorumu (eski biçim
    // dahil) `AppModel.startAnalytics`te
    fun loadAnalytics(): JSON? = JSON.parseOrNull(store.read(AnalyticsState.storageKey))
    fun save(a: AnalyticsState) = store.write(AnalyticsState.storageKey, a.json.serialized)

    // Gizlilik onayı (solvato_privacy_consent_v1): tanıtımın ilk adımında onaylandığı gün (YYYY-MM-DD)
    fun privacyConsent(): String? = store.read(privacyConsentKey)
    fun setPrivacyConsent(day: String?) = store.write(privacyConsentKey, day)

    /** Ayarlar › Çıkış yap: telefon ilk kurulum gibi boşalır */
    fun wipeAll() {
        for (k in allKeys) store.write(k, null)
    }

    companion object {
        const val lastLessonKey = "solvato_last_lesson_v1"
        const val rotateHintKey = "notalik_rotate_hint_v1"
        const val syncDocumentKey = "solvato_sync_doc_v1"
        const val playedChallengesKey = "solvato_played_challenges_v1"
        private const val playedLimit = 1000
        const val privacyConsentKey = "solvato_privacy_consent_v1"

        /** Uygulamanın bütün kayıtları (çıkışta silinir; analitik kaydı ve gizlilik onayı hariç) */
        val allKeys = listOf(
            Settings.storageKey, AppStats.storageKey, ThemeMode.storageKey, Games.dailyStorageKey, rotateHintKey, lastLessonKey,
            SyncState.storageKey, syncDocumentKey, AccountRecord.storageKey, playedChallengesKey,
        )
    }
}
