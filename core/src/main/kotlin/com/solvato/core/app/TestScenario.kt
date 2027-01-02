// UI testleri için senaryo: depolama, tarih ve rastgelelik sabit (iOS ile aynı veri, aynı an). UI testi senaryoyu
// başlatma argümanlarıyla (Intent extra) verir; uygulama gerçek kayıtlara dokunmadan bellekte çalışır.
// iOS karşılığı App/TestScenario.swift.
package com.solvato.core

import java.time.Instant
import java.time.ZoneId

class TestScenario private constructor(
    val store: Map<String, String>,
    val now: Date,
    val seed: UInt,
    val splash: Boolean,
    val revealAnswers: Boolean,
    val whatsNew: Boolean,
) {
    /** Senaryonun uygulama durumu: bellekte depo, İstanbul saatiyle sabit an, tohumlu rastgelelik */
    fun makeModel(): AppModel {
        val clock = DayClock(ZoneId.of("Europe/Istanbul"))
        val n = now
        val m = AppModel(Persistence(MemoryStore(store)), seededRandom(seed)) { Now(n, clock) }
        m.showSplash = splash
        m.revealAnswers = revealAnswers
        // Puan ver penceresi testlerde ve ekran görüntüsü alımında çıkmaz (puan-ver.md)
        m.reviewAskEnabled = false
        m.whatsNewPending = whatsNew
        return m
    }

    companion object {
        /** Argümanlar: SOLVATO_SENARYO_STORE (anahtar → metin JSON), SOLVATO_SENARYO_SIMDI (ISO 8601),
         *  SOLVATO_SENARYO_TOHUM, SOLVATO_SENARYO_ACILIS ("1": açılış animasyonu gösterilsin) */
        const val storeKey = "SOLVATO_SENARYO_STORE"
        const val nowKey = "SOLVATO_SENARYO_SIMDI"
        const val seedKey = "SOLVATO_SENARYO_TOHUM"
        const val splashKey = "SOLVATO_SENARYO_ACILIS"
        /** "1": soru ekranında doğru tuş ve şık test kimliğiyle işaretlenir (mağaza görselleri; kullanıcıya görünmez) */
        const val answersKey = "SOLVATO_SENARYO_CEVAP"
        /** "1": "Solfado'da yenilikler" penceresi açılsın (yenilikler.md); verilmezse testlerde çıkmaz */
        const val whatsNewKey = "SOLVATO_SENARYO_YENILIK"

        /** Senaryo yoksa null (normal açılış) */
        fun from(env: Map<String, String>): TestScenario? {
            val raw = env[storeKey] ?: return null
            val o = JSON.parseOrNull(raw)?.obj ?: return null
            val store = LinkedHashMap<String, String>()
            for ((k, v) in o.entries) v.string?.let { store[k] = it }
            val now = env[nowKey]?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: Date.now()
            return TestScenario(
                store, now, env[seedKey]?.toUIntOrNull() ?: 20_261_118u, env[splashKey] == "1", env[answersKey] == "1",
                env[whatsNewKey] == "1",
            )
        }
    }
}
