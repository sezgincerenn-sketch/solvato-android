// Hesabın ağ ve kimlik katmanı (iOS Account/AccountNetwork.swift; solvato-ios docs/ozellikler/veri-kullanici-hesabinda.md):
// Google ile giriş (Credential Manager, olmazsa eski hesap penceresi), Drive izni ve erişim belirteci (Google'ın
// yetkilendirme istemcisi; belirteci Google Play hizmetleri tutar, uygulama kaydetmez), Drive istekleri ve eski sunucu
// hesabından geçişin istekleri (60 gün). Eski oturum anahtarı Android Keystore ile şifreli, yedeklenmeyen klasörde.
// Uygulamada hesap ağ isteği yalnız bu dosyada: Google'a ve (geçiş için) AccountConfig.serverBase'e. Misafirde ve hesap
// kapalıyken hiç çağrılmaz.
package com.solvato.app.account

import android.accounts.Account
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.solvato.core.AccessTokens
import com.solvato.core.AccountConfig
import com.solvato.core.AccountName
import com.solvato.core.CloudError
import com.solvato.core.CloudHTTP
import com.solvato.core.CloudRequest
import com.solvato.core.CloudResponse
import com.solvato.core.DriveStore
import com.solvato.core.JSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.google.android.gms.auth.api.signin.GoogleSignIn as LegacyGoogleSignIn

// MARK: Eski oturum anahtarı
interface SessionBox {
    fun read(): String?
    fun write(token: String?)
}

/** Eski sunucu hesabının oturum anahtarı (yalnız geçiş bitene kadar): Keystore anahtarıyla AES-GCM; dosya yedeklenmeyen klasörde, anahtar cihazdan çıkmaz */
class SessionStore(context: Context) : SessionBox {
    private val file = File(context.noBackupFilesDir, "oturum")
    private val alias = "com.solvato.app.session"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return g.generateKey()
    }

    override fun read(): String? = runCatching {
        if (!file.exists()) return null
        val parts = file.readText().split(":")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(c.doFinal(data), Charsets.UTF_8)
    }.getOrNull()

    override fun write(token: String?) {
        if (token == null) {
            file.delete()
            return
        }
        runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key())
            val out = Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(c.doFinal(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            file.parentFile?.mkdirs()
            file.writeText(out)
        }
    }
}

// MARK: Sunucu
sealed class AccountError : Exception() {
    /** İnternet yok ya da sunucuya ulaşılamadı */
    object Offline : AccountError() { private fun readResolve(): Any = Offline }
    /** Oturum geçersiz (hesap silinmiş) */
    object Unauthorized : AccountError() { private fun readResolve(): Any = Unauthorized }
    /** Yol yok (404) */
    object Missing : AccountError() { private fun readResolve(): Any = Missing }
    object Failed : AccountError() { private fun readResolve(): Any = Failed }
    object Cancelled : AccountError() { private fun readResolve(): Any = Cancelled }
}

/** Tek HTTPS isteği (çerez, önbellek ve yönlendirme yok); bağlantı kurulamazsa `CloudError.Offline` */
object CloudNetwork {
    suspend fun send(r: CloudRequest): CloudResponse = withContext(Dispatchers.IO) {
        try {
            val c = URL(r.url).openConnection() as HttpURLConnection
            try {
                c.requestMethod = r.method
                c.connectTimeout = 20_000
                c.readTimeout = 20_000
                c.useCaches = false
                c.instanceFollowRedirects = false
                for ((k, v) in r.headers) c.setRequestProperty(k, v)
                r.body?.let { body ->
                    c.doOutput = true
                    c.outputStream.use { it.write(body) }
                }
                val status = c.responseCode
                CloudResponse(status, (if (status < 400) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0))
            } finally {
                c.disconnect()
            }
        } catch (e: IOException) {
            throw CloudError.Offline()
        }
    }
}

/** Eski sunucuya istek (geçiş): belge okunur ya da hesap silinir; gövde gönderilmez */
class AccountServer(private val base: String, private val http: CloudHTTP) {
    suspend fun send(method: String, path: String, token: String): JSON {
        val r = http(CloudRequest(method, base + path, mapOf("Authorization" to "Bearer $token")))
        return when (r.status) {
            in 200..299 -> JSON.parseOrNull(r.body.toString(Charsets.UTF_8)) ?: JSON.Null
            401, 403 -> throw AccountError.Unauthorized
            404 -> throw AccountError.Missing
            else -> throw if (r.status >= 500) AccountError.Offline else AccountError.Failed
        }
    }
}

// MARK: Google
/** Google'ın uygulamadaki yüzü (testte sahte) */
interface GoogleGate : AccessTokens {
    /** Hesap seçme penceresi ve Drive izni; dönüşte ilk ad (öneri). İzin verilmezse `CloudError.Denied`. */
    suspend fun signIn(activity: Context): String?
    /** Çıkış ya da silme: seçili Google hesabı unutulur */
    suspend fun forget()
}

/**
 * Drive izni ve erişim belirteci. Belirteç yalnız bellekte; Google Play hizmetleri yeniler. Hangi Google hesabı olduğu
 * telefona yazılmaz: Play hizmetleri uygulama için son izin verilen hesabı kullanır.
 */
class GoogleDrive(context: Context) : GoogleGate {
    private val context = context.applicationContext
    private var access: String? = null

    private fun request(email: String?) = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(DriveStore.scope)))
        .apply { if (email != null) setAccount(Account(email, "com.google")) }
        .build()

    override suspend fun signIn(activity: Context): String? {
        val c = GoogleSignIn.run(activity, AccountConfig.googleWebClientId ?: throw AccountError.Failed)
        val client = Identity.getAuthorizationClient(activity)
        val first = google("izin") { client.authorize(request(c.email)).await() }
        val pending = first.pendingIntent
        access = granted(
            if (!first.hasResolution() || pending == null) first else {
                val data = launch(activity, ActivityResultContracts.StartIntentSenderForResult(), IntentSenderRequest.Builder(pending.intentSender).build())
                google("izin") { client.getAuthorizationResultFromIntent(data) }
            },
        )
        return AccountName.suggestion(c.givenName)
    }

    override suspend fun accessToken(fresh: Boolean): String {
        val old = access
        if (old != null && !fresh) return old
        if (old != null) withContext(Dispatchers.IO) { runCatching { GoogleAuthUtil.clearToken(context, old) } }
        access = null
        return granted(google("belirtec") { Identity.getAuthorizationClient(context).authorize(request(null)).await() }).also { access = it }
    }

    override suspend fun forget() {
        access = null
        runCatching { Identity.getSignInClient(context).signOut().await() }
    }

    /** İzin penceresi gerekiyorsa ya da Drive satırı işaretlenmediyse izin yok demektir */
    private fun granted(r: AuthorizationResult): String {
        val t = r.accessToken
        if (r.hasResolution() || t == null || DriveStore.scope !in r.grantedScopes) throw CloudError.Denied()
        return t
    }

    /** Google Play hizmetlerinin hataları: pencere kapatıldı / izin yok → izin verilmedi; bağlantı ve geçici → çevrimdışı */
    private inline fun <T> google(step: String, f: () -> T): T = try {
        f()
    } catch (e: ApiException) {
        GoogleSignIn.lastCode = "$step-${e.statusCode}"
        throw when (e.statusCode) {
            CommonStatusCodes.CANCELED, CommonStatusCodes.SIGN_IN_REQUIRED, CommonStatusCodes.RESOLUTION_REQUIRED -> CloudError.Denied()
            CommonStatusCodes.DEVELOPER_ERROR -> CloudError.Failed()
            else -> CloudError.Offline()
        }
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { k ->
    addOnCompleteListener { t ->
        val e = t.exception
        if (!k.isActive) return@addOnCompleteListener
        if (e != null) k.resumeWithException(e) else if (t.isCanceled) k.cancel() else k.resume(t.result)
    }
}

/** Google'ın bir penceresini açar, kapanınca dönen veriyi verir */
private suspend fun <I> launch(context: Context, contract: ActivityResultContract<I, ActivityResult>, input: I): Intent? {
    val activity = context.componentActivity() ?: throw AccountError.Failed
    return suspendCancellableCoroutine { k ->
        lateinit var launcher: ActivityResultLauncher<I>
        launcher = activity.activityResultRegistry.register("solvato_google_" + System.nanoTime(), contract) {
            launcher.unregister()
            if (k.isActive) k.resume(it.data)
        }
        k.invokeOnCancellation { launcher.unregister() }
        launcher.launch(input)
    }
}

private tailrec fun Context.componentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.componentActivity()
    else -> null
}

// MARK: Google ile giriş
/** Google'ın hesap seçme penceresi (Credential Manager); dönüşte ilk ad (öneri) ve Drive izninin isteneceği hesap */
object GoogleSignIn {
    /** `email` yalnız bellekte, izin penceresi aynı hesapla açılsın diye; hiçbir yere yazılmaz ve gönderilmez */
    class Credential(val givenName: String?, val email: String?)

    /** Son hatanın kısa kodu ("Giriş yapılamadı (kod: …)"): Credential Manager hata türü ve Google'ın [sayı] kodu */
    var lastCode: String? = null

    private fun code(type: String, message: CharSequence?): String {
        val t = type.substringAfterLast('.').removePrefix("TYPE_").lowercase()
        val n = Regex("^\\[(\\d+)]").find(message?.toString().orEmpty())?.groupValues?.get(1)
        return if (n != null) "$t-$n" else t
    }

    suspend fun run(activity: Context, webClientId: String): Credential {
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        lastCode = null
        val result = try {
            CredentialManager.create(activity).getCredential(activity, request)
        } catch (e: GetCredentialCancellationException) {
            // Google uygulamayı tanıyamayınca (Cloud'daki Android istemcisi: paket adı ya da SHA-1) pencere açılmadan
            // "[16] Account reauth failed" ile "vazgeçildi" der; bu bir hata, kullanıcıya "giriş yapılamadı" gösterilir
            // (Ceren, 14 Aralık: düğmeye dokununca hiçbir şey olmuyordu)
            // Bu durumda (iki testçide, 14 Aralık: "user_canceled-16") Google'ın eski hesap seçme penceresiyle bir kez
            // daha denenir; o da olmazsa kodu "eski-<durum>" olur (10 = imza ya da istemci ayarı)
            val m = e.errorMessage?.toString().orEmpty()
            if (m.startsWith("[16]") || m.contains("reauth", ignoreCase = true)) {
                lastCode = code(e.type, e.errorMessage)
                return legacy(activity, webClientId)
            }
            throw AccountError.Cancelled
        } catch (e: GetCredentialException) {
            lastCode = code(e.type, e.errorMessage)
            throw AccountError.Failed
        }
        val c = result.credential
        if (c !is CustomCredential || c.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            lastCode = "tur"
            throw AccountError.Failed
        }
        val g = try {
            GoogleIdTokenCredential.createFrom(c.data)
        } catch (e: Exception) {
            lastCode = "belge"
            throw AccountError.Failed
        }
        return Credential(g.givenName, g.id)
    }

    /**
     * Yedek yol: Google Play hizmetlerinin eski hesap seçme penceresi (play-services-auth; Credential Manager'ın
     * Google eklentisiyle zaten uygulamada). Aynı web istemci kimliğine hedefli kimlik belgesi döner. Pencereyi her
     * seferinde göstermek için önce eski oturum unutulur. Kullanıcı kapatırsa "vazgeçildi".
     */
    private suspend fun legacy(context: Context, webClientId: String): Credential {
        val activity = context.componentActivity() ?: throw AccountError.Failed
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestProfile()
            .build()
        val client = LegacyGoogleSignIn.getClient(activity, options)
        runCatching { client.signOut().await() }
        val data = launch(activity, ActivityResultContracts.StartActivityForResult(), client.signInIntent)
        val account = try {
            LegacyGoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
        } catch (e: ApiException) {
            if (e.statusCode == GoogleSignInStatusCodes.SIGN_IN_CANCELLED) throw AccountError.Cancelled
            // 10 = Google uygulamanın imzasını tanımadı: Cloud'da imza zincirindeki her Play anahtarının Android
            // istemcisi olmalı (16 Aralık; PLAY-REHBERI 5. adım)
            lastCode = "eski-${e.statusCode}"
            throw AccountError.Failed
        }
        if (account == null) {
            lastCode = "eski-belge"
            throw AccountError.Failed
        }
        return Credential(account.givenName, account.email)
    }
}
