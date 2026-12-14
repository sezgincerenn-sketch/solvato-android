// Hesap (hesap.md, android.md "Hesap"): ayarlar (sunucu adresi, Google istemci kimliği), yaş kontrolü, sunucu
// isteklerinin gövdeleri ve yanıtları, karşılama ekranının kuralı, ad önerisi, kullanıcıya görünen metinler. iOS
// karşılığı App/Account.swift. Android'de yalnız Misafir ve Google: Google kimlik belgesi Credential Manager'dan alınır,
// sunucu doğrular (aynı Google Cloud projesi → aynı hesap). Ağ ve Google penceresi uygulama katmanında.
package com.solvato.core

/**
 * Hesap özelliğinin ayarları. Sunucu adresi ve Google istemci kimliği girilene kadar hesap kapalı: hiçbir hesap ekranı
 * görünmez, uygulama Misafir olarak çalışır, ağ kodu çağrılmaz.
 */
object AccountConfig {
    /** Kendi sunucumuz (Cloudflare Worker, solvato-admin). null yapılırsa hesap kapanır. */
    val serverBase: String? = "https://solvato.solfado.workers.dev"
    /**
     * Google Cloud Console'daki web OAuth istemcisinin kimliği ("…apps.googleusercontent.com"): Credential Manager kimlik
     * belgesini bu kimliğe hedefli verir, sunucu `GOOGLE_WEB_CLIENT_ID` ile doğrular (Solfado projesi, "Solfado web";
     * Ceren, 11 Aralık). Android istemcileri paket adı + Play imzalama ve yükleme anahtarlarının SHA-1'iyle açıldı.
     */
    val googleWebClientId: String? = "874226265896-8cpsp0rcn1822uo7nbm0466lh79dms2i.apps.googleusercontent.com"

    val enabled: Boolean get() = serverBase != null && googleWebClientId != null
}

enum class AccountProvider {
    apple, google;

    val rawValue: String get() = name

    companion object {
        fun from(raw: String?): AccountProvider? = entries.firstOrNull { it.name == raw }
    }
}

/** Telefondaki hesap kaydı (`solvato_account_v1`). Oturum anahtarı burada değil, Android Keystore ile şifreli depoda. */
data class AccountRecord(
    val provider: AccountProvider,
    /** Apple kimliği (Android'de hep boş; Apple ile giriş yalnız iPhone ve iPad'de) */
    val appleUser: String = "",
) {
    val json: JSON get() = JSON.obj("provider" to JSON.of(provider.rawValue), "appleUser" to JSON.of(appleUser))

    companion object {
        const val storageKey = "solvato_account_v1"

        fun from(json: JSON): AccountRecord? {
            val p = AccountProvider.from(json["provider"]?.string) ?: return null
            return AccountRecord(p, json["appleUser"]?.string ?: "")
        }
    }
}

/**
 * Karşılama ekranı (hesap.md Revize 1): uygulamanın ilk ekranı, tanıtımdan önce. Hesap açıkken, giriş yapılmamışken,
 * tanıtım bitmemişken ve Misafir henüz seçilmemişken.
 */
object AccountWelcome {
    fun shows(enabled: Boolean, signedIn: Boolean, settings: Settings): Boolean =
        enabled && !signedIn && !settings.onboarded && !settings.welcomeDone
}

/** Google'ın verdiği addan tanıtımdaki "Adın" kutusuna öneri: yalnız ilk ad, boşluklar kırpılır, en çok 24 karakter */
object AccountName {
    const val limit = 24

    fun suggestion(given: String?): String? {
        val t = given?.trim() ?: return null
        if (t.isEmpty()) return null
        return t.take(limit)
    }
}

/** Yaş sorusu: yalnız doğum yılı, yalnız telefonda (sunucuya gönderilmez) */
object AccountAge {
    const val minimum = 13

    /** Yalnız yıl bilindiği için temkinli: bu yıl doğum günü henüz gelmemiş olsa da 13 yaşında olmalı */
    fun isOldEnough(birthYear: Int, currentYear: Int): Boolean = currentYear - birthYear - 1 >= minimum

    /** Seçicideki yıllar, yeniden eskiye (bu yıl → 100 yıl önce) */
    fun years(currentYear: Int): List<Int> = (currentYear downTo currentYear - 100).toList()
}

/** Sunucu istekleri ve yanıtları (hesap-api.md) */
object AccountAPI {
    object Path {
        const val apple = "/auth/apple"
        const val google = "/auth/google"
        const val account = "/account"
        const val sync = "/sync"
    }

    /** Google (Android): Credential Manager'ın verdiği kimlik belgesi; sunucu imzasını ve hedefini doğrular */
    fun googleBody(idToken: String): JSON = JSON.obj("idToken" to JSON.of(idToken))

    fun createBody(ticket: String): JSON = JSON.obj("ticket" to JSON.of(ticket))

    /** Giriş yanıtı: var olan hesap → oturum; yeni kimlik → hesap açmak için bilet (Google'da ilk ad da gelebilir) */
    sealed class AuthResult {
        data class Session(val token: String) : AuthResult()
        data class NewAccount(val ticket: String, val name: String?) : AuthResult()
    }

    fun authResult(j: JSON): AuthResult? {
        j["session"]?.string?.let { return AuthResult.Session(it) }
        j["ticket"]?.string?.let { return AuthResult.NewAccount(it, AccountName.suggestion(j["name"]?.string)) }
        return null
    }

    data class SyncResponse(val version: Int, val doc: SyncDocument?)

    /**
     * `GET /sync` ve 409 yanıtı: sürüm ve belge (hesap boşsa belge yok). Belge uygulamanın tanımadığı yeni bir biçimdeyse
     * null (üzerine yazılmaz; uygulama güncellenince eşitlenir).
     */
    fun syncResponse(j: JSON): SyncResponse? {
        val v = j["version"]?.int ?: return null
        val f = j["doc"]?.get("format")?.int
        if (f != null && f > SyncDocument.format) return null
        val doc = j["doc"]?.let { if (it == JSON.Null) null else SyncDocument.from(it) }
        return SyncResponse(v, doc)
    }

    /** `PUT /sync`: bilinen sürüm ve yeni belge; sürüm değiştiyse sunucu 409 ile güncelini döner */
    fun syncBody(version: Int, doc: SyncDocument): JSON = JSON.obj("version" to JSON.of(version), "doc" to doc.json)
}

/** Eşitleme durumu (Ayarlar › Hesap'taki satır) */
enum class SyncStatus { synced, offline }

/** Hesap ekranlarının yazıları */
object AccountText {
    // Karşılama (uygulamanın ilk ekranı, Revize 1)
    const val welcomeTitle = "Solfado'ya hoş geldin"
    const val welcomeBody = "Hemen başla. İstediğin zaman hesap açarak ilerlemeni diğer cihazlarına taşıyabilirsin."
    const val guest = "Misafir olarak devam et"
    const val guestNote = "Girişsiz başlarsın; ilerlemen bu cihazda tutulur."
    const val mergeNote =
        "Yeni hesap açarsan bu cihazdaki ilerlemen hesaba taşınır. Var olan hesabına girersen hesabındaki ilerleme gelir."
    const val privacyPolicy = "Gizlilik Politikası"
    /** Android: Apple ile giriş yok (android.md "Bilinçli farklar") */
    const val appleOnlyNote = "Apple ile açılan hesaplar şimdilik yalnız iPhone ve iPad'de."

    // Hesap aç sayfası (Ayarlar › Hesap)
    const val title = "İlerlemen kaybolmasın"
    /** iOS'ta "iPad'inde"; Android'de "tabletinde" (android.md "Bilinçli farklar") */
    const val body = "Hesap açarsan tabletinde ya da yeni telefonunda kaldığın yerden devam edersin."
    const val google = "Google ile devam et"
    const val offline = "İnternet bağlantısı yok. Misafir olarak devam edip sonra Ayarlar'dan hesap açabilirsin."
    const val failed = "Giriş yapılamadı. Biraz sonra yeniden dene."
    /** Android: hata kodu mesajın sonunda; testçi ekran görüntüsü gönderince sebep görünsün (Ceren, 14 Aralık) */
    fun failed(code: String?): String = if (code.isNullOrBlank()) failed else "$failed (kod: $code)"
    /** Gizlilik duyurusu (hesap sayfasında) */
    const val privacyNote =
        "Yeni: isteğe bağlı hesap. Hesap açarsan ilerlemen ve ayarların sunucumuzda saklanır; e-posta adresin ve doğum yılın saklanmaz. Misafirken hiçbir şey gönderilmez."
    const val privacyLink = "Gizlilik politikası"
    const val close = "Kapat"

    // Yaş
    const val ageTitle = "Doğum yılın"
    const val ageBody = "Hesap açmak için doğum yılını seç. Yalnız bu telefonda kontrol edilir, kaydedilmez."
    const val ageContinue = "Devam"
    const val tooYoung = "Hesap açmak için 13 yaşında olmalısın. İlerlemen bu telefonda saklanır."
    const val tooYoungOk = "Tamam"
    fun yearLabel(y: Int): String = "Doğum yılın, $y"

    // Ayarlar › Hesap
    const val settingsGroup = "Hesap"
    const val openTitle = "Hesap aç"
    fun signedIn(p: AccountProvider): String = if (p == AccountProvider.apple) "Apple ile giriş yapıldı" else "Google ile giriş yapıldı"
    fun status(s: SyncStatus): String = if (s == SyncStatus.synced) "Az önce eşitlendi" else "Çevrimdışı · bağlanınca eşitlenecek"
    /** Giriş türü ve eşitleme durumu tek satır: "Google ile giriş yapıldı · Az önce eşitlendi" */
    fun statusLine(p: AccountProvider, s: SyncStatus): String = signedIn(p) + " · " + status(s)
    const val signOut = "Çıkış yap"
    const val signOutConfirm = "Çıkış yapılsın mı? Bu telefondaki ilerleme silinir; hesabındaki ilerleme korunur."
    const val delete = "Hesabı sil"
    const val deleteConfirm =
        "Hesabın ve sunucudaki bütün ilerlemen kalıcı olarak silinir. Bu telefondaki ilerleme kalır ve Misafir olarak devam edersin."
    const val cancel = "Vazgeç"
    const val signOutOffline =
        "Çıkış yapılamadı: bu telefonda henüz hesabına gönderilmemiş ilerleme var. İnternete bağlanıp yeniden dene."
    const val deleteFailed = "Hesap silinemedi. İnternet bağlantını kontrol edip yeniden dene."

    /** İlerlemeyi sıfırla uyarısı (hesaplıysa ek cümleyle) */
    fun resetWarning(signedIn: Boolean): String =
        "XP, seri ve tüm istatistiklerin silinecek. Bu geri alınamaz." + (if (signedIn) " Hesabındaki ilerleme de sıfırlanır." else "")
}
