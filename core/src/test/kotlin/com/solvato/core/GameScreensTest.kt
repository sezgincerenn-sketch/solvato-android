// Oyunlar ekranlarının yazıları web'le aynı mı (altın tablo oyun-ekranlari.json): 60 durumda liste, günün meydan
// okuması, meydan oku ve üç tür oyun sonucu; paylaşım metinleri ve kod kutusu (R30, R31). iOS: GameScreensTests.swift.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameScreensTest {
    @Test fun textsMatchWeb() {
        for ((i, r) in Golden.load("oyun-ekranlari").array!!.withIndex()) {
            val now = Golden.now(r["now"]!!.long!!, "Europe/Istanbul")
            val daily = mutableMapOf<String, DailyRecord>()
            for ((k, v) in r["daily"]?.obj?.entries ?: emptyList()) daily[k] = DailyRecord(k, v["correct"]!!.int!!, v["sec"]!!.int!!, v["marks"]!!.string!!)
            val today = Games.dailyInfo(now.todayKey)
            val played = daily[today.date]
            val streak = Games.dailyStreak(daily.keys, now)
            val level = r["level"]!!.int!!
            assertEquals(r["list"]?.get("texts")?.strings, GameScreens.listTexts(today, played), "$i liste")
            assertEquals(r["dailyScreen"]?.get("texts")?.strings, GameScreens.dailyTexts(today, played, streak), "$i günlük")
            assertEquals(r["challenge"]?.get("texts")?.strings, GameScreens.challengeTexts(level), "$i meydan oku")
            if (played != null) {
                assertEquals(r["dailyShare"]?.string, GameScreens.dailyShareText(today.number, today.category, played.correct, played.sec, played.marks), "$i paylaşım")
            }
            val correct = r["results"]!!.array!!.map { it.bool!! }
            val times = r["timesMs"]!!.ints
            val results = correct.zip(times).mapIndexed { k, (c, t) -> RoundAnswer(k, c, t) }
            val cat = GameCategory.from(r["cat"]!!.string)!!
            val seed = r["seed"]!!.int!!
            val opp = Challenge(cat, level, seed, r["opp"]!!["correct"]!!.int!!, r["opp"]!!["sec"]!!.int!!)
            val ctxs = listOf(
                GameContext.Daily(today.date, today.category, today.seed, today.number),
                GameContext.ChallengeGame(cat, level, seed, null),
                GameContext.ChallengeGame(cat, level, seed, opp),
            )
            for ((k, ctx) in ctxs.withIndex()) {
                val c = GameResultContent(ctx, results, r["name"]!!.string!!, streak)
                assertEquals(r["result"]?.array?.get(k)?.get("texts")?.strings, c.texts, "$i sonuç $k")
            }
        }
    }

    @Test fun shareTexts() {
        val rs = (0 until 10).map { RoundAnswer(it, it < 7, 4200) }
        val o = Challenge(GameCategory.rhythm, 2, 9, 6, 50)
        val win = GameResultContent(GameContext.ChallengeGame(GameCategory.rhythm, 2, 9, o), rs, "", 0)
        assertEquals("Kazandın!", win.title)
        assertEquals("🎹 Solfado · Meydan okuma sonucu\nRitim · 7/10 · 42 sn\n🟩🟩🟩🟩🟩🟩🟩🟥🟥🟥\nSeni geçtim! Sen: 6/10 · 50 sn 😎", win.shareText)
        fun result(correct: Int, sec: Int) =
            GameResultContent(GameContext.ChallengeGame(GameCategory.rhythm, 2, 9, Challenge(GameCategory.rhythm, 2, 9, correct, sec)), rs, "", 0).shareText
        assertEquals("🎹 Solfado · Meydan okuma sonucu\nRitim · 7/10 · 42 sn\n🟩🟩🟩🟩🟩🟩🟩🟥🟥🟥\nSen kazandın: 8/10 · 50 sn. Rövanş istiyorum!", result(8, 50))
        assertEquals("🎹 Solfado · Meydan okuma sonucu\nRitim · 7/10 · 42 sn\n🟩🟩🟩🟩🟩🟩🟩🟥🟥🟥\nBerabere kaldık, sen de aynısını yapmıştın 🤝", result(7, 42))
        val mine = GameResultContent(GameContext.ChallengeGame(GameCategory.rhythm, 2, 9, null), rs, " Ayşe ", 0)
        val code = (mine.kind as GameResultContent.Kind.NewChallenge).code
        assertEquals(7, ChallengeCode.decode(code)?.correct)
        // R30: kod en üstte, tek başına; mesajın tamamı yapıştırılsa da kod bulunur
        assertEquals(
            "$code\n\n🎹 Solfado · Ayşe sana meydan okuyor!\nRitim · 7/10 · 42 sn\n🟩🟩🟩🟩🟩🟩🟩🟥🟥🟥\nGeçebilir misin? Bağlantıya dokun ya da kodu Oyunlar'a yapıştır.",
            mine.shareText,
        )
        assertEquals(code, GameScreens.pastedCode(mine.shareText))
        assertEquals(code, GameScreens.pastedCode("  ${code.lowercase()}  "))
    }

    /** R31: yazılırken tire kendiliğinden; 8 karakter */
    @Test fun challengeCodeInput() {
        assertEquals("ABCD", GameScreens.sanitizeCode("abcd"))
        assertEquals("ABCD-E", GameScreens.sanitizeCode("abcde"))
        assertEquals("ABCD-EFGH", GameScreens.sanitizeCode("ABCD-EFGH"))
        assertEquals("ABCD-EFGH", GameScreens.sanitizeCode("abcd efghij"))
        assertEquals("ABCD", GameScreens.sanitizeCode("ABCD-"), "silerken tire kalmaz")
    }
}

/**
 * Kaydırma hafızası (G-10): ileri gidince saklanır, geri dönünce bir kez uygulanır, geri hareketinde altta görünen
 * ekranda da uygulanır; sekmeye geçmek ve sonuç ekranından gitmek hafızayı değiştirmez/siler. iOS: ScrollMemoryTests.
 */
class ScrollMemoryTest {
    private fun model() = AppModel(Persistence(FileStore(java.nio.file.Files.createTempDirectory("solvato-scroll").toFile())), seededRandom(3u))

    @Test fun specialRoundsFollowLevel() {
        val m = model()
        m.editSettings { it.level = 3 }
        // Akor turu effectiveChordLevel'la, Ritmi Tut genel seviyeyle (İleri: 4 kendi + 2 alt seviyeden ritim)
        val chords = m.newChordRound()
        assertEquals(m.settings.effectiveChordLevel, chords.level)
        assertTrue(chords.questions.isNotEmpty())
        val rhythm = m.newRhythmRound()
        assertEquals(3, rhythm.level)
        assertEquals(RhythmTap.roundLength, rhythm.patterns.size)
        assertEquals("Ritmi Tut · 1/6", rhythm.header)
    }

    @Test fun profileKeepsPlaceAfterSettings() {
        val m = model()
        m.go(AppView.profile)
        m.scroll.report(AppView.profile, 0, 420.0)
        m.go(AppView.settings)
        m.scroll.report(AppView.settings, 0, 900.0)
        assertEquals(420.0, m.scroll.restore(AppView.profile, 0, m.nav.current))
        assertEquals(420.0, m.scroll.restore(AppView.profile, 0, m.nav.current))
        assertEquals(null, m.scroll.restore(AppView.settings, 0, m.nav.current))
        m.back()
        assertEquals(AppView.profile, m.nav.current)
        assertEquals(420.0, m.scroll.restore(AppView.profile, 0, AppView.profile))
        assertEquals(null, m.scroll.restore(AppView.profile, 0, AppView.profile))
    }

    @Test fun freshOpenStartsAtTop() {
        val m = model()
        m.go(AppView.profile)
        m.scroll.report(AppView.profile, 0, 300.0)
        m.go(AppView.settings)
        m.back()
        m.back()
        assertEquals(AppView.home, m.nav.current)
        m.go(AppView.profile)
        assertEquals(null, m.scroll.restore(AppView.profile, 0, AppView.profile))
    }

    @Test fun tabClearsAndSlotsAreSeparate() {
        val m = model()
        m.scroll.report(AppView.home, 0, 250.0)
        m.go(AppView.games)
        m.scroll.report(AppView.games, 0, 10.0)
        m.scroll.report(AppView.games, 1, 80.0)
        m.go(AppView.gameDaily)
        m.back()
        assertEquals(80.0, m.scroll.restore(AppView.games, 1, AppView.games))
        assertEquals(10.0, m.scroll.restore(AppView.games, 0, AppView.games))
        m.go(AppView.study)
        m.go(AppView.lesson)
        m.back()
        assertEquals(null, m.scroll.restore(AppView.study, 0, AppView.study))
        assertEquals(null, m.scroll.restore(AppView.home, 0, AppView.study))
    }

    @Test fun resultScreenIsNotSaved() {
        val m = model()
        m.scroll.report(AppView.home, 0, 500.0)
        m.startQuiz(FilterCategory.all)
        m.completeQuiz(emptyList())
        assertEquals(AppView.result, m.nav.current)
        m.scroll.report(AppView.result, 0, 200.0)
        m.back()
        assertEquals(AppView.home, m.nav.current)
        assertEquals(500.0, m.scroll.restore(AppView.home, 0, AppView.home))
        assertEquals(null, m.scroll.restore(AppView.result, 0, AppView.home))
    }
}
