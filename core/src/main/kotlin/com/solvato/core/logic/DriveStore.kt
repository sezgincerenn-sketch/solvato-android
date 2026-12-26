// Google ile girişte ilerleme belgesi: kullanıcının Google Drive'ında, yalnız Solfado'nun gördüğü gizli klasörde
// (`appDataFolder`) tek dosya (solvato-ios docs/ozellikler/veri-kullanici-hesabinda.md "Drive"). İstekler ve yanıtların
// anlamı burada (testli, CloudSyncTest); isteği uygulamanın ağ katmanı gönderir (`CloudHTTP`), erişim belirtecini
// `AccessTokens` verir. iOS karşılığı Logic/DriveStore.swift: aynı dosya, aynı istekler (iPhone ↔ Android eşitlemesi).
package com.solvato.core

class CloudRequest(val method: String, val url: String, val headers: Map<String, String> = emptyMap(), val body: ByteArray? = null)

class CloudResponse(val status: Int, val body: ByteArray = ByteArray(0)) {
    internal val json: JSON get() = runCatching { JSON.parse(body) }.getOrDefault(JSON.Null)
}

/** Tek HTTPS isteği; bağlantı kurulamazsa `CloudError.Offline` */
typealias CloudHTTP = suspend (CloudRequest) -> CloudResponse

fun interface AccessTokens {
    /** Erişim belirteci. `fresh`: eldeki reddedildi, yenisi alınır. İzin geri alınmışsa `CloudError.Denied`. */
    suspend fun accessToken(fresh: Boolean): String
}

class DriveStore(private val http: CloudHTTP, private val tokens: AccessTokens) : CloudStore {
    companion object {
        const val fileName = "solfado-ilerleme.json"
        const val scope = "https://www.googleapis.com/auth/drive.appdata"
        private const val files = "https://www.googleapis.com/drive/v3/files"
        private const val upload = "https://www.googleapis.com/upload/drive/v3/files"

        /** 403'ün nedeni: yer yok, izin yok, istek sınırı ya da Drive API kapalı */
        internal fun forbidden(j: JSON): CloudError = when (j["error"]?.get("errors")?.array?.firstOrNull()?.get("reason")?.string) {
            "storageQuotaExceeded", "quotaExceeded" -> CloudError.Full()
            "insufficientPermissions", "insufficientFilePermissions", "appNotAuthorizedToFile", "authError" -> CloudError.Denied()
            "rateLimitExceeded", "userRateLimitExceeded", "dailyLimitExceeded", "sharingRateLimitExceeded" -> CloudError.Offline()
            else -> CloudError.Failed()
        }
    }

    override suspend fun read(): CloudFile {
        val f = list().firstOrNull() ?: return CloudFile()
        val r = send(CloudRequest("GET", "$files/${f.id}?alt=media"))
        return CloudFile(SyncDocument.cloud(r.body), f.id, f.hash)
    }

    override suspend fun write(doc: SyncDocument, over: CloudFile) {
        val body = doc.json.serialized.toByteArray(Charsets.UTF_8)
        // Yazmadan hemen önce bakılır. Drive "değişmediyse yaz" isteği sunmaz; aradaki çok kısa boşlukta başka cihaz
        // yazarsa onun payı kaybolmaz: her cihaz kendi payını kendi eşitlemesinde yeniden yazar.
        val now = list().firstOrNull()
        if (now?.id != over.id || now?.hash != over.revision) throw CloudError.Conflict()
        val id = over.id
        if (id != null) {
            send(CloudRequest("PATCH", "$upload/$id?uploadType=media&fields=id", mapOf("Content-Type" to "application/json"), body))
            return
        }
        val mine = create(body)
        // İki cihaz aynı anda ilk kez yazdıysa iki dosya olur: eskisi kalır, yenisini yazan silip birleştirir
        val first = list().firstOrNull()
        if (first != null && first.id != mine) {
            send(CloudRequest("DELETE", "$files/$mine"), missingOK = true)
            throw CloudError.Conflict()
        }
    }

    override suspend fun delete() {
        for (f in list()) send(CloudRequest("DELETE", "$files/${f.id}"), missingOK = true)
    }

    // MARK: İstekler
    private class Entry(val id: String, val hash: String?, val created: String)

    /** Solfado'nun dosyaları, en eski önde (birden çoksa hep aynısı seçilir) */
    private suspend fun list(): List<Entry> {
        val r = send(CloudRequest("GET", "$files?spaces=appDataFolder&pageSize=100&fields=files(id,name,md5Checksum,createdTime)"))
        val a = r.json["files"]?.array ?: throw CloudError.Failed()
        return a.mapNotNull { f ->
            val id = f["id"]?.string
            if (id == null || f["name"]?.string != fileName) null else Entry(id, f["md5Checksum"]?.string, f["createdTime"]?.string ?: "")
        }.sortedWith(compareBy({ it.created }, { it.id }))
    }

    private suspend fun create(body: ByteArray): String {
        val mark = "solfado-parca"
        val meta = JSON.obj("name" to JSON.of(fileName), "parents" to JSON.Arr(listOf(JSON.of("appDataFolder")))).serialized
        val head = "--$mark\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$mark\r\nContent-Type: application/json\r\n\r\n"
        val data = head.toByteArray(Charsets.UTF_8) + body + "\r\n--$mark--\r\n".toByteArray(Charsets.UTF_8)
        val r = send(
            CloudRequest("POST", "$upload?uploadType=multipart&fields=id", mapOf("Content-Type" to "multipart/related; boundary=$mark"), data),
        )
        return r.json["id"]?.string ?: throw CloudError.Failed()
    }

    private suspend fun send(request: CloudRequest, missingOK: Boolean = false): CloudResponse {
        for (fresh in listOf(false, true)) {
            val token = tokens.accessToken(fresh)
            val res = http(CloudRequest(request.method, request.url, request.headers + ("Authorization" to "Bearer $token"), request.body))
            when (res.status) {
                in 200..299 -> return res
                401 -> continue
                // Okuma ile yazma arasında dosya silinmiş
                404 -> if (missingOK) return res else throw CloudError.Conflict()
                409, 412 -> throw CloudError.Conflict()
                403 -> throw forbidden(res.json)
                408, 429 -> throw CloudError.Offline()
                else -> throw if (res.status >= 500) CloudError.Offline() else CloudError.Failed()
            }
        }
        throw CloudError.Denied()
    }
}

/** Buluttaki dosyanın içi. Bozuksa ya da daha yeni bir biçimdeyse hata: üzerine yazılmaz. */
internal fun SyncDocument.Companion.cloud(data: ByteArray): SyncDocument {
    val j = runCatching { JSON.parse(data) }.getOrNull()
    val f = j?.get("format")?.int
    if (j == null || f == null || f > format) throw CloudError.Failed()
    return from(j)
}

/**
 * Google'daki izin geri alınır (hesap silme). Zaten geri alınmışsa da başarılı sayılır. iOS karşılığı
 * App/GoogleSession.swift `revoke`; Android'de belirteçleri Google Play hizmetleri tuttuğu için oturum sınıfı yok.
 */
object GoogleAccess {
    suspend fun revoke(token: String, http: CloudHTTP) {
        val body = "token=" + java.net.URLEncoder.encode(token, "UTF-8")
        val r = http(
            CloudRequest(
                "POST", "https://oauth2.googleapis.com/revoke", mapOf("Content-Type" to "application/x-www-form-urlencoded"),
                body.toByteArray(Charsets.UTF_8),
            ),
        )
        if (r.status != 200 && r.status != 400) throw CloudError.Offline()
    }
}
