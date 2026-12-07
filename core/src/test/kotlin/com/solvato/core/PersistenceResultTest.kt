// Kalıcı depolama (G-09: web'le aynı anahtar ve biçim, bozuk kayıtta varsayılan, ilk deneme kuralı, sıfırlama, yedeğe
// girmeyen son ders) ve tur sonucu / kutlama yazıları (E-08, E-09, K-09, K-10). iOS: PersistenceTests, ResultContentTests.
package com.solvato.core

import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersistenceTest {
    private lateinit var dir: File
    private lateinit var p: Persistence

    @BeforeTest fun setUp() {
        dir = Files.createTempDirectory("solvato-test-").toFile()
        p = Persistence(FileStore(dir))
    }

    @AfterTest fun tearDown() {
        dir.deleteRecursively()
    }

    @Test fun emptyStoreGivesDefaults() {
        assertEquals(Settings(), p.loadSettings())
        assertEquals(AppStats(), p.loadStats())
        assertEquals(ThemeMode.system, p.loadTheme())
        assertEquals(emptyMap(), p.loadDaily())
        assertEquals(0, p.rotateHintCount())
        assertNull(p.lastLesson())
    }

    @Test fun fileNamesAreWebKeys() {
        p.save(Settings())
        p.save(AppStats())
        p.save(ThemeMode.dark)
        p.saveDaily(DailyRecord("2026-11-18", 7, 42, "🟩🟥"))
        p.bumpRotateHint()
        p.setLastLesson("notes-1")
        val names = dir.list()!!.toSet()
        assertEquals(setOf("pianote_settings_v1", "notausta_stats_v1", "pianote_theme_v1", "notalik-daily", "notalik_rotate_hint_v1", "NoBackup"), names)
        assertEquals(listOf("solvato_last_lesson_v1"), File(dir, "NoBackup").list()!!.toList())
        assertEquals("dark", p.store.read("pianote_theme_v1"))
        assertEquals("1", p.store.read("notalik_rotate_hint_v1"))
        assertEquals("notes-1", p.store.read("solvato_last_lesson_v1"))
    }

    /** React'ın yazdığı istatistikler (altın tablodan) okunup yazılınca aynı JSON (sözlüklerin ekleme sırası dahil) */
    @Test fun webStatsRoundTrip() {
        var n = 0
        for (sc in Golden.load("seri-Europe-Istanbul")["scenarios"]!!.array!!) {
            for (step in sc["steps"]!!.array!!) {
                val web = step["stats"] ?: continue
                p.store.write(AppStats.storageKey, web.serialized)
                p.save(p.loadStats())
                val saved = JSON.parse(p.store.read(AppStats.storageKey)!!)
                assertNull(Golden.diff(saved, web))
                for (k in listOf("dailyLog", "dailyQuestions", "noteStats", "dailyAccuracy", "bestStars", "dailyTopics")) {
                    assertEquals(web[k]?.obj?.keys, saved[k]?.obj?.keys, k)
                }
                for (d in web["dailyTopics"]?.obj?.keys ?: emptyList()) {
                    assertEquals(web["dailyTopics"]?.get(d)?.obj?.keys, saved["dailyTopics"]?.get(d)?.obj?.keys, d)
                }
                n++
            }
        }
        assertTrue(n > 50)
    }

    @Test fun brokenOrPartialData() {
        p.store.write(Settings.storageKey, "{bozuk")
        assertEquals(Settings(), p.loadSettings())
        p.store.write(Settings.storageKey, """{"level":3,"dailyGoal":30,"teacherCode":"K7M-2QX","sound":true}""")
        val s = p.loadSettings()
        assertEquals(listOf(3, 30), listOf(s.level, s.dailyGoal))
        assertEquals("K7M-2QX", s.teacherCode)
        assertEquals(allNotes, s.notes)
        p.store.write(AppStats.storageKey, "null")
        assertEquals(AppStats(), p.loadStats())
        p.store.write(AppStats.storageKey, """{"totalPoints":120,"categoryAccuracy":{"treble":{"correct":3,"total":4}}}""")
        val st = p.loadStats()
        assertEquals(120, st.totalPoints)
        assertEquals(Tally(3, 4), st.categoryAccuracy.treble)
        assertEquals(Tally.zero, st.categoryAccuracy.ear)
        p.store.write(ThemeMode.storageKey, "mavi")
        assertEquals(ThemeMode.system, p.loadTheme())
        p.store.write(Persistence.rotateHintKey, "abc")
        assertEquals(0, p.rotateHintCount())
    }

    @Test fun settingsRoundTrip() {
        val s = Settings()
        s.level = 2
        s.notes = listOf("Do", "Mi", "Sol")
        s.clef = ClefChoice.bass
        s.name = "Ada"
        s.topics = listOf("rhythm", "ear")
        s.levelProgress = LevelProgress(23, 19)
        p.save(s)
        assertEquals(s, p.loadSettings())
    }

    @Test fun dailyFirstAttemptOnlyAndStreak() {
        p.saveDaily(DailyRecord("2026-11-17", 5, 60, "🟩"))
        p.saveDaily(DailyRecord("2026-11-18", 7, 42, "🟩🟥"))
        p.saveDaily(DailyRecord("2026-11-18", 10, 30, "🟩🟩"))
        assertEquals(7, p.loadDaily()["2026-11-18"]?.correct, "yalnız ilk deneme")
        assertEquals(listOf("2026-11-17", "2026-11-18"), JSON.parse(p.store.read(Games.dailyStorageKey)!!).obj?.keys)
        val clock = DayClock(ZoneId.of("Europe/Istanbul"))
        val wed = clock.date(2026, 11, 18).plusSeconds(10 * 3600)
        assertEquals(2, p.dailyStreak(Now(wed, clock)))
        assertEquals(2, p.dailyStreak(Now(wed.plusSeconds(86400), clock)), "bugün oynanmadıysa dünden")
        assertEquals(0, p.dailyStreak(Now(wed.plusSeconds(2 * 86400), clock)))
    }

    @Test fun resetKeepsSettingsAndDaily() {
        val s = Settings()
        s.level = 3
        p.save(s)
        val st = AppStats()
        st.totalPoints = 500
        st.bestStars = OrderedMap(listOf("treble" to 3))
        p.save(st)
        p.saveDaily(DailyRecord("2026-11-18", 7, 42, ""))
        p.resetProgress()
        assertEquals(0, p.loadStats().totalPoints)
        assertNull(p.loadStats().bestStars)
        assertEquals(emptyList(), p.loadStats().history)
        assertEquals(3, p.loadSettings().level)
        assertEquals(1, p.loadDaily().size)
    }

    @Test fun rotateHint() {
        p.bumpRotateHint()
        p.bumpRotateHint()
        assertEquals(2, p.rotateHintCount())
        p.bumpRotateHint(done = true)
        assertEquals(99, p.rotateHintCount())
    }
}

class ResultContentTest {
    private fun answers(c: List<Boolean>, ms: Int = 2400) = c.withIndex().map { RoundAnswer(QuestionBank.all[it.index].id, it.value, ms) }

    @Test fun trNumberFormat() {
        assertEquals("2,4", trNumber(2.4))
        assertEquals("2", trNumber(2.0))
        assertEquals("12,5", trNumber(12.5))
        assertEquals("1.234,5", trNumber(1234.5))
        assertEquals("22.000", trNumber(22000.0))
        assertEquals("0", trNumber(0.0))
    }

    @Test fun quizResult() {
        val a = answers(listOf(true, true, true, true, true, true, true, false, false, false), 2440)
        val r = ResultContent.make(a, "treble", 70, 2, 1, 1340, QuestionBank.all)
        assertEquals("Tur bitti · Çok iyi!", r.title)
        assertEquals("Sol Anahtarı Pratiği", r.categoryLabel)
        assertTrue(r.newBest)
        assertEquals("Bu konuda yeni rekor!", r.solfieText)
        assertEquals(70, r.pct)
        assertEquals("2,4 sn", r.timeValue)
        assertEquals("Ort. Süre", r.timeLabel)
        assertEquals("Hatalarını tekrar et · 3 soru", r.primaryTitle)
        assertEquals("Porte Gezgini", r.rank.label)
        assertEquals("Bu turda +70 XP. Ritim Tutan ünvanına 160 XP kaldı.", r.rankNote)
    }

    @Test fun specialAndPerfect() {
        val chords = ResultContent.make(answers(List(10) { true }, 0), "chords", 100, 3, 3, 23000, emptyList())
        assertEquals("Tur bitti · Harika iş!", chords.title)
        assertFalse(chords.newBest)
        assertEquals("Tam puan: 3 yıldız", chords.solfieText)
        assertEquals("Yeni tur", chords.primaryTitle)
        assertEquals("Bu turda +100 XP. En üst ünvandasın.", chords.rankNote)
        val tap = ResultContent.make(answers(listOf(true, false, false, false, true, false), 38), "rhythmtap", 20, 0, null, 50, emptyList())
        assertEquals("Tur bitti · Tekrarla, oturacak", tap.title)
        assertEquals("1. yıldız için %50 doğru yap", tap.solfieText)
        assertEquals("38 ms", tap.timeValue)
        assertEquals("Ort. Sapma", tap.timeLabel)
        assertEquals("Yeni tur", tap.primaryTitle, "akor ve Ritmi Tut'ta hata tekrarı yok")
    }

    @Test fun studySuggestion() {
        val bass = QuestionBank.all.filter { it.category == QuestionCategory.noteIdentification && it.clef == Clef.bass && it.accidental == null }.take(10)
        fun run(correct: Int, key: String, qs: List<Question>): ResultContent {
            val a = qs.withIndex().map { RoundAnswer(it.value.id, it.index < correct, 1000) }
            return ResultContent.make(a, key, 0, 0, null, 0, qs)
        }
        assertEquals("Öğren'de çalış: Fa anahtarı notaları", run(5, "bass", bass).studyTitle)
        assertEquals("notes-bass", run(5, "bass", bass).studyLesson?.id)
        assertNull(run(6, "bass", bass).studyLesson)
        val treble = QuestionBank.all.filter { it.category == QuestionCategory.noteIdentification && it.clef == Clef.treble && it.accidental == null }.take(5)
        val rhythm = QuestionBank.all.filter { it.category == QuestionCategory.rhythm }.take(5)
        val mixed = treble + rhythm
        fun mark(wrong: Set<Int>) = mixed.withIndex().map { RoundAnswer(it.value.id, it.index !in wrong, 1) }
        val m = ResultContent.make(mark(setOf(0, 1, 5, 6, 7, 2, 3)), "all", 0, 0, null, 0, mixed)
        assertEquals("notes-treble", m.studyLesson?.id)
        assertEquals("rhythm-values", StudySuggestion.lesson("all", 40, mark(setOf(0, 1, 5, 6, 7, 8)), mixed)?.id)
        assertEquals("notes-treble", StudySuggestion.lesson("all", 40, mark(setOf(0, 1, 2, 5, 6, 7)), mixed)?.id)
        assertEquals("Majör ve minör nasıl kurulur", StudySuggestion.lesson("chords", 30, emptyList(), emptyList())?.title)
        assertNull(StudySuggestion.lesson("rhythmtap", 0, emptyList(), emptyList()))
    }

    @Test fun topicLessonTable() {
        for (t in LessonTopic.entries) assertNotNull(t.lessonId?.let { Lessons.byId(it) }, t.name)
        assertEquals("terms-Dinamikler", LessonTopic.terms.lessonId)
        assertEquals("chords-build", LessonTopic.ear.lessonId)
        assertEquals("rhythm-values", LessonTopic.writing.lessonId)
    }

    @Test fun celebrationRowsOrder() {
        val c = Celebration()
        c.rankUp = Celebration.RankUp(5, "Porte Gezgini", "Ritim Tutan")
        c.unlocked = "Orta"
        c.goalDone = true
        c.streak = 1
        assertEquals(listOf("Yeni ünvan: Porte Gezgini", "Yeni seviye: Orta", "Günlük hedef tamam", "1 günlük seri"), c.rows.map { it.title })
        assertEquals(
            listOf("5. ünvan · sırada Ritim Tutan", "Turlarda artık yeni sorular da var", "Bugünkü çalışmanı bitirdin", "Yeni bir seri başladı"),
            c.rows.map { it.sub },
        )
        assertFalse(c.rows[2].filled)
        c.streak = 4
        assertEquals("Devam, bozma!", c.rows.last().sub)
    }

    @Test fun widgetOffer() {
        val s = Settings()
        s.dailyGoal = 20
        assertTrue(WidgetOffer.shouldOffer(s, 2, 20, false, false))
        assertFalse(WidgetOffer.shouldOffer(s, 1, 20, false, false), "ilk seri günü değil")
        assertFalse(WidgetOffer.shouldOffer(s, 3, 12, false, false), "hedef tamam değil")
        assertFalse(WidgetOffer.shouldOffer(s, 3, 25, true, false), "widget ekli")
        assertFalse(WidgetOffer.shouldOffer(s, 3, 25, false, true), "önce hatırlatma")
        s.widgetOffered = true
        assertFalse(WidgetOffer.shouldOffer(s, 3, 25, false, false), "bir kez")
        assertEquals(3, WidgetOffer.steps.size)
        assertTrue(WidgetOffer.steps[1].contains("Widget'lar"), "Android adımları")
        assertFalse("widgetOffered" in Sync.settingsKeys)
        assertFalse(Settings.from(JSON.parse("""{"reminder":false}"""))!!.widgetOffered)
        assertTrue(Settings.from(JSON.parse(s.json.serialized))!!.widgetOffered)
    }

    @Test fun reminderNextFire() {
        val z = java.time.ZoneId.of("Europe/Istanbul")
        val now = java.time.ZonedDateTime.of(2026, 12, 7, 18, 30, 0, 0, z)
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 7, 19, 0, 0, 0, z), ReminderText.nextFire(now, 19, 0))
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 8, 18, 30, 0, 0, z), ReminderText.nextFire(now, 18, 30), "tam o an: yarın")
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, z), ReminderText.nextFire(now, 9, 0))
        // Yaz saati geçişinde yerel saat korunur
        val b = java.time.ZoneId.of("Europe/Berlin")
        val before = java.time.ZonedDateTime.of(2026, 3, 28, 20, 0, 0, 0, b)
        assertEquals(19, ReminderText.nextFire(before, 19, 0).hour)
        assertEquals(29, ReminderText.nextFire(before, 19, 0).dayOfMonth)
        assertEquals("Bildirim izni kapalı. Ayarlar'dan açabilirsin.", ReminderText.permissionOff)
    }

    @Test fun reminderOffer() {
        val s = Settings()
        assertTrue(ReminderOffer.shouldOffer(s, 1))
        assertFalse(ReminderOffer.shouldOffer(s, 0))
        assertFalse(ReminderOffer.shouldOffer(s, 2), "yalnız ilk seri günü")
        s.reminderOffered = true
        assertFalse(ReminderOffer.shouldOffer(s, 1), "bir kez")
        s.reminderOffered = false
        s.reminder = true
        assertFalse(ReminderOffer.shouldOffer(s, 1), "hatırlatma açıksa yok")
        assertFalse(Settings.from(JSON.parse("""{"reminder":false}"""))!!.reminderOffered)
        val n = Settings()
        n.reminderOffered = true
        assertTrue(Settings.from(JSON.parse(n.json.serialized))!!.reminderOffered)
    }
}
