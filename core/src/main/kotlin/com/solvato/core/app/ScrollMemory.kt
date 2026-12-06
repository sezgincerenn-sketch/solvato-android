// Kaydırma hafızası (web utils/scrollMemory.ts): bir ekrandan ileri gidip geri dönünce ekran kalınan yerden açılır.
// iOS karşılığı App/ScrollMemory.swift. Sekmeye geçmek hafızayı siler. AppModel.go / back çağırır.
package com.solvato.core

class ScrollMemory {
    /** Saklanan konumlar: ekran → kaydırma alanı sırası → üstten uzaklık */
    private var saved: MutableMap<AppView, MutableMap<Int, Double>> = mutableMapOf()
    /** Görünen ekranın o anki konumları */
    private val live: MutableMap<AppView, MutableMap<Int, Double>> = mutableMapOf()
    /** Geri dönülen ekran: açılınca saklanan konum bir kez uygulanır */
    var restoring: AppView? = null
        private set

    /** Kaydırma alanı konumunu bildirir (yalnız o an görünen ekran için anlamlı) */
    fun report(v: AppView, slot: Int, y: Double) {
        live.getOrPut(v) { mutableMapOf() }[slot] = y
    }

    /** İleri gidiliyor (ScreenStack.go'dan önce) */
    internal fun willGo(from: AppView, to: AppView) {
        restoring = null
        if (to.isTab) saved = mutableMapOf()
        else if (from != AppView.result && from != AppView.gameresult && from != to) saved[from] = live[from]?.toMutableMap() ?: mutableMapOf()
        live.remove(to)
    }

    /** Geri dönüldü */
    internal fun didBack(to: AppView) {
        restoring = to
        live.remove(to)
    }

    /**
     * Kaydırma alanı açılınca uygulanacak konum. Geri dönülen ekranda bir kez (sonra unutulur); altta görünen ekranda
     * (şu anki ekran değil) her seferinde. Konum yoksa ya da en üstteyse null.
     */
    fun restore(v: AppView, slot: Int, current: AppView): Double? {
        if (!(restoring == v || current != v)) return null
        val y = saved[v]?.get(slot) ?: return null
        if (y <= 0) return null
        if (current == v) saved[v]?.remove(slot)
        return y
    }
}
