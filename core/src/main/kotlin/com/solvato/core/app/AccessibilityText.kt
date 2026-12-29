// TalkBack metinleri (iOS'ta VoiceOver; erisilebilirlik-ipad.md §2): tur ekranlarında okunan ve duyurulan yazılar.
// iOS karşılığı App/AccessibilityText.swift; metinler aynı. Kural: soru turunda portedeki notanın adı ya da yeri hiçbir
// öğede okunmaz.
package com.solvato.core

import kotlin.math.abs

object AccessibilityText {
    /** Widget'ın dokunma ipucu; widget'ın kendi metni WidgetContent.accessibilityLabel */
    const val widgetTapHint = "Bugünün turunu başlatır."

    /** Tur üstündeki noktalar: "3. soru, 10 sorudan" */
    fun roundPosition(index: Int, count: Int): String = "${index + 1}. soru, $count sorudan"

    /** Anahtarın okunuşu: "Sol anahtarı" / "Fa anahtarı" */
    fun clefName(clef: Clef): String = if (clef == Clef.treble) "Sol anahtarı" else "Fa anahtarı"

    /** Soru portesi (nota adı ve yeri yok): "Porte: Sol anahtarı, bir nota" */
    fun noteStaff(clef: Clef): String = "Porte: ${clefName(clef)}, bir nota"

    /** Akor portesi: "Porte: Sol anahtarı, bir akor" */
    fun chordStaff(clef: Clef = Clef.treble): String = "Porte: ${clefName(clef)}, bir akor"

    /** Ritim portesi */
    const val rhythmStaff = "Porte: bir ritim"

    /** Kulak sorusunun çalma düğmesi (notanın adı okunmaz) */
    const val listen = "Dinle"

    /** İpucu düğmesinin durumu: "açık" / "kapalı" */
    fun hintState(on: Boolean): String = if (on) "açık" else "kapalı"

    /** Süre çubuğu: "Kalan süre 5 saniye" */
    fun timeLeft(seconds: Int): String = "Kalan süre $seconds saniye"

    /** Her saniye duyurulmaz; yalnız son 3 saniye */
    fun announcesTime(seconds: Int): Boolean = seconds in 1..3

    /** İlerleme'nin sağ üstündeki paylaş simgesi */
    const val shareWeeklyReport = "Haftalık raporu öğretmenine gönder"

    /** Profil'in sağ üstündeki dişli */
    const val openSettings = "Ayarlar"

    /** Açılır-kapanır satırın durumu (Yardım ve destek) */
    fun disclosure(expanded: Boolean): String = if (expanded) "genişletilmiş" else "daraltılmış"

    /** Ana sayfadaki seri hapının ipucu (dokununca seri balonu açılır) */
    const val streakHint = "Seri hakkında bilgi"

    /** Konu kartındaki yüzde halkası (iOS UI/PercentRing) */
    fun percentRing(percent: Int?): String = if (percent == null) "Henüz çözülmedi" else "Yüzde $percent doğru"

    /** Yıldızlar: "3 yıldızdan 2" */
    fun stars(value: Int, total: Int = 3): String = "$total yıldızdan $value"

    /** Kartın tek öğe olarak okunuşu: boş parçalar atlanır, virgülle birleşir ("Sol Anahtarı, %72, 10 soru") */
    fun join(parts: List<String?>): String = parts.mapNotNull { it?.trim(' ', '\t') }.filter { it.isNotEmpty() }.joinToString(", ")

    /** "Kelimelerle ritim" satırı: "Ankara, An ka ra, sekizlik ve iki onaltılık" */
    fun cityRhythm(p: CityPattern): String = "${p.city}, ${p.syllables.joinToString(" ")}, ${p.reading}"

    /** "Birlikte vur" dokunma alanı */
    const val cityTapArea = "Buraya dokun"

    /** Beşliler çemberi dilimi: "Sol majör, Mi minör, 1 diyez" */
    fun fifthsSlot(s: FifthsSlot): String = s.spoken

    /** Beşliler çemberi kartındaki porte: "Porte: Sol anahtarı, 1 diyez" */
    fun keyStaff(k: KeySpelling): String {
        val sig = if (k.signature == 0) "diyez ya da bemol yok" else "${abs(k.signature)} ${if (k.signature > 0) "diyez" else "bemol"}"
        return "Porte: Sol anahtarı, $sig"
    }
}

/**
 * Soru kartının TalkBack adı: nota sorusunda yalnız anahtar, ritimde "Porte: bir ritim", terim sorusunda terimin kendisi;
 * yazım ve kulak sorularında null (kendi öğeleri okunur)
 */
val QuizRound.promptAccessibilityLabel: String?
    get() {
        val q = question
        return when (q.category) {
            QuestionCategory.noteIdentification -> AccessibilityText.noteStaff(q.clef ?: Clef.treble)
            QuestionCategory.rhythm -> AccessibilityText.rhythmStaff
            QuestionCategory.musicalTerms -> if (termScore != null) (q.displayText ?: termText) else termText
            QuestionCategory.writing, QuestionCategory.ear -> null
        }
    }

/** Cevaptan sonra duyurulacak sonuç: mesaj alanındaki yazı; cevap yoksa null */
val QuizRound.answerAnnouncement: String? get() = message.announcement

/** Kontrolden ya da süre dolunca duyurulacak sonuç (mesaj alanındaki yazı); bekliyorsa null */
val ChordRound.answerAnnouncement: String? get() = message.announcement

/** Akor klavyesinde tuşun durumu TalkBack değeri olarak: "seçili", sonuçta "doğru" / "yanlış"; boşta null */
val PianoKey.stateAccessibilityValue: String?
    get() = when (state) {
        KeyState.selected -> "seçili"
        KeyState.correct -> "doğru"
        KeyState.wrong -> "yanlış"
        else -> null
    }
