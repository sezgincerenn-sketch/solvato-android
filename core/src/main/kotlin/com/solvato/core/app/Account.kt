// Hesap (solvato-ios docs/ozellikler/hesap.md, veri-kullanici-hesabinda.md): ilerleme kullanıcının kendi Google
// Drive'ında, sunucumuzda değil. Burada: ayarlar, hesap kaydı, yaş kontrolü, karşılama ekranının kuralı, eski sunucu
// hesabından geçişin istekleri (60 gün), kullanıcıya görünen metinler. iOS karşılığı App/Account.swift. Android'de yalnız
// Misafir ve Google; kimlik Credential Manager'dan, Drive izni Google'ın yetkilendirme istemcisinden (AccountNetwork.kt).
package com.solvato.core

/** Hesap özelliğinin ayarları. Google istemci kimliği null yapılırsa hesap kapanır: hiçbir hesap ekranı görünmez. */
object AccountConfig {
    /** Kendi sunucumuz (Cloudflare Worker, solvato-admin): hesapta yalnız eski sürümden geçiş için */
    val serverBase: String? = "https://solvato.solfado.workers.dev"
    /**
     * Google Cloud Console'daki web OAuth istemcisinin kimliği ("…apps.googleusercontent.com"): Credential Manager kimlik
     * belgesini bu kimliğe hedefli verir (belge cihazdan çıkmaz, yalnız ilk ad okunur; Solfado projesi, "Solfado web";
     * Ceren, 11 Aralık). Android istemcileri paket adı + Play imzalama ve yükleme anahtarlarının SHA-1'iyle açıldı.
     */
    val googleWebClientId: String? = "874226265896-8cpsp0rcn1822uo7nbm0466lh79dms2i.apps.googleusercontent.com"

    val enabled: Boolean get() = googleWebClientId != null
}

enum class AccountProvider {
    apple, google;

    val rawValue: String get() = name

    companion object {
        fun from(raw: String?): AccountProvider? = entries.firstOrNull { it.name == raw }
    }
}

/** Telefondaki hesap kaydı (`solvato_account_v1`). Belirteç ve oturum anahtarı burada değil. */
data class AccountRecord(
    val provider: AccountProvider,
    /** Apple kimliği (Android'de hep boş; Apple ile giriş yalnız iPhone ve iPad'de) */
    val appleUser: String = "",
    /** İlerleme kullanıcının bulutunda. false: eski sürümün sunucu hesabı, geçiş bekliyor. */
    val cloud: Boolean = true,
    /** Geçişin ilk denendiği an (ms; 0 = denenmedi). Android'de kullanılmaz, iOS'la kayıt biçimi aynı. */
    val movingSince: Long = 0,
    /** Google izni sorusuna "Şimdi değil" denen an (ms; 0 = denmedi) */
    val moveAskedAt: Long = 0,
) {
    /** Eski sürümün hesabı: Google izni şimdi sorulsun mu */
    fun asksMove(now: Long): Boolean = !cloud && (moveAskedAt == 0L || now - moveAskedAt >= askAgainDays * 24L * 3600 * 1000)

    val json: JSON
        get() = JSON.obj(
            "provider" to JSON.of(provider.rawValue), "appleUser" to JSON.of(appleUser), "cloud" to JSON.of(cloud),
            "movingSince" to JSON.of(movingSince), "moveAskedAt" to JSON.of(moveAskedAt),
        )

    companion object {
        const val storageKey = "solvato_account_v1"
        /** "Şimdi değil" diyene kaç gün sonra yeniden sorulur (Ceren, 27 Aralık) */
        const val askAgainDays = 3

        fun from(json: JSON): AccountRecord? {
            val p = AccountProvider.from(json["provider"]?.string) ?: return null
            return AccountRecord(
                p, json["appleUser"]?.string ?: "", json["cloud"]?.bool ?: false, json["movingSince"]?.long ?: 0,
                json["moveAskedAt"]?.long ?: 0,
            )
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

/** Eski sunucu hesabından geçiş (60 gün; hesap-api.md). Yeni hesap açılmaz, belge gönderilmez: yalnız okunur ve silinir. */
object AccountAPI {
    object Path {
        const val sync = "/sync"
        /** Kullanıcı hesabını sildi */
        const val account = "/account"
        /** İlerleme buluta taşındı: sunucudaki kayıt silinir */
        const val moved = "/account/moved"
    }

    data class SyncResponse(val version: Int, val doc: SyncDocument?)

    /**
     * `GET /sync` yanıtı: sürüm ve belge (hesap boşsa belge yok). Belge uygulamanın tanımadığı yeni bir biçimdeyse null
     * (üzerine yazılmaz; uygulama güncellenince eşitlenir).
     */
    fun syncResponse(j: JSON): SyncResponse? {
        val v = j["version"]?.int ?: return null
        val f = j["doc"]?.get("format")?.int
        if (f != null && f > SyncDocument.format) return null
        val doc = j["doc"]?.let { if (it == JSON.Null) null else SyncDocument.from(it) }
        return SyncResponse(v, doc)
    }
}

/** Eşitleme durumu (Ayarlar › Hesap'taki satır). iOS'taki "iCloud kapalı" Android'de yok. */
enum class SyncStatus {
    synced, offline,
    /** Google Drive'da yer yok */
    full,
    /** Eski sürümün hesabı: ilerlemenin Google hesabına taşınması için izin bekleniyor */
    needsMove,
}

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
        "Hesap isteğe bağlı. İlerlemen ve ayarların kendi Google hesabında ya da iCloud'unda saklanır; bize gelmez, biz göremeyiz. E-posta adresin ve doğum yılın saklanmaz."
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
    /**
     * Giriş türü ve eşitleme durumu tek satır: "Google ile giriş yapıldı · Az önce eşitlendi". Yer yokken ve izin beklerken yalnız giriş türü
     * (nedeni `problem` yazar).
     */
    fun statusLine(p: AccountProvider, s: SyncStatus): String = 
        if (s == SyncStatus.full || s == SyncStatus.needsMove) signedIn(p) else signedIn(p) + " · " + status(s)
    /** İlerlemenin yeri; Google izni verilene kadar yazılmaz (nedeni `problem` yazar) */
    fun storage(p: AccountProvider, s: SyncStatus = SyncStatus.synced): String? =
        if (s == SyncStatus.needsMove) null else if (p == AccountProvider.apple) "İlerlemen iCloud'unda saklanır." else "İlerlemen Google hesabında saklanır."
    /** Eşitleme sürmüyorsa küçük not. `lastSyncAt` ms, 0 = hiç eşitlenmedi. */
    fun problem(s: SyncStatus, lastSyncAt: Long, clock: DayClock): String? = when (s) {
        SyncStatus.synced -> null
        SyncStatus.needsMove -> "İlerlemen şimdilik yalnız bu cihazda. Google hesabında saklanması için izin ver."
        SyncStatus.full -> "Google Drive'ında yer yok, ilerlemen yalnız bu cihazda."
        SyncStatus.offline -> if (lastSyncAt <= 0) null else {
            val d = dateFromMs(lastSyncAt)
            "Son eşitleme: ${clock.day(d)} ${ProfileText.months[clock.month(d) - 1]} %02d.%02d".format(clock.hour(d), clock.minute(d))
        }
    }

    // Drive izni
    /** "Google ile devam et"e basınca, Google'ın sayfasından önce (Ceren, 27 Aralık: boş Drive kutusu ürkütebilir) */
    const val driveAskTitle = "Google senden izin isteyecek"
    const val driveAskBody =
        "İlerlemen kendi Google hesabında saklanacak. Google'ın sayfasında Google Drive kutusu çıkarsa işaretle.\n\nBu izin yalnız Solfado'nun kendi kaydı için: Drive'ındaki dosyalarını, fotoğraflarını ve e-postalarını göremeyiz."
    const val driveAskContinue = "Devam et"
    const val driveDenied = "Solfado ilerlemeni Google hesabına kaydedemedi. Giriş için Drive iznini vermen gerekiyor."
    const val retry = "Tekrar dene"
    // Eski sürümden geçiş
    const val moveTitle = "İlerlemen artık senin hesabında"
    const val moveBody =
        "İlerlemen bundan sonra bizim sunucumuzda değil, kendi Google hesabında saklanacak; biz göremeyeceğiz.\n\nŞimdi Google senden ek izin isteyecek. Bu izin yalnız Solfado'nun kendi kaydı için: Drive'ındaki dosyalarını, fotoğraflarını ve e-postalarını göremeyiz."
    const val moveContinue = "Devam et"
    const val moveLater = "Şimdi değil"
    /** "Şimdi değil" diyenin Ayarlar › Hesap'taki satırı: pencereyi yeniden açar */
    const val moveRow = "Google izni ver"
    const val signOut = "Çıkış yap"
    const val signOutConfirm = "Çıkış yapılsın mı? Bu telefondaki ilerleme silinir; hesabındaki ilerleme korunur."
    const val delete = "Hesabı sil"
    /** Yalnız Google (Android'de Apple ile giriş yok) */
    const val deleteConfirm =
        "Google hesabındaki Solfado ilerlemen kalıcı olarak silinir. Bu cihazdaki ilerleme de silinir."
    const val cancel = "Vazgeç"
    /** Gönderilmemiş ilerleme varken çıkış yapılmaz: cihazdaki silinir, buluttaki eksik kalırdı */
    fun signOutBlocked(s: SyncStatus): String =
        if (s == SyncStatus.needsMove) {
            "Çıkış yapılamadı: ilerlemen yalnız bu telefonda. Önce Google hesabında saklanması için izin ver."
        } else if (s == SyncStatus.full) {
            "Çıkış yapılamadı: Google Drive'ında yer yok, ilerlemen yalnız bu telefonda. Yer açıp yeniden dene."
        } else {
            "Çıkış yapılamadı: bu telefonda henüz hesabına gönderilmemiş ilerleme var. İnternete bağlanıp yeniden dene."
        }
    const val deleteFailed = "Hesap silinemedi. İnternet bağlantını kontrol edip yeniden dene."

    /** İlerlemeyi sıfırla uyarısı (hesaplıysa ek cümleyle) */
    fun resetWarning(signedIn: Boolean): String =
        "XP, seri ve tüm istatistiklerin silinecek. Bu geri alınamaz." + (if (signedIn) " Hesabındaki ilerleme de sıfırlanır." else "")
}
