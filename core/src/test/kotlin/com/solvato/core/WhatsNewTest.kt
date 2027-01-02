// Yenilikler penceresi (yenilikler.md): yalnız güncelleyene, bir kez; hesap taşıma penceresiyle aynı açılışta değil;
// "Dene" dersi açar; metinler. iOS: WhatsNewTests.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WhatsNewTest {
    /** Tanıtımı ve ipuçlarını bitirmiş kullanıcının telefonu */
    private fun updated(account: AccountRecord? = null): Persistence {
        val p = Persistence(MemoryStore())
        val s = Settings()
        s.onboarded = true
        s.coachDone = true
        p.save(s)
        p.save(account)
        return p
    }

    private fun open(p: Persistence) = AppModel(p).also { it.showSplash = false }

    @Test fun updatedUserSeesOnce() {
        val p = updated()
        val m = AppModel(p)
        assertFalse(m.whatsNewVisible, "açılış animasyonu sürerken çıkmaz")
        m.showSplash = false
        assertTrue(m.whatsNewVisible)
        m.go(AppView.profile)
        assertFalse(m.whatsNewVisible, "yalnız Ana sayfada")
        m.go(AppView.home)
        assertTrue(open(p).whatsNewVisible, "kapatılmadan uygulama kapanırsa yine çıkar")
        m.closeWhatsNew()
        assertFalse(m.whatsNewVisible)
        assertEquals(AppView.home, m.nav.current)
        assertFalse(open(p).whatsNewVisible, "bir kez")
    }

    @Test fun newInstallNeverSees() {
        val p = Persistence(MemoryStore())
        val m = open(p)
        m.finishOnboarding()
        m.editSettings { it.coachDone = true }
        assertFalse(m.whatsNewVisible)
        assertFalse(open(p).whatsNewVisible, "sonraki açılışta da çıkmaz")
    }

    @Test fun waitsForCoachAndCelebration() {
        val m = open(updated())
        m.editSettings { it.coachDone = false }
        assertFalse(m.whatsNewVisible)
        m.editSettings { it.coachDone = true }
        assertTrue(m.whatsNewVisible)
        m.showTutorial()
        assertFalse(m.whatsNewVisible)
    }

    @Test fun tryOpensLesson() {
        val p = updated()
        val m = open(p)
        m.tryWhatsNew()
        assertEquals(AppView.lesson, m.nav.current)
        assertEquals("Kelimelerle ritim", Lessons.byId(m.lessonId)?.title)
        m.back()
        assertEquals(AppView.study, m.nav.current, "geri: Öğren")
        assertFalse(open(p).whatsNewVisible)
    }

    /** Önce hesap taşıma, yenilikler sonraki açılışta */
    @Test fun accountMoveFirst() {
        val p = updated(AccountRecord(AccountProvider.google, cloud = false))
        assertFalse(open(p).whatsNewVisible, "bu açılışta taşıma sorulacak")
        p.save(AccountRecord(AccountProvider.google, cloud = false, moveAskedAt = System.currentTimeMillis()))
        assertTrue(open(p).whatsNewVisible, "Şimdi değil dendi: sonraki açılış")
        assertTrue(open(updated(AccountRecord(AccountProvider.google))).whatsNewVisible, "taşınmış hesap")
        assertTrue(open(updated(AccountRecord(AccountProvider.apple, cloud = false))).whatsNewVisible, "Apple'da taşıma sorulmaz")
    }

    @Test fun storage() {
        val p = updated()
        p.store.write(WhatsNew.storageKey, "2026-12")
        assertTrue(open(p).whatsNewVisible, "önceki baskıyı görmüş: yenisi çıkar")
        p.markWhatsNewSeen()
        assertEquals("2027-01", p.store.read("solvato_whatsNew"))
        // Çıkışta silinmez
        p.wipeAll()
        assertEquals("2027-01", p.whatsNewSeen())
        // Test senaryosunda yalnız istenirse
        val store = """{"solvato_settings_v1":"{\"onboarded\":true}"}"""
        assertFalse(TestScenario.from(mapOf(TestScenario.storeKey to store))!!.makeModel().whatsNewPending)
        assertTrue(TestScenario.from(mapOf(TestScenario.storeKey to store, TestScenario.whatsNewKey to "1"))!!.makeModel().whatsNewPending)
    }

    @Test fun texts() {
        assertEquals("Solfado'da yenilikler", WhatsNew.title)
        assertEquals(
            listOf(
                "🎵 Kelimelerle ritim: Ritimleri Ankara, Tatvan, Terazi diye heceleyerek öğren.",
                "⭕ Beşliler çemberi: Tonları çember üzerinde gör.",
                "🔗 Bağlantıyla meydan oku: Arkadaşın dokunsun, aynı soruları çözsün.",
            ),
            WhatsNew.items.map { "${it.emoji} ${it.title}: ${it.text}" },
        )
        assertEquals(listOf("Kapat", "Dene"), listOf(WhatsNew.close, WhatsNew.tryIt))
    }
}
