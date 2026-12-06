// Piyano klavyeleri (0.4), Ana sayfa içeriği (E-04), gezinme yığını (G-10), SVG yol okuyucusu ve ikonlar React'la aynı mı.
// iOS: PianoTests, HomeContentTests, ScreenStackTests, SVGPathTests, IconsTests.
package com.solvato.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class PianoTest {
    private fun close(a: Double?, b: Double?): Boolean {
        if (a == null || b == null) return a == null && b == null
        return abs(a - b) <= 1e-9 * max(1.0, abs(a))
    }

    private fun checkKeys(mine: List<PianoKey>, web: List<JSON>, label: String) {
        assertEquals(web.size, mine.size, label)
        for ((i, p) in mine.zip(web).withIndex()) {
            val (k, w) = p
            val l = "$label tuş $i ${k.note}${k.octave}"
            assertEquals(w["black"]?.bool, k.isBlack, l)
            w["aria"]?.string?.let { assertEquals(it, k.accessibilityLabel, l) }
            assertTrue(close(k.leftPct, w["left"]?.double), "$l sol ${k.leftPct}")
            assertTrue(close(k.widthPct, w["width"]?.double), "$l genişlik")
            assertEquals(w["top"]?.string, k.look.top.hex, l)
            assertEquals(w["bottom"]?.string, k.look.bottom.hex, l)
            assertEquals(w["border"]?.string, k.look.border?.hex ?: "transparent", l)
            val shadows = w["shadows"]!!.array!!
            assertEquals(shadows.size, k.look.shadows.size, "$l gölge")
            for ((s, ws) in k.look.shadows.zip(shadows)) {
                assertEquals(ws["inset"]?.bool, s.inset, l)
                assertEquals(listOf(ws["x"]!!.double!!, ws["y"]!!.double!!, ws["blur"]!!.double!!), listOf(s.x, s.y, s.blur), l)
                assertEquals(ws["color"]?.string, s.color.hex, "$l gölge rengi")
            }
            val labels = w["labels"]!!.array!!
            assertEquals(labels.map { it["text"]!!.string!! }, k.labels.map { it.text }, l)
            assertEquals(labels.map { it["size"]!!.double!! }, k.labels.map { it.size }, l)
            assertEquals(labels.map { it["weight"]!!.int!! }, k.labels.map { it.weight }, l)
            assertEquals(labels.map { it["color"]!!.string!! }, k.labels.map { it.color.hex }, l)
            assertEquals(w["dot"]?.bool, k.dot, l)
        }
    }

    @Test fun noteKeysAndWindows() {
        val rows = Golden.load("piyano")["notes"]!!.array!!
        assertEquals(564, rows.size)
        for (r in rows) {
            val q = QuestionBank.byId[r["id"]!!.int!!]!!
            val t = Piano.noteKey(q)
            assertEquals(r["target"]?.get("key")?.string, t?.key, "soru ${q.id}")
            assertEquals(r["target"]?.get("octave")?.int, t?.octave, "soru ${q.id}")
            for (w in r["windows"]!!.array!!) {
                val win = Piano.window(q, w["kbOctaves"]!!.int!!)
                assertEquals(w["kbStart"]?.int, win.start, "soru ${q.id} ${w.serialized}")
                assertEquals(w["octaveMode"]?.bool, win.octaveMode, "soru ${q.id}")
            }
        }
    }

    @Test fun quizKeyboard() {
        for ((i, r) in Golden.load("piyano")["quiz"]!!.array!!.withIndex()) {
            val p = r["props"]!!
            val keys = Piano.quizKeys(
                octaves = p["octaves"]!!.int!!, startOctave = p["startOctave"]?.int, octaveMode = p["octaveMode"]!!.bool!!,
                answerState = p["answerState"]!!.string!!, selectedNote = p["selectedNote"]?.string,
                correctAnswer = p["correctAnswer"]?.string, hintNote = p["hintNote"]?.string, showLabels = p["showLabels"]!!.bool!!,
            )
            checkKeys(keys, r["keys"]!!.array!!, "klavye $i ${p.serialized}")
            val tall = p["tall"]?.bool ?: false
            assertEquals(if (tall) "clamp(120px, 38vh, 190px)" else "clamp(120px, 21vh, 190px)", r["height"]?.string)
        }
        assertEquals(844 * 0.21, Piano.quizHeight(844.0, false))
        assertEquals(148.2, Piano.quizHeight(390.0, true), 1e-9)
        assertEquals(190.0, Piano.quizHeight(1366.0, false))
        assertEquals(120.0, Piano.quizHeight(400.0, false))
    }

    @Test fun chordKeyboard() {
        for (r in Golden.load("piyano")["multi"]!!.array!!) {
            val keys = Piano.multiKeys(
                selected = r["selected"]!!.strings.toSet(), correctKeys = r["correctKeys"]!!.strings, showResult = r["showResult"]!!.bool!!,
                lit = r["lit"]?.array?.mapNotNull { it.string }?.toSet(),
            )
            checkKeys(keys, r["keys"]!!.array!!, "${r["chord"]!!.string} ${r["mode"]!!.string}")
            assertEquals(r["markers"]?.strings, Piano.octaveMarkers)
        }
    }
}

class HomeContentTest {
    @Test fun homeTexts() {
        for ((i, r) in Golden.load("ana-sayfa").array!!.withIndex()) {
            val s = Settings.from(r["settings"]!!)!!
            val stats = AppStats.from(r["stats"]!!)
            val daily = r["daily"]?.let { d -> d["date"]?.string?.let { DailyRecord(it, d["correct"]!!.int!!, d["sec"]!!.int!!, "") } }
            val c = HomeContent(stats, s, daily, Golden.now(r["now"]!!.double!!.toLong(), "Europe/Istanbul"))
            assertTexts(r["texts"]!!.strings, c.texts.texts, "durum $i")
            assertTexts(r["labels"]!!.strings, c.texts.labels, "durum $i etiket")
        }
    }

    @Test fun greeting() {
        assertEquals(
            listOf("İyi geceler", "İyi geceler", "Günaydın", "Günaydın", "Merhaba", "Merhaba", "İyi akşamlar", "İyi akşamlar"),
            listOf(0, 5, 6, 11, 12, 17, 18, 23).map(HomeContent::greeting),
        )
    }

    /** Bugün çubuğu: bölme sayısı hedef kadar, her bölme bir soru (Ceren, 2 Aralık) */
    @Test fun goalSegments() {
        assertEquals(listOf(0, 1, 9, 10, 10), listOf(0, 1, 9, 10, 25).map { HomeContent.goalSegments(it, 10) })
        assertEquals(listOf(1, 12, 19, 20, 20), listOf(1, 12, 19, 20, 31).map { HomeContent.goalSegments(it, 20) })
        assertEquals(listOf(29, 30, 30), listOf(29, 30, 31).map { HomeContent.goalSegments(it, 30) })
        assertEquals(listOf(4, 50, 50), listOf(4, 50, 99).map { HomeContent.goalSegments(it, 50) })
        assertEquals(0, HomeContent.goalSegments(5, 0))
        assertEquals(listOf(10, 20, 30, 50, 1), listOf(10, 20, 30, 50, 0).map(HomeContent::goalBoxes))
    }

    @Test fun percentRing() {
        assertNull(Tally.zero.percent)
        assertEquals(80, Tally(4, 5).percent)
        assertEquals(13, Tally(1, 8).percent, "12,5 yukarı yuvarlanır")
        assertEquals(0, Tally(0, 3).percent)
        val stats = AppStats()
        stats.categoryAccuracy.treble = Tally(8, 10)
        stats.categoryAccuracy.rhythm = Tally(3, 4)
        stats.categoryAccuracy.chords = Tally(1, 2)
        stats.noteStats = AppStats.from(
            JSON.parse("""{"noteStats":{"treble:50:sharp":{"correct":2,"total":3},"bass:30:flat":{"correct":1,"total":1},"treble:50":{"correct":0,"total":5}}}"""),
        ).noteStats
        val s = Settings()
        s.level = 2
        val c = HomeContent(stats, s, null, Now())
        val cats = c.groups[0].rows.filterIsInstance<HomeContent.Row.CategoryRow>().associate { it.category.key to it.category.acc }
        val links = c.groups[0].rows.filterIsInstance<HomeContent.Row.LinkRow>().associate { it.link.round to it.link.acc }
        assertEquals(7, cats.size, "dokuz satır: yedi konu + Akor + Ritmi Tut")
        assertEquals(2, links.size)
        assertEquals(80, cats[FilterCategory.treble]?.percent)
        assertEquals(Tally(3, 4), cats[FilterCategory.accidentals])
        assertNull(cats[FilterCategory.ear]?.percent)
        assertEquals(50, links[SpecialRound.chords]?.percent)
        assertNull(links[SpecialRound.rhythmtap]?.percent, "Ritmi Tut hiç oynanmadı")
        stats.bestStars = OrderedMap(listOf("rhythmtap" to 2))
        val c2 = HomeContent(stats, s, null, Now())
        val rt = c2.groups[0].rows.filterIsInstance<HomeContent.Row.LinkRow>().first { it.link.round == SpecialRound.rhythmtap }
        assertEquals(75, rt.link.acc.percent)
    }

    @Test fun todaySubAndGoalLabel() {
        val stats = AppStats()
        val now = Now()
        stats.dailyQuestions = OrderedMap(listOf(now.todayKey to 12))
        val s = Settings()
        s.dailyGoal = 20
        var c = HomeContent(stats, s, null, now)
        assertEquals("Karma · 10 soru · ~3 dk", c.todaySub)
        assertEquals("20 soruluk hedefin 12 sorusu çözüldü", c.goalLabel)
        assertEquals(12, c.goalSegments)
        assertEquals(20, c.goalBoxes)
        s.topics = listOf("treble")
        c = HomeContent(stats, s, null, now)
        assertEquals("Karma · 10 soru · ~3 dk · öğretmeninin konuları", c.todaySub)
        assertEquals("Seri yok. Bugün bir tur çözünce başlar", c.streakLabel)
    }

    @Test fun streakTip() {
        assertEquals("5 günlük seri. Her gün günlük hedefini tamamlayınca 1 artar.", HomeContent.streakTip(5))
        assertEquals("Bugün hedefini tamamlayınca serin başlar.", HomeContent.streakTip(0))
        assertEquals(3.0, HomeContent.streakTipSeconds)
        assertEquals("Seri hakkında bilgi", AccessibilityText.streakHint)
    }
}

class ScreenStackTest {
    @Test fun settingsFromProfileSwipeBack() {
        val s = ScreenStack()
        s.go(AppView.games)
        s.go(AppView.profile)
        assertEquals(emptyList(), s.stack, "Profil sekme: yığın sıfırlanır")
        assertFalse(s.canSwipeBack(false), "Profil'de kaydırarak geri yok")
        s.go(AppView.settings)
        assertEquals(listOf(AppView.profile), s.stack)
        assertTrue(s.canSwipeBack(false))
        assertEquals(AppView.profile, s.backTarget)
        assertEquals(AppView.profile, s.back(), "Ayarlar'dan geri: Profil")
        assertEquals(AppView.home, s.back(), "boş yığında ana sayfa")
    }

    @Test fun resultReturnsToWhereRoundStarted() {
        val s = ScreenStack()
        s.go(AppView.dashboard)
        s.go(AppView.quiz)
        s.replace(AppView.result)
        assertEquals(listOf(AppView.dashboard), s.stack)
        assertEquals(AppView.dashboard, s.back(), "Bitir → İlerleme")
        val h = ScreenStack()
        h.go(AppView.quiz)
        h.replace(AppView.result)
        h.go(AppView.quiz)
        assertEquals(listOf(AppView.home), h.stack)
        h.replace(AppView.result)
        assertEquals(AppView.home, h.back())
    }

    @Test fun tabsResetAndNoDuplicate() {
        val s = ScreenStack()
        s.go(AppView.games)
        s.go(AppView.gameDaily)
        s.go(AppView.gameDaily)
        assertEquals(listOf(AppView.home, AppView.games), s.stack)
        s.go(AppView.study)
        assertEquals(emptyList(), s.stack)
        assertEquals(AppView.study, s.current)
    }

    @Test fun swipeOnlyOnSubScreens() {
        assertEquals(13, AppView.entries.count { it.swipesBack })
        for (v in listOf(AppView.quiz, AppView.chordquiz, AppView.rhythmtap, AppView.duel, AppView.home, AppView.dashboard, AppView.study, AppView.profile)) {
            assertFalse(v.swipesBack, v.rawValue)
        }
        assertEquals(listOf(AppView.home, AppView.dashboard, AppView.study, AppView.profile), AppView.entries.filter { it.isTab }, "alt menüde dört sekme")
        val s = ScreenStack()
        s.go(AppView.settings)
        assertFalse(s.canSwipeBack(true), "kutlama açıkken kaydırma yok")
        assertEquals(listOf(AppView.quiz, AppView.chordquiz), AppView.entries.filter { it.allowsLandscape })
    }

    @Test fun navigationPath() {
        val s = ScreenStack()
        assertEquals(AppView.home, s.rootTab)
        assertEquals(emptyList(), s.navPath)
        s.go(AppView.profile)
        s.go(AppView.settings)
        s.go(AppView.notes)
        assertEquals(AppView.profile, s.rootTab)
        assertEquals(listOf(AppView.settings, AppView.notes), s.navPath)
        assertEquals("Ayarlar", s.stack.last().title, "geri düğmesi: ‹ Ayarlar")
        s.back()
        assertEquals(listOf(AppView.settings), s.navPath)
        val g = ScreenStack()
        g.go(AppView.games)
        g.go(AppView.gameDaily)
        g.go(AppView.quiz)
        assertEquals(AppView.home, g.rootTab)
        assertEquals(listOf(AppView.games, AppView.gameDaily), g.navPath, "tur tam ekran; altında Günün meydan okuması")
        g.replace(AppView.gameresult)
        assertEquals(listOf(AppView.games, AppView.gameDaily, AppView.gameresult), g.navPath)
        assertEquals(AppView.gameDaily, g.back())
        val l = ScreenStack()
        l.go(AppView.study)
        l.go(AppView.lesson)
        l.go(AppView.quiz)
        l.replace(AppView.result)
        assertEquals(AppView.study, l.rootTab)
        assertEquals(listOf(AppView.lesson), l.navPath)
        assertEquals(AppView.lesson, l.back())
        assertEquals(listOf(AppView.quiz, AppView.result, AppView.chordquiz, AppView.rhythmtap), AppView.entries.filter { it.isFullScreen })
        assertFalse(AppView.duel.isFullScreen, "düello kurulumu çubuklu alt ekran")
        for (v in AppView.entries.filter { it.isTab }) assertFalse(v.title.isEmpty(), v.rawValue)
        assertEquals("Ana sayfa", AppView.home.title)
    }
}

class SVGPathTest {
    private fun pt(x: Number, y: Number) = Point(x.toDouble(), y.toDouble())
    private fun mv(x: Number, y: Number) = PathCommand.Move(pt(x, y))
    private fun ln(x: Number, y: Number) = PathCommand.Line(pt(x, y))

    @Test fun linesAbsoluteAndRelative() {
        assertEquals(listOf(mv(18, 6), ln(6, 18), mv(6, 6), ln(18, 18)), SVGPath.parse("M18 6L6 18 M6 6l12 12"))
        assertEquals(listOf(mv(9, 18), ln(15, 18), mv(10, 22), ln(14, 22)), SVGPath.parse("M9 18h6 M10 22h4"))
        assertEquals(listOf(mv(4, 7), ln(4, 4), ln(20, 4), ln(20, 7), PathCommand.Close), SVGPath.parse("M4 7V4h16v3z"))
        assertEquals(listOf(mv(1, 1), ln(2, 2), ln(3, 3)), SVGPath.parse("M1 1 2 2 3 3"))
    }

    @Test fun compactNumbers() {
        assertEquals(listOf(mv(1.5, 0.25), ln(1, -1)), SVGPath.parse("M1.5.25l-.5-1.25"))
    }

    @Test fun cubicAndSmooth() {
        val cmds = SVGPath.parse("M0 0C1 2 3 4 5 6s1 1 2 2")
        assertEquals(3, cmds.size)
        assertEquals(PathCommand.Cubic(pt(1, 2), pt(3, 4), pt(5, 6)), cmds[1])
        assertEquals(PathCommand.Cubic(pt(7, 8), pt(6, 7), pt(7, 8)), cmds[2])
    }

    @Test fun arcCircleStaysOnCircle() {
        val cmds = SVGPath.parse("M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z")
        var last = pt(12, 22)
        var segments = 0
        for (c in cmds) {
            if (c !is PathCommand.Cubic) continue
            val mid = Point(
                0.125 * last.x + 0.375 * c.c1.x + 0.375 * c.c2.x + 0.125 * c.end.x,
                0.125 * last.y + 0.375 * c.c1.y + 0.375 * c.c2.y + 0.125 * c.end.y,
            )
            assertEquals(10.0, hypot(mid.x - 12, mid.y - 12), 0.01)
            assertEquals(10.0, hypot(c.end.x - 12, c.end.y - 12), 1e-9)
            last = c.end
            segments++
        }
        assertEquals(4, segments, "iki yarım çember, her biri iki çeyrek")
        assertEquals(12.0, last.x, 1e-9)
        assertEquals(22.0, last.y, 1e-9)
        assertEquals(PathCommand.Close, cmds.last())
    }

    @Test fun arcSweepDirection() {
        val up = SVGPath.parse("M0 0A5 5 0 0 1 10 0")[1] as? PathCommand.Cubic ?: fail("eğri yok")
        assertTrue(up.c1.y < 0)
        val down = SVGPath.parse("M0 0A5 5 0 0 0 10 0")[1] as? PathCommand.Cubic ?: fail("eğri yok")
        assertTrue(down.c1.y > 0)
    }

    @Test fun brokenInputThrows() {
        assertFailsWith<SVGPathError> { SVGPath.parse("12 4") }
        assertFailsWith<SVGPathError> { SVGPath.parse("M1") }
        assertFailsWith<SVGPathError> { SVGPath.parse("M0 0a1 1 0 2 0 1 1") }
    }
}

class IconsTest {
    @Test fun iconsMatchWeb() {
        val web = Golden.fixture("icons")
        val icons = web["icons"]!!.obj!!
        assertEquals(icons.keys.toSet(), IconName.entries.map { it.rawValue }.toSet(), "ikon adları")
        for (icon in IconName.entries) assertEquals(icons[icon.rawValue]?.string, icon.path, "ikon ${icon.rawValue}")
        assertEquals(web["star"]?.string, starPath, "yıldız yolu")
    }

    @Test fun everyIconParsesInsideViewBox() {
        for (icon in IconName.entries) {
            val cmds = SVGPath.parse(icon.path)
            assertFalse(cmds.isEmpty(), icon.rawValue)
            for (c in cmds) {
                val points = when (c) {
                    is PathCommand.Move -> listOf(c.p)
                    is PathCommand.Line -> listOf(c.p)
                    is PathCommand.Cubic -> listOf(c.end)
                    is PathCommand.Quad -> listOf(c.end)
                    PathCommand.Close -> emptyList()
                }
                for (p in points) assertTrue(p.x in -0.5..24.5 && p.y in -0.5..24.5, "${icon.rawValue}: $p")
            }
        }
        SVGPath.parse(starPath)
    }
}
