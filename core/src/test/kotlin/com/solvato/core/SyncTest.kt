// Hesap ve eşitleme (hesap.md): birleştirme kuralları iki cihazla (telefon, tablet), Misafir ilerlemesinin hesaba eklenmesi,
// çevrimdışı turların kaybolmadan ve iki kez sayılmadan birleşmesi, ayarlarda son değiştirilen, sıfırlama, günün meydan
// okuması; yaş kontrolü, eski sunucunun yanıtı ve kayıtların JSON'u. iOS: SyncTests. Android farkı: Google girişi
// Credential Manager ile (adres ve PKCE testleri yok).
package com.solvato.core

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncTest {
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))

    /** Bir cihaz: kendi deposu ve saati (dakika ilerletilebilir) */
    private class Device(id: String, clock: DayClock, day: Int = 18) {
        var minutes = 0
        // Cihazların saatleri birkaç saniye farklı (aynı dakikada biten turlar ayrı turlar)
        private val base = clock.date(2026, 11, day).plusSeconds((10 * 3600 + id.length).toLong())
        val model = AppModel(Persistence(MemoryStore()), seededRandom(id.length.toUInt())) { Now(base.plusSeconds(minutes * 60L), clock) }
        var state = SyncState(id)
        val nowMs: Long get() = epochMs(model.now.date)
        fun tick(m: Int = 1) { minutes += m }

        fun playRound(correct: Int) {
            tick()
            model.startQuiz(FilterCategory.all)
            model.completeQuiz(model.sessionQuestions.withIndex().map { SessionResult(it.value, it.index < correct, 2000) })
            model.back()
        }

        fun change(f: (Settings) -> Unit) {
            tick()
            model.editSettings(f)
            Sync.noteChanges(state, model.settings, model.themeMode, nowMs)
        }

        fun sync(server: SyncDocument?): SyncDocument {
            tick()
            val r = Sync.merge(model.syncLocal, state, server, nowMs)
            model.applySynced(r.local)
            state = r.state
            return r.upload
        }
    }

    private fun assertSame(a: AppStats, b: AppStats) =
        assertTrue(a.json.sameValue(b.json), "${a.json.serialized}\n≠\n${b.json.serialized}")

    @Test fun guestProgressMovesToAccountAndOtherDevice() {
        val phone = Device("phone", clock)
        phone.change { it.name = "Ada"; it.dailyGoal = 20; it.level = 2 }
        phone.playRound(8)
        phone.playRound(10)
        phone.model.stats.studySeconds += 300
        val before = phone.model.stats.copy()
        assertTrue(before.totalPoints > 0)
        var server: SyncDocument? = phone.sync(null)
        assertEquals(before, phone.model.stats, "ilk bağlanmada telefondaki ilerleme değişmez")
        assertEquals(before.totalPoints, server?.devices?.get("phone")?.totalPoints)
        val pad = Device("pad", clock)
        server = pad.sync(server)
        val s = pad.model.stats
        assertEquals(before.totalPoints, s.totalPoints)
        assertEquals(Ranks.from(before.totalPoints).label, Ranks.from(s.totalPoints).label)
        assertEquals(before.streak, s.streak)
        assertEquals(before.lastPlayDate, s.lastPlayDate)
        assertEquals(before.bestStars, s.bestStars)
        assertEquals(before.studySeconds, s.studySeconds)
        assertEquals(before.history, s.history)
        assertEquals(before.dailyQuestions, s.dailyQuestions)
        assertEquals(before.categoryAccuracy, s.categoryAccuracy)
        assertEquals("Ada", pad.model.settings.name)
        assertEquals(20, pad.model.settings.dailyGoal)
        assertEquals(2, pad.model.settings.level)
    }

    @Test fun offlineRoundsMergeOnce() {
        val phone = Device("phone", clock)
        val pad = Device("pad", clock)
        var server: SyncDocument? = null
        phone.playRound(10)
        server = phone.sync(server)
        server = pad.sync(server)
        val shared = pad.model.stats.totalPoints
        phone.playRound(5)
        phone.playRound(7)
        phone.model.stats.studySeconds += 120
        pad.tick(5)
        pad.playRound(9)
        pad.model.stats.studySeconds += 60
        val phoneAdded = phone.model.stats.totalPoints - shared
        val padAdded = pad.model.stats.totalPoints - shared
        val phoneSec = phone.model.stats.studySeconds
        val padSec = pad.model.stats.studySeconds
        server = pad.sync(server)
        server = phone.sync(server)
        server = pad.sync(server)
        repeat(3) {
            server = phone.sync(server)
            server = pad.sync(server)
        }
        val a = phone.model.stats
        val b = pad.model.stats
        assertSame(a, b)
        assertEquals(shared + phoneAdded + padAdded, a.totalPoints)
        assertEquals(4, a.totalSessions)
        assertEquals(4, a.history?.size)
        assertEquals(4, a.history!!.map { it.at }.toSet().size)
        assertEquals(a.history!!.map { it.at }.sortedDescending(), a.history!!.map { it.at }, "son turlar tarih sırasıyla")
        assertEquals(phoneSec + padSec, a.studySeconds)
        assertEquals(40, a.dailyQuestions.values.sum())
        assertEquals(10 + 5 + 7 + 9, a.dailyAccuracy?.values?.sumOf { it.correct })
    }

    /** Var olan hesaba, ilerlemesi olan bir Misafir telefonla giriş: telefondaki silinir, yalnız hesaptaki gelir */
    @Test fun guestProgressDiscardedOnExistingAccountSignIn() {
        val pad = Device("pad", clock)
        var server: SyncDocument? = pad.sync(run { pad.playRound(10); null })
        val phone = Device("phone", clock)
        phone.playRound(6)
        phone.model.persistence.saveDaily(DailyRecord("2026-11-18", 1, 9, "🟥"))
        phone.model.discardGuestProgress()
        server = phone.sync(server)
        assertSame(phone.model.stats, pad.model.stats)
        assertEquals(1, phone.model.stats.history?.size)
        assertNull(phone.model.persistence.loadDaily()["2026-11-18"])
        pad.sync(server)
        assertEquals(1, pad.model.stats.totalSessions)
    }

    @Test fun settingsLastWriteWins() {
        val phone = Device("phone", clock)
        val pad = Device("pad", clock)
        var server: SyncDocument? = phone.sync(null)
        server = pad.sync(server)
        phone.change { it.name = "Telefon" }
        pad.tick(3)
        pad.change { it.name = "Tablet"; it.dailyGoal = 30 }
        phone.change { it.clef = ClefChoice.bass }
        pad.change { it.reminder = true; it.reminderHour = 7 }
        server = phone.sync(server)
        server = pad.sync(server)
        phone.sync(server)
        for (d in listOf(phone, pad)) {
            assertEquals("Tablet", d.model.settings.name, "sonra değiştirilen")
            assertEquals(30, d.model.settings.dailyGoal)
            assertEquals(ClefChoice.bass, d.model.settings.clef)
        }
        assertFalse(phone.model.settings.reminder)
        assertTrue(pad.model.settings.reminder)
        assertFalse("reminder" in Sync.settingsKeys)
        assertFalse("onboarded" in Sync.settingsKeys)
        assertFalse("coachDone" in Sync.settingsKeys)
    }

    @Test fun signInDeviceTakesAccountSettings() {
        val phone = Device("phone", clock)
        phone.model.editSettings { it.name = "Ada"; it.dailyGoal = 30 }
        phone.model.themeMode = ThemeMode.light
        var server: SyncDocument? = phone.sync(null)
        val pad = Device("pad", clock)
        Sync.noteChanges(pad.state, pad.model.settings, pad.model.themeMode, 0)
        server = pad.sync(server)
        phone.sync(server)
        for (d in listOf(phone, pad)) {
            assertEquals("Ada", d.model.settings.name)
            assertEquals(30, d.model.settings.dailyGoal)
            assertEquals(ThemeMode.light, d.model.themeMode)
        }
    }

    @Test fun unknownFormatNotOverwritten() {
        assertNull(AccountAPI.syncResponse(JSON.parse("""{"version":3,"doc":{"format":2}}""")))
        assertNotNull(AccountAPI.syncResponse(JSON.parse("""{"version":3,"doc":{"format":1}}""")))
    }

    @Test fun theme() {
        val phone = Device("phone", clock)
        val pad = Device("pad", clock)
        var server: SyncDocument? = phone.sync(null)
        server = pad.sync(server)
        pad.tick()
        pad.model.themeMode = ThemeMode.light
        Sync.noteThemeChange(pad.state, pad.nowMs)
        server = pad.sync(server)
        phone.sync(server)
        assertEquals(ThemeMode.light, phone.model.themeMode)
    }

    @Test fun joinedAtKeepsEarliest() {
        val phone = Device("phone", clock, 10)
        val pad = Device("pad", clock, 18)
        var server: SyncDocument? = pad.sync(null)
        server = phone.sync(server)
        pad.sync(server)
        assertEquals("2026-11-10", pad.model.settings.joinedAt)
        assertEquals("2026-11-10", phone.model.settings.joinedAt)
    }

    @Test fun streakAndStarsBest() {
        val a = Sync.emptyStats
        a.streak = 9
        a.lastPlayDate = "Mon Nov 16 2026"
        a.bestStars = OrderedMap(listOf("treble" to 3, "bass" to 1))
        val b = Sync.emptyStats
        b.streak = 2
        b.lastPlayDate = "Wed Nov 18 2026"
        b.bestStars = OrderedMap(listOf("bass" to 2, "rhythm" to 1))
        val c = Sync.combine(listOf(a, b))
        assertEquals(2, c.streak)
        assertEquals("Wed Nov 18 2026", c.lastPlayDate)
        assertEquals(OrderedMap(listOf("treble" to 3, "bass" to 2, "rhythm" to 1)), c.bestStars)
        val d = b.copy()
        d.streak = 5
        assertEquals(5, Sync.combine(listOf(b, d)).streak)
    }

    @Test fun historyCap() {
        val a = Sync.emptyStats
        a.history = (0 until 80).map { RoundRecord(it * 2L, "A", 1, 1, 1) }
        val b = Sync.emptyStats
        b.history = (0 until 80).map { RoundRecord(it * 2L + 1, "B", 1, 1, 1) }
        val c = Sync.combine(listOf(a, b))
        assertEquals(100, c.history?.size)
        assertEquals(159L, c.history?.first()?.at)
    }

    @Test fun resetPropagates() {
        val phone = Device("phone", clock)
        val pad = Device("pad", clock)
        var server: SyncDocument? = null
        phone.playRound(10)
        server = phone.sync(server)
        pad.playRound(4)
        server = pad.sync(server)
        server = phone.sync(server)
        assertTrue(phone.model.stats.totalPoints > 0)
        phone.model.resetProgress()
        phone.state.epoch += 1
        phone.state.baseline = Sync.emptyStats
        server = phone.sync(server)
        assertEquals(1, server?.epoch)
        assertEquals(0, phone.model.stats.totalPoints)
        server = pad.sync(server)
        assertEquals(0, pad.model.stats.totalPoints)
        assertEquals(emptyList(), pad.model.stats.history)
        pad.playRound(3)
        server = pad.sync(server)
        phone.sync(server)
        assertEquals(30, phone.model.stats.totalPoints)
    }

    @Test fun dailyFirstPlayedKept() {
        val phone = Device("phone", clock)
        val pad = Device("pad", clock)
        phone.model.persistence.saveDaily(DailyRecord("2026-11-18", 7, 40, "🟩"))
        pad.model.persistence.saveDaily(DailyRecord("2026-11-18", 10, 30, "🟥"))
        pad.model.persistence.saveDaily(DailyRecord("2026-11-17", 5, 50, "🟦"))
        var server: SyncDocument? = phone.sync(null)
        server = pad.sync(server)
        phone.sync(server)
        for (d in listOf(phone, pad)) {
            val daily = d.model.persistence.loadDaily()
            assertEquals(7, daily["2026-11-18"]?.correct)
            assertEquals(5, daily["2026-11-17"]?.correct)
        }
    }

    @Test fun changeNotifications() {
        val d = Device("phone", clock)
        val got = mutableListOf<AppModel.Change>()
        d.model.onChange = { got += it }
        d.model.editSettings { it.name = "X" }
        d.model.themeMode = ThemeMode.dark
        assertEquals(2, got.size)
        d.sync(null)
        assertEquals(2, got.size)
        d.model.resetProgress()
        assertEquals(AppModel.Change.reset, got.last())
    }

    @Test fun wipeForSignOut() {
        val d = Device("phone", clock)
        d.playRound(10)
        d.model.editSettings { it.onboarded = true }
        d.model.persistence.save(d.state)
        d.model.persistence.save(AccountRecord(AccountProvider.google))
        d.model.wipeForSignOut()
        assertEquals(0, d.model.stats.totalPoints)
        assertTrue(d.model.showOnboarding)
        assertFalse(d.model.settings.onboarded)
        assertNull(d.model.persistence.loadSyncState())
        assertNull(d.model.persistence.loadAccount())
        assertEquals(0, d.model.persistence.loadStats().totalPoints)
    }

    @Test fun jsonRoundTrip() {
        val phone = Device("phone", clock)
        phone.change { it.name = "Ada" }
        phone.playRound(9)
        phone.model.persistence.saveDaily(DailyRecord("2026-11-18", 7, 40, "🟩"))
        val doc = phone.sync(null)
        assertEquals(doc, SyncDocument.from(JSON.parse(doc.json.serialized)))
        assertEquals(phone.state, SyncState.from(JSON.parse(phone.state.json.serialized)))
        val acc = AccountRecord(AccountProvider.google)
        assertEquals(acc, AccountRecord.from(JSON.parse(acc.json.serialized)))
        val text = doc.json.serialized
        for (word in listOf("birth", "email", "year", "givenName")) assertFalse(text.contains(word), word)
    }

    @Test fun age() {
        assertFalse(AccountAge.isOldEnough(2014, 2026))
        assertFalse(AccountAge.isOldEnough(2013, 2026), "12 ya da 13: temkinli")
        assertTrue(AccountAge.isOldEnough(2012, 2026))
        assertTrue(AccountAge.isOldEnough(1980, 2026))
        val years = AccountAge.years(2026)
        assertEquals(2026, years.first())
        assertEquals(1926, years.last())
        assertEquals("Doğum yılın, 2012", AccountText.yearLabel(2012))
    }

    /** Eski sunucunun yanıtı (geçiş) */
    @Test fun apiResponses() {
        val empty = AccountAPI.syncResponse(JSON.parse("""{"version":0,"doc":null}"""))!!
        assertEquals(0, empty.version)
        assertNull(empty.doc)
        assertEquals("https://solvato.solfado.workers.dev", AccountConfig.serverBase)
    }

    @Test fun nameSuggestion() {
        assertEquals("Ada", AccountName.suggestion(" Ada \n"))
        assertNull(AccountName.suggestion(null))
        assertNull(AccountName.suggestion("   "))
        assertEquals(24, AccountName.suggestion("a".repeat(30))?.length)
    }

    @Test fun texts() {
        assertEquals("Apple ile giriş yapıldı", AccountText.signedIn(AccountProvider.apple))
        assertEquals("Giriş yapılamadı. Biraz sonra yeniden dene. (kod: no_credential-10)", AccountText.failed("no_credential-10"))
        assertEquals(AccountText.failed, AccountText.failed(null))
        assertEquals("Google ile giriş yapıldı · Az önce eşitlendi", AccountText.statusLine(AccountProvider.google, SyncStatus.synced))
        assertEquals("Solfado'ya hoş geldin", AccountText.welcomeTitle)
        assertEquals("Girişsiz başlarsın; ilerlemen bu cihazda tutulur.", AccountText.guestNote)
        assertTrue(AccountText.offline.contains("Ayarlar'dan"))
        assertTrue(AccountText.privacyNote.contains("E-posta adresin ve doğum yılın saklanmaz"))
        assertEquals("İlerlemen Google hesabında saklanır.", AccountText.storage(AccountProvider.google))
        assertEquals("Google ile giriş yapıldı", AccountText.statusLine(AccountProvider.google, SyncStatus.full))
        val t = epochMs(clock.date(2026, 12, 26).plusSeconds(9 * 3600 + 300))
        assertEquals("Son eşitleme: 26 Aralık 09.05", AccountText.problem(SyncStatus.offline, t, clock))
        assertNull(AccountText.problem(SyncStatus.offline, 0, clock))
        // Google izni bekleyen eski hesap: "saklanır" ve "Çevrimdışı" denmez
        assertNull(AccountText.storage(AccountProvider.google, SyncStatus.needsMove))
        assertEquals("Google ile giriş yapıldı", AccountText.statusLine(AccountProvider.google, SyncStatus.needsMove))
        assertTrue(AccountText.problem(SyncStatus.needsMove, t, clock)!!.contains("izin ver"))
        assertTrue(AccountText.signOutBlocked(SyncStatus.needsMove).contains("izin ver"))
        assertNull(AccountText.problem(SyncStatus.synced, t, clock))
        assertEquals("Google Drive'ında yer yok, ilerlemen yalnız bu cihazda.", AccountText.problem(SyncStatus.full, t, clock))
        assertTrue(AccountText.driveAskBody.contains("Google Drive kutusu çıkarsa işaretle"), "kutu boş gelir")
        assertTrue(AccountText.deleteConfirm.startsWith("Google hesabındaki Solfado ilerlemen kalıcı olarak silinir."))
        assertTrue(AccountText.signOutBlocked(SyncStatus.full).contains("yer yok"))
        assertEquals("Çevrimdışı · bağlanınca eşitlenecek", AccountText.status(SyncStatus.offline))
        assertEquals(
            "XP, seri ve tüm istatistiklerin silinecek. Bu geri alınamaz. Hesabındaki ilerleme de sıfırlanır.",
            AccountText.resetWarning(true),
        )
        assertEquals("XP, seri ve tüm istatistiklerin silinecek. Bu geri alınamaz.", AccountText.resetWarning(false))
    }
}
