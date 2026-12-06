// Nota çizimi React'la aynı mı (0.4: nota metinleri, portelar, akorlar, hedef portesi, anahtar ikonları; cizim.json) ve
// ana ekran widget'ının içeriği (widget.md, kilit-ekrani-widget.md). iOS: NotationTests, WidgetSnapshotTests.
package com.solvato.core

import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class NotationTest {
    private fun close(a: Double?, b: Double?): Boolean {
        if (a == null || b == null) return a == null && b == null
        return abs(a - b) <= 1e-9 * max(1.0, max(abs(a), abs(b)))
    }

    private fun pts(c: PathCommand): List<Point> = when (c) {
        is PathCommand.Move -> listOf(c.p)
        is PathCommand.Line -> listOf(c.p)
        is PathCommand.Cubic -> listOf(c.c1, c.c2, c.end)
        is PathCommand.Quad -> listOf(c.c, c.end)
        PathCommand.Close -> emptyList()
    }

    private fun pathClose(a: List<PathCommand>, b: List<PathCommand>): Boolean =
        a.size == b.size && a.zip(b).all { (x, y) ->
            x::class == y::class && pts(x).size == pts(y).size && pts(x).zip(pts(y)).all { close(it.first.x, it.second.x) && close(it.first.y, it.second.y) }
        }

    /** Bir öğe web'dekiyle aynı mı; değilse farkı anlatan metin */
    private fun compare(item: DrawItem, w: JSON): String? {
        fun n(k: String) = w[k]?.double
        fun p(k: String) = w[k]?.string
        fun bad(what: String) = "$what: Kotlin $item ≠ web ${w.serialized}"
        when (item) {
            is DrawItem.Line -> {
                if (p("t") != "line") return bad("tür")
                if (!(close(item.x1, n("x1")) && close(item.y1, n("y1")) && close(item.x2, n("x2")) && close(item.y2, n("y2")))) return bad("konum")
                if (item.stroke.key != p("stroke") || !close(item.width, n("w")) || item.round != w["round"]?.bool) return bad("çizgi")
            }
            is DrawItem.Rect -> {
                if (p("t") != "rect") return bad("tür")
                if (!(close(item.x, n("x")) && close(item.y, n("y")) && close(item.w, n("w")) && close(item.h, n("h")) && close(item.rx, n("rx")))) return bad("konum")
                if (item.fill?.key != p("fill") || item.stroke?.key != p("stroke") || !close(item.strokeWidth, n("sw"))) return bad("renk")
            }
            is DrawItem.Circle -> {
                if (p("t") != "circle") return bad("tür")
                if (!(close(item.cx, n("cx")) && close(item.cy, n("cy")) && close(item.r, n("r"))) || item.fill.key != p("fill")) return bad("daire")
            }
            is DrawItem.Path -> {
                if (p("t") != "path") return bad("tür")
                val web = runCatching { SVGPath.parse(p("d") ?: "") }.getOrNull()
                if (web == null || !pathClose(item.commands, web)) return bad("yol")
                if (item.fill?.key != p("fill") || item.stroke?.key != p("stroke") || !close(item.width, n("w")) || item.round != w["round"]?.bool) return bad("yol rengi")
            }
            is DrawItem.Glyph -> {
                if (p("t") != "glyph") return bad("tür")
                if (item.name != p("name") || !close(item.x, n("x")) || !close(item.y, n("y")) || !close(item.sp, n("sp"))) return bad("sembol")
                if (item.fill.key != p("fill") || !close(item.opacity, n("opacity")) || item.glow?.key != p("glow")) return bad("sembol rengi")
            }
            is DrawItem.Text -> {
                if (p("t") != "text") return bad("tür")
                if (item.text != p("s") || !close(item.x, n("x")) || !close(item.y, n("y")) || !close(item.size, n("size"))) return bad("yazı")
                if (item.weight.toDouble() != n("weight") || item.italic != w["italic"]?.bool || item.anchor.rawValue != p("anchor") ||
                    item.font.rawValue != p("font") || item.fill.key != p("fill")
                ) return bad("yazı biçimi")
            }
        }
        return null
    }

    private fun check(d: Drawing, web: JSON, label: String) {
        val vb = web["viewBox"]!!.array!!.mapNotNull { it.double }
        assertTrue(
            close(d.viewBox.x, vb[0]) && close(d.viewBox.y, vb[1]) && close(d.viewBox.w, vb[2]) && close(d.viewBox.h, vb[3]),
            "$label viewBox ${d.viewBox} ≠ $vb",
        )
        val items = web["items"]!!.array!!
        assertEquals(items.size, d.items.size, "$label öğe sayısı")
        for ((i, p) in d.items.zip(items).withIndex()) compare(p.first, p.second)?.let { fail("$label öğe $i $it") }
    }

    private fun px(style: String, key: String): Double? {
        val i = style.indexOf("$key:")
        if (i < 0) return null
        val rest = style.substring(i + key.length + 1).takeWhile { it != ';' }
        return if (rest.endsWith("px")) rest.dropLast(2).toDoubleOrNull() else null
    }

    private fun hexColor(hex: String) = RGBA((hex.drop(1).toUInt(16) shl 8) or 0xFFu)

    @Test fun notation() {
        val rows = Golden.load("cizim")["notation"]!!.array!!
        assertTrue(rows.size > 200)
        for (r in rows) {
            val score = r["score"]!!.string!!
            val d = NotationLayout.notation(score, r["maxW"]?.double)
            check(d, r, score)
            assertTrue(close(d.sizing.maxWidth, px(r["style"]!!.string!!, "max-width")), "$score en geniş")
            assertEquals(220.0, d.sizing.maxHeight)
        }
    }

    @Test fun noteStaves() {
        for (r in Golden.load("cizim")["staff"]!!.array!!) {
            val clef = Clef.from(r["clef"]!!.string)!!
            val d = Staves.note(
                clef, r["noteY"]!!.int!!, r["ledgerLines"]!!.ints, Accidental.from(r["accidental"]?.string), r["showLabel"]!!.bool!!,
                maxHeight = r["maxHeight"]?.double,
            )
            check(d, r, "$clef ${r["noteY"]!!.int} ${r["accidental"]?.string ?: ""}")
            assertEquals(px(r["style"]!!.string!!, "height"), d.sizing.height)
            assertTrue(d.sizing.notationShadow)
        }
    }

    @Test fun noteStaffFeedbackColors() {
        val ok = Staves.note(Clef.treble, 70, emptyList(), Accidental.sharp, feedback = Staves.Feedback.correct)
        val green = Paint.palette(PaletteColor.green400)
        val colored = ok.items.filter {
            (it is DrawItem.Glyph && it.name != "gClef" && it.fill == green) || (it is DrawItem.Line && it.stroke == green)
        }
        assertEquals(3, colored.size, "işaret, baş, sap yeşil")
    }

    @Test fun chordStaves() {
        for (r in Golden.load("cizim")["chords"]!!.array!!) {
            val chord = Chords.all.first { it.id == r["id"]!!.string }
            val color = r["color"]?.string?.let { Paint.color(hexColor(it)) } ?: Paint.theme(ThemeColor.violetText)
            val d = Staves.chord(chord, color, r["maxWidth"]?.double ?: 310.0)
            check(d, r, "${chord.id} ${color.key}")
            assertTrue(close(d.sizing.maxWidth, px(r["style"]!!.string!!, "max-width")))
        }
    }

    @Test fun goalStaves() {
        for (r in Golden.load("cizim")["goal"]!!.array!!) {
            val goal = r["goal"]!!.int!!
            val done = r["done"]!!.int!!
            check(Staves.goal(done, goal), r, "hedef $done/$goal")
        }
    }

    @Test fun keyIntervals() {
        for ((i, r) in Golden.load("cizim")["keyIntervals"]!!.array!!.withIndex()) {
            val d = Diagrams.keyIntervals(
                r["semis"]!!.ints, hexColor(r["color"]!!.string!!), r["names"]?.array?.mapNotNull { it.string }, r["gaps"]?.bool ?: true,
                r["skip"]?.ints ?: emptyList(), r["octaves"]?.int,
            )
            check(d, r, "şema $i")
            assertEquals("width:100%;display:block", r["style"]?.string)
        }
    }

    @Test fun mnemonicStaves() {
        for (m in Golden.load("nota-dersleri")["memo"]!!.array!!) {
            val clef = Clef.from(m["clef"]?.string)!!
            val cards = m["cards"]!!.array!!
            assertEquals(2, cards.size)
            for ((w, card) in cards.zip(Mnemonics.cards(clef))) {
                check(Mnemonics.staff(card, clef), w, "ezber $clef ${card.title}")
                assertEquals("${card.title}: ${card.noteNames.joinToString(", ")}", w["label"]?.string)
            }
        }
    }

    @Test fun clefIcons() {
        for (r in Golden.load("cizim")["clefIcons"]!!.array!!) {
            val d = Staves.clefIcon(Clef.from(r["clef"]!!.string)!!, r["size"]!!.double!!)
            check(d, r, "anahtar ${r["clef"]!!.string} ${r["size"]!!.int}")
            assertTrue(close(d.sizing.width, r["width"]?.double))
            assertTrue(close(d.sizing.height, r["height"]?.double))
        }
    }

    @Test fun termAndRhythmScores() {
        assertEquals("q q q q dyn:mf", NotationLayout.termScore("mf"))
        assertEquals("tx:Andante q q q q", NotationLayout.termScore("Andante"))
        assertNull(NotationLayout.termScore("2/4"))
        for (q in QuestionBank.all.filter { it.category == QuestionCategory.musicalTerms && !it.questionText.startsWith("Hangi") }) {
            val s = q.displayText?.let { NotationLayout.termScore(it) } ?: continue
            assertTrue(NotationLayout.notation(s).items.size > 5, s)
        }
        assertEquals("er", NotationLayout.rhythmScore("eighth_rest", null))
        assertEquals("ts:6/8", NotationLayout.rhythmScore("", "6/8"))
        assertNull(NotationLayout.rhythmScore("", "Allegro"))
    }

    @Test fun everyGlyphParses() {
        assertEquals(44, Smufl.glyphs.size)
        for ((name, g) in Smufl.glyphs) assertFalse(g.path.isEmpty(), name)
    }
}

class WidgetSnapshotTest {
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))

    /** 18 Kasım 2026 Çarşamba, saat h:m */
    private fun at(h: Int, m: Int = 0, day: Int = 18) = Now(clock.date(2026, 11, day).plusSeconds((h * 3600 + m * 60).toLong()), clock)

    /** Bugün 12 soru (hedef 20), seri 5 (dün seri günü), Pazartesi 20 soru, Salı 25 */
    private fun stats(): AppStats {
        val s = AppStats()
        s.streak = 5
        s.lastPlayDate = clock.dateString(clock.date(2026, 11, 17))
        s.dailyQuestions = OrderedMap(listOf("2026-11-16" to 20, "2026-11-17" to 25, "2026-11-18" to 12, "2026-10-01" to 30))
        s.totalSessions = 9
        return s
    }

    private fun settings(goal: Int = 20, onboarded: Boolean = true) = Settings().also {
        it.dailyGoal = goal
        it.onboarded = onboarded
    }

    private fun content(st: AppStats, se: Settings, writtenAt: Now? = null, now: Now) =
        WidgetContent(WidgetSnapshot.make(st, se, writtenAt ?: now), now)

    @Test fun snapshotHasOnlyNumbersAndRoundTrips() {
        val snap = WidgetSnapshot.make(stats(), settings(), at(10))
        assertEquals(mapOf("2026-11-16" to 20, "2026-11-17" to 25, "2026-11-18" to 12), snap.days, "yalnız son 14 gün")
        assertEquals(snap, WidgetSnapshot.from(snap.json))
        assertEquals(listOf("goal", "streak", "lastPlayDate", "days", "started"), snap.json.obj?.keys)
        assertNull(WidgetSnapshot.from(JSON.Obj(OrderedMap())))
    }

    @Test fun galleryTexts() {
        assertEquals("Solfado · Bugün", WidgetContent.title)
        assertEquals("Günlük hedefin ve serin.", WidgetContent.galleryText)
    }

    @Test fun ringAndStreak() {
        val c = content(stats(), settings(), now = at(10))
        assertEquals(WidgetContent.Mode.Normal, c.mode)
        assertEquals("12/20", c.ringText)
        assertEquals("soru", c.ringSub)
        assertEquals(0.6, c.progress, 0.0001)
        assertEquals("5 gün", c.streakLine)
        assertEquals(WidgetContent.Pose.idle, c.pose)
        assertEquals("Bugün 12/20 soru. Seri 5 gün.", c.accessibilityLabel)
    }

    @Test fun goalDone() {
        val s = stats()
        s.dailyQuestions["2026-11-18"] = 22
        s.lastPlayDate = clock.dateString(clock.date(2026, 11, 18))
        s.streak = 6
        val c = content(s, settings(), now = at(22, 30))
        assertEquals(WidgetContent.Mode.Done, c.mode, "hedef tamamsa uyarı yok")
        assertEquals("22/20", c.ringText)
        assertEquals(1.0, c.progress)
        assertEquals("Hedef tamam", c.ringSub)
        assertEquals("6 gün", c.streakLine)
        assertEquals(WidgetContent.Pose.cheer, c.pose)
    }

    @Test fun eveningAndLastCall() {
        assertEquals(WidgetContent.Mode.Normal, content(stats(), settings(), now = at(17, 59)).mode)
        val e = content(stats(), settings(), now = at(18))
        assertEquals(WidgetContent.Mode.Evening, e.mode)
        assertEquals("5 gün · Serin bugün bitmesin", e.streakLine)
        assertEquals(WidgetContent.Pose.wave, e.pose)
        assertEquals("Bugün 12/20 soru. Seri 5 gün. Serin bugün bitmesin.", e.accessibilityLabel)
        assertEquals(WidgetContent.Mode.Evening, content(stats(), settings(), now = at(21, 59)).mode)
        val l = content(stats(), settings(), now = at(22))
        assertEquals(WidgetContent.Mode.LastCall(2), l.mode)
        assertEquals("Serini kaybedeceksin · 2 saat kaldı", l.streakLine)
        assertEquals("Bugün 12/20 soru. Seri 5 gün. Serini kaybedeceksin, 2 saat kaldı.", l.accessibilityLabel)
        assertEquals("Serini kaybedeceksin · 2 saat kaldı", content(stats(), settings(), now = at(22, 59)).streakLine)
        assertEquals("Serini kaybedeceksin · 1 saatten az kaldı", content(stats(), settings(), now = at(23)).streakLine)
        val zero = stats()
        zero.lastPlayDate = clock.dateString(clock.date(2026, 11, 10))
        val z = content(zero, settings(), now = at(22))
        assertEquals(WidgetContent.Mode.Normal, z.mode)
        assertEquals("Seri yok", z.streakLine)
        assertEquals(WidgetContent.Pose.idle, z.pose)
        assertEquals("Bugün 12/20 soru. Seri yok.", z.accessibilityLabel)
    }

    @Test fun midnightWithoutApp() {
        val written = at(23, 30)
        val next = content(stats(), settings(), written, at(0, 5, 19))
        assertEquals("0/20", next.ringText)
        assertEquals(0, next.streak, "son seri günü 17'si: 19'unda seri bitti")
        val today = stats()
        today.lastPlayDate = clock.dateString(clock.date(2026, 11, 18))
        today.streak = 6
        val kept = content(today, settings(), written, at(0, 5, 19))
        assertEquals(6, kept.streak, "dün seri günüyse seri sürer")
        assertEquals("6 gün", kept.streakLine)
    }

    @Test fun weekStrip() {
        val c = content(stats(), settings(), now = at(10))
        assertEquals(listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz"), c.week.map { it.label })
        assertEquals(listOf(WidgetContent.DayFill.full, WidgetContent.DayFill.full, WidgetContent.DayFill.half, WidgetContent.DayFill.empty, WidgetContent.DayFill.empty, WidgetContent.DayFill.empty, WidgetContent.DayFill.empty), c.week.map { it.fill })
        assertEquals(listOf(false, false, true, false, false, false, false), c.week.map { it.isToday })
        assertEquals(listOf(false, false, false, true, true, true, true), c.week.map { it.future })
        assertEquals("3 gün çalıştın", c.weekText)
        assertEquals("Bu hafta 3 gün çalıştın.", c.weekAccessibilityLabel)
        val r = WeeklyReport(stats(), settings(), at(10))
        assertEquals(c.week.map { it.fill == WidgetContent.DayFill.full }, r.days.map { it.goalMet })
        assertEquals(c.week.map { it.fill != WidgetContent.DayFill.empty }, r.days.map { it.questions > 0 })
    }

    @Test fun firstUse() {
        val c = content(AppStats(), settings(10, false), now = at(19))
        assertEquals(WidgetContent.Mode.FirstUse, c.mode)
        assertEquals("0/10", c.ringText)
        assertEquals("İlk turunu çöz", c.streakLine)
        assertEquals(WidgetContent.Pose.wave, c.pose)
        assertTrue(c.week.all { it.fill == WidgetContent.DayFill.empty })
        assertEquals("Henüz çalışmadın", c.weekText)
        assertEquals("Bugün 0/10 soru. İlk turunu çöz.", c.accessibilityLabel)
        assertEquals(WidgetContent.Mode.FirstUse, content(AppStats(), settings(), now = at(10)).mode)
    }

    // Küçük boyutlar (iOS'ta kilit ekranı; Android'de 1×1 ve 2×1 widget, android.md)
    @Test fun compactNormal() {
        val c = content(stats(), settings(), now = at(10))
        assertEquals("12", c.lockCount)
        assertEquals("/20", c.lockGoal)
        assertFalse(c.lockDone)
        assertEquals("5 gün", c.rectTitle)
        assertEquals("Bugün 12/20 soru", c.rectDetail)
        assertEquals("5 gün · 12/20", c.inlineText)
        assertTrue(c.rectShowsFlame && c.inlineShowsFlame && c.flameFilled && c.rectShowsBar)
        assertFalse(c.flameBold)
        assertEquals("solfado://today", WidgetContent.tapURL)
        assertEquals("Bugünün turunu başlatır.", AccessibilityText.widgetTapHint)
    }

    @Test fun compactStreakZero() {
        val zero = stats()
        zero.lastPlayDate = clock.dateString(clock.date(2026, 11, 10))
        zero.dailyQuestions["2026-11-18"] = 3
        val c = content(zero, settings(), now = at(22))
        assertEquals("Seri yok", c.rectTitle)
        assertEquals("Bugün 3/20 soru", c.rectDetail)
        assertEquals("Seri yok · 3/20", c.inlineText)
        assertTrue(c.rectShowsFlame, "boş alev")
        assertFalse(c.flameFilled)
        assertFalse(c.inlineShowsFlame)
    }

    @Test fun compactGoalDone() {
        val s = stats()
        s.dailyQuestions["2026-11-18"] = 22
        s.lastPlayDate = clock.dateString(clock.date(2026, 11, 18))
        val c = content(s, settings(), now = at(22, 30))
        assertTrue(c.lockDone)
        assertEquals(1.0, c.progress)
        assertEquals("5 gün", c.rectTitle)
        assertEquals("Hedef tamam", c.rectDetail)
        assertEquals("5 gün · Hedef tamam", c.inlineText)
        assertFalse(c.flameBold, "hedef tamamlanınca uyarı kalkar")
    }

    @Test fun compactWarnings() {
        assertEquals("Bugün 12/20 soru", content(stats(), settings(), now = at(17, 59)).rectDetail)
        assertEquals("5 gün · 12/20", content(stats(), settings(), now = at(17, 59)).inlineText)
        val e = content(stats(), settings(), now = at(18))
        assertEquals("Serin bugün bitmesin", e.rectDetail)
        assertEquals("Serin bugün bitmesin", e.inlineText)
        assertTrue(e.flameBold)
        assertEquals("Serin bugün bitmesin", content(stats(), settings(), now = at(21, 59)).inlineText)
        val l = content(stats(), settings(), now = at(22))
        assertEquals("5 gün", l.rectTitle)
        assertEquals("2 saat kaldı · Serin bitmesin", l.rectDetail)
        assertEquals("2 saat kaldı · Serin bitmesin", l.inlineText)
        assertTrue(l.flameBold && l.flameFilled)
        val last = content(stats(), settings(), now = at(23))
        assertEquals("1 saatten az kaldı · Serin bitmesin", last.rectDetail)
        assertEquals("1 saatten az kaldı · Serin bitmesin", last.inlineText)
    }

    @Test fun compactFirstUse() {
        val c = content(AppStats(), settings(10, false), now = at(19))
        assertEquals("0", c.lockCount)
        assertEquals("/10", c.lockGoal)
        assertEquals(0.0, c.progress)
        assertEquals("Solfado", c.rectTitle)
        assertEquals("İlk turunu çöz", c.rectDetail)
        assertEquals("Solfado · İlk turunu çöz", c.inlineText)
        assertFalse(c.rectShowsFlame || c.inlineShowsFlame || c.rectShowsBar)
    }

    @Test fun refreshDates() {
        val f = DateTimeFormatter.ofPattern("dd HH:mm").withZone(clock.timeZone)
        fun names(n: Now) = WidgetContent.refreshDates(n.date, clock).map { f.format(it) }
        assertEquals(listOf("18 18:00", "18 22:00", "18 23:00", "19 00:00", "19 18:00", "19 22:00", "19 23:00", "20 00:00"), names(at(10)))
        assertEquals("18 23:00", names(at(22, 30)).first())
        assertEquals("19 00:00", names(at(23, 30)).first())
    }
}
