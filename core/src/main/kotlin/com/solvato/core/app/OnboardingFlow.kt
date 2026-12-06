// Tanıtımın adım sırası, geri/ileri kuralları ve giriş metinleri (tanitim.md, kullanici-testi-revize.md madde 2). iOS
// karşılığı App/OnboardingFlow.swift. Altı adım: giriş + ad → Do → Sol → öğretmen sorusu → Ayarların → hazırsın.
// Android'de sistem geri tuşu da `back` kuralıyla çalışır; ilk adımda karşılama ekranına döner (android.md).
package com.solvato.core

import kotlin.math.max

enum class OnboardingStep { intro, try1, try2, teacher, setup, done;
    val rawValue: Int get() = ordinal
}

data class RoleOption(val role: TeacherRole, val title: String, val sub: String)

object OnboardingFlow {
    /** Tanıtımın adımları (adım noktaları) */
    val steps: List<OnboardingStep> = OnboardingStep.entries

    /** Sonraki adım; null ise tanıtım biter (öğretmen yolu: soru cevaplandı, rol öğretmen) */
    fun next(after: OnboardingStep, role: TeacherRole): OnboardingStep? {
        if (after == OnboardingStep.teacher && role == TeacherRole.teacher) return null
        return OnboardingStep.entries.getOrNull(after.ordinal + 1)
    }

    /** Geri oku: bir önceki adım (ilk adımda yerinde kalır) */
    fun back(from: OnboardingStep): OnboardingStep = OnboardingStep.entries[max(0, from.ordinal - 1)]

    /** Geri oku görünür mü (ilk adımda yeri boş kalır) */
    fun showsBack(step: OnboardingStep): Boolean = step != OnboardingStep.intro

    /** Giriş başlığı */
    const val introTitle = "Her gün birkaç dakikayla nota okumak kolaylaşsın."
    /** Girişteki simgeli listenin satırları (simge ekranda; ad) */
    val features = listOf("Nota okuma", "Ritim", "Akor", "Kulak")
    /** Liste TalkBack'te tek öğe */
    const val featuresLabel = "Nota okuma, ritim, akor ve kulak çalışmaları"
    /** Girişteki gizlilik onayı (avukat önerisi, Ceren 3 Aralık): işaretlenmeden "Başla" ve "Atla" çalışmaz */
    const val consentText = "Gizlilik politikasını okudum, onaylıyorum."
    /** Onayın altındaki bağlantı (gizlilik metnini açar) */
    const val consentLink = "Gizlilik politikasını oku"
    /** Onay kutusunun TalkBack adı */
    const val consentLabel = "Gizlilik politikasını okudum, onaylıyorum"
    /** Denemede doğru tuştan sonra sonraki adıma geçmeden önceki bekleme (sn) */
    const val autoAdvanceDelay = 1.0

    /** Öğretmen sorusunda işaretli seçenek: daha önce cevaplandıysa o, değilse "Evet, öğretmenim var" */
    fun initialRole(s: Settings): TeacherRole = if (s.teacherRole == TeacherRole.unset) TeacherRole.student else s.teacherRole

    /** Öğretmen sorusunun seçenekleri (sırasıyla) */
    val roles = listOf(
        RoleOption(TeacherRole.student, "Evet, öğretmenim var", "Öğretmeninle birlikte çalışıyorsun"),
        RoleOption(TeacherRole.solo, "Hayır, kendi kendime", "Anahtar ve seviyeyi birlikte seçelim"),
        RoleOption(TeacherRole.teacher, "Ben öğretmenim", "Öğrencilerim için kullanacağım"),
    )
}
