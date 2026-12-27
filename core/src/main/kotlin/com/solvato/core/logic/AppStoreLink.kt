// Mağaza indirme bağlantısı (R32): paylaşım mesajlarının sonuna eklenir; alan kişi uygulamayı oradan indirir.
// iOS karşılığı Logic/AppStoreLink.swift; Android'de bağlantı Google Play (android.md "Bilinçli farklar": mağaza
// bağlantısı). Kullanıldığı yerler: oyun sonucu ve meydan okuma kodu, öğretmen kodu, haftalık rapor.
package com.solvato.core

object AppStoreLink {
    const val packageName = "com.solvato.app"
    const val url = "https://play.google.com/store/apps/details?id=$packageName"
    const val line = "Solfado'yu Google Play'den indir: $url"

    /**
     * Paylaşılacak metin + boş satır + indirme bağlantısı. Meydan okumada onun yerine yalnız uygulamayı açan bağlantı
     * (`ChallengeLink`, meydan-okuma-baglantisi.md): yüklü değilse aynı bağlantı mağazaya götürür (Ceren, 27 Aralık)
     */
    fun appended(text: String, link: String? = null): String = "$text\n\n${link ?: line}"

    /** WhatsApp'a giden metin: mağaza bağlantısı "https://" olmadan (kullanici-testi-revize.md madde 12); meydan okuma bağlantısı olduğu gibi */
    fun forWhatsApp(text: String): String = if (text.contains(ChallengeLink.base)) text else text.replace("https://", "")

    /** Paylaşımda seçilen uygulama WhatsApp mı (paket adı, ör. "com.whatsapp") */
    fun isWhatsApp(target: String?): Boolean = target?.lowercase()?.contains("whatsapp") == true
}
