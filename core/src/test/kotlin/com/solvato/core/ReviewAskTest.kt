// Puan ver penceresi (puan-ver.md): 5 gün, 3 yıldız, kutlama yok; 120 gün ve yeni sürüm; "Puan ver" sonrası hiç;
// `solvato_reviewAsk` kaydı ve tur sonundaki AppModel bağlantısı. iOS: ReviewAskTests.
package com.solvato.core

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewAskTest {
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))

    private fun ask(
        s: ReviewAskState?, days: Int = 5, stars: Int = 3, celebrating: Boolean = false, version: String = "1.1",
        today: String = "2027-01-10",
    ) = ReviewAsk.shouldAsk(s, days, stars, celebrating, version, today, clock)

    @Test fun firstAskRules() {
        assertFalse(ask(null, days = 4), "4 gün → sorulmaz")
        assertTrue(ask(null, days = 5), "5. gün 3 yıldız → sorulur")
        assertFalse(ask(null, stars = 2), "2 yıldız → sorulmaz")
        assertFalse(ask(null, celebrating = true), "kutlama varken → sorulmaz")
    }

    @Test fun repeatNeedsGapAndNewVersion() {
        val s = ReviewAskState("2027-01-01", "1.1")
        // 2027-01-01 + 119 = 2027-04-30, + 121 = 2027-05-02
        assertFalse(ask(s, version = "1.2", today = "2027-04-30"), "119. gün → sorulmaz")
        assertFalse(ask(s, version = "1.1", today = "2027-05-02"), "121. gün aynı sürüm → sorulmaz")
        assertTrue(ask(s, version = "1.2", today = "2027-05-02"), "121. gün yeni sürüm → sorulur")
        assertTrue(ask(s, version = "1.2", today = "2027-05-01"), "tam 120. gün → sorulur")
        assertFalse(ask(ReviewAskState("2027-01-01", "1.1", rated = true), version = "2.0", today = "2028-01-01"), "Puan ver sonrası → hiç")
        assertFalse(ask(ReviewAskState("bozuk", "1.1"), version = "1.2"), "bozuk gün → sorulmaz")
    }

    @Test fun playedDaysCountsDaysWithRounds() {
        val st = AppStats()
        listOf("2026-12-01", "2026-12-02", "2026-12-05").forEachIndexed { i, d -> st.dailyLog[d] = i + 1 }
        st.dailyLog["2026-12-06"] = 0
        assertEquals(3, ReviewAsk.playedDays(st))
    }

    @Test fun storageRoundTrip() {
        val p = Persistence(MemoryStore())
        assertNull(p.reviewAsk())
        p.save(ReviewAskState("2027-01-01", "1.1", rated = true))
        assertEquals("""{"day":"2027-01-01","version":"1.1","rated":true}""", p.store.read("solvato_reviewAsk"))
        assertEquals(ReviewAskState("2027-01-01", "1.1", rated = true), p.reviewAsk())
        // Cihaza özel: çıkışta silinmez, eşitleme anahtarlarında yok
        p.wipeAll()
        assertNotNull(p.reviewAsk())
        assertFalse(ReviewAskState.storageKey in Persistence.allKeys)
    }

    /** Tur sonu: 5. günde 3 yıldızlı tur → istenir; soruştan sonra aynı sürümde bir daha istenmez */
    @Test fun appModelAfterRound() {
        val p = Persistence(MemoryStore())
        val st = AppStats()
        for (d in listOf("2026-11-14", "2026-11-15", "2026-11-16", "2026-11-17")) st.dailyLog[d] = 1
        p.save(st)
        val wed = clock.date(2026, 11, 18).plusSeconds(10 * 3600)
        val c = clock
        val m = AppModel(p, seededRandom(7u)) { Now(wed, c) }
        assertFalse(m.reviewAskDue("1.1"), "tur yokken yıldız 0")
        m.startQuiz(FilterCategory.treble)
        m.completeQuiz(m.sessionQuestions.map { SessionResult(it, true, 1500) })
        assertEquals(3, m.lastStars.stars)
        m.celebrate = null
        assertTrue(m.reviewAskDue("1.1"))
        m.markReviewAsked("1.1")
        assertEquals(ReviewAskState("2026-11-18", "1.1"), p.reviewAsk())
        assertFalse(m.reviewAskDue("1.1"))
        // Test senaryosu: hiç istenmez
        assertFalse(TestScenario.from(mapOf(TestScenario.storeKey to "{}"))!!.makeModel().reviewAskEnabled)
    }

    @Test fun texts() {
        assertEquals("Solfado'yu beğendin mi?", ReviewAsk.title)
        assertEquals("Bir puan vermen başka öğrencilerin de bizi bulmasına yardım eder.", ReviewAsk.text)
        assertEquals(listOf("Puan ver", "Sonra"), listOf(ReviewAsk.rate, ReviewAsk.later))
    }
}
