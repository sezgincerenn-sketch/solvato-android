// Profil ve Ayarlar yazıları (web ProfileScreen.tsx, RankCard.tsx, SettingsScreen.tsx, NotesPicker.tsx; öğretmen kodu
// kartı docs/ozellikler/gezinme.md). iOS karşılığı App/ProfileSettingsContent.swift; Compose ekranları kullanır.
package com.solvato.core

import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class Option<T>(val value: T, val label: String)

object SettingsText {
    val goalText = mapOf(
        10 to "Günde 10 soru: rahat tempo.", 20 to "Günde 20 soru: düzenli çalışma.", 30 to "Günde 30 soru: hızlı ilerleme.",
        50 to "Günde 50 soru: yoğun tempo.",
    )

    /** Seviye satırının açıklaması */
    fun levelSub(s: Settings): String {
        if (s.level >= 3) return "Tüm sorular açık."
        val n = s.levelProgress.n
        return "Sonraki seviyeye: $n/50 soru" + (if (n > 0) " · %${jsRound(s.levelProgress.c.toDouble() / n * 100)} doğru" else "")
    }

    /** "Her gün 19:30'da", "Her gün 07:45'te" (Ayarlar'da artık gösterilmiyor; saat kendi satırında) */
    fun reminderSub(s: Settings): String? = if (s.reminder) "Her gün ${timeText(s.reminderHour, s.reminderMinute)}" else null

    /** 24 saat biçimi: "09:05" */
    fun clock(hour: Int, minute: Int): String = String.format(Locale.ROOT, "%02d:%02d", hour, minute)

    /**
     * Saat ve bulunma eki: "19:00'da", "07:45'te", "20:00'de". Ek, saatin okunuşundaki son sözcüğe uyar (dakika sıfırsa
     * saat: "on dokuz"da; değilse dakika: "kırk beş"te).
     */
    fun timeText(hour: Int, minute: Int): String = clock(hour, minute) + "'" + locativeSuffix(if (minute == 0) hour else minute)

    /** 0–59 arası sayının okunuşuna göre bulunma eki */
    internal fun locativeSuffix(n: Int): String {
        val ones = listOf("da", "de", "de", "te", "te", "te", "da", "de", "de", "da") // sıfır bir iki üç dört beş altı yedi sekiz dokuz
        val tens = listOf("da", "da", "de", "da", "ta", "de") // sıfır on yirmi otuz kırk elli
        return if (n % 10 != 0) ones[n % 10] else tens[(n / 10) % 6]
    }

    // Satır değerleri (ayarlar.md: her satırın sağında o anki değer, dokununca seçim penceresi)
    /** Günlük hedef penceresi: seçenek ve açıklaması */
    val goalOptions = listOf(Option(10, "rahat tempo"), Option(20, "düzenli çalışma"), Option(30, "hızlı ilerleme"), Option(50, "yoğun tempo"))
    fun goalValue(n: Int): String = "$n soru"
    val levelOptions = listOf(Option(1, "Başlangıç"), Option(2, "Orta"), Option(3, "İleri"))
    fun levelValue(l: Int): String = levelOptions.firstOrNull { it.value == l }?.label ?: ""
    val clefOptions = listOf(Option(ClefChoice.treble, "Sol"), Option(ClefChoice.bass, "Fa"), Option(ClefChoice.both, "İkisi de"))
    fun clefValue(c: ClefChoice): String = clefOptions.firstOrNull { it.value == c }?.label ?: ""
    val inputOptions = listOf(Option(InputMode.piano, "Klavye"), Option(InputMode.choice, "Şıklar"))
    fun inputValue(m: InputMode): String = inputOptions.firstOrNull { it.value == m }?.label ?: ""
    val themeOptions = listOf(Option(ThemeMode.system, "Sistem"), Option(ThemeMode.dark, "Koyu"), Option(ThemeMode.light, "Açık"))
    fun themeValue(t: ThemeMode): String = themeOptions.firstOrNull { it.value == t }?.label ?: ""

    /** "Hepsi" ya da seçili notalar ("Do Re Mi Sol"); sığmazsa ekran sondan kısaltır */
    fun notesValue(notes: List<String>): String =
        if (notes.size >= allNotes.size) "Hepsi" else allNotes.filter { it in notes }.joinToString(" ")

    /**
     * Ayarlar'daki "Çalışılacak notalar" satırı: anahtar seçimine göre; iki anahtarda listeler farklıysa
     * "Sol: Hepsi · Fa: Do Re Mi" (ogretmen-kodu-2.md)
     */
    fun notesValue(s: Settings): String = when (s.clef) {
        ClefChoice.treble -> notesValue(s.notes)
        ClefChoice.bass -> notesValue(s.notesBass)
        ClefChoice.both ->
            if (s.notes == s.notesBass) notesValue(s.notes) else "Sol: ${notesValue(s.notes)} · Fa: ${notesValue(s.notesBass)}"
    }

    /** Çalışılacak notalar ekranının bir bölümü */
    data class NotesSection(val clef: Clef, val title: String)

    /** Çalışılacak notalar ekranının bölümleri: öğrencinin anahtar seçimine göre sol, fa ya da ikisi */
    fun notesSections(clef: ClefChoice): List<NotesSection> {
        val all = listOf(NotesSection(Clef.treble, "Sol anahtarı"), NotesSection(Clef.bass, "Fa anahtarı"))
        return when (clef) {
            ClefChoice.treble -> listOf(all[0])
            ClefChoice.bass -> listOf(all[1])
            ClefChoice.both -> all
        }
    }

    /** Seviye seçimi (`s` değişir): farklı seviyede sayaç sıfırlanır, aynı seviyede dokunulmaz */
    fun setLevel(l: Int, s: Settings) {
        if (l == s.level) return
        s.level = l
        s.levelProgress = LevelProgress(0, 0)
    }

    // Çalışılacak notalar (web NotesPicker)
    val notePresets: List<Pair<String, List<String>>> = listOf(
        "Do Re Mi" to listOf("Do", "Re", "Mi"), "Do – Sol" to listOf("Do", "Re", "Mi", "Fa", "Sol"), "Hepsi" to allNotes,
    )

    fun notesSummary(notes: List<String>): String =
        if (notes.size >= allNotes.size) "Tüm notalar soruluyor. Bir süre yalnızca birkaç notaya odaklanmak için daralt (en az 3)."
        else "Nota sorularında yalnızca ${notes.joinToString(" ")} çıkar."

    /** Notaya dokununca: aç/kapat, en az 3 kalır, sıra Do…Si */
    fun toggleNote(n: String, value: List<String>): List<String> {
        val next = if (n in value) value.filter { it != n } else value + n
        if (next.size < TeacherCode.minNotes) return value
        return allNotes.filter { it in next }
    }
}

object ProfileText {
    internal val months = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

    /** "Porte Gezgini ünvanı · 3 Kasım 2026'den beri". Web joinedAt'i UTC gece yarısı okuyup yerel tarihle yazar. */
    fun subtitle(rankLabel: String, joinedAt: String, clock: DayClock): String {
        var s = "$rankLabel ünvanı"
        val p = joinedAt.split("-").mapNotNull { it.toIntOrNull() }
        if (p.size == 3) {
            val d = runCatching {
                LocalDate.of(p[0], 1, 1).plusMonths((p[1] - 1).toLong()).plusDays((p[2] - 1).toLong()).atStartOfDay(ZoneOffset.UTC).toInstant()
            }.getOrNull()
            if (d != null) s += " · ${clock.day(d)} ${months[clock.month(d) - 1]} ${clock.year(d)}'den beri"
        }
        return s
    }

    /** Profildeki ünvan listesi: bir önceki, şimdiki, sonraki üçü; son ünvan hep görünür (web visibleRanks). 0'dan sıra. */
    fun visibleRanks(rank: Int): List<Int> {
        val cur = rank - 1
        val from = max(0, cur - 1)
        val to = min(Ranks.all.size - 1, cur + 3)
        val list = (from..to).toMutableList()
        if (to < Ranks.all.size - 1) list += Ranks.all.size - 1
        return list
    }

    /**
     * Profil'deki öğretmen kodu kartı: başlık, alt yazı ve öne çıkıp çıkmadığı. Kod uygulanmışsa kod; değilse tanıtımdaki
     * öğretmen sorusuna göre (Öğretmenim var / Ben öğretmenim kart mor çerçeveyle öne çıkar).
     */
    data class TeacherCard(
        val title: String,
        val sub: String,
        val highlight: Boolean,
        /** Kod uygulanmışsa altta açıklama ve iki düğme ("Diğer konuları da göster", "Kodu kaldır") */
        val applied: Boolean,
    )

    fun teacherCard(s: Settings): TeacherCard {
        if (s.teacherCode.isNotEmpty()) return TeacherCard("Öğretmen kodu", "Uygulandı · ${s.teacherCode}", false, true)
        return when (s.teacherRole) {
            TeacherRole.student -> TeacherCard("Öğretmen kodunu gir", "Öğretmeninin gönderdiği kodu yaz", true, false)
            TeacherRole.teacher -> TeacherCard("Öğrenci kodu hazırla", "Öğrencilerine konu, seviye ve hedef gönder", true, false)
            TeacherRole.solo, TeacherRole.unset ->
                TeacherCard("Öğretmen kodu", "Öğretmeninin kodunu gir ya da öğrencine kod hazırla", false, false)
        }
    }

    const val teacherNote = "Öğretmeninin konuları Ana sayfada üstte. Diğer konuları da açık tutabilirsin."
    fun showRestLabel(on: Boolean): String = if (on) "Diğer konular açık ✓" else "Diğer konuları da göster"

    /** Toplam çözülen soru */
    fun solved(stats: AppStats): Int = stats.dailyQuestions.values.sum()
}
