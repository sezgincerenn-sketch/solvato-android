// Profil ve Ayarlar yazıları, ses sentezi (G-07, Fixtures/ses.json), öğretmen/meydan okuma kodları, günün meydan okuması,
// tohumlu oyun soruları ve tur için soru seçimi React'la aynı mı. iOS: ProfileSettingsTests, SettingsRowsTests, SynthTests,
// CodeGameTests.
package com.solvato.core

import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileSettingsTest {
    @Test fun texts() {
        val s = Settings()
        s.level = 2
        s.levelProgress = LevelProgress(31, 26)
        assertEquals("Sonraki seviyeye: 31/50 soru · %84 doğru", SettingsText.levelSub(s))
        s.levelProgress = LevelProgress(0, 0)
        assertEquals("Sonraki seviyeye: 0/50 soru", SettingsText.levelSub(s))
        s.level = 3
        assertEquals("Tüm sorular açık.", SettingsText.levelSub(s))
        s.reminder = true
        s.reminderHour = 9
        assertEquals("Her gün 09:00'da", SettingsText.reminderSub(s))
        assertEquals("Nota sorularında yalnızca Do Re Mi çıkar.", SettingsText.notesSummary(listOf("Do", "Re", "Mi")))
        assertEquals(listOf("Do", "Re", "Mi"), SettingsText.toggleNote("Mi", listOf("Do", "Re", "Mi")), "en az 3")
        assertEquals(listOf("Do", "Re", "Mi", "Sol"), SettingsText.toggleNote("Do", listOf("Re", "Mi", "Sol")), "sıra Do…Si")
    }

    @Test fun profile() {
        val clock = DayClock(ZoneId.of("Europe/Istanbul"))
        assertEquals("Porte Gezgini ünvanı · 3 Kasım 2026'den beri", ProfileText.subtitle("Porte Gezgini", "2026-11-03", clock))
        assertEquals("Meraklı ünvanı", ProfileText.subtitle("Meraklı", "", clock))
        val ny = DayClock(ZoneId.of("America/New_York"))
        assertTrue(ProfileText.subtitle("X", "2026-11-03", ny).contains("2 Kasım"), "web gibi bir gün önce")
        assertEquals(listOf(0, 1, 2, 3, 14), ProfileText.visibleRanks(1))
        assertEquals(listOf(3, 4, 5, 6, 7, 14), ProfileText.visibleRanks(5))
        assertEquals(listOf(12, 13, 14), ProfileText.visibleRanks(14))
    }

    @Test fun teacherCard() {
        val s = Settings()
        val solo = ProfileText.teacherCard(s)
        assertEquals(listOf("Öğretmen kodu", "Öğretmeninin kodunu gir ya da öğrencine kod hazırla"), listOf(solo.title, solo.sub))
        assertFalse(solo.highlight)
        s.teacherRole = TeacherRole.solo
        assertEquals(solo, ProfileText.teacherCard(s), "kendi kendime = atlandı")
        s.teacherRole = TeacherRole.student
        val st = ProfileText.teacherCard(s)
        assertEquals(listOf("Öğretmen kodunu gir", "Öğretmeninin gönderdiği kodu yaz"), listOf(st.title, st.sub))
        assertTrue(st.highlight)
        s.teacherRole = TeacherRole.teacher
        val te = ProfileText.teacherCard(s)
        assertEquals(listOf("Öğrenci kodu hazırla", "Öğrencilerine konu, seviye ve hedef gönder"), listOf(te.title, te.sub))
        assertTrue(te.highlight)
        s.teacherCode = "K7M-2QX"
        val ap = ProfileText.teacherCard(s)
        assertEquals(listOf("Öğretmen kodu", "Uygulandı · K7M-2QX"), listOf(ap.title, ap.sub))
        assertTrue(ap.applied)
        assertFalse(ap.highlight, "kod varken öne çıkmaz")
        assertEquals(listOf("Diğer konuları da göster", "Diğer konular açık ✓"), listOf(false, true).map(ProfileText::showRestLabel))
    }

    @Test fun removeTeacherCode() {
        val s = Settings()
        s.teacherCode = "K7M-2QX"
        s.topics = listOf("treble", "rhythm")
        s.showRestTopics = true
        s.level = 2
        s.dailyGoal = 30
        s.notes = listOf("Do", "Re", "Mi")
        s.clef = ClefChoice.treble
        val before = s.copy()
        s.removeTeacherCode()
        assertEquals("", s.teacherCode)
        assertEquals(emptyList(), s.topics)
        assertFalse(s.showRestTopics)
        before.teacherCode = ""
        before.topics = emptyList()
        before.showRestTopics = false
        assertEquals(before, s, "başka hiçbir ayar değişmez")
        val home = HomeContent(AppStats(), s, null, Now())
        assertEquals("Pratik Kategorileri", home.sectionTitle)
        assertEquals(1, home.groups.size, "Diğer konular grubu yok")
    }

    @Test fun newSettingsDefaultsAndRoundTrip() {
        val old = Settings.from(JSON.parse("""{"level":2,"teacherCode":"K7M-2QX"}"""))!!
        assertFalse(old.showRestTopics)
        assertEquals(TeacherRole.unset, old.teacherRole)
        val bad = Settings.from(JSON.parse("""{"teacherRole":"mavi","showRestTopics":"evet"}"""))!!
        assertEquals(TeacherRole.unset, bad.teacherRole)
        assertFalse(bad.showRestTopics)
        val s = Settings()
        s.showRestTopics = true
        s.teacherRole = TeacherRole.solo
        val json = s.json.serialized
        assertTrue(json.contains(""""teacherRole":"self""""), json)
        assertEquals(s, Settings.from(JSON.parse(json)))
    }

    /** Fa anahtarı listesi (ogretmen-kodu-2.md): anahtarı `solvato_notesBass`; eski kayıtta yoksa sol listesiyle aynı */
    @Test fun notesBassStorage() {
        val old = Settings.from(JSON.parse("""{"notes":["Do","Re","Mi"]}"""))!!
        assertEquals(listOf("Do", "Re", "Mi"), old.notesBass)
        val s = Settings()
        s.notesBass = listOf("Do", "Re", "Mi")
        val json = s.json.serialized
        assertTrue(json.contains(""""solvato_notesBass":["Do","Re","Mi"]"""), json)
        assertFalse(json.contains(""""notesBass""""), json)
        assertEquals(s, Settings.from(JSON.parse(json)))
        assertTrue("solvato_notesBass" in Sync.settingsKeys)
        assertEquals(listOf("Do", "Re", "Mi"), Sync.settingsFields(s)["solvato_notesBass"]?.strings)
    }

    /** Çalışılacak notalar satırı ve ekranın bölümleri anahtar seçimine göre (ogretmen-kodu-2.md) */
    @Test fun notesValueAndSections() {
        val s = Settings()
        s.notesBass = listOf("Do", "Re", "Mi")
        s.clef = ClefChoice.both
        assertEquals("Sol: Hepsi · Fa: Do Re Mi", SettingsText.notesValue(s))
        s.clef = ClefChoice.treble
        assertEquals("Hepsi", SettingsText.notesValue(s))
        s.clef = ClefChoice.bass
        assertEquals("Do Re Mi", SettingsText.notesValue(s))
        s.notes = listOf("Do", "Re", "Mi")
        s.clef = ClefChoice.both
        assertEquals("Do Re Mi", SettingsText.notesValue(s))
        assertEquals(listOf("Sol anahtarı", "Fa anahtarı"), SettingsText.notesSections(ClefChoice.both).map { it.title })
        assertEquals(listOf(Clef.treble), SettingsText.notesSections(ClefChoice.treble).map { it.clef })
        assertEquals(listOf(Clef.bass), SettingsText.notesSections(ClefChoice.bass).map { it.clef })
        // Ana sayfada fa kartı fa listesini söyler, sol kartı kendi listesini
        val h = Settings()
        h.notesBass = listOf("Do", "Re", "Mi")
        val home = HomeContent(AppStats(), h, null, Now())
        val subs = mutableMapOf<String, String>()
        for (g in home.groups) for (r in g.rows) if (r is HomeContent.Row.CategoryRow) subs[r.category.key.rawValue] = r.category.sub
        assertEquals("Sadece Do Re Mi", subs["bass"])
        assertTrue(subs["treble"] != null && subs["treble"] != "Sadece Do Re Mi")
    }

    @Test fun rowValues() {
        assertEquals("20 soru", SettingsText.goalValue(20))
        assertEquals(listOf(10, 20, 30, 50), SettingsText.goalOptions.map { it.value })
        assertEquals(listOf("rahat tempo", "düzenli çalışma", "hızlı ilerleme", "yoğun tempo"), SettingsText.goalOptions.map { it.label })
        assertEquals(listOf("Başlangıç", "Orta", "İleri"), listOf(1, 2, 3).map(SettingsText::levelValue))
        assertEquals(listOf("Sol", "Fa", "İkisi de"), ClefChoice.entries.map(SettingsText::clefValue))
        assertEquals(listOf("Klavye", "Şıklar"), listOf(InputMode.piano, InputMode.choice).map(SettingsText::inputValue))
        assertEquals(listOf("Sistem", "Koyu", "Açık"), ThemeMode.entries.map(SettingsText::themeValue))
        assertEquals("Hepsi", SettingsText.notesValue(allNotes))
        assertEquals("Do Re Mi Sol", SettingsText.notesValue(listOf("Sol", "Do", "Mi", "Re")), "sıra Do…Si")
    }

    @Test fun setLevel() {
        val s = Settings()
        s.level = 2
        s.levelProgress = LevelProgress(12, 9)
        SettingsText.setLevel(2, s)
        assertEquals(LevelProgress(12, 9), s.levelProgress, "aynı seviye: sayaç kalır")
        SettingsText.setLevel(3, s)
        assertEquals(3, s.level)
        assertEquals(LevelProgress(0, 0), s.levelProgress)
    }
}

class SynthTest {
    /** Sesi 48 kHz'de, uygulamadaki gibi 512 örneklik parçalarla üretir; 5 ms'lik pencerelerin RMS'i (sondaki sessizlik atılır) */
    private fun rms(voices: List<Voice>, at: Double? = null): List<Double> {
        val m = SynthMixer(48000.0)
        m.schedule(voices, at)
        val n = 48000 * 4
        val buf = FloatArray(n)
        val part = FloatArray(512)
        var i = 0
        while (i < n) {
            val k = minOf(512, n - i)
            m.render(part, k)
            System.arraycopy(part, 0, buf, i, k)
            i += k
        }
        val out = mutableListOf<Double>()
        for (w in 0 until n step 240) {
            var s = 0.0
            for (j in w until w + 240) s += buf[j].toDouble() * buf[j].toDouble()
            out += swiftRound(sqrt(s / 240) * 1e5) / 1e5
        }
        while (out.lastOrNull() == 0.0) out.removeAt(out.size - 1)
        return out
    }

    @Test fun soundsMatchWeb() {
        val sounds = Golden.fixture("ses")["sounds"]!!.obj!!
        val ear = Sounds.ear(EarPrompt.Note(Pitch("Do", 4), Pitch("Sol", 4)))
        val earChord = Sounds.ear(EarPrompt.Chord(listOf(Pitch("Do", 4), Pitch("Mi", 4), Pitch("Sol", 4))))
        val cases: List<Triple<String, List<Voice>, Double?>> = listOf(
            Triple("piyano-Do4", Sounds.pianoNote("Do", 4), null),
            Triple("piyano-La#5", Sounds.pianoNote("La#", 5), null),
            Triple("piyano-Sol3-akor", Sounds.pianoNote("Sol", 3, 0.25, 0.24), null),
            Triple("dogru", Sounds.correctChime, null),
            Triple("yanlis", Sounds.wrongBuzz, null),
            Triple("tur-sonu", Sounds.sessionDone, null),
            Triple("hedef", Sounds.goalDone, null),
            Triple("seviye", Sounds.levelUp, null),
            Triple("seri", Sounds.streakUp, null),
            Triple("tik-vurgulu", Sounds.click(true), 0.1),
            Triple("tik", Sounds.click(false), 0.1),
            Triple("ritim-notasi", Sounds.beat, 0.1),
            Triple("kulak-nota", ear.voices, null),
            Triple("kulak-akor", earChord.voices, null),
        )
        assertEquals(sounds.keys.toSet(), cases.map { it.first }.toSet())
        for ((name, voices, at) in cases) {
            val web = sounds[name]?.get("rms")?.array?.mapNotNull { it.double } ?: emptyList()
            val mine = rms(voices, at)
            assertTrue(abs(web.size - mine.size) <= 1, "$name: süre ${web.size} ≠ ${mine.size} pencere")
            // "Yanlış" sesinde ikinci nota Chrome'un 128 örneklik bloğunun ortasında başlar (iOS testindeki açıklama):
            // orada toplam enerji karşılaştırılır; tek notalı ilk 130 ms birebir.
            val peak = web.maxOrNull() ?: 1.0
            val strict = if (name == "yanlis") 26 else minOf(web.size, mine.size)
            if (name == "yanlis") {
                fun e(a: List<Double>) = a.sumOf { it * it }
                assertEquals(1.0, e(mine) / e(web), 0.05, "$name: toplam enerji")
            }
            var worst = 0.0
            var wi = 0
            for (k in 0 until strict) if (abs(web[k] - mine[k]) > worst) { worst = abs(web[k] - mine[k]); wi = k }
            assertTrue(worst / peak < 0.03, "$name: ${wi * 5} ms'de ${web[wi]} ≠ ${mine[wi]}")
        }
        assertEquals(sounds["kulak-nota"]?.get("ms")?.double ?: 0.0, ear.duration * 1000, 0.001)
        assertEquals(sounds["kulak-akor"]?.get("ms")?.double ?: 0.0, earChord.duration * 1000, 0.001)
    }

    @Test fun mixerClockAndScheduling() {
        val m = SynthMixer(48000.0)
        assertEquals(0.0, m.time)
        val buf = FloatArray(4800) { 1f }
        m.schedule(Sounds.click(true), 0.05)
        m.render(buf, 2400)
        assertEquals(0.05, m.time, 1e-9)
        assertTrue((0 until 2400).all { buf[it] == 0f })
        assertTrue(m.isBusy)
        m.render(buf, 4800)
        assertTrue((0 until 480).maxOf { abs(buf[it]) } > 0.05f)
        assertFalse(m.isBusy)
        m.schedule(Sounds.correctChime)
        m.stopAll()
        assertFalse(m.isBusy)
    }

    @Test fun hostClockIsContinuous() {
        val m = SynthMixer(48000.0)
        val buf = FloatArray(480)
        assertEquals(0.0, m.clock(100.0))
        m.render(buf, 480, 100.0)
        assertEquals(0.004, m.clock(100.004), 1e-9)
        m.render(buf, 480, 100.01)
        assertEquals(0.012, m.clock(100.012), 1e-9)
        assertEquals(0.02, m.time, 1e-9)
    }

    @Test fun celebrationSound() {
        assertEquals(Sounds.levelUp, Celebration(rankUp = Celebration.RankUp(2, "x", null), goalDone = true, streak = 3).sound)
        assertEquals(Sounds.levelUp, Celebration(goalDone = true, streak = 3, unlocked = "Orta").sound)
        assertEquals(Sounds.goalDone, Celebration(goalDone = true, streak = 3).sound)
        assertEquals(Sounds.streakUp, Celebration(streak = 3).sound)
    }

    @Test fun unknownNoteIsSilent() {
        assertTrue(Sounds.pianoNote("Mib", 4).isEmpty())
        assertEquals(523.26, Sounds.pianoNote("Do", 5).first().freq, 1e-9)
    }
}

class CodeGameTest {
    private fun setup(j: JSON) = TeacherSetup(
        j["notes"]!!.strings, ClefChoice.from(j["clef"]!!.string)!!, j["level"]!!.int!!,
        j["dailyGoal"]!!.int!!, j["keyLabels"]!!.bool!!, j["topics"]!!.strings,
        j["notesBass"]?.strings ?: j["notes"]!!.strings,
    )

    private fun checkTeacher(code: String, web: JSON, label: String) {
        val mine = TeacherCode.decode(code)
        if (web.isNull) assertNull(mine, "$label: $code reddedilmeliydi") else assertEquals(setup(web), mine, "$label: $code")
    }

    @Test fun teacherCode() {
        val g = Golden.load("ogretmen-kodu")
        // Eski 6 haneli kodlar (web'den): hâlâ okunur, tek nota listesi iki anahtara da yazılır
        for (row in g["valid"]!!.array!!) {
            assertEquals(row["code"]?.string, TeacherCode.encodeLegacy(setup(row["setup"]!!)))
            checkTeacher(row["code"]!!.string!!, row["decoded"]!!, "geçerli")
            if (row["decoded"]!!.isNull) continue
            val d = TeacherCode.decode(row["code"]!!.string!!)!!
            assertEquals(d.notes, d.notesBass)
            // Yeniden kodlanınca 7 haneli olur, aynı ayarı verir
            assertEquals(7, normalizeCode(TeacherCode.encode(d)).size)
            assertEquals(d, TeacherCode.decode(TeacherCode.encode(d)))
        }
        for (row in g["random"]!!.array!!) checkTeacher(row["code"]!!.string!!, row["decoded"]!!, "rastgele")
        for (row in g["odd"]!!.array!!) checkTeacher(row["code"]!!.string!!, row["decoded"]!!, "bozuk")
        // Yeni 7 haneli kodlar (ogretmen-kodu-2.md): ayrı sol ve fa listesi
        for (row in g["valid7"]!!.array!!) {
            assertEquals(row["code"]?.string, TeacherCode.encode(setup(row["setup"]!!)))
            checkTeacher(row["code"]!!.string!!, row["decoded"]!!, "geçerli 7")
            assertEquals(row["describe"]?.strings, TeacherCode.describe(setup(row["setup"]!!)))
        }
        for (row in g["odd7"]!!.array!!) checkTeacher(row["code"]!!.string!!, row["decoded"]!!, "bozuk 7")
    }

    /** Doküman örneği: sol tümü, fa Do Re Mi; kod 7 haneli, açıklama iki satır, uygulanınca iki liste ayrı */
    @Test fun separateClefNotes() {
        val t = TeacherSetup(allNotes, ClefChoice.both, 1, 10, false, emptyList(), listOf("Do", "Re", "Mi"))
        val code = TeacherCode.encode(t)
        assertEquals(8, code.length)
        assertEquals('-', code[3])
        assertTrue("Sol anahtarı: Tüm notalar" in TeacherCode.describe(t))
        assertTrue("Fa anahtarı: Do Re Mi" in TeacherCode.describe(t))
        val s = Settings()
        assertTrue(TeacherFlow.apply(code, s) != null)
        assertEquals(allNotes, s.notes)
        assertEquals(listOf("Do", "Re", "Mi"), s.notesBass)

        // Bu ayarla fa anahtarı sorularında yalnız Do Re Mi; sol anahtarında hepsi çıkabilir
        val bassNames = mutableSetOf<String>()
        val trebleNames = mutableSetOf<String>()
        for (seed in 1..60) {
            for (cat in listOf(FilterCategory.all, FilterCategory.bass, FilterCategory.treble)) {
                for (q in Session.pick(cat, s, seededRandom(seed.toUInt()))) {
                    if (q.category != QuestionCategory.noteIdentification) continue
                    val name = q.noteName ?: q.correctAnswer
                    if (q.clef == Clef.bass) {
                        bassNames += name
                        if (q.accidental == null) assertTrue(q.options.all { it in listOf("Do", "Re", "Mi") }, "${q.options}")
                    } else {
                        trebleNames += name
                    }
                }
            }
        }
        assertEquals(setOf("Do", "Re", "Mi"), bassNames)
        assertEquals(allNotes.toSet(), trebleNames)

        // Aynı listeler tek satır
        val same = TeacherSetup(listOf("Do", "Re", "Mi"), ClefChoice.both, 1, 10, false, emptyList())
        assertTrue("Notalar: Do Re Mi" in TeacherCode.describe(same))
        // Tek anahtarda yalnız o anahtarın listesi
        assertTrue("Notalar: Do Re Mi" in TeacherCode.describe(t.copy(clef = ClefChoice.bass)))
        assertTrue("Tüm notalar" in TeacherCode.describe(t.copy(clef = ClefChoice.treble)))
    }

    private fun challenge(j: JSON) = Challenge(
        GameCategory.from(j["cat"]!!.string)!!, j["level"]!!.int!!, j["seed"]!!.int!!, j["correct"]!!.int!!, j["sec"]!!.int!!,
    )

    private fun checkChallenge(code: String, web: JSON) {
        val mine = ChallengeCode.decode(code)
        if (web.isNull) assertNull(mine, code) else assertEquals(challenge(web), mine, code)
    }

    @Test fun challengeCodes() {
        val g = Golden.load("oyun")
        for (row in g["codes"]!!.array!!) {
            assertEquals(row["code"]?.string, ChallengeCode.encode(challenge(row["input"]!!)))
            checkChallenge(row["code"]!!.string!!, row["decoded"]!!)
        }
        for (row in g["random"]!!.array!!) checkChallenge(row["code"]!!.string!!, row["decoded"]!!)
        for (row in g["odd"]!!.array!!) checkChallenge(row["code"]!!.string!!, row["decoded"]!!)
    }

    @Test fun dailyChallenge2026And2027() {
        val rows = Golden.load("oyun")["daily"]!!.array!!
        assertEquals(730, rows.size)
        for (row in rows) {
            val d = Games.dailyInfo(row["date"]!!.string!!)
            assertEquals(row["cat"]?.string, d.category.rawValue, d.date)
            assertEquals(row["seed"]?.int, d.seed, d.date)
            assertEquals(row["no"]?.int, d.number, d.date)
        }
    }

    /** Web'deki iz: "id:şık|şık;id:…" → FNV-1a (UTF-16 birimleri) */
    private fun fnv(s: String): String {
        var h = 2_166_136_261u
        for (c in s) h = (h xor c.code.toUInt()) * 16_777_619u
        return "%08x".format(h.toLong())
    }

    @Test fun gameQuestions() {
        val g = Golden.load("oyun")
        for (row in g["full"]!!.array!!) {
            val qs = Games.questions(GameCategory.from(row["cat"]!!.string)!!, row["level"]!!.int!!, row["seed"]!!.int!!)
            assertEquals(row["ids"]?.ints, qs.map { it.id })
            assertEquals(row["options"]!!.array!!.map { it.strings }, qs.map { it.options })
        }
        val hashes = g["hashes"]!!.obj!!
        assertEquals(18000, hashes.size)
        for ((key, hash) in hashes.entries) {
            val p = key.split("/")
            val qs = Games.questions(GameCategory.from(p[0])!!, p[1].toInt(), p[2].toInt())
            val trace = qs.joinToString(";") { "${it.id}:${it.options.joinToString("|")}" }
            assertEquals(hash.string, fnv(trace), key)
        }
    }

    private fun earJson(e: EarPrompt?): JSON = when (e) {
        is EarPrompt.Note -> JSON.obj("kind" to JSON.of("note"), "ref" to e.ref.json, "target" to e.target.json)
        is EarPrompt.Chord -> JSON.obj("kind" to JSON.of("chord"), "notes" to JSON.Arr(e.notes.map { it.json }))
        null -> JSON.Null
    }

    @Test fun roundPicking() {
        val g = Golden.load("tur-secimi")
        for ((i, row) in g["rows"]!!.array!!.withIndex()) {
            val sj = row["settings"]!!
            val s = Settings()
            s.level = sj["level"]!!.int!!
            s.clef = ClefChoice.from(sj["clef"]!!.string)!!
            s.notes = sj["notes"]!!.strings
            // Web'de tek liste vardı: iki anahtara da geçer
            s.notesBass = sj["notesBass"]?.strings ?: s.notes
            s.topics = sj["topics"]!!.strings
            val category = FilterCategory.from(row["category"]!!.string)!!
            val r = seededRandom(row["seed"]!!.double!!.toLong().toUInt())
            val label = "tur $i $category"
            val web = row["questions"]!!.array!!
            if (category == FilterCategory.ear) {
                val mine = Ear.questions(s, r)
                assertEquals(web.size, mine.size, label)
                for ((m, w) in mine.zip(web)) {
                    assertEquals(w["id"]?.int, m.id, label)
                    assertEquals(w["options"]?.strings, m.options, label)
                    assertEquals(w["correctAnswer"]?.string, m.correctAnswer, label)
                    assertEquals(w["explanation"]?.string, m.explanation, label)
                    assertEquals(w["questionText"]?.string, m.questionText, label)
                    assertNull(Golden.diff(earJson(m.ear), w["ear"]!!), label)
                }
            } else {
                val mine = Session.pick(category, s, r)
                assertEquals(web.map { it["id"]!!.int!! }, mine.map { it.id }, label)
                assertEquals(web.map { it["options"]!!.strings }, mine.map { it.options }, label)
            }
        }
        for (row in g["weak"]!!.array!!) {
            val ids = Session.weakQuestions(row["keys"]!!.strings, seededRandom(row["seed"]!!.double!!.toLong().toUInt())).map { it.id }
            assertEquals(row["ids"]?.ints, ids)
        }
    }

    /** Başlangıç seviyesinde hiçbir turda Orta/İleri soru gelmez (1.000 tur) */
    @Test fun beginnerNeverGetsHarderQuestions() {
        val s = Settings()
        s.level = 1
        val r = seededRandom(42u)
        val cats = listOf(FilterCategory.all, FilterCategory.treble, FilterCategory.bass, FilterCategory.rhythm, FilterCategory.terms, FilterCategory.writing)
        for (i in 0 until 1000) {
            val cat = cats[i % 6]
            for (q in Session.questions(cat, s, r)) assertEquals(1, QuestionBank.level(q), "$cat ${q.id}")
        }
    }
}
