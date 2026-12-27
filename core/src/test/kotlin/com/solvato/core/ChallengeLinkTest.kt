// Meydan okuma bağlantısı (meydan-okuma-baglantisi.md): bağlantıdan kod okuma, paylaşım metninin son satırı ve
// uygulamada açma (geçerli kod turu başlatır, bozuk kod ekranı uyarıyla açar, `/g` günün meydan okuması; tanıtımda
// bekletilir, açık turda önce çıkış onayı). iOS: ChallengeLinkTests.
package com.solvato.core

import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class ChallengeLinkTest {
    private lateinit var dir: File
    private lateinit var p: Persistence
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))
    private val sample = Challenge(GameCategory.treble, 2, 1234, 7, 95)

    @BeforeTest fun setUp() {
        dir = Files.createTempDirectory("solvato-link-").toFile()
        p = Persistence(FileStore(dir))
    }

    @AfterTest fun tearDown() {
        dir.deleteRecursively()
    }

    private fun model(onboarded: Boolean = true): AppModel {
        val wed = clock.date(2026, 11, 18).plusSeconds(10 * 3600)
        val c = clock
        val m = AppModel(p, seededRandom(7u)) { Now(wed, c) }
        if (onboarded) m.finishOnboarding()
        return m
    }

    private fun link(s: String) = ChallengeLink.from(s)
    private fun ch(code: String) = ChallengeLink.Challenge(code)

    // MARK: Bağlantıdan kod okuma
    @Test fun parse() {
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev/m/ABCD-EFGH"))
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev/m/abcd-efgh"), "küçük harf")
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev/m/abcdefgh"), "tiresiz")
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev/m/ABCD-EFGH/"), "sonda /")
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev//m//ABCD-EFGH"), "fazladan /")
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev/M/ABCD-EFGH?x=1"), "sorgu")
        assertEquals(ch("ABCDEFGH"), link("https://SOLVATO.solfado.workers.dev/m/ABCD-EFGH"), "adres büyük harf")
        assertEquals(ch("ABCDEFGH"), link("http://solvato.solfado.workers.dev/m/ABCD-EFGH"))
        assertEquals(ch("ABCDEFGH"), link("https://solvato.solfado.workers.dev/m/AB%20CD-EF%3CGH"))
        assertEquals(ch(""), link("https://solvato.solfado.workers.dev/m"), "kodsuz")
        assertEquals(ChallengeLink.Daily, link("https://solvato.solfado.workers.dev/g"))
        assertEquals(ChallengeLink.Daily, link("https://solvato.solfado.workers.dev/g/"))
        assertNull(link("https://solvato.solfado.workers.dev/"))
        assertNull(link("https://solvato.solfado.workers.dev/health"))
        assertNull(link("https://baska.workers.dev/m/ABCD-EFGH"), "başka adres")
        assertNull(link("solfado://today"))
        assertNull(link("ftp://solvato.solfado.workers.dev/g"))
    }

    @Test fun urls() {
        assertEquals("https://solvato.solfado.workers.dev/m/ABCD-EFGH", ChallengeLink.url("ABCD-EFGH"))
        assertEquals("https://solvato.solfado.workers.dev/g", ChallengeLink.dailyURL)
        assertEquals(AccountConfig.serverBase, ChallengeLink.base, "bağlantı kendi sunucumuzda")
        assertEquals("https://" + ChallengeLink.host, ChallengeLink.base)
        // Paylaşılan kod bağlantıdan geri okunur
        val code = ChallengeCode.encode(sample)
        val c = link(ChallengeLink.url(code)) as? ChallengeLink.Challenge ?: fail("bağlantı okunmadı")
        assertEquals(sample, ChallengeCode.decode(c.code))
    }

    // MARK: Paylaşım metni
    @Test fun shareText() {
        val code = ChallengeCode.encode(sample)
        val answers = (0 until Games.length).map { RoundAnswer(it, true, 1000) }
        val c = GameResultContent(GameContext.ChallengeGame(GameCategory.treble, 2, 1234, null), answers, "Ayşe", 0)
        val shared = (c.kind as? GameResultContent.Kind.NewChallenge)?.code ?: fail()
        assertEquals("https://solvato.solfado.workers.dev/m/$shared", c.shareLink)
        val msg = AppStoreLink.appended(c.shareText, c.shareLink)
        assertTrue(msg.startsWith(shared + "\n"), "kod metinde kalır, en üstte")
        assertTrue(msg.endsWith("\n\nhttps://solvato.solfado.workers.dev/m/$shared"), "bağlantı son satır")
        assertFalse(msg.contains("play.google.com"), "tek bağlantı: mağaza satırı yok")
        assertEquals(shared, GameScreens.pastedCode(msg), "bütün mesaj yapıştırılsa da kod bulunur")
        assertNotEquals("", code)

        val daily = GameResultContent(GameContext.Daily("2026-11-18", GameCategory.treble, 5, 3), answers, "", 1)
        assertEquals("https://solvato.solfado.workers.dev/g", daily.shareLink)
        assertTrue(AppStoreLink.appended(daily.shareText, daily.shareLink).endsWith("\nhttps://solvato.solfado.workers.dev/g"))

        val compare = GameResultContent(GameContext.ChallengeGame(GameCategory.treble, 2, 1234, sample), answers, "", 0)
        assertEquals("https://solvato.solfado.workers.dev/m/", compare.shareLink, "Sonucu gönder: rövanş bağlantısı")
        assertEquals(ch(""), ChallengeLink.from(compare.shareLink!!), "Arkadaşına meydan oku ekranı boş açılır")
        assertEquals(AppStoreLink.appended("A"), AppStoreLink.appended("A", null))
        // WhatsApp: "https://" kalır, yoksa adres dokunulabilir olmuyor
        assertEquals(msg, AppStoreLink.forWhatsApp(msg))
    }

    // MARK: Uygulamada açma
    @Test fun validCodeStartsRound() {
        val m = model()
        m.go(AppView.profile)
        m.go(AppView.settings)
        assertEquals(AppModel.LinkOpen.startedChallenge, m.openChallengeLink(ch(ChallengeCode.encode(sample).replace("-", ""))))
        assertEquals(AppView.quiz, m.nav.current)
        assertEquals(listOf(AppView.home, AppView.games, AppView.gameChallenge), m.nav.stack, "turdan çıkınca Arkadaşına meydan oku")
        assertEquals(GameContext.ChallengeGame(GameCategory.treble, 2, 1234, sample), m.game, "Kabul et ile aynı")
        assertEquals(Games.questions(GameCategory.treble, 2, 1234), m.sessionQuestions)
        assertNull(m.challengePrefill)
        m.back()
        assertEquals(AppView.gameChallenge, m.nav.current)
    }

    /** Aynı kod bir kez oynanır: bağlantıyla da elle de; yarıda bırakılan tur sayılmaz */
    @Test fun challengePlayedOnce() {
        val m = model()
        val code = ChallengeCode.encode(sample)
        fun results() = m.sessionQuestions.map { SessionResult(it, correct = true, timeMs = 1000) }
        assertNull(m.acceptChallenge(code))
        m.back()
        assertEquals(AppModel.LinkOpen.startedChallenge, m.openChallengeLink(ch(code)), "yarıda bırakılan sayılmaz")
        m.completeQuiz(results())
        assertEquals(AppView.gameresult, m.nav.current)
        assertEquals(AppModel.LinkOpen.alreadyPlayed, m.openChallengeLink(ch(code)))
        assertEquals(AppView.gameChallenge, m.nav.current)
        assertEquals(AppModel.ChallengePrefill(code, "Bu meydan okumayı zaten oynadın."), m.challengePrefill)
        assertEquals(GameScreens.alreadyPlayed, m.acceptChallenge(code))
        // Aynı sorular, başka sonuçla gelen kod da
        val other = sample.copy(correct = if (sample.correct == 0) 1 else 0)
        assertEquals(GameScreens.alreadyPlayed, m.acceptChallenge(ChallengeCode.encode(other)))
        // Kendi hazırladığı kod
        m.startNewChallenge(GameCategory.treble)
        m.completeQuiz(results())
        val own = (m.gameResult?.kind as? GameResultContent.Kind.NewChallenge)?.code ?: fail()
        assertEquals(GameScreens.alreadyPlayed, m.acceptChallenge(own))
        // Yeni açılışta da hatırlanır; çıkışta silinir
        assertEquals(GameScreens.alreadyPlayed, AppModel(m.persistence).acceptChallenge(code))
        m.persistence.wipeAll()
        assertNull(m.acceptChallenge(code))
    }

    @Test fun invalidCodeOpensScreenWithWarning() {
        val m = model()
        assertEquals(AppModel.LinkOpen.invalidCode, m.openChallengeLink(ch("ABCDEFGX")))
        assertEquals(AppView.gameChallenge, m.nav.current)
        assertEquals(listOf(AppView.home, AppView.games), m.nav.stack)
        assertEquals(AppModel.ChallengePrefill("ABCD-EFGX", "Kod geçersiz. 8 karakteri kontrol et."), m.challengePrefill)
        assertNull(m.game)
        // Kısa kod da kutuya olduğu gibi yazılır
        m.challengePrefill = null
        assertEquals(AppModel.LinkOpen.invalidCode, m.openChallengeLink(ch("ABC")))
        assertEquals("ABC", m.challengePrefill?.code)
        // Kodsuz bağlantı: ekran boş
        m.challengePrefill = null
        assertEquals(AppModel.LinkOpen.challengeScreen, m.openChallengeLink(ch("")))
        assertEquals(AppView.gameChallenge, m.nav.current)
        assertNull(m.challengePrefill)
    }

    @Test fun dailyLink() {
        val m = model()
        m.go(AppView.study)
        assertEquals(AppModel.LinkOpen.daily, m.openChallengeLink(ChallengeLink.Daily))
        assertEquals(AppView.gameDaily, m.nav.current)
        assertEquals(listOf(AppView.home, AppView.games), m.nav.stack)
        assertNull(m.game, "tur kendiliğinden başlamaz")
        // Sonuç ekranından da
        m.go(AppView.result)
        assertEquals(AppModel.LinkOpen.daily, m.openChallengeLink(ChallengeLink.Daily))
        assertEquals(AppView.gameDaily, m.nav.current)
    }

    @Test fun waitsForOnboarding() {
        val m = model(onboarded = false)
        assertTrue(m.showOnboarding)
        assertEquals(AppModel.LinkOpen.afterOnboarding, m.openChallengeLink(ch(ChallengeCode.encode(sample))))
        assertEquals(AppView.home, m.nav.current)
        assertTrue(m.showOnboarding)
        m.finishOnboarding()
        assertEquals(AppView.quiz, m.nav.current, "tanıtım bitince açılır")
        assertEquals(GameCategory.treble, m.game?.category)
        // Bir kez açılır
        m.back()
        m.showTutorial()
        m.finishOnboarding()
        assertEquals(AppView.home, m.nav.current)
        // Öğretmen yolunda da bağlantı açılır
        m.showTutorial()
        m.openChallengeLink(ChallengeLink.Daily)
        m.finishOnboarding(OnboardingEnd.teacher)
        assertEquals(AppView.gameDaily, m.nav.current)
    }

    @Test fun roundWithoutAnswersExitsSilently() {
        val m = model()
        m.startQuiz(FilterCategory.all)
        assertEquals(AppModel.LinkOpen.daily, m.openChallengeLink(ChallengeLink.Daily))
        assertEquals(AppView.gameDaily, m.nav.current)
    }

    @Test fun roundWithAnswersAsksFirst() {
        val m = model()
        m.startQuiz(FilterCategory.all)
        m.roundHasAnswers = true
        val before = m.exitRequest
        assertEquals(AppModel.LinkOpen.confirmingExit, m.openChallengeLink(ch(ChallengeCode.encode(sample))))
        assertEquals(before + 1, m.exitRequest, "turun çıkış onayı açılır")
        assertEquals(AppView.quiz, m.nav.current, "onaydan önce tur yerinde")
        // "Çık": tur kapanır, bağlantı açılır
        m.back()
        assertEquals(AppView.quiz, m.nav.current)
        assertEquals(GameCategory.treble, m.game?.category, "meydan okumanın turu")
        assertEquals(listOf(AppView.home, AppView.games, AppView.gameChallenge), m.nav.stack)
    }

    @Test fun stayInRoundDropsLink() {
        val m = model()
        m.startQuiz(FilterCategory.all)
        m.roundHasAnswers = true
        m.openChallengeLink(ChallengeLink.Daily)
        m.stayInRound()
        m.back()
        assertEquals(AppView.home, m.nav.current, "Devam et denince bağlantı açılmaz")
        // Onay penceresi yeni bir çıkış isteğiyle kapanırsa da (geri tuşu)
        m.startQuiz(FilterCategory.all)
        m.roundHasAnswers = true
        m.openChallengeLink(ChallengeLink.Daily)
        m.requestExit()
        m.back()
        assertEquals(AppView.home, m.nav.current)
    }
}
