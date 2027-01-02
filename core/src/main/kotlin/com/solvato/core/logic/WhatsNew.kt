// "Solfado'da yenilikler" penceresi (yenilikler.md): güncellemeden sonra Ana sayfada bir kez; içeriği, metinleri ve
// "görüldü" kaydı (`solvato_whatsNew`). Ne zaman görüneceği AppModel.whatsNewVisible'da, çizim ui/WhatsNewDialog'da.
// Kayıt cihaza özel: eşitlemeye girmez, çıkışta silinmez. iOS karşılığı Logic/WhatsNew.swift.
package com.solvato.core

data class WhatsNewItem(val emoji: String, val title: String, val text: String)

object WhatsNew {
    const val storageKey = "solvato_whatsNew"
    /** Yeniliklerin sayısı (baskısı). Yalnız gerçekten yeni bir şey gelince değişir (hata düzeltmesinde değişmez);
     *  değişince pencere herkese bir kez daha çıkar. */
    const val edition = "2027-01"

    const val title = "Solfado'da yenilikler"
    /** En fazla üç yenilik */
    val items = listOf(
        WhatsNewItem("🎵", "Kelimelerle ritim", "Ritimleri Ankara, Tatvan, Terazi diye heceleyerek öğren."),
        WhatsNewItem("⭕", "Beşliler çemberi", "Tonları çember üzerinde gör."),
        WhatsNewItem("🔗", "Bağlantıyla meydan oku", "Arkadaşın dokunsun, aynı soruları çözsün."),
    )
    const val close = "Kapat"
    const val tryIt = "Dene"
    /** "Dene"nin açtığı ders (Öğren'deki kimliği) */
    const val lessonId = "rhythm-cities"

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
