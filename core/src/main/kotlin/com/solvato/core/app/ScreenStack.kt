// Ekranlar arası gezinme kuralları (web App.tsx setView / replaceView / goBack). iOS karşılığı App/ScreenStack.swift.
// Basit bir yığın: sekmeler (Ana sayfa, İlerleme, Öğren, Profil) yığını sıfırlar; alt ekranlar üstüne eklenir; geri bir
// önceki ekrana döner. Sonuç ekranları yığına girmez. Android'de sistem geri tuşu da bu kurallarla çalışır (android.md).
package com.solvato.core

enum class AppView(val rawValue: String) {
    home("home"), dashboard("dashboard"), study("study"),
    quiz("quiz"), result("result"), chordquiz("chordquiz"), rhythmtap("rhythmtap"), settings("settings"), duel("duel"),
    games("games"),
    gameDaily("game-daily"),
    gameChallenge("game-challenge"),
    gameresult("gameresult"), profile("profile"), lesson("lesson"), teacher("teacher"), privacy("privacy"), licenses("licenses"),
    /** Ayarlar › Yardım ve destek */
    help("help"),
    /** Ayarlar › Çalışılacak notalar */
    notes("notes"),
    /** Ayarlar › Yardım ve destek › Bize yaz */
    contact("contact");

    val isTab: Boolean get() = this == home || this == dashboard || this == study || this == profile

    /** Telefonda yan çevrilebilen ekranlar (G-02) */
    val allowsLandscape: Boolean get() = this == quiz || this == chordquiz

    /** Ekranda geçen süre toplam çalışma süresine sayılır: turlar, akor turu, Ritmi Tut, düello ve dersler */
    val countsStudyTime: Boolean get() = this in setOf(quiz, chordquiz, rhythmtap, duel, lesson)

    /** Kenardan kaydırınca (Android: geri hareketi) bir önceki ekrana dönülen ekranlar; turlarda çıkış onayı açılır */
    val swipesBack: Boolean
        get() = this in setOf(settings, notes, result, games, gameDaily, gameChallenge, gameresult, lesson, teacher, privacy, licenses, help, contact)

    /** Gezinme çubuğu olmayan, sekmelerin üstünde tam ekran açılan ekranlar: turlar ve tur sonucu */
    val isFullScreen: Boolean get() = this == quiz || this == chordquiz || this == rhythmtap || this == result

    /** Gezinme çubuğundaki başlık; sonraki ekranın geri düğmesi de bu adı taşır ("‹ Profil") */
    val title: String
        get() = when (this) {
            home -> "Ana sayfa"
            dashboard -> "İlerleme"
            study -> "Öğren"
            profile -> "Profil"
            settings -> "Ayarlar"
            notes -> "Çalışılacak notalar"
            games -> "Oyunlar"
            gameDaily -> "Günün meydan okuması"
            gameChallenge -> "Arkadaşına meydan oku"
            gameresult -> ""
            duel -> "Akor düellosu"
            quiz -> "Soru"
            chordquiz -> "Akor"
            rhythmtap -> "Ritmi Tut"
            result -> "Tur sonucu"
            lesson -> "Ders"
            teacher -> "Öğretmen kodu"
            privacy -> "Gizlilik"
            licenses -> "Lisanslar"
            help -> HelpContent.title
            contact -> SupportContent.title
        }

    /** Kendi çıkış onayı olan tur ekranları: geri hareketi onayı açar (R34) */
    val confirmsExit: Boolean get() = this == quiz || this == chordquiz || this == rhythmtap || this == duel

    companion object {
        fun from(raw: String?): AppView? = entries.firstOrNull { it.rawValue == raw }
    }
}

data class ScreenStack(private var currentView: AppView = AppView.home, private val items: MutableList<AppView> = mutableListOf()) {
    val current: AppView get() = currentView
    val stack: List<AppView> get() = items.toList()

    fun copy(): ScreenStack = ScreenStack(currentView, items.toMutableList())

    /** Yeni ekrana git. Sekme yığını sıfırlar; sonuç ekranından gidilirse sonuç yığına girmez. */
    fun go(v: AppView) {
        if (v.isTab) items.clear()
        else if (currentView != AppView.result && currentView != AppView.gameresult && currentView != v) items.add(currentView)
        currentView = v
    }

    /** Bulunulan ekranın yerine geç (tur → sonuç) */
    fun replace(v: AppView) {
        currentView = v
    }

    /** Geri dönülecek ekran (kaydırırken altta görünen) */
    val backTarget: AppView get() = items.lastOrNull() ?: AppView.home

    /** Bir önceki ekrana dön; dönülen ekranı verir (kaydırma konumu geri yüklenir) */
    fun back(): AppView {
        currentView = if (items.isEmpty()) AppView.home else items.removeAt(items.size - 1)
        return currentView
    }

    /** Yığının ait olduğu sekme (alt menüde seçili olan): yığının dibindeki sekme, yoksa bulunulan sekme */
    val rootTab: AppView
        get() {
            if (currentView.isTab) return currentView
            val first = items.firstOrNull()
            if (first != null && first.isTab) return first
            return AppView.home
        }

    /** Sekmenin gezinme yığınında sekmenin üstüne açılmış alt ekranlar, alttan üste (turlar ve tur sonucu girmez) */
    val navPath: List<AppView> get() = (items.drop(1) + currentView).filter { !it.isTab && !it.isFullScreen }

    /** Kenardan kaydırma şu an geri götürür mü (açılış, tanıtım ya da kutlama açıkken hayır) */
    fun canSwipeBack(overlayOpen: Boolean): Boolean = !overlayOpen && currentView.swipesBack
}
