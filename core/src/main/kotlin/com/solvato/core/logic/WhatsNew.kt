// "Solfado'da yenilikler" (yenilikler.md): güncellemeden sonra Ana sayfada bir kez, alttan açılır; sayfaları, metinleri ve
// "görüldü" kaydı (`solvato_whatsNew`). Ne zaman görüneceği AppModel.whatsNewVisible'da, çizim ui/WhatsNewSheet'da.
// Kayıt cihaza özel: eşitlemeye girmez, çıkışta silinmez. iOS karşılığı Logic/WhatsNew.swift.
package com.solvato.core

/** Yeniliğin açtığı yer; sayfadaki çizim de buna göre */
enum class WhatsNewTarget {
    /** Öğren › Kelimelerle ritim */
    rhythm,
    /** Öğren › Beşliler çemberi */
    fifths,
    /** Oyunlar › Arkadaşına meydan oku */
    challenge,
}

data class WhatsNewItem(val target: WhatsNewTarget, val title: String, val text: String)

object WhatsNew {
    const val storageKey = "solvato_whatsNew"
    /** Yeniliklerin sayısı (baskısı). Yalnız gerçekten yeni bir şey gelince değişir (hata düzeltmesinde değişmez);
     *  değişince pencere herkese bir kez daha çıkar. */
    const val edition = "2027-01"

    const val title = "Solfado'da yenilikler"
    /** En fazla üç yenilik */
    val items = listOf(
        WhatsNewItem(WhatsNewTarget.rhythm, "Kelimelerle ritim", "Ritimleri Ankara, Tatvan, Terazi diye heceleyerek öğren."),
        WhatsNewItem(WhatsNewTarget.fifths, "Beşliler çemberi", "Tonları çember üzerinde gör."),
        WhatsNewItem(WhatsNewTarget.challenge, "Bağlantıyla meydan oku", "Arkadaşın dokunsun, aynı soruları çözsün."),
    )
    const val next = "Sıradaki"
    const val close = "Kapat"
    const val tryIt = "Dene"

    fun isLast(page: Int): Boolean = page >= items.size - 1
    /** Soldaki düğme: sonraki sayfa, son sayfada "Kapat" */
    fun leftTitle(page: Int): String = if (isLast(page)) close else next
    /** TalkBack: noktalar ve "Dene" */
    fun position(page: Int): String = "${items.size} yenilikten ${page + 1}."
    fun tryLabel(item: WhatsNewItem): String = "$tryIt: ${item.title}"

    // Çizimlerin örnekleri
    /** Kelimelerle ritim: cümlede geçen üç kelime */
    val samplePatterns = listOf("Ankara", "Tatvan", "Terazi").mapNotNull { c -> CityRhythm.patterns.firstOrNull { it.city == c } }
    /** Meydan okuma: paylaşılan mesajın kalıbı (bağlantısız) */
    val sampleMessage = GameScreens.shareText("Meydan okuma", GameCategory.all, 8, 42, "🟩🟩🟥🟩🟩🟩🟩🟥🟩🟩")

    /**
     * Açılışta pencere beklesin mi: bu baskı görülmemişse. Google hesabının taşınması bu açılışta sorulacaksa iki
     * pencere üst üste gelmesin diye sonraki açılışa kalır.
     */
    fun pending(seen: String?, account: AccountRecord?, nowMs: Long): Boolean {
        if (seen == edition) return false
        return !(account != null && account.provider == AccountProvider.google && account.asksMove(nowMs))
    }
}

// Yenilikler (solvato_whatsNew; yenilikler.md): görülen son baskı
fun Persistence.whatsNewSeen(): String? = store.read(WhatsNew.storageKey)
fun Persistence.markWhatsNewSeen() = store.write(WhatsNew.storageKey, WhatsNew.edition)
