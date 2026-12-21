// Cihazlar arası eşitleme: hesaptaki ilerleme belgesi ve birleştirme kuralları (hesap.md "Kurallar"). iOS karşılığı
// Logic/Sync.swift; belge biçimi aynı, böylece aynı Google hesabı iPhone ve Android'de aynı ilerlemeyi görür.
// İstatistikler cihaz payıyla tutulur: her cihazın kendi eklediği istatistik ayrı durur (yalnız o cihaz yazar).
// Telefondaki istatistik = diğer cihazların payı (taban) + bu cihazın payı.
package com.solvato.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/** Ayar ya da tema değeri ve son değiştirildiği an (ms). Ayarlarda en son değiştirilen kazanır. */
data class Stamped(val value: JSON, val at: Long) {
    val json: JSON get() = JSON.obj("v" to value, "t" to JSON.of(at))

    companion object {
        fun from(json: JSON?): Stamped? {
            val v = json?.get("v") ?: return null
            val t = json["t"]?.long ?: return null
            return Stamped(v, t)
        }
    }
}

val DailyRecord.json: JSON
    get() = JSON.obj("date" to JSON.of(date), "correct" to JSON.of(correct), "sec" to JSON.of(sec), "marks" to JSON.of(marks))

fun DailyRecord.Companion.from(json: JSON?): DailyRecord? {
    val j = json ?: return null
    val d = j["date"]?.string ?: return null
    val c = j["correct"]?.int ?: return null
    val s = j["sec"]?.int ?: return null
    return DailyRecord(d, c, s, j["marks"]?.string ?: "")
}

/** Hesaptaki ilerleme belgesi (sunucuda tek JSON olarak saklanır; `GET/PUT /sync`) */
class SyncDocument {
    /** İlerlemeyi sıfırla her seferinde bir artırır; daha eski dönemin payları geçersiz */
    var epoch = 0
    /** Cihaz kimliği → o cihazın eklediği istatistik */
    var devices = OrderedMap<AppStats>()
    /** Eşitlenen ayar alanı → değer */
    var settings = OrderedMap<Stamped>()
    var theme: Stamped? = null
    /** Günün meydan okuması: gün → ilk oynanan */
    var daily = OrderedMap<DailyRecord>()

    fun copy(): SyncDocument = SyncDocument().also {
        it.epoch = epoch
        it.devices = devices.mapValues { s -> s.copy() }
        it.settings = settings.copy()
        it.theme = theme
        it.daily = daily.copy()
    }

    private fun fields() = listOf(epoch, devices, settings, theme, daily)
    override fun equals(other: Any?) = other is SyncDocument && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    val json: JSON
        get() {
            val o = OrderedMap<JSON>()
            o["format"] = JSON.of(format)
            o["epoch"] = JSON.of(epoch)
            o["devices"] = JSON.Obj(devices.mapValues { it.json })
            o["settings"] = JSON.Obj(settings.mapValues { it.json })
            theme?.let { o["theme"] = it.json }
            o["daily"] = JSON.Obj(daily.mapValues { it.json })
            return JSON.Obj(o)
        }

    companion object {
        /** Biçim sürümü: sunucu belgeyi okumaz, yalnız saklar; uygulama tanımadığı sürümü değiştirmez */
        const val format = 1

        fun from(json: JSON): SyncDocument = SyncDocument().also { d ->
            d.epoch = json["epoch"]?.int ?: 0
            d.devices = json["devices"]?.obj?.mapValues { AppStats.from(it) } ?: OrderedMap()
            d.settings = OrderedMap((json["settings"]?.obj?.entries ?: emptyList()).mapNotNull { (k, v) -> Stamped.from(v)?.let { k to it } })
            d.theme = Stamped.from(json["theme"])
            d.daily = OrderedMap((json["daily"]?.obj?.entries ?: emptyList()).mapNotNull { (k, v) -> DailyRecord.from(v)?.let { k to it } })
        }
    }
}

/** Telefondaki eşitleme kaydı (`solvato_sync_v1`; hesap yoksa yok) */
class SyncState(
    /** Bu kurulumun kimliği (giriş yapınca yeni; çıkışta silinir) */
    var deviceId: String,
) {
    /** Bilinen sıfırlama dönemi */
    var epoch = 0
    /** Diğer cihazların payı (son eşitlemede telefona eklenen) */
    var baseline = Sync.emptyStats
    /** Ayar alanlarının son değiştirildiği an (ms) */
    var settingsAt = OrderedMap<Long>()
    /** Değişikliği fark etmek için ayarların son bilinen hali */
    var settingsSnapshot = OrderedMap<JSON>()
    var themeAt = 0L
    /** Son başarılı eşitleme (ms); 0 = hiç */
    var lastSyncAt = 0L
    /** Gönderilmemiş değişiklik var */
    var pending = true

    fun copy(): SyncState = SyncState(deviceId).also {
        it.epoch = epoch
        it.baseline = baseline.copy()
        it.settingsAt = settingsAt.copy()
        it.settingsSnapshot = settingsSnapshot.copy()
        it.themeAt = themeAt
        it.lastSyncAt = lastSyncAt
        it.pending = pending
    }

    private fun fields() = listOf(deviceId, epoch, baseline, settingsAt, settingsSnapshot, themeAt, lastSyncAt, pending)
    override fun equals(other: Any?) = other is SyncState && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    val json: JSON
        get() {
            val o = OrderedMap<JSON>()
            o["deviceId"] = JSON.of(deviceId)
            o["epoch"] = JSON.of(epoch)
            o["baseline"] = baseline.json
            o["settingsAt"] = JSON.Obj(settingsAt.mapValues { JSON.of(it) })
            o["settingsSnapshot"] = JSON.Obj(settingsSnapshot)
            o["themeAt"] = JSON.of(themeAt)
            o["lastSyncAt"] = JSON.of(lastSyncAt)
            o["pending"] = JSON.of(pending)
            return JSON.Obj(o)
        }

    companion object {
        const val storageKey = "solvato_sync_v1"

        fun from(json: JSON): SyncState? {
            val id = json["deviceId"]?.string ?: return null
            return SyncState(id).also { s ->
                s.epoch = json["epoch"]?.int ?: 0
                s.baseline = json["baseline"]?.let { AppStats.from(it) } ?: Sync.emptyStats
                s.settingsAt = OrderedMap((json["settingsAt"]?.obj?.entries ?: emptyList()).mapNotNull { (k, v) -> v.long?.let { k to it } })
                s.settingsSnapshot = json["settingsSnapshot"]?.obj ?: OrderedMap()
                s.themeAt = json["themeAt"]?.long ?: 0
                s.lastSyncAt = json["lastSyncAt"]?.long ?: 0
                s.pending = json["pending"]?.bool ?: true
            }
        }
    }
}

/** Telefondaki eşitlenen veriler */
data class SyncLocal(val stats: AppStats, val settings: Settings, val theme: ThemeMode, val daily: Map<String, DailyRecord>)

/** Birleştirme sonucu: telefona yazılacak veri, yeni eşitleme kaydı, sunucuya gidecek belge */
data class SyncMerge(val local: SyncLocal, val state: SyncState, val upload: SyncDocument)

object Sync {
    /** Eşitlenen ayar alanları. Eşitlenmeyenler (cihaza özgü): hatırlatma ve saati, tanıtım ve ipuçlarının görülmesi… */
    val settingsKeys = listOf(
        "soundKeys", "notes", "timer", "haptics", "inputMode", "keyLabels", "dailyGoal", "level", "clef", "levelProgress",
        "name", "avatarColor", "joinedAt", "teacherCode", "topics", "showRestTopics", "teacherRole", "solvato_notesBass",
    )

    /** Boş istatistik (sıfırlanmış kayıtla aynı biçim) */
    val emptyStats: AppStats
        get() = AppStats().also {
            it.history = emptyList()
            it.dailyAccuracy = OrderedMap()
        }

    // Ayar değişikliklerini damgalama
    /** Ayarların eşitlenen alanları JSON olarak */
    fun settingsFields(s: Settings): OrderedMap<JSON> {
        val o = s.json.obj!!
        return OrderedMap(settingsKeys.mapNotNull { k -> o[k]?.let { k to it } })
    }

    /** Ayar ya da tema değişti: değişen alanlar şimdiki anla damgalanır, gönderilecek değişiklik işaretlenir */
    fun noteChanges(state: SyncState, settings: Settings, theme: ThemeMode, now: Long) {
        val fields = settingsFields(settings)
        for ((k, v) in fields.entries) {
            if (state.settingsSnapshot[k]?.let { !it.sameValue(v) } ?: true) state.settingsAt[k] = now
        }
        state.settingsSnapshot = fields
        state.pending = true
    }

    fun noteThemeChange(state: SyncState, now: Long) {
        state.themeAt = now
        state.pending = true
    }

    // Birleştirme
    /**
     * Telefondaki veriyi hesaptaki belgeyle birleştirir. `remote` null ise hesap boş (ilk bağlanma). `now` ms.
     */
    fun merge(local: SyncLocal, state: SyncState, remote: SyncDocument?, now: Long): SyncMerge {
        val doc = remote?.copy() ?: SyncDocument()
        val st = state.copy()
        var stats = local.stats

        // Başka cihazda ilerleme sıfırlandı: bu telefondaki istatistik de sıfırlanır
        if (doc.epoch > st.epoch) {
            stats = emptyStats
            st.baseline = emptyStats
            st.epoch = doc.epoch
        } else if (doc.epoch < st.epoch) {
            // Bu telefonda sıfırlandı, sunucu henüz bilmiyor: eski dönemin payları silinir
            doc.epoch = st.epoch
            doc.devices = OrderedMap()
        }

        // İstatistik: bu cihazın payı güncellenir; telefon = diğerleri + bu cihaz
        val own = subtract(stats, st.baseline)
        doc.devices[st.deviceId] = own
        val others = combine(doc.devices.entries.filter { it.first != st.deviceId }.map { it.second })
        stats = combine(listOf(others, own))
        st.baseline = others

        // Ayarlar: alan alan, en son değiştirilen kazanır; ilk açılış tarihinde en eskisi
        val fields = settingsFields(local.settings)
        for (k in settingsKeys) {
            val mine = fields[k]?.let { Stamped(it, st.settingsAt[k] ?: 0) }
            val theirs = doc.settings[k]
            val win: Stamped? = if (k == "joinedAt") {
                val dates = listOfNotNull(mine, theirs).filter { (it.value.string ?: "") != "" }
                dates.minWithOrNull { a, b -> compareStrings(a.value.string ?: "", b.value.string ?: "") } ?: mine ?: theirs
            } else if (mine != null && theirs != null) {
                // Eşitlikte hesaptaki kazanır (giriş yapan cihazın damgasız ayarları hesabı ezmesin)
                if (theirs.at >= mine.at) theirs else mine
            } else {
                mine ?: theirs
            }
            if (win == null) continue
            fields[k] = win.value
            doc.settings[k] = win
            st.settingsAt[k] = win.at
        }
        val settings = applying(fields, local.settings)
        st.settingsSnapshot = settingsFields(settings)

        // Tema
        var theme = local.theme
        val t = doc.theme
        val raw = t?.value?.string
        if (t != null && t.at >= st.themeAt && raw != null) {
            theme = ThemeMode.stored(raw)
            st.themeAt = t.at
        } else {
            doc.theme = Stamped(JSON.of(local.theme.rawValue), st.themeAt)
        }

        // Günün meydan okuması: her gün için ilk oynanan (hesapta olan) kalır
        val daily = local.daily.toMutableMap()
        for (day in (local.daily.keys + doc.daily.keys).toSortedSet(::compareStrings)) {
            val r = doc.daily[day]
            if (r != null) daily[day] = r else local.daily[day]?.let { doc.daily[day] = it }
        }

        st.lastSyncAt = now
        st.pending = false
        return SyncMerge(SyncLocal(stats, settings, theme, daily), st, doc)
    }

    /** Ayarların eşitlenen alanlarını JSON'dan uygular (diğer alanlar olduğu gibi) */
    internal fun applying(fields: OrderedMap<JSON>, s: Settings): Settings {
        val o = s.json.obj!!
        for ((k, v) in fields.entries) o[k] = v
        return Settings.from(JSON.Obj(o)) ?: s
    }

    // İstatistik aritmetiği
    /**
     * Cihaz paylarının birleşimi: sayılar toplanır; seri en son oynanan cihazınki (eşitse en uzunu); yıldızlarda en iyisi;
     * son turlar tarih sırasıyla (en çok 100); konu doğrulukları son 60 gün. Sözlüklerin anahtar sırası korunur.
     */
    fun combine(parts: List<AppStats>): AppStats {
        val out = emptyStats
        val history = mutableListOf<RoundRecord>()
        var stars = OrderedMap<Int>()
        var topics = OrderedMap<OrderedMap<Tally>>()
        var anyTopics = false
        var lastDay: LocalDate? = null
        for (p in parts) {
            out.totalPoints += p.totalPoints
            out.totalSessions += p.totalSessions
            out.studySeconds += p.studySeconds
            p.dailyStudy?.let { d -> out.dailyStudy = add(out.dailyStudy ?: OrderedMap(), d, Int::plus) }
            out.dailyLog = add(out.dailyLog, p.dailyLog, Int::plus)
            out.dailyQuestions = add(out.dailyQuestions, p.dailyQuestions, Int::plus)
            out.noteStats = add(out.noteStats, p.noteStats, ::addTally)
            for (k in CategoryAccuracy.keys) out.categoryAccuracy[k] = addTally(out.categoryAccuracy[k], p.categoryAccuracy[k])
            out.dailyAccuracy = add(out.dailyAccuracy ?: OrderedMap(), p.dailyAccuracy ?: OrderedMap(), ::addTally)
            // Paylar ayrık: bir tur yalnız onu çözen cihazın payında
            history += p.history ?: emptyList()
            p.bestStars?.let { b -> stars = add(stars, b) { a, c -> max(a, c) } }
            p.dailyTopics?.let { t ->
                anyTopics = true
                topics = add(topics, t) { a, b -> add(a, b, ::addTally) }
            }
            // Seri: en son oynanan günün serisi
            val d = playDate(p.lastPlayDate)
            if (d != null) {
                val ld = lastDay
                if (ld == null || d > ld) {
                    lastDay = d
                    out.lastPlayDate = p.lastPlayDate
                    out.streak = p.streak
                } else if (d == ld) {
                    out.streak = max(out.streak, p.streak)
                }
            }
        }
        out.history = history.sortedByDescending { it.at }.take(AppStats.historyMax)
        out.bestStars = if (stars.isEmpty) null else stars
        if (anyTopics) {
            val keep = topics.keys.sortedWith(::compareStrings).takeLast(AppStats.topicDays).toSet()
            out.dailyTopics = OrderedMap(topics.entries.filter { it.first in keep })
        }
        return out
    }

    /**
     * Bu cihazın payı: telefondaki − taban (sayılar; eksiye düşmez). Seri, yıldızlar ve son oynama telefondaki gibi; son
     * turlardan tabanda olmayanlar.
     */
    fun subtract(a: AppStats, base: AppStats): AppStats {
        val out = emptyStats
        out.totalPoints = max(0, a.totalPoints - base.totalPoints)
        out.totalSessions = max(0, a.totalSessions - base.totalSessions)
        out.studySeconds = max(0, a.studySeconds - base.studySeconds)
        a.dailyStudy?.let { d -> out.dailyStudy = minus(d, base.dailyStudy ?: OrderedMap()) { x, y -> max(0, x - y) } }
        out.dailyLog = minus(a.dailyLog, base.dailyLog) { x, y -> max(0, x - y) }
        out.dailyQuestions = minus(a.dailyQuestions, base.dailyQuestions) { x, y -> max(0, x - y) }
        out.noteStats = minus(a.noteStats, base.noteStats, ::subTally)
        for (k in CategoryAccuracy.keys) out.categoryAccuracy[k] = subTally(a.categoryAccuracy[k], base.categoryAccuracy[k])
        out.dailyAccuracy = minus(a.dailyAccuracy ?: OrderedMap(), base.dailyAccuracy ?: OrderedMap(), ::subTally)
        a.dailyTopics?.let { t -> out.dailyTopics = minus(t, base.dailyTopics ?: OrderedMap()) { x, y -> minus(x, y, ::subTally) } }
        val baseRounds = (base.history ?: emptyList()).map(::roundKey).toSet()
        out.history = (a.history ?: emptyList()).filter { roundKey(it) !in baseRounds }
        out.bestStars = a.bestStars?.copy()
        out.streak = a.streak
        out.lastPlayDate = a.lastPlayDate
        return out
    }

    /** Bir turun kimliği: bitiş anı (ms), adı ve sonucu. Aynı milisaniyede aynı sonuçla iki tur bitmez. */
    internal fun roundKey(r: RoundRecord): String = "${r.at}|${r.label}|${r.correct}/${r.total}|${r.sec ?: -1}"

    internal fun addTally(a: Tally, b: Tally) = Tally(a.correct + b.correct, a.total + b.total)
    internal fun subTally(a: Tally, b: Tally) = Tally(max(0, a.correct - b.correct), max(0, a.total - b.total))

    /** İki sözlüğün birleşimi; ortak anahtarda `f`. Sıra: `a`nınki, sonra `b`deki yeni anahtarlar. */
    internal fun <V> add(a: OrderedMap<V>, b: OrderedMap<V>, f: (V, V) -> V): OrderedMap<V> {
        val out = a.copy()
        for ((k, y) in b.entries) out[k] = a[k]?.let { f(it, y) } ?: y
        return out
    }

    /** `a`nın anahtarlarında `a − b`; sonucu boş/sıfır olanlar atılır */
    internal fun <V> minus(a: OrderedMap<V>, b: OrderedMap<V>, f: (V, V) -> V): OrderedMap<V> {
        val out = OrderedMap<V>()
        for ((k, v) in a.entries) {
            val r = b[k]?.let { f(v, it) } ?: v
            if (!isZero(r)) out[k] = r
        }
        return out
    }

    private fun isZero(v: Any?): Boolean = when (v) {
        is Int -> v == 0
        is Tally -> v == Tally.zero
        is OrderedMap<*> -> v.isEmpty
        else -> false
    }

    private val playDateFormat = DateTimeFormatter.ofPattern("MMM dd yyyy", Locale.US)

    /** "Wed Nov 18 2026" (JS toDateString) → gün (haftanın günü okunmaz) */
    internal fun playDate(s: String): LocalDate? {
        if (s.isEmpty()) return null
        val parts = s.split(" ")
        if (parts.size != 4) return null
        return runCatching { LocalDate.parse(parts.drop(1).joinToString(" "), playDateFormat) }.getOrNull()
    }
}

/** Swift String karşılaştırması (Unicode skaler sırası); ASCII anahtarlarda Kotlin compareTo ile aynı */
internal fun compareStrings(a: String, b: String): Int {
    val x = a.codePoints().toArray()
    val y = b.codePoints().toArray()
    for (i in 0 until minOf(x.size, y.size)) if (x[i] != y[i]) return x[i].compareTo(y[i])
    return x.size.compareTo(y.size)
}

