// Ayarlar › Yardım ve destek › Bize yaz (solvato-ios docs/ozellikler/veri-kullanici-hesabinda.md "Bize yaz"): telefonun
// e-posta uygulaması hazır alıcı, konu ve en altta sürüm satırıyla açılır; mesaj sunucumuza gelmez. E-posta uygulaması
// yoksa ContactScreen adresi gösterir. iOS karşılığı App/Support.swift. Açma isteği uygulamada MailOpener.kt'te.
package com.solvato.core

object SupportContent {
    const val title = "Bize yaz"
    const val intro = "Bir sorun ya da önerin mi var? Yaz, okuyalım."
    const val address = "solfado.destek@gmail.com"
    const val subject = "Solfado destek"

    // E-posta uygulaması yoksa
    const val noMail = "E-posta uygulaması bulunamadı. Bize şu adresten yazabilirsin:"
    const val copy = "Kopyala"
    const val copied = "Kopyalandı"

    /** "Uygulama 1.1 (2050) · Android 15 · telefon" */
    fun versionLine(app: String, os: String, form: DeviceForm): String =
        "Uygulama $app · $os · ${if (form == DeviceForm.tablet) "tablet" else "telefon"}"

    /** E-posta uygulamasını açan adres; sürüm satırı en altta, kullanıcı silebilir */
    fun mailURL(versionLine: String): String {
        fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")
        return "mailto:$address?subject=${enc(subject)}&body=${enc("\r\n\r\n\r\n$versionLine")}"
    }
}
