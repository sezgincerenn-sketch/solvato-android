// Ana sayfa ilk kullanım ipuçları (web App.tsx COACH_STEPS; iOS UI/Coachmark.swift CoachStep.home): aydınlatılan öğe,
// başlık ve açıklama. Sayfadaki sırayla, yukarıdan aşağı (R29): sayfa hep aşağı iner, bitince en üste döner.
package com.solvato.core

data class CoachStep(val target: String, val title: String, val text: String) {
    companion object {
        val home: List<CoachStep> = listOf(
            CoachStep(
                "level", "Seviyen",
                "Bu seviyede 50 soru çözüp %80 doğru yapınca bir üst seviyenin soruları açılır. Seviyeni buradan değiştirebilirsin.",
            ),
            CoachStep("today", "Buradan başla", "Her gün karışık 10 soru. Günlük hedefini tamamlayınca serin bir gün artar."),
            CoachStep("games", "Oyunlar", "Günün meydan okumasını oyna ya da arkadaşına meydan oku."),
            CoachStep("categories", "Bir konuya odaklan", "Sadece Sol anahtarı, ritim ya da terim çalışmak istersen bir karta dokun."),
            CoachStep(
                "nav", "İlerleme, Öğren ve Profil",
                "Gelişimini İlerleme'de gör, notaları Öğren'de çalış; öğretmen kodu ve ayarlar Profil'de.",
            ),
        )

        /** "1/5" hapının erişilebilirlik adı */
        fun position(index: Int, count: Int = home.size): String = "$count adımdan ${index + 1}."
    }
}
