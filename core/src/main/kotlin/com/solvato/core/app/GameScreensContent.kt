// Oyunlar ekranlarının yazıları: liste, günün meydan okuması, arkadaşına meydan oku ve oyun sonucu (günlük / yeni kod /
// karşılaştırma). Web GamesScreen.tsx, GameResultScreen.tsx, gameShared.ts; iOS App/GameScreensContent.swift.
package com.solvato.core

object GameScreens {
    const val invalidCode = "Kod geçersiz. 8 karakteri kontrol et."
    /** Aynı kod aynı telefonda bir kez oynanır (AppModel.acceptChallenge) */
    const val alreadyPlayed = "Bu meydan okumayı zaten oynadın."

    /** Listedeki günün meydan okuması satırı */
    fun dailySub(today: DailyInfo): String = "Herkese aynı ${Games.length} soru · bugün ${today.category.label}"
    fun dailyStatus(played: DailyRecord?): String = played?.let { "Bugün oynandı · ${it.correct}/${Games.length}" } ?: "Bugün henüz oynanmadı"

    /** Paylaşılan oyun mesajlarının ortak kalıbı (Ceren, 27 Aralık: üçü tutarlı): başlık, sonuç, renkli kareler */
    internal fun shareText(title: String, category: GameCategory, correct: Int, sec: Int, marks: String): String =
        "🎹 Solfado · $title\n${category.label} · $correct/${Games.length} · ${Games.formatSeconds(sec)}\n$marks"

    fun dailyShareText(no: Int, category: GameCategory, correct: Int, sec: Int, marks: String): String =
        shareText("Günün meydan okuması #$no", category, correct, sec, marks)

    /** Bugün oynandıysa sonucun altında: üst üste kaç gündür oynandığı (2 ve üstü) */
    fun dailyStreakNote(streak: Int): String? = if (streak > 1) "$streak gündür üst üste oynuyorsun." else null

    /** Bugün oynandıysa "Sonucu paylaş"ın altında (günde bir kez; gece yarısı yenisi açılır) */
    const val dailyNext = "Yeni meydan okuma yarın"

    val dailyIntro =
        "Herkes bugün aynı ${Games.length} soruyu çözüyor. Günde bir kez oynanır. Bitince sonucunu arkadaşlarına gönder, kim daha iyi yapmış görün."

    /** Meydan okuma kodu kutusu: büyük harf, 8 karakter, dördüncüden sonra tire kendiliğinden (R31) */
    fun sanitizeCode(s: String): String = formatCodeInput(s, 8, 4)

    /** "Kodu yapıştır": panodaki metinden meydan okuma kodu (R30) */
    fun pastedCode(s: String): String = codeFromPaste(s, 8, 4)

    /** Ekran yazıları sırasıyla (altın tablo karşılaştırması için) */
    fun listTexts(today: DailyInfo, played: DailyRecord?): List<String> = listOf(
        "Oyunlar", "Bir oyun seç.", "Günün meydan okuması", dailySub(today), dailyStatus(played), "›", "Arkadaşına meydan oku",
        "Oyna, kodu gönder; o da aynı soruları çözsün. Sana kod geldiyse buradan gir.", "›", "Akor düellosu",
        "İki kişi, tek telefon: akoru ilk bilen kazanır", "›",
    )

    fun dailyTexts(today: DailyInfo, played: DailyRecord?, streak: Int): List<String> {
        val t = mutableListOf("Günün meydan okuması", "Bugün · #${today.number}", today.category.label)
        if (played != null) {
            t += listOf("${played.correct}/${Games.length}", Games.formatSeconds(played.sec), played.marks)
            dailyStreakNote(streak)?.let { t += it }
            t += listOf("Sonucu paylaş", dailyNext)
        } else {
            t += listOf(dailyIntro, "Oyna")
        }
        return t
    }

    fun challengeTexts(level: Int): List<String> =
        listOf("Arkadaşına meydan oku", "Yeni meydan okuma", "Konuyu seç, ${Games.length} soruyu çöz. Sonunda arkadaşına göndereceğin bir kod çıkar.") +
            GameCategory.entries.map { it.label } +
            listOf(
                "Sorular senin seviyende gelir (${QuestionLevel.label(level)}).", "Başla", "Sana kod mu geldi?",
                "Arkadaşının gönderdiği 8 karakterlik kodu yaz; aynı soruları çöz, sonuçları karşılaştır.", "Kabul et",
            )
}

/** Oyun sonucu ekranının içeriği (web GameResultScreen) */
class GameResultContent(ctx: GameContext, results: List<RoundAnswer>, name: String, val dailyStreak: Int) {
    sealed class Kind {
        data object Daily : Kind()
        data class NewChallenge(val code: String) : Kind()
        data class Compare(val opponent: Challenge, val win: Boolean?) : Kind()
    }

    enum class Badge { calendar, users, trophy }

    val kind: Kind
    val correct: Int
    val sec: Int
    val marks: List<Boolean> = results.map { it.correct }
    val title: String
    val categoryLabel: String = ctx.category.label
    val badge: Badge
    val badgeColor: PaletteColor
    val shareLabel: String
    val shareText: String
    /** Paylaşım metninin son satırı (meydan-okuma-baglantisi.md): günlükte `…/g`, yeni kodda `…/m/KOD`, karşılaştırmada `…/m/` */
    val shareLink: String?

    init {
        val sum = Games.summarize(results.map { it.correct to it.timeMs })
        correct = sum.correct
        sec = sum.sec
        val n = Games.length
        fun fmt(s: Int) = Games.formatSeconds(s)
        when (ctx) {
            is GameContext.Daily -> {
                kind = Kind.Daily
                badge = Badge.calendar
                badgeColor = PaletteColor.green500
                title = "Günün meydan okuması #${ctx.number}"
                shareLabel = "Sonucu paylaş"
                shareText = GameScreens.dailyShareText(ctx.number, ctx.category, sum.correct, sum.sec, sum.marks)
                shareLink = ChallengeLink.dailyURL
            }
            is GameContext.ChallengeGame -> {
                val o = ctx.opponent
                if (o == null) {
                    val code = ChallengeCode.encode(Challenge(ctx.category, ctx.level, ctx.seed, sum.correct, sum.sec))
                    kind = Kind.NewChallenge(code)
                    badge = Badge.users
                    badgeColor = PaletteColor.violet500
                    title = "Meydan okuman hazır"
                    shareLabel = "Kodu gönder"
                    shareLink = ChallengeLink.url(code)
                    val who = name.trim()
                    // Kod en üstte, tek başına (R30)
                    val title = "${if (who.isEmpty()) "Bir arkadaşın" else who} sana meydan okuyor!"
                    shareText = "$code\n\n" + GameScreens.shareText(title, ctx.category, sum.correct, sum.sec, sum.marks) +
                        "\nGeçebilir misin? Bağlantıya dokun ya da kodu Oyunlar'a yapıştır."
                } else {
                    // Önce doğru sayısı, eşitse süre; ikisi de eşitse berabere
                    val win: Boolean? = if (sum.correct != o.correct) sum.correct > o.correct else if (sum.sec != o.sec) sum.sec < o.sec else null
                    kind = Kind.Compare(o, win)
                    if (win == false) {
                        badge = Badge.users
                        badgeColor = PaletteColor.amber500
                    } else {
                        badge = Badge.trophy
                        badgeColor = if (win == true) PaletteColor.amber400 else PaletteColor.violet500
                    }
                    title = if (win == null) "Berabere!" else if (win) "Kazandın!" else "Bu sefer o kazandı"
                    shareLabel = "Sonucu gönder"
                    shareLink = ChallengeLink.rematchURL
                    val theirs = "${o.correct}/$n · ${fmt(o.sec)}"
                    val line = when (win) {
                        null -> "Berabere kaldık, sen de aynısını yapmıştın 🤝"
                        true -> "Seni geçtim! Sen: $theirs 😎"
                        false -> "Sen kazandın: $theirs. Rövanş istiyorum!"
                    }
                    shareText = GameScreens.shareText("Meydan okuma sonucu", ctx.category, sum.correct, sum.sec, sum.marks) + "\n" + line
                }
            }
        }
    }

    /** "Doğru sayısı eşit, hızlı olan kazandı." görünsün mü */
    val showsTieBreak: Boolean
        get() = (kind as? Kind.Compare)?.let { it.win != null && correct == it.opponent.correct } ?: false

    /** Ekrandaki yazılar sırasıyla (halka içindeki sayılar hariç; altın tablo karşılaştırması için) */
    val texts: List<String>
        get() {
            val t = mutableListOf(title, categoryLabel)
            when (val k = kind) {
                Kind.Daily -> t += listOf(Games.formatSeconds(sec), "Süre", "$dailyStreak gün", "Seri", dailyNote)
                is Kind.NewChallenge -> t += listOf("Meydan okuma kodu", k.code, "${Games.formatSeconds(sec)} · arkadaşın aynı soruları çözecek")
                is Kind.Compare -> {
                    t += listOf("Sen", Games.formatSeconds(sec), "Arkadaşın", Games.formatSeconds(k.opponent.sec))
                    if (showsTieBreak) t += tieBreakNote
                }
            }
            t += shareLabel
            if (kind is Kind.Compare) t += "Sen de ona meydan oku"
            return t + "Kapat"
        }

    companion object {
        const val dailyNote = "Arkadaşların da bugün aynı soruları çözüyor. Sonucunu gönder, kim daha iyi yapmış görün."
        const val tieBreakNote = "Doğru sayısı eşit, hızlı olan kazandı."
    }
}
