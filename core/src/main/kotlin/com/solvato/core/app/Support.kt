// Ayarlar › Yardım ve destek › Bize yaz: uygulama içindeki mesaj formunun metinleri, denetimi ve sunucuya giden gövde.
// iOS karşılığı App/Support.swift. Adresimiz hiçbir yerde görünmez. Mesajla yalnız uygulama sürümü, işletim sistemi
// sürümü ve cihaz türü gider (sunucu alanı `ios`; Android'de Android sürümü). Sunucu: solvato-admin `POST /v1/messages`.
package com.solvato.core

object SupportConfig {
    /** Kendi sunucumuz (hesap ve kullanım verisiyle aynı Worker). null ise gönderilemez. */
    val serverBase: String? get() = AnalyticsConfig.serverBase
    const val path = "/v1/messages"
}

/** Gönderimin sonucu (ekrandaki yazıyı seçer) */
enum class SupportSendResult {
    sent,
    /** İnternet yok: metin silinmez */
    offline,
    /** Dakikada 3 mesajı aştı (sunucu 429) */
    tooMany,
    /** Sunucu hatası ya da geçersiz istek */
    failed,
}

object SupportContent {
    const val title = "Bize yaz"
    const val intro = "Bir sorun ya da önerin mi var? Yaz, okuyalım."
    const val messageLabel = "Mesaj"
    const val messagePlaceholder = "Mesajını buraya yaz"
    const val emailLabel = "Cevap istersen e-postan (isteğe bağlı)"
    const val emailPlaceholder = "ornek@eposta.com"
    const val emailNote = "13 yaşından küçüksen e-posta yazma; mesajını yine okuruz."
    const val emailInvalid = "E-posta adresini kontrol et."
    const val send = "Gönder"
    const val sending = "Gönderiliyor…"

    /** Mesajın en çok uzunluğu (karakter) */
    const val maxLength = 1000
    /** E-postanın en çok uzunluğu */
    const val emailMaxLength = 254

    /** Sayaç: "120/1000" */
    fun counter(text: String): String = "${graphemeCount(text)}/$maxLength"

    /** Kutuya yazılan metin sınırı aşarsa kesilir */
    fun limited(text: String): String = graphemePrefix(text, maxLength)

    /** E-posta basit denetim: boş ya da `@`'nın iki yanında yazı olan, boşluksuz */
    fun isValidEmail(email: String): Boolean {
        val e = email.trim()
        if (e.isEmpty()) return true
        if (graphemeCount(e) > emailMaxLength || e.any { it.isWhitespace() }) return false
        val parts = e.split("@")
        return parts.size == 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty()
    }

    /** "Gönder" etkin mi: mesaj boş değil, en çok 1000 karakter, e-posta geçerli */
    fun canSend(message: String, email: String): Boolean =
        message.trim().isNotEmpty() && graphemeCount(message) <= maxLength && isValidEmail(email)

    /** Gönderimden sonra ekranda görünen yazı */
    fun resultText(r: SupportSendResult): String = when (r) {
        SupportSendResult.sent -> "Mesajın bize ulaştı. Teşekkürler!"
        SupportSendResult.offline -> "İnternet bağlantısı yok. Mesajın burada duruyor; bağlanınca yeniden gönder."
        SupportSendResult.tooMany -> "Kısa sürede çok mesaj gönderdin. Bir dakika sonra yeniden dene; mesajın burada duruyor."
        SupportSendResult.failed -> "Mesaj şu an gönderilemedi. Biraz sonra yeniden dene; mesajın burada duruyor."
    }

    /** Gönderildiyse form temizlenir; diğer durumlarda metin kalır */
    fun clearsForm(r: SupportSendResult): Boolean = r == SupportSendResult.sent

    /**
     * Sunucuya giden gövde: mesaj, (varsa) e-posta, uygulama sürümü, işletim sistemi sürümü (alan adı iOS'la ortak "ios"),
     * cihaz türü ve platform ("android"; panel mesajın nereden geldiğini gösterir). Başka bir şey yok.
     */
    fun body(message: String, email: String, appVersion: String, osVersion: String, form: DeviceForm): JSON {
        val pairs = mutableListOf<Pair<String, JSON>>("message" to JSON.of(limited(message.trim())))
        val e = email.trim()
        if (e.isNotEmpty()) pairs.add("email" to JSON.of(e))
        pairs += listOf("app" to JSON.of(appVersion), "ios" to JSON.of(osVersion), "form" to JSON.of(form.rawValue), "platform" to JSON.of(AnalyticsConfig.platform))
        return JSON.Obj(OrderedMap(pairs))
    }

    /** HTTP durum kodundan sonuç (bağlantı kurulamadıysa `offline` çağıran tarafından) */
    fun result(status: Int): SupportSendResult = when (status) {
        in 200..299 -> SupportSendResult.sent
        429 -> SupportSendResult.tooMany
        else -> SupportSendResult.failed
    }
}
