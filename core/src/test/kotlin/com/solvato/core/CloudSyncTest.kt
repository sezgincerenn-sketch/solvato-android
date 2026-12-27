// İlerlemenin kullanıcının Google Drive'ıyla eşitlenmesi (solvato-ios docs/ozellikler/veri-kullanici-hesabinda.md): iki
// cihaz aynı anda yazar, hiçbir tur kaybolmaz ve iki kez sayılmaz; Drive istekleri (sahte Google ile), Drive dolu, izin
// geri alınmış; eski sunucu hesabından geçişin sınır durumları. iOS: CloudSyncTests (iCloud ve belirteç yenileme testleri
// Android'de yok: belirteci Google Play hizmetleri verir).
package com.solvato.core

import java.time.ZoneId
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Testte askıya alan işlev hemen koşar (core'un eşyordam kitaplığı bağımlılığı yok) */
private fun <T> bekle(f: suspend () -> T): T {
    var out: Result<T>? = null
    f.startCoroutine(Continuation(EmptyCoroutineContext) { out = it })
    return out!!.getOrThrow()
}

class CloudSyncTest {
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))
    private val nowMs = { 1_800_000_000_000L }

    private fun device(id: String, xp: Int = 0): AppModel {
        val t = clock.date(2026, 12, 26).plusSeconds(36000)
        val c = clock
        val m = AppModel(Persistence(MemoryStore()), seededRandom(3u)) { Now(t, c) }
        m.persistence.save(SyncState(id))
        play(m, xp)
        return m
    }
    private fun play(m: AppModel, xp: Int) {
        m.stats = m.stats.copy().also { it.totalPoints += xp }
    }
    private fun xp(m: AppModel) = m.stats.totalPoints
    private suspend fun sync(c: CloudStore, m: AppModel) = CloudSync.sync(c, ModelHost(m), nowMs)
    private suspend fun migrate(c: CloudStore, m: AppModel, s: ServerCopy) = CloudSync.migrate(c, ModelHost(m), s, nowMs)
    private fun assertThrows(e: KClass<out CloudError>, f: suspend () -> Unit) { assertFailsWith(e) { bekle(f) } }

    /** Bellekte bulut; `beforeWrite` ile okuma ve yazma arasına başka cihaz girer */
    private class Cloud : CloudStore {
        var doc: SyncDocument? = null
        var rev = 0
        var error: CloudError? = null
        var writes = 0
        var lose = false
        var beforeWrite: (suspend () -> Unit)? = null
        private fun now() = if (doc == null) null else "$rev"
        override suspend fun read() = CloudFile(doc?.copy(), if (doc == null) null else "f", now())
        override suspend fun write(doc: SyncDocument, over: CloudFile) {
            beforeWrite?.let {
                beforeWrite = null
                it()
            }
            error?.let { throw it }
            if (over.revision != now()) throw CloudError.Conflict()
            writes += 1
            if (lose) return
            this.doc = doc.copy()
            rev += 1
        }
        override suspend fun delete() { doc = null }
    }

    // Çakışma
    @Test fun twoDevicesWriteAtOnce() = bekle {
        val cloud = Cloud()
        val a = device("a", 100)
        val b = device("b", 40)
        cloud.beforeWrite = { sync(cloud, b) }
        sync(cloud, a)
        assertEquals(140, xp(a))
        sync(cloud, b)
        assertEquals(140, xp(b), "hiçbir tur kaybolmadı")
        val n = cloud.writes
        for (m in listOf(a, b, a)) sync(cloud, m)
        assertEquals(listOf(140, 140), listOf(xp(a), xp(b)), "hiçbiri iki kez sayılmadı")
        assertEquals(n, cloud.writes, "değişiklik yokken yazılmaz")
    }

    @Test fun givesUpAfterThreeConflicts() {
        val cloud = Cloud()
        val a = device("a", 10)
        cloud.error = CloudError.Conflict()
        assertThrows(CloudError.Offline::class) { sync(cloud, a) }
        assertEquals(10, xp(a))
        assertNull(cloud.doc)
    }

    /** Yazılırken telefonda biten tur kaybolmaz */
    @Test fun roundFinishedWhileWriting() = bekle {
        val cloud = Cloud()
        val a = device("a", 10)
        cloud.beforeWrite = { play(a, 5) }
        sync(cloud, a)
        assertEquals(15, xp(a))
        assertEquals(15, cloud.doc?.devices?.get("a")?.totalPoints)
    }

    @Test fun missingFile() {
        val cloud = Cloud()
        val a = device("a", 10)
        bekle { sync(cloud, a) }
        cloud.doc = null
        assertThrows(CloudError.Gone::class) { sync(cloud, a) }
        assertNull(cloud.doc, "silinen ilerleme geri yazılmaz")
    }

    // Geçiş
    /** Eski sunucuda iki cihazın belgesi: telefon 100 + tablet 40; ikisi de eşitlenmiş */
    private fun oldAccount(): Triple<AppModel, AppModel, SyncDocument> {
        val phone = device("phone", 100)
        val pad = device("pad", 40)
        var doc: SyncDocument? = null
        for (m in listOf(phone, pad, phone)) {
            val r = Sync.merge(m.syncLocal, m.persistence.loadSyncState()!!, doc, 1)
            m.applySynced(r.local)
            m.persistence.save(r.state)
            doc = r.upload
        }
        return Triple(phone, pad, doc!!)
    }

    @Test fun migrationBothDevices() = bekle {
        val (phone, pad, doc) = oldAccount()
        val cloud = Cloud()
        play(phone, 5)
        play(pad, 3)
        migrate(cloud, phone, ServerCopy.Document(doc))
        assertEquals(145, xp(phone))
        // İkinci cihaz: sunucuda hesap kalmamış, gönderilmemiş 3 XP'si var
        migrate(cloud, pad, ServerCopy.Gone)
        assertEquals(148, xp(pad))
        sync(cloud, phone)
        assertEquals(148, xp(phone))
        // Yarıda kalıp yeniden koşarsa iki kez saymaz
        migrate(cloud, phone, ServerCopy.Document(doc))
        assertEquals(148, xp(phone))
    }

    @Test fun migrationAfterSixtyDays() = bekle {
        // Sunucu silinmiş: her iki cihaz da yalnız telefondakiyle geçer
        for (phoneFirst in listOf(true, false)) {
            val (phone, pad, _) = oldAccount()
            val cloud = Cloud()
            play(phone, 5)
            play(pad, 3)
            val order = if (phoneFirst) listOf(phone, pad) else listOf(pad, phone)
            for (m in order) migrate(cloud, m, ServerCopy.Gone)
            for (m in order) sync(cloud, m)
            assertEquals(listOf(148, 148), listOf(xp(phone), xp(pad)))
        }
    }

    @Test fun migrationFailures() {
        val (phone, _, doc) = oldAccount()
        val cloud = Cloud()
        for (e in listOf(CloudError.Full(), CloudError.Offline(), CloudError.Denied())) {
            cloud.error = e
            assertThrows(e::class) { migrate(cloud, phone, ServerCopy.Document(doc)) }
            assertEquals(140, xp(phone))
        }
        // Yazıldı sanılıp geri okunamayan belge: başarı sayılmaz, sunucudaki silinmez
        cloud.error = null
        cloud.lose = true
        assertThrows(CloudError.Offline::class) { migrate(cloud, phone, ServerCopy.Document(doc)) }
        assertNull(cloud.doc)
        assertEquals("/account/moved", AccountAPI.Path.moved)
    }

    /** Eski sürümün hesap kaydı "geçiş bekliyor" diye okunur */
    @Test fun oldRecordNeedsMove() {
        assertFalse(AccountRecord.from(JSON.parse("""{"provider":"google","appleUser":""}"""))!!.cloud)
        val r = AccountRecord(AccountProvider.google)
        assertTrue(r.cloud)
        assertEquals(r, AccountRecord.from(JSON.parse(r.json.serialized)))
    }

    /** "Şimdi değil" diyene üç gün sonra yeniden sorulur; taşınmış hesaba hiç sorulmaz */
    @Test fun asksMoveAgain() {
        val day = 24L * 3600 * 1000
        assertTrue(AccountRecord(AccountProvider.google, cloud = false).asksMove(day))
        val r = AccountRecord(AccountProvider.google, cloud = false, moveAskedAt = day)
        assertFalse(r.asksMove(day * 4 - 1))
        assertTrue(r.asksMove(day * 4))
        assertEquals(r, AccountRecord.from(JSON.parse(r.json.serialized)))
        assertFalse(r.copy(cloud = true).asksMove(day * 9))
    }

    // Drive (sahte Google)
    private class FakeGoogle {
        class File(val id: String, var body: ByteArray, val created: Int)
        val files = mutableListOf<File>()
        val log = mutableListOf<CloudRequest>()
        var fail: CloudResponse? = null
        var afterCreate: (() -> Unit)? = null
        private var n = 0
        fun add(body: ByteArray, created: Int? = null): String {
            n += 1
            files += File("dosya$n", body, created ?: n)
            return "dosya$n"
        }
        fun ok(text: String) = CloudResponse(200, text.toByteArray())
        fun handle(r: CloudRequest): CloudResponse {
            log += r
            if (r.headers["Authorization"] != "Bearer A1") return CloudResponse(401)
            fail?.let { if (r.method != "GET") return it }
            val id = r.url.substringBefore("?").substringAfterLast("/")
            val f = files.firstOrNull { it.id == id }
            return when {
                r.method == "GET" && id == "files" -> ok(
                    files.joinToString(",", """{"files":[""", "]}") {
                        """{"id":"${it.id}","name":"solfado-ilerleme.json","md5Checksum":"${it.body.contentHashCode()}","createdTime":"2026-12-${10 + it.created}"}"""
                    },
                )
                r.method == "POST" -> {
                    val new = add(r.body!!.toString(Charsets.UTF_8).split("\r\n")[7].toByteArray())
                    afterCreate?.invoke()
                    afterCreate = null
                    ok("""{"id":"$new"}""")
                }
                f == null -> CloudResponse(404)
                r.method == "GET" -> CloudResponse(200, f.body)
                r.method == "PATCH" -> {
                    f.body = r.body!!
                    ok("{}")
                }
                else -> {
                    files.remove(f)
                    CloudResponse(204)
                }
            }
        }
    }
    private var freshTokens = 0
    private fun drive(g: FakeGoogle) = DriveStore({ g.handle(it) }) { fresh ->
        if (fresh) freshTokens += 1
        if (fresh) "A1" else "eski"
    }

    @Test fun driveRoundTrip() {
        val g = FakeGoogle()
        val store = drive(g)
        val a = device("a", 10)
        val b = device("b", 4)
        bekle { for (m in listOf(a, b, a)) sync(store, m) }
        assertEquals(listOf(14, 14), listOf(xp(a), xp(b)))
        assertEquals(1, g.files.size)
        assertTrue(freshTokens > 0, "eskiyen belirteç yenilenir")
        assertTrue(g.log.all { it.url.startsWith("https://www.googleapis.com/") })
        val post = g.log.first { it.method == "POST" }.body!!.toString(Charsets.UTF_8)
        assertTrue(post.contains("""{"name":"solfado-ilerleme.json","parents":["appDataFolder"]}"""))

        // Okuduktan sonra değişen dosyanın üzerine yazılmaz
        val old = bekle { store.read() }
        play(a, 1)
        bekle { sync(store, a) }
        assertThrows(CloudError.Conflict::class) { store.write(SyncDocument(), old) }

        bekle { store.delete() }
        assertTrue(g.files.isEmpty())
        bekle { store.delete() }
    }

    /** İki cihaz aynı anda ilk dosyayı açarsa tek dosyada birleşirler */
    @Test fun driveTwoFirstFiles() = bekle {
        val g = FakeGoogle()
        val a = device("a", 10)
        val b = device("b", 4)
        val other = Sync.merge(b.syncLocal, b.persistence.loadSyncState()!!, null, 1).upload
        g.afterCreate = { g.add(other.json.serialized.toByteArray(), created = 0) }
        sync(drive(g), a)
        assertEquals(1, g.files.size)
        assertEquals(14, xp(a))
    }

    @Test fun newerFormatNotOverwritten() {
        val g = FakeGoogle()
        g.add("""{"format":2,"devices":{}}""".toByteArray())
        assertThrows(CloudError.Failed::class) { sync(drive(g), device("a", 5)) }
        assertEquals("""{"format":2,"devices":{}}""", g.files.single().body.toString(Charsets.UTF_8))
    }

    @Test fun driveErrors() {
        val g = FakeGoogle()
        val store = drive(g)
        val a = device("a", 10)
        fun body(reason: String) = CloudResponse(403, """{"error":{"code":403,"errors":[{"reason":"$reason"}]}}""".toByteArray())
        for ((r, e) in listOf(
            body("storageQuotaExceeded") to CloudError.Full::class, body("insufficientPermissions") to CloudError.Denied::class,
            body("userRateLimitExceeded") to CloudError.Offline::class, body("accessNotConfigured") to CloudError.Failed::class,
            CloudResponse(503) to CloudError.Offline::class, CloudResponse(401) to CloudError.Denied::class,
        )) {
            g.fail = r
            assertThrows(e) { sync(store, a) }
            assertEquals(10, xp(a), "ilerleme telefonda kalır")
        }
        // Yer açılınca kendiliğinden sürer
        g.fail = null
        bekle { sync(store, a) }
        assertEquals(1, g.files.size)
    }

    @Test fun googleRevoke() {
        var sent: CloudRequest? = null
        var status = 200
        val http: CloudHTTP = { r ->
            sent = r
            CloudResponse(status)
        }
        bekle { GoogleAccess.revoke("A/1", http) }
        assertEquals("https://oauth2.googleapis.com/revoke", sent?.url)
        assertEquals("token=A%2F1", sent?.body?.toString(Charsets.UTF_8))
        status = 400
        bekle { GoogleAccess.revoke("A", http) }
        status = 503
        assertThrows(CloudError.Offline::class) { GoogleAccess.revoke("A", http) }
    }
}
