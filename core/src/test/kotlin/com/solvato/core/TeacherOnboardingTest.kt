// Öğretmen kodu ekranının kuralları (web TeacherScreen.tsx), Gizlilik/Lisans metinleri, Yardım ve destek, "Bize yaz" formu
// ve tanıtım akışı (tanitim.md). iOS: TeacherLegalTests, HelpContentTests, SupportTests, OnboardingTests.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TeacherLegalTest {
    @Test fun sanitize() {
        assertEquals("ABC-DEFG", TeacherFlow.sanitize("abc-defgh"))
        assertEquals("K7M", TeacherFlow.sanitize("k7m"))
        assertEquals("K7M-2", TeacherFlow.sanitize("k7m2"))
        assertEquals("K7M-2QX", TeacherFlow.sanitize("K7M2QX"))
        assertEquals("K7M", TeacherFlow.sanitize("K7M-"))
        assertEquals("7M2-QX", TeacherFlow.sanitize("ç7m 2qx!"))
        // 7 haneli yeni kod (ogretmen-kodu-2.md); tire yine üçüncüden sonra
        assertEquals("K7M-2QXA", TeacherFlow.sanitize("k7m2qxa"))
        assertEquals("K7M-2QXA", TeacherFlow.sanitize("K7M-2QXAB"))
    }

    /** Yapıştırmada 6 ve 7 haneli kod tanınır */
    @Test fun pasteBothLengths() {
        assertEquals("NN9-97S", TeacherFlow.pasted("Kod: NN9-97S\nçalış"))
        assertEquals("NN9-97S", TeacherFlow.pasted("NN997S"))
        assertEquals("UXE-Y5A7", TeacherFlow.pasted("UXE-Y5A7\n\n🎹 Solfado"))
        assertEquals("UXE-Y5A7", TeacherFlow.pasted("merhaba UXEY5A7 kod"))
        assertTrue(TeacherCode.decode(TeacherFlow.pasted("NN9-97S")) != null)
        assertTrue(TeacherCode.decode(TeacherFlow.pasted("UXE-Y5A7")) != null)
    }

    @Test fun shareAndPaste() {
        val setup = TeacherSetup(listOf("Do", "Re", "Mi"), ClefChoice.bass, 2, 30, true, listOf("rhythm"))
        val code = TeacherCode.encode(setup)
        val text = TeacherCode.shareText(code, setup)
        assertEquals(code, text.split("\n").first())
        assertTrue(text.endsWith("Solfado'da Profil › Öğretmen kodu bölümüne bu kodu yapıştır."))
        assertEquals(code, TeacherFlow.pasted(text))
        assertEquals(code, TeacherFlow.pasted(code.lowercase()))
        assertEquals(code, TeacherFlow.pasted("🎹 Solvato · Öğretmen kodu\nKod: $code\n"), "eski mesaj biçimi")
        assertEquals("K7M-2", TeacherFlow.pasted("k7m2"), "kod bulunmazsa metnin başı")
    }

    @Test fun initialSetupGoalFallback() {
        val s = Settings()
        s.dailyGoal = 15
        assertEquals(10, TeacherFlow.initialSetup(s).dailyGoal)
        s.dailyGoal = 30
        assertEquals(30, TeacherFlow.initialSetup(s).dailyGoal)
    }

    @Test fun apply() {
        val s = Settings()
        s.level = 1
        s.levelProgress = LevelProgress(8, 7)
        val setup = TeacherSetup(listOf("Do", "Re", "Mi"), ClefChoice.bass, 2, 30, true, listOf("rhythm"))
        val code = TeacherCode.encode(setup)
        val r = TeacherFlow.apply(code.lowercase().replace("-", ""), s)
        assertEquals(code, r?.code)
        assertEquals(setup, r?.setup)
        assertEquals(code, s.teacherCode)
        assertEquals(listOf("Do", "Re", "Mi"), s.notes)
        assertEquals(ClefChoice.bass, s.clef)
        assertEquals(2, s.level)
        assertEquals(30, s.dailyGoal)
        assertTrue(s.keyLabels)
        assertEquals(listOf("rhythm"), s.topics)
        assertEquals(LevelProgress(0, 0), s.levelProgress)
        s.levelProgress = LevelProgress(3, 2)
        TeacherFlow.apply(code, s)
        assertEquals(LevelProgress(3, 2), s.levelProgress)
        val before = s.copy()
        assertNull(TeacherFlow.apply("ZZZ-ZZZ", s))
        assertEquals(before, s)
    }

    @Test fun toggleTopic() {
        val keys = TeacherCode.topics.map { it.first }
        assertEquals(listOf(keys[2]), TeacherFlow.toggleTopic(keys[2], emptyList()))
        assertEquals(listOf(keys[0], keys[2]), TeacherFlow.toggleTopic(keys[0], listOf(keys[2])))
        assertEquals(emptyList(), TeacherFlow.toggleTopic(keys[2], listOf(keys[2])))
        assertTrue(TeacherFlow.topicSelected(keys[2], listOf(keys[2])))
        assertFalse(TeacherFlow.topicSelected(keys[2], emptyList()))
        assertFalse(TeacherFlow.topicSelected(keys[2], keys))
    }

    @Test fun legalTexts() {
        assertEquals(
            listOf("Özet", "Cihazında tutulan bilgiler", "Hesap", "Kullanım verisi", "Bize yaz", "İzinler", "Paylaşım", "Çocuklar", "KVKK", "Değişiklikler"),
            Legal.privacy.map { it.title },
        )
        assertEquals(listOf("Bravura", "Outfit", "JetBrains Mono", "Liberation Serif"), Legal.licenses.map { it.name })
        assertTrue(Legal.licenses.all { (it.text ?: "").length > 500 })
    }
}

class HelpSupportTest {
    @Test fun helpItems() {
        assertEquals("Yardım ve destek", AppView.help.title)
        assertTrue(AppView.help.swipesBack)
        assertFalse(AppView.help.countsStudyTime)
        assertEquals(
            listOf(
                "Günlük hedef ve seri nasıl işler?", "Seviyem nasıl yükselir?", "Öğretmen kodu nedir, nasıl kullanılır?",
                "Haftalık raporu öğretmenime nasıl gönderirim?", "Ana ekrana widget nasıl eklenir?", "Ses gelmiyor, ne yapmalıyım?",
                "Verilerim nerede, silinir mi?",
            ),
            HelpContent.items.map { it.question },
        )
        assertTrue(HelpContent.items[1].answer.contains("son 50 sorunun en az %80'ini"))
        assertEquals("genişletilmiş", AccessibilityText.disclosure(true))
        assertEquals("daraltılmış", AccessibilityText.disclosure(false))
    }

    @Test fun supportTexts() {
        assertEquals("Bize yaz", SupportContent.title)
        assertEquals("Bize yaz", AppView.contact.title)
        assertEquals("Bir sorun ya da önerin mi var? Yaz, okuyalım.", SupportContent.intro)
        assertEquals("120/1000", SupportContent.counter("a".repeat(120)))
        assertEquals(1000, SupportContent.limited("a".repeat(1200)).length)
        assertEquals("Mesajın bize ulaştı. Teşekkürler!", SupportContent.resultText(SupportSendResult.sent))
        assertEquals("İnternet bağlantısı yok. Mesajın burada duruyor; bağlanınca yeniden gönder.", SupportContent.resultText(SupportSendResult.offline))
        assertTrue(SupportContent.clearsForm(SupportSendResult.sent))
        assertFalse(SupportContent.clearsForm(SupportSendResult.offline))
        assertEquals(SupportSendResult.sent, SupportContent.result(201))
        assertEquals(SupportSendResult.tooMany, SupportContent.result(429))
        assertEquals(SupportSendResult.failed, SupportContent.result(500))
        val all = listOf(SupportContent.intro, SupportContent.emailLabel, SupportContent.emailNote, HelpContent.contactNote)
        assertFalse(all.any { it.contains("@") })
    }

    @Test fun validation() {
        assertTrue(SupportContent.isValidEmail(""))
        assertTrue(SupportContent.isValidEmail(" veli@ornek.com "))
        assertFalse(SupportContent.isValidEmail("veli"))
        assertFalse(SupportContent.isValidEmail("@ornek.com"))
        assertFalse(SupportContent.isValidEmail("ve li@ornek.com"))
        assertFalse(SupportContent.isValidEmail("a@b@c"))
        assertFalse(SupportContent.canSend("   ", ""), "boş mesajda pasif")
        assertTrue(SupportContent.canSend("Ses gelmiyor", ""))
        assertFalse(SupportContent.canSend("Ses gelmiyor", "yanlis"))
        assertFalse(SupportContent.canSend("a".repeat(1001), ""))
    }

    /** Yalnız mesaj, (varsa) e-posta, sürümler ve cihaz türü gider; kimlik ya da ad yok. Sunucu alan adı "ios" (iOS'la ortak), platform "android" */
    @Test fun body() {
        val b = SupportContent.body("  Ses gelmiyor\n", "", "1.0 (2042)", "15", DeviceForm.tablet)
        assertEquals("""{"message":"Ses gelmiyor","app":"1.0 (2042)","ios":"15","form":"tablet","platform":"android"}""", b.serialized)
        val e = SupportContent.body("Merhaba", " veli@ornek.com ", "1.0", "Android 15", DeviceForm.phone)
        assertEquals(listOf("message", "email", "app", "ios", "form", "platform"), e.obj?.keys)
        assertEquals("veli@ornek.com", e["email"]?.string)
    }
}

class OnboardingTest {
    @Test fun stepOrder() {
        fun walk(role: TeacherRole): List<OnboardingStep> {
            val out = mutableListOf(OnboardingStep.intro)
            while (true) out += OnboardingFlow.next(out.last(), role) ?: break
            return out
        }
        assertEquals(
            listOf(OnboardingStep.intro, OnboardingStep.try1, OnboardingStep.try2, OnboardingStep.teacher, OnboardingStep.setup, OnboardingStep.done),
            walk(TeacherRole.student),
        )
        assertEquals(6, OnboardingFlow.steps.size)
        assertEquals(OnboardingFlow.steps, walk(TeacherRole.solo))
        assertEquals(listOf(OnboardingStep.intro, OnboardingStep.try1, OnboardingStep.try2, OnboardingStep.teacher), walk(TeacherRole.teacher))
        assertNull(OnboardingFlow.next(OnboardingStep.done, TeacherRole.student))
    }

    @Test fun welcome() {
        val s = Settings()
        assertTrue(AccountWelcome.shows(true, false, s))
        assertFalse(AccountWelcome.shows(false, false, s), "hesap kapalı")
        assertFalse(AccountWelcome.shows(true, true, s), "giriş yapılmış")
        s.welcomeDone = true
        assertFalse(AccountWelcome.shows(true, false, s), "Misafir seçildi")
        s.welcomeDone = false
        s.onboarded = true
        assertFalse(AccountWelcome.shows(true, false, s), "Tanıtımı tekrar göster")
        assertFalse(OnboardingStep.entries.map { it.analyticsName }.contains("account"))
        assertFalse(Settings.from(JSON.parse("{}"))!!.welcomeDone)
        s.welcomeDone = true
        assertTrue(Settings.from(JSON.parse(s.json.serialized))!!.welcomeDone)
        assertFalse("welcomeDone" in Sync.settingsKeys)
    }

    @Test fun back() {
        assertEquals(OnboardingStep.intro, OnboardingFlow.back(OnboardingStep.try1))
        assertEquals(OnboardingStep.teacher, OnboardingFlow.back(OnboardingStep.setup))
        assertEquals(OnboardingStep.setup, OnboardingFlow.back(OnboardingStep.done))
        assertEquals(OnboardingStep.intro, OnboardingFlow.back(OnboardingStep.intro))
        assertFalse(OnboardingFlow.showsBack(OnboardingStep.intro))
        assertTrue(OnboardingFlow.showsBack(OnboardingStep.try1))
        assertTrue(OnboardingFlow.showsBack(OnboardingStep.done))
    }

    @Test fun introTexts() {
        assertEquals("Her gün birkaç dakikayla nota okumak kolaylaşsın.", OnboardingFlow.introTitle)
        assertEquals(listOf("Nota okuma", "Ritim", "Akor", "Kulak"), OnboardingFlow.features)
        assertEquals("Nota okuma, ritim, akor ve kulak çalışmaları", OnboardingFlow.featuresLabel)
        assertEquals(1.0, OnboardingFlow.autoAdvanceDelay)
    }

    @Test fun initialRole() {
        val s = Settings()
        assertEquals(TeacherRole.student, OnboardingFlow.initialRole(s))
        s.teacherRole = TeacherRole.teacher
        assertEquals(TeacherRole.teacher, OnboardingFlow.initialRole(s))
        assertEquals(listOf(TeacherRole.student, TeacherRole.solo, TeacherRole.teacher), OnboardingFlow.roles.map { it.role })
    }

    @Test fun teacherSection() {
        val enter = TeacherSection.of(TeacherRole.student)
        assertEquals(TeacherSection.enter, enter)
        assertEquals("Öğretmen kodunu gir", enter.title)
        assertTrue(enter.showsEnter)
        assertFalse(enter.showsPrepare)
        assertEquals("Öğretmen misin? Öğrencin için kod hazırla", enter.switchLink?.text)
        assertEquals(TeacherRole.teacher, enter.switchLink?.role)
        val prep = TeacherSection.of(TeacherRole.teacher)
        assertEquals("Öğrenci kodu hazırla", prep.title)
        assertFalse(prep.showsEnter)
        assertTrue(prep.showsPrepare)
        assertEquals("Öğrencin için konu, seviye, hedef ve notaları seç; kodu WhatsApp ya da mesajla gönder.", prep.intro)
        assertEquals("Öğrenci misin? Öğretmeninin kodunu gir", prep.switchLink?.text)
        assertEquals(TeacherRole.student, prep.switchLink?.role)
        for (r in listOf(TeacherRole.solo, TeacherRole.unset)) {
            val both = TeacherSection.of(r)
            assertEquals(TeacherSection.both, both)
            assertEquals("Öğretmen kodu", both.title)
            assertTrue(both.showsEnter && both.showsPrepare)
            assertNull(both.switchLink)
            assertEquals(enter.intro, both.intro)
        }
        val s = Settings()
        for (r in TeacherRole.entries) {
            s.teacherRole = r
            assertEquals(ProfileText.teacherCard(s).title, TeacherSection.of(r).title)
        }
    }

    @Test fun reminderText() {
        val s = Settings()
        assertEquals(0, s.reminderMinute)
        assertNull(SettingsText.reminderSub(s))
        s.reminder = true
        s.reminderHour = 7
        s.reminderMinute = 45
        assertEquals("Her gün 07:45'te", SettingsText.reminderSub(s))
        val cases = listOf(
            Triple(19, 30, "19:30'da"), Triple(19, 0, "19:00'da"), Triple(20, 0, "20:00'de"), Triple(9, 5, "09:05'te"), Triple(0, 0, "00:00'da"),
            Triple(13, 0, "13:00'te"), Triple(21, 40, "21:40'ta"), Triple(18, 50, "18:50'de"), Triple(10, 0, "10:00'da"), Triple(16, 0, "16:00'da"),
            Triple(12, 0, "12:00'de"), Triple(8, 1, "08:01'de"),
        )
        for ((h, m, t) in cases) assertEquals(t, SettingsText.timeText(h, m))
    }

    @Test fun reminderMinuteStorage() {
        val old = Settings.from(JSON.parse("""{"reminder":true,"reminderHour":18}"""))!!
        assertEquals(0, old.reminderMinute)
        assertEquals(18, old.reminderHour)
        val s = Settings()
        s.reminderMinute = 45
        val json = s.json.serialized
        assertTrue(json.contains(""""reminderMinute":45"""), json)
    }

    @Test fun finish() {
        val m = AppModel(Persistence(MemoryStore()))
        m.go(AppView.settings)
        m.showTutorial()
        val top = m.scrollTopRequest
        m.finishOnboarding()
        assertFalse(m.showOnboarding)
        assertTrue(m.settings.onboarded)
        assertEquals(AppView.home, m.nav.current)
        assertEquals(top + 1, m.scrollTopRequest, "Ana sayfa en üste")
        m.showTutorial()
        m.settings.teacherRole = TeacherRole.teacher
        m.finishOnboarding(OnboardingEnd.teacher)
        assertEquals(AppView.teacher, m.nav.current)
        m.back()
        assertEquals(AppView.profile, m.nav.current)
    }

    @Test fun privacyConsent() {
        assertEquals("Gizlilik politikasını okudum, onaylıyorum.", OnboardingFlow.consentText)
        val store = MemoryStore()
        val m = AppModel(Persistence(store))
        assertFalse(m.privacyAccepted)
        m.setPrivacyAccepted(true)
        assertTrue(m.privacyAccepted)
        assertEquals(m.now.todayKey, store.read(Persistence.privacyConsentKey))
        Persistence(store).wipeAll()
        assertTrue(AppModel(Persistence(store)).privacyAccepted, "çıkışta silinmez")
        m.setPrivacyAccepted(false)
        assertFalse(m.privacyAccepted)
        assertFalse(Persistence.privacyConsentKey in Persistence.allKeys)
    }
}
