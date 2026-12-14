// Hesabın ağ ve kimlik katmanı (iOS Account/AccountNetwork.swift; hesap.md, android.md "Hesap"): oturum anahtarı
// Android Keystore'daki bir anahtarla şifrelenip yedeklenmeyen klasörde (yalnız bu cihaz), kendi sunucumuza HTTPS
// istekleri (çerez ve önbellek yok) ve Google ile giriş (Credential Manager; kimlik belgesi web istemci kimliğine
// hedefli). Uygulamada hesap ağ isteği yalnız bu dosyada ve yalnız AccountConfig.serverBase adresine gider. Misafirde
// ve hesap kapalıyken hiç çağrılmaz.
package com.solvato.app.account

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.solvato.core.JSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// MARK: Oturum anahtarı
/** Oturum anahtarı: Keystore anahtarıyla AES-GCM; dosya yedeklenmeyen klasörde, anahtar cihazdan çıkmaz */
class SessionStore(context: Context) {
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

    fun read(): String? = runCatching {
        if (!file.exists()) return null
        val parts = file.readText().split(":")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(c.doFinal(data), Charsets.UTF_8)
    }.getOrNull()

    fun write(token: String?) {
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
    /** Eşitlemede belge değişmiş (409) */
    class Conflict(val json: JSON) : AccountError()
    object Failed : AccountError() { private fun readResolve(): Any = Failed }
    object Cancelled : AccountError() { private fun readResolve(): Any = Cancelled }
}

/** Kendi sunucumuza JSON istekleri */
class AccountServer(private val base: String) {
    suspend fun send(method: String, path: String, body: JSON? = null, token: String? = null): JSON = withContext(Dispatchers.IO) {
        val c = try {
            (URL(base + path).openConnection() as HttpURLConnection)
        } catch (e: Exception) {
            throw AccountError.Failed
        }
        try {
            c.requestMethod = method
            c.connectTimeout = 20_000
            c.readTimeout = 20_000
            c.useCaches = false
            c.instanceFollowRedirects = false
            if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.serialized.toByteArray(Charsets.UTF_8)) }
            }
            val status = c.responseCode
            val text = (if (status < 400) c.inputStream else c.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            val json = JSON.parseOrNull(text) ?: JSON.Null
            when {
                status in 200..299 -> json
                status == 401 || status == 403 -> throw AccountError.Unauthorized
                status == 409 -> throw AccountError.Conflict(json)
                status >= 500 -> throw AccountError.Offline
                else -> throw AccountError.Failed
            }
        } catch (e: AccountError) {
            throw e
        } catch (e: Exception) {
            throw AccountError.Offline
        } finally {
            c.disconnect()
        }
    }
}

// MARK: Google ile giriş
/** Google'ın hesap seçme penceresi (Credential Manager); dönüşte kimlik belgesi (sunucu doğrular) ve ilk ad (öneri) */
object GoogleSignIn {
    data class Credential(val idToken: String, val givenName: String?)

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
            val m = e.errorMessage?.toString().orEmpty()
            if (m.startsWith("[16]") || m.contains("reauth", ignoreCase = true)) {
                lastCode = code(e.type, e.errorMessage)
                throw AccountError.Failed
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
        return Credential(g.idToken, g.givenName)
    }
}
