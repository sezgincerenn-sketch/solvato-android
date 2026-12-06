// Ayarlar › Gizlilik ve Ayarlar › Lisanslar sayfalarının metinleri: resources/hukuk.json (iOS'la ortak dosya; site de
// bunu okur). Yalnız Android'de kullanılan yazı tipinin lisansı resources/hukuk-android.json'da (Liberation Serif: iOS'taki
// Times New Roman Android'de yok). iOS karşılığı App/LegalContent.swift.
package com.solvato.core

data class LegalSection(val title: String, val body: List<String>)

data class License(val name: String, val use: String, val notice: String, val text: String?)

object Legal {
    private val file: Pair<List<LegalSection>, List<License>> by lazy {
        runCatching {
            val j = JSON.parse(resourceText("hukuk.json"))
            val privacy = j["privacy"]!!.array!!.map { s ->
                LegalSection(s["title"]!!.string!!, s["body"]!!.array!!.map { it.string!! })
            }
            val licenses = j["licenses"]!!.array!!.map { l ->
                License(l["name"]!!.string!!, l["use"]!!.string!!, l["notice"]!!.string!!, l["text"]?.string)
            }
            val android = JSON.parse(resourceText("hukuk-android.json"))["licenses"]!!.array!!.map { l ->
                License(l["name"]!!.string!!, l["use"]!!.string!!, l["notice"]!!.string!!, l["text"]?.string)
            }
            privacy to licenses + android
        }.getOrElse { emptyList<LegalSection>() to emptyList() }
    }

    val privacy: List<LegalSection> get() = file.first
    /** Native sürüm yalnız yazı tiplerini kullanır */
    val licenses: List<License> get() = file.second
    const val licensesIntro = "Solfado aşağıdaki açık kaynaklı yazı tiplerini kullanır. Teşekkürler!"
}
