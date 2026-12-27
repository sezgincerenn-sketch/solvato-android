// Hesap akışı baştan sona (veri-kullanici-hesabinda.md), sahte Google Drive ve eski sunucuyla: giriş, izin verilmemesi,
// ikinci cihaz, çıkış, hesap silme, başka cihazda silme, eski sunucu hesabından geçiş ve geçişin yarıda kalması. Gerçek
// AccountService koşar; Google penceresi ve ağ sahte.
package com.solvato.app

import android.content.Context
import com.solvato.app.account.AccountError
import com.solvato.app.account.AccountService
import com.solvato.app.account.GoogleGate
import com.solvato.app.account.SessionBox
import com.solvato.core.AccountProvider
import com.solvato.core.AccountRecord
import com.solvato.core.AccountText
import com.solvato.core.AppModel
import com.solvato.core.CloudError
import com.solvato.core.CloudRequest
import com.solvato.core.CloudResponse
import com.solvato.core.JSON
import com.solvato.core.MemoryStore
import com.solvato.core.Persistence
import com.solvato.core.Sync
import com.solvato.core.SyncState
import com.solvato.core.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class HesapAkisiTest {
    /** Drive (tek dosya), Google izni ve eski sunucu */
    private class World {
        var file: ByteArray? = null
        var rev = 0
        var allowed = false
        var offline = false
        var full = false
        var serverDoc: String? = null
        val log = mutableListOf<String>()

        fun handle(r: CloudRequest): CloudResponse {
            if (offline) throw CloudError.Offline()
            val url = r.url.substringBefore("?")
            log += r.method + " " + url
            fun ok(s: String) = CloudResponse(200, s.toByteArray())
            if (url.contains("workers.dev")) {
                assertEquals("Bearer oturum", r.headers["Authorization"])
                val doc = serverDoc ?: return CloudResponse(401)
                if (r.method == "DELETE") serverDoc = null
                return ok("""{"version":3,"doc":$doc}""")
            }
            if (url.endsWith("/revoke")) {
                allowed = false
                return ok("{}")
            }
            if (r.headers["Authorization"] != "Bearer A" || !allowed) return CloudResponse(401)
            if (full && r.method != "GET") {
                return CloudResponse(403, """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}""".toByteArray())
            }
            return when {
                r.method == "GET" && url.endsWith("/files") ->
                    ok(if (file == null) """{"files":[]}""" else """{"files":[{"id":"f","name":"solfado-ilerleme.json","md5Checksum":"$rev","createdTime":"1"}]}""")
                r.method == "GET" -> CloudResponse(200, file!!)
                r.method == "DELETE" -> CloudResponse(204).also { file = null }
                else -> {
                    val text = r.body!!.toString(Charsets.UTF_8)
                    file = (if (r.method == "POST") text.split("\r\n")[7] else text).toByteArray()
                    rev += 1
                    ok("""{"id":"f"}""")
                }
            }
        }
    }

    private class Phone(val w: World, saved: (AppModel) -> Unit = {}) {
        var session: String? = null
        /** Google penceresinde ne olacak: izin, ret, vazgeçme */
        var answer: Exception? = null
        val model = AppModel(Persistence(MemoryStore())).also(saved)
        private val google = object : GoogleGate {
            override suspend fun signIn(activity: Context): String? {
                answer?.let { throw it }
                w.allowed = true
                return "Ayşe"
            }
            override suspend fun accessToken(fresh: Boolean): String {
                if (w.offline) throw CloudError.Offline()
                if (!w.allowed) throw CloudError.Denied()
                return "A"
            }
            override suspend fun forget() = Unit
        }
        private val box = object : SessionBox {
            override fun read() = session
            override fun write(token: String?) { session = token }
        }
        val service = AccountService(box, google, { w.handle(it) }, enabled = true)
        val xp get() = model.stats.totalPoints
        fun play(n: Int) { model.stats = model.stats.copy().also { it.totalPoints += n } }
        fun signIn() = wait { service.signIn(RuntimeEnvironment.getApplication()) }
        fun create(o: AccountService.Outcome) = wait { service.create((o as AccountService.Outcome.NeedsAge).pending) }
        fun sync() = wait { service.sync() }
    }

    /** Oturumu yeni açılmış, hesaplı telefon */
    private fun joined(w: World, xp: Int): Phone = Phone(w).also {
        it.service.attach(it.model)
        it.play(xp)
        assertEquals(AccountService.Outcome.Created, it.create(it.signIn()))
    }

    @Test fun izinVerilmezse() {
        val p = Phone(World())
        p.service.attach(p.model)
        p.play(10)
        p.answer = CloudError.Denied()
        assertEquals(AccountService.Outcome.DriveDenied, p.signIn())
        p.answer = AccountError.Cancelled
        assertEquals(AccountService.Outcome.Cancelled, p.signIn())
        assertFalse(p.service.isSignedIn)
        assertEquals(10, p.xp)
    }

    @Test fun ikiCihazVeCikis() {
        val w = World()
        val a = joined(w, 10)
        assertEquals("Ayşe", a.service.takeSuggestedName())
        assertEquals(SyncStatus.synced, a.service.status)
        // İkinci cihaz: hesaptaki gelir, misafir ilerlemesi silinir, yaş sorulmaz
        val b = Phone(w)
        b.service.attach(b.model)
        b.play(99)
        assertEquals(AccountService.Outcome.SignedIn, b.signIn())
        assertEquals(10, b.xp)
        b.play(5)
        b.sync()
        a.sync()
        assertEquals(listOf(15, 15), listOf(a.xp, b.xp))
        // Çevrimdışıyken gönderilmemiş ilerleme varken çıkılmaz
        w.offline = true
        b.play(1)
        assertEquals(AccountText.signOutBlocked(SyncStatus.offline), wait { b.service.signOut() })
        assertEquals(16, b.xp)
        assertTrue(b.service.problem!!.startsWith("Son eşitleme:"))
        w.offline = false
        assertNull(wait { b.service.signOut() })
        assertEquals(0, b.xp)
        assertTrue(b.model.showOnboarding)
        assertNotNull(w.file)
        a.sync()
        assertEquals(16, a.xp)
        assertFalse("sunucumuza hiçbir istek yok", w.log.any { it.contains("workers.dev") })
    }

    @Test fun driveDolu() {
        val w = World()
        val a = joined(w, 10)
        w.full = true
        a.play(5)
        a.sync()
        assertEquals(SyncStatus.full, a.service.status)
        assertEquals("Google Drive'ında yer yok, ilerlemen yalnız bu cihazda.", a.service.problem)
        assertEquals(15, a.xp)
        w.full = false
        a.sync()
        assertNull(a.service.problem)
    }

    @Test fun hesapSilme() {
        val w = World()
        val a = joined(w, 10)
        val b = Phone(w)
        b.service.attach(b.model)
        b.signIn()
        w.offline = true
        assertEquals(AccountText.deleteFailed, wait { a.service.deleteAccount() })
        assertEquals(10, a.xp)
        w.offline = false
        assertNull(wait { a.service.deleteAccount() })
        assertNull(w.file)
        assertTrue(w.log.last().endsWith("/revoke"))
        assertEquals(0, a.xp)
        assertTrue(a.model.showOnboarding)
        // Öteki cihaz Misafir olur, ilerlemesi kalır, geri yazılmaz
        b.sync()
        assertFalse(b.service.isSignedIn)
        assertEquals(10, b.xp)
        assertNull(w.file)
    }

    /** Eski sürümün hesabı: sunucuda belge, telefonda eski biçim kayıt */
    private fun old(w: World, session: String? = "oturum"): Phone {
        val p = Phone(w) { m ->
            m.stats = m.stats.copy().also { it.totalPoints = 40 }
            val r = Sync.merge(m.syncLocal, SyncState("eski"), null, 1)
            m.persistence.save(r.state)
            m.persistence.save(AccountRecord(AccountProvider.google, cloud = false))
            w.serverDoc = r.upload.json.serialized
        }
        p.session = session
        p.service.attach(p.model)
        idle()
        return p
    }

    @Test fun gecis() {
        val w = World()
        val p = old(w)
        assertTrue("izin sorulur", p.service.askMove)
        assertNotNull(w.serverDoc)
        p.service.allowMove(RuntimeEnvironment.getApplication())
        idle()
        assertFalse(p.service.askMove)
        assertTrue(p.service.record!!.cloud)
        assertEquals(40, p.xp)
        assertTrue(JSON.parse(w.file!!)["devices"]!!["eski"] != null)
        assertNull("sunucudaki silindi", w.serverDoc)
        assertTrue("DELETE https://solvato.solfado.workers.dev/account/moved" in w.log)
        assertNull(p.session)
    }

    @Test fun gecisteDriveDoluysaSunucudakiKalir() {
        val w = World()
        w.full = true
        val p = old(w)
        p.service.allowMove(RuntimeEnvironment.getApplication())
        idle()
        assertEquals(SyncStatus.full, p.service.status)
        assertNotNull(w.serverDoc)
        assertEquals("oturum", p.session)
        w.full = false
        p.sync()
        assertTrue(p.service.record!!.cloud)
        assertNull(w.serverDoc)
        assertEquals(40, p.xp)
    }

    /** "Şimdi değil" ve Google penceresinde İptal: hesap açık, ilerleme telefonda; hemen yeniden sorulmaz */
    @Test fun gecisErtelenirse() {
        for (cancelInGoogle in listOf(false, true)) {
            val w = World()
            val p = old(w)
            if (cancelInGoogle) {
                p.answer = AccountError.Cancelled
                p.service.allowMove(RuntimeEnvironment.getApplication())
                idle()
                p.answer = null
            } else {
                p.service.postponeMove()
            }
            p.play(5)
            p.sync()
            assertFalse(p.service.askMove)
            assertTrue(p.service.isSignedIn)
            assertEquals(SyncStatus.needsMove, p.service.status)
            assertEquals(45, p.xp)
            assertNotNull("sunucudaki durur", w.serverDoc)
            assertEquals(AccountText.signOutBlocked(SyncStatus.needsMove), wait { p.service.signOut() })
            // Üç gün geçmişse yeniden sorulur
            p.model.persistence.save(p.service.record!!.copy(moveAskedAt = 1))
            val again = AccountService(null, null, enabled = true)
            again.attach(p.model)
            assertTrue(again.record!!.asksMove(System.currentTimeMillis()))
            // Ayarlar'daki satırdan izin verince taşınır
            p.service.openMove()
            p.service.allowMove(RuntimeEnvironment.getApplication())
            idle()
            assertTrue(p.service.record!!.cloud)
            assertEquals(45, p.xp)
            assertNull(w.serverDoc)
        }
    }

    @Test fun altmisGunSonra() {
        val w = World()
        val p = old(w)
        w.serverDoc = null
        p.service.allowMove(RuntimeEnvironment.getApplication())
        idle()
        assertTrue(p.service.record!!.cloud)
        assertEquals(40, p.xp)
        assertNotNull(w.file)
    }

    private companion object {
        fun idle() = shadowOf(Looper.getMainLooper()).idleFor(5, TimeUnit.SECONDS)
        fun <T> wait(f: suspend () -> T): T {
            val d = CoroutineScope(Dispatchers.Main.immediate).async { f() }
            idle()
            check(d.isCompleted) { "bitmedi" }
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            return d.getCompleted()
        }
    }
}
