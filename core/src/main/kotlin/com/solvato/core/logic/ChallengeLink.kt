// Meydan okuma bağlantısı (solvato-ios docs/ozellikler/meydan-okuma-baglantisi.md): paylaşım metninin son satırına giren
// sunucu adresi (`…/m/KOD`, `…/g`) ve uygulamaya gelen App Links bağlantısının çözülmesi. Kod bağlantının içinde;
// uygulama bağlantıyı açarken ağ isteği yapmaz. Açma kuralları AppModel.openChallengeLink'te. iOS karşılığı
// Logic/ChallengeLink.swift.
package com.solvato.core

sealed class ChallengeLink {
    /**
     * `/m/KOD`: arkadaşın meydan okuması. Kod büyük harf, harf/rakam dışı atılmış (tiresiz yazılsa da okunur); boşsa
     * Arkadaşına meydan oku ekranı boş açılır.
     */
    data class Challenge(val code: String) : ChallengeLink()

    /** `/g`: günün meydan okuması */
    data object Daily : ChallengeLink()

    companion object {
        /** Bağlantının adresi: kendi sunucumuz (alan adı alınırsa yalnız burası değişir; iOS ve sunucu da) */
        const val host = "solvato.solfado.workers.dev"
        const val base = "https://solvato.solfado.workers.dev"
        /** "Kodu gönder" metninin son satırı */
        fun url(code: String): String = "$base/m/$code"
        /** "Sonucu gönder" (rövanş) metninin son satırı: kodsuz, Arkadaşına meydan oku ekranını açar */
        const val rematchURL = "$base/m/"
        /** "Sonucu paylaş" (günün meydan okuması) metninin son satırı */
        const val dailyURL = "$base/g"

        /** Gelen bağlantı: yalnız bizim adresimiz ve `/m/…`, `/g`; büyük/küçük harf, fazladan `/` ve sorgu önemsenmez */
        fun from(url: String): ChallengeLink? {
            val u = runCatching { java.net.URI(url) }.getOrNull() ?: return null
            val scheme = u.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") return null
            if (u.host?.lowercase() != host) return null
            val parts = (u.path ?: "").split("/").filter { it.isNotEmpty() }
            return when (parts.firstOrNull()?.lowercase()) {
                "g" -> Daily
                "m" -> Challenge(parts.drop(1).joinToString("").uppercase().filter { it.code < 128 && it.isLetterOrDigit() })
                else -> null
            }
        }
    }
}
