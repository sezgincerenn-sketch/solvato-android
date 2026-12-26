// Ayarlar › Yardım ve destek ekranının metinleri: kısa sık sorulan sorular (kullanici-testi-revize.md madde 10). iOS
// karşılığı App/HelpContent.swift; metinler harfi harfine aynı.
package com.solvato.core

data class HelpItem(val question: String, val answer: String)

object HelpContent {
    const val title = "Yardım ve destek"

    // Bize yaz (e-posta uygulamasını açar)
    val contactTitle get() = SupportContent.title
    val contactNote get() = SupportContent.intro

    val items: List<HelpItem> = listOf(
        HelpItem(
            "Günlük hedef ve seri nasıl işler?",
            "Günlük hedefin, bir günde çözmek istediğin soru sayısı (10, 20 ya da 30). Hedefini tamamladığın her gün serin 1 artar; bir gün atlarsan seri yeniden başlar. Hedefini Ayarlar › Günlük hedef'ten değiştirebilirsin.",
        ),
        HelpItem(
            "Seviyem nasıl yükselir?",
            "Üç seviye var: Başlangıç, Orta ve İleri. Bulunduğun seviyede son ${Progress.levelNeed} sorunun en az %${(Progress.levelAcc * 100).toInt()}'ini doğru cevaplayınca bir üst seviye açılır. Seviyeni Ayarlar › Seviye'den kendin de seçebilirsin. Kazandığın XP ise ünvanını yükseltir.",
        ),
        HelpItem(
            "Öğretmen kodu nedir, nasıl kullanılır?",
            "Öğretmenin senin için konuları, seviyeyi, günlük hedefi ve notaları seçip bir kod hazırlar. Kodu Profil › Öğretmen kodu bölümüne yapıştırınca çalışman öğretmeninin seçtiği gibi ayarlanır. Öğretmensen aynı bölümden öğrencin için kod hazırlayabilirsin.",
        ),
        HelpItem(
            "Haftalık raporu öğretmenime nasıl gönderirim?",
            "Profil'in altındaki \"Haftalık raporu öğretmenine gönder\" düğmesine dokun (İlerleme'nin sağ üstündeki paylaş düğmesi de aynı raporu açar). Açılan menüden WhatsApp, Mesajlar ya da Mail'i seçip öğretmenine gönder.",
        ),
        HelpItem(
            "Ana ekrana widget nasıl eklenir?",
            "Ana ekranda boş bir yere basılı tut, sol üstteki \"Düzenle\"ye, sonra \"Widget ekle\"ye dokun. Listeden \"Solfado\"yu seç ve küçük ya da orta boyu ekle. Widget bugünkü hedefini, serini ve bu haftayı gösterir; akşam hedefin eksikse seni uyarır.",
        ),
        HelpItem(
            "Ses gelmiyor, ne yapmalıyım?",
            "Ayarlar › Ses açık mı, bak. Solfado telefonun sessiz anahtarı açıkken de çalar; ses yine gelmiyorsa telefonun ses düzeyini yükselt.",
        ),
        HelpItem(
            "Verilerim nerede, silinir mi?",
            "Misafirken ilerlemen ve ayarların yalnız bu telefonda saklanır; uygulamayı silersen onlar da silinir. Hesap açarsan kendi Google hesabında ya da iCloud'unda saklanır, biz göremeyiz. Hepsini silmek için Ayarlar › Hesap › Hesabı sil; baştan başlamak için Ayarlar › İlerlemeyi sıfırla.",
        ),
    )
}
