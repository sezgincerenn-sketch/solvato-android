// Mağaza indirme bağlantısı (R32): paylaşım mesajlarının sonuna eklenir; alan kişi uygulamayı oradan indirir.
// iOS karşılığı Logic/AppStoreLink.swift; Android'de bağlantı Google Play (android.md "Bilinçli farklar": mağaza
// bağlantısı). Kullanıldığı yerler: oyun sonucu ve meydan okuma kodu, öğretmen kodu, haftalık rapor.
package com.solvato.core

object AppStoreLink {
    const val packageName = "com.solvato.app"
    const val url = "https://play.google.com/store/apps/details?id=$packageName"
    const val line = "Solfado'yu Google Play'den indir: $url"

    /**
     * Paylaşılacak metin + boş satır + indirme bağlantısı; meydan okumalarda en sona uygulamayı açan bağlantı
     * (`ChallengeLink`, meydan-okuma-baglantisi.md)
     */
    fun appended(text: String, link: String? = null): String = "$text\n\n$line" + (link?.let { "\n$it" } ?: "")

    /** WhatsApp'a giden metin: bağlantı "https://" olmadan (kullanici-testi-revize.md madde 12) */
    fun forWhatsApp(text: String): String = text.replace("https://", "")

    /** Paylaşımda seçilen uygulama WhatsApp mı (paket adı, ör. "com.whatsapp") */
    fun isWhatsApp(target: String?): Boolean = target?.lowercase()?.contains("whatsapp") == true
}
