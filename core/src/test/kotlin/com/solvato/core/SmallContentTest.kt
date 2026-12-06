// Küçük içerik testleri: paylaşım bağlantısı (R32), CSS eğrileri, akor kartları, İlerleme yazıları, son turlar (R17),
// haftalık rapor (K-13, K-14), Çalışma sekmesi, akor düellosu ve uygulama adı. iOS: AppStoreLinkTests, CurveTests,
// ChordStudyTests, ProgressContentTests, WeeklyReportTests, StudyContentTests, DuelGameTests, AppNameTests.
package com.solvato.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** İki yazı listesinin ilk farkı (altın tablo karşılaştırması) */
fun assertTexts(web: List<String>, mine: List<String>, label: String) {
    val i = mine.zip(web).indexOfFirst { it.first != it.second }
    if (i >= 0) fail("$label yazı $i: Kotlin «${mine[i]}» ≠ web «${web[i]}»")
    assertEquals(web.size, mine.size, "$label yazı sayısı")
}

class AppStoreLinkTest {
    /** Android: Google Play bağlantısı (android.md "Paylaşım") */
    @Test fun appended() {
        assertEquals("https://play.google.com/store/apps/details?id=com.solvato.app", AppStoreLink.url)
        assertEquals("A\n\nSolfado'yu Google Play'den indir: https://play.google.com/store/apps/details?id=com.solvato.app", AppStoreLink.appended("A"))
    }

    /** Mesajın tamamı yapıştırılsa da kod bulunur (bağlantı kod sanılmaz) */
    @Test fun pasteStillFindsCode() {
        assertEquals("ABCD-EFGH", GameScreens.pastedCode(AppStoreLink.appended("ABCD-EFGH\n\nAyşe sana meydan okuyor!")))
        assertEquals("ABC-DEF", TeacherFlow.pasted(AppStoreLink.appended("ABC-DEF\n\n🎹 Solfado")))
    }

    /** WhatsApp'a bağlantı "https://" olmadan gider; diğer uygulamalara tam metin */
    @Test fun whatsApp() {
        val msg = AppStoreLink.appended("ABC-DEF")
        assertEquals("ABC-DEF\n\nSolfado'yu Google Play'den indir: play.google.com/store/apps/details?id=com.solvato.app", AppStoreLink.forWhatsApp(msg))
        assertTrue(AppStoreLink.isWhatsApp("com.whatsapp"))
        assertTrue(AppStoreLink.isWhatsApp("com.whatsapp.w4b"))
        assertFalse(AppStoreLink.isWhatsApp("com.google.android.apps.messaging"))
        assertFalse(AppStoreLink.isWhatsApp(null))
        assertEquals("ABC-DEF", TeacherFlow.pasted(AppStoreLink.forWhatsApp(msg)))
        // Kod, bağlantıdaki harf kümeleriyle karışmaz
        assertEquals("ABCD-EFGH", GameScreens.pastedCode(AppStoreLink.forWhatsApp(AppStoreLink.appended("ABCD-EFGH"))))
    }
}

class CurveTest {
    @Test fun curves() {
        assertEquals(0.3, Curve.linear.value(0.3), 1e-6)
        assertEquals(0.5, Curve.easeInOut.value(0.5), 1e-6)
        assertEquals(0.0, Curve.easeOut.value(0.0))
        assertEquals(1.0, Curve.easeOut.value(1.0))
        assertTrue(Curve.easeOut.value(0.3) > 0.3)
        // CSS "ease" 0,5'te ≈ 0,8024
        assertEquals(0.8024, Curve.cssEase.value(0.5), 1e-3)
        // Yay (spring): bir yerde 1'i aşar
        assertTrue((1 until 100).maxOf { Motion.spring.value(it / 100.0) } > 1.0)
        assertEquals(0.25, Curve.linear.progress(1.5, 1.0, 2.0), 1e-9)
        assertEquals(0.0, Curve.linear.progress(0.5, 1.0, 2.0))
    }

    @Test fun timeReaching() {
        val c = Curve(0.16, 1.0, 0.3, 1.0)
        val t = c.time(0.5)
        assertEquals(0.5, c.value(t), 1e-6)
        assertTrue(t < 0.2)
        assertEquals(0.5, Curve.linear.time(0.5), 1e-9)
    }
}

class ChordStudyTest {
    @Test fun textsMatchWeb() {
        for (r in Golden.load("akor-kartlari").array!!) {
            val level = r["level"]!!.int!!
            assertEquals(r["initial"]?.strings, ChordStudy.texts(level, null), "seviye $level açılış")
            assertTexts(r["all"]?.strings ?: emptyList(), ChordStudy.texts(level, "*"), "seviye $level tümü")
        }
        assertEquals(94, ChordStudy.cards.size)
    }
}

class ProgressContentTest {
    @Test fun progressTexts() {
        for ((i, r) in Golden.load("ilerleme").array!!.withIndex()) {
            val s = Settings.from(r["settings"]!!)!!
            val c = ProgressContent(AppStats.from(r["stats"]!!), s, Golden.now(r["now"]!!.long!!, "Europe/Istanbul"))
            val t = c.texts()
            assertTexts(r["texts"]?.strings ?: emptyList(), t.texts, "durum $i")
            assertEquals(r["labels"]?.strings, t.labels, "durum $i")
        }
    }

    @Test fun replay() {
        assertEquals(ProgressContent.RoundReplay.Quiz(FilterCategory.treble), ProgressContent.replay("Sol Anahtarı"))
        assertEquals(ProgressContent.RoundReplay.Quiz(FilterCategory.all), ProgressContent.replay("Karışık"))
        assertEquals(ProgressContent.RoundReplay.Quiz(FilterCategory.rhythm), ProgressContent.replay("Ritim"))
        assertEquals(ProgressContent.RoundReplay.Chords, ProgressContent.replay("Akorlar"))
        assertEquals(ProgressContent.RoundReplay.RhythmTap, ProgressContent.replay("Ritmi Tut"))
        assertEquals(ProgressContent.RoundReplay.Weak, ProgressContent.replay("Zayıf notalar"))
        assertEquals(ProgressContent.RoundReplay.Games, ProgressContent.replay("Oyun · Ritim"))
        assertEquals(ProgressContent.RoundReplay.Quiz(FilterCategory.all), ProgressContent.replay("Hataların tekrarı"))
    }
}

class WeeklyReportTest {
    @Test fun weeklyReports() {
        for ((i, c) in Golden.load("haftalik-rapor").array!!.withIndex()) {
            val now = Golden.now(c["now"]!!.long!!, "Europe/Istanbul")
            val stats = AppStats.from(c["stats"]!!)
            val s = Settings()
            s.name = c["settings"]!!["name"]!!.string!!
            s.level = c["settings"]!!["level"]!!.int!!
            s.dailyGoal = c["settings"]!!["dailyGoal"]!!.int!!
            s.teacherCode = c["settings"]!!["teacherCode"]!!.string!!
            val r = WeeklyReport(stats, s, now)
            val w = c["report"]!!
            val label = "rapor $i ${r.range}"
            assertEquals(c["text"]?.string, r.text, label)
            assertEquals(w["range"]?.string, r.range, label)
            assertEquals(w["name"]?.string, r.name, label)
            assertEquals(w["days"]!!.array!!.map { it["key"]!!.string!! }, r.days.map { it.key }, label)
            assertEquals(w["days"]!!.array!!.map { it["future"]!!.bool!! }, r.days.map { it.future }, label)
            assertEquals(w["accuracy"]?.int, r.accuracy, label)
            assertEquals(w["prevAccuracy"]?.int, r.prevAccuracy, label)
            assertEquals(w["topics"]!!.array!!.map { it["key"]!!.string!! }, r.topics.map { it.key }, label)
            assertEquals(w["streak"]?.int, r.streak, label)
            val acc = c["acc"]!!
            fun eq(t: Tally, j: JSON, what: String) {
                assertEquals(j["correct"]?.int, t.correct, "$label $what")
                assertEquals(j["total"]?.int, t.total, "$label $what")
            }
            eq(Progress.accuracy(stats, now = now), acc["all"]!!, "tümü")
            for (o in 0..2) eq(Progress.accuracy(stats, Period.week, o, now), acc["week"]!!.array!![o], "hafta $o")
            for (o in 0..1) eq(Progress.accuracy(stats, Period.month, o, now), acc["month"]!!.array!![o], "ay $o")
        }
    }
}

class StudyContentTest {
    @Test fun lessonsMatchWeb() {
        val web = Golden.load("calisma")["lessons"]!!.array!!
        assertEquals(web.size, Lessons.all.size)
        for ((w, l) in web.zip(Lessons.all)) {
            assertEquals(w["id"]?.string, l.id)
            assertEquals(w["section"]?.string, l.section.rawValue)
            assertEquals(w["title"]?.string, l.title)
            assertEquals(w["sub"]?.string, l.sub)
            assertEquals(w["icon"]?.string, l.icon.rawValue)
            assertEquals(w["color"]?.string, l.color.name)
        }
    }

    @Test fun termsMatchWeb() {
        val web = Golden.load("calisma")["terms"]!!.array!!
        assertEquals(web.size, Terms.groups.size)
        for ((w, g) in web.zip(Terms.groups)) {
            assertEquals(w["group"]?.string, g.group)
            assertEquals(w["color"]?.string, g.color.name)
            val items = w["items"]!!.array!!
            assertEquals(items.size, g.items.size, g.group)
            for ((wi, t) in items.zip(g.items)) {
                assertEquals(wi["symbol"]?.string, t.symbol)
                assertEquals(wi["name"]?.string, t.name)
                assertEquals(wi["meaning"]?.string, t.meaning)
            }
        }
    }

    @Test fun searchMatchesWeb() {
        for (s in Golden.load("calisma")["searches"]!!.array!!) {
            val q = s["query"]!!.string!!
            assertEquals(s["ids"]?.strings, Lessons.groups(q).flatMap { g -> g.items.map { it.id } }, "arama: $q")
        }
        assertEquals("“xyz” için konu bulunamadı. Başka bir kelime dene.", Lessons.emptyText(" xyz "))
    }
}

class DuelGameTest {
    @Test fun buildMatchesWeb() {
        for (r in Golden.load("duello").array!!) {
            val qs = DuelGame.build(r["level"]!!.int!!, seededRandom(r["seed"]!!.long!!.toUInt()))
            val web = r["questions"]!!.array!!
            assertEquals(web.map { it["id"]!!.string!! }, qs.map { it.chord.id })
            assertEquals(web.map { it["type"]!!.string!! }, qs.map { it.type.rawValue })
            assertEquals(web.map { it["options"]!!.strings }, qs.map { q -> q.options.map { it.id } })
        }
    }

    @Test fun rules() {
        val g = DuelGame(DuelGame.build(1, seededRandom(3u)))
        val q = g.current!!
        val wrong = q.options.first { it.id != q.chord.id }.id
        assertEquals("1/10 · ${if (q.type == DuelQuestion.Kind.staff) "portedeki akor" else "basılı tuşlar"}", g.counter)
        assertEquals(DuelGame.PickResult.wrong, g.pick(1, wrong))
        assertEquals(DuelGame.PickResult.ignored, g.pick(1, q.chord.id)) // kilitli
        assertEquals(DuelGame.PickResult.correct, g.pick(0, q.chord.id))
        assertEquals(listOf(1, 0), g.scores)
        assertEquals(DuelGame.PickResult.ignored, g.pick(1, q.chord.id)) // gösterimde
        g.advance()
        val q2 = g.current!!
        val w2 = q2.options.first { it.id != q2.chord.id }.id
        assertEquals(DuelGame.PickResult.wrong, g.pick(0, w2))
        assertEquals(DuelGame.PickResult.bothWrong, g.pick(1, w2))
        assertTrue(g.reveal)
        repeat(9) { g.advance() }
        assertTrue(g.finished)
        assertEquals("Ayşe kazandı!", g.resultTitle(listOf("Ayşe", "Can")))
        assertEquals("1 – 0", g.scoreText)
        assertEquals("Skor 1 – 0. Çıkarsan düello yarıda kalır.", g.exitText)
    }

    @Test fun playerNames() {
        assertEquals(listOf("1. oyuncu", "2. oyuncu"), DuelGame.playerNames(listOf("", "")))
        assertEquals(listOf("Ada", "2. oyuncu"), DuelGame.playerNames(listOf("Ada", "  ")))
        assertEquals(listOf("Ali", "Can"), DuelGame.playerNames(listOf(" Ali ", "Can")))
    }
}

/**
 * Uygulamanın görünen adı Solfado: kullanıcıya görünen hiçbir metinde eski ad (Solvato) kalmamalı. Kotlin kaynaklarındaki
 * tırnak içi metinleri, Android kaynaklarını ve gizlilik metnini tarar. Paket ve klasör adları (solvato) bilerek kalır.
 */
class AppNameTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() && File(it, "app").exists() }

    @Test fun noOldNameInStrings() {
        val hits = mutableListOf<String>()
        for (dir in listOf("core/src/main", "app/src/main", "widget/src/main")) {
            val base = File(root, dir)
            if (!base.exists()) continue
            for (f in base.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml") }) {
                for ((i, line) in f.readLines().withIndex()) {
                    val t = line.trim()
                    if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || t.startsWith("import ") || t.startsWith("package ")) continue
                    val quoted = if (f.extension == "xml") listOf(t.replace(Regex("""name="[^"]*""""), "")) else t.split("\"").filterIndexed { k, _ -> k % 2 == 1 }
                    if (quoted.any { it.contains("Solvato") }) hits += "${f.name}:${i + 1}"
                }
            }
        }
        assertEquals(emptyList(), hits)
    }

    @Test fun displayNameAndLegal() {
        assertTrue(File(root, "app/src/main/res/values/strings.xml").readText().contains(">Solfado<"))
        val legal = File(root, "core/src/main/resources/hukuk.json").readText()
        assertFalse(legal.contains("Solvato"))
        assertTrue(legal.contains("Solfado"))
        assertTrue(AppStoreLink.line.startsWith("Solfado'yu Google Play'den indir"))
    }
}

/** Ana sayfa ipuçları: iOS CoachStep.home ile aynı sıra ve metin; son adım sekme çubuğu */
class CoachStepTest {
    @Test fun homeSteps() {
        assertEquals(listOf("level", "today", "games", "categories", "nav"), CoachStep.home.map { it.target })
        assertEquals("Buradan başla", CoachStep.home[1].title)
        assertTrue(CoachStep.home[0].text.contains("%80"))
        assertEquals("5 adımdan 2.", CoachStep.position(1))
    }
}
