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

    @Test fun tryOpensEachFeature() {
        listOf(AppView.study, AppView.study, AppView.games).forEachIndexed { i, back ->
            val p = updated()
            val m = open(p)
            val item = WhatsNew.items[i]
            m.tryWhatsNew(item)
            if (i < 2) {
                assertEquals(AppView.lesson, m.nav.current)
                assertEquals(item.title, Lessons.byId(m.lessonId)?.title)
            } else {
                assertEquals(AppView.gameChallenge, m.nav.current)
            }
            m.back()
            assertEquals(back, m.nav.current, "geri: Öğren ya da Oyunlar")
            assertFalse(open(p).whatsNewVisible, "Dene de bitirir")
        }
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
                "Kelimelerle ritim: Ritimleri Ankara, Tatvan, Terazi diye heceleyerek öğren.",
                "Beşliler çemberi: Tonları çember üzerinde gör.",
                "Bağlantıyla meydan oku: Arkadaşın dokunsun, aynı soruları çözsün.",
            ),
            WhatsNew.items.map { "${it.title}: ${it.text}" },
        )
        assertEquals(listOf("Sıradaki", "Sıradaki", "Kapat"), (0..2).map(WhatsNew::leftTitle))
        assertEquals("Dene", WhatsNew.tryIt)
        assertEquals("3 yenilikten 1.", WhatsNew.position(0))
        assertEquals("Dene: Beşliler çemberi", WhatsNew.tryLabel(WhatsNew.items[1]))
        assertEquals(listOf("Ankara", "Tatvan", "Terazi"), WhatsNew.samplePatterns.map { it.city })
        assertEquals("🎹 Solfado · Meydan okuma\nKarışık · 8/10 · 42 sn\n🟩🟩🟥🟩🟩🟩🟩🟥🟩🟩", WhatsNew.sampleMessage)
    }
}
