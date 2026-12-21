// Puan ver penceresi (puan-ver.md): tur sonucu ekranında mağaza puanı ne zaman istenir, kayıt (`solvato_reviewAsk`)
// ve pencerenin metinleri. iOS karşılığı Logic/ReviewAsk.swift; iOS'ta pencere Apple'ın, Android'de kendi penceremiz
// (android.md "Bilinçli farklar"). Kayıt cihaza özel: eşitlemeye girmez, çıkışta silinmez.
package com.solvato.core

import java.time.temporal.ChronoUnit

/** Son soruş: gün (YYYY-MM-DD), o günkü uygulama sürümü, "Puan ver"e basıldı mı */
data class ReviewAskState(val day: String, val version: String, val rated: Boolean = false) {
    val json: JSON get() = JSON.obj("day" to JSON.Str(day), "version" to JSON.Str(version), "rated" to JSON.Bool(rated))

    companion object {
        const val storageKey = "solvato_reviewAsk"

        fun from(json: JSON): ReviewAskState? {
            val d = json["day"]?.string ?: return null
            val v = json["version"]?.string ?: return null
            return ReviewAskState(d, v, json["rated"]?.bool ?: false)
        }
    }
}

object ReviewAsk {
    /** Tur oynanan en az gün sayısı */
    const val minDays = 5
    /** Tekrar sormadan önce en az geçen gün (sürüm de değişmiş olmalı) */
    const val gapDays = 120
    /** Pencere tur sonucu ekranı açıldıktan bu kadar sonra çıkar (sn; sonuç önce görünsün) */
    const val delay = 1.0

    const val title = "Solfado'yu beğendin mi?"
    const val text = "Bir puan vermen başka öğrencilerin de bizi bulmasına yardım eder."
    const val rate = "Puan ver"
    const val later = "Sonra"

    /** Tur oynanan farklı gün sayısı (istatistiklerdeki günlük tur kaydı) */
    fun playedDays(stats: AppStats): Int = stats.dailyLog.entries.count { it.second > 0 }

    /** Bu tur sonucunda puan istensin mi (stars: bu turun yıldızı; celebrating: ekranda kutlama var) */
    fun shouldAsk(
        state: ReviewAskState?, playedDays: Int, stars: Int, celebrating: Boolean, version: String, today: String,
        clock: DayClock = DayClock(),
    ): Boolean {
        if (playedDays < minDays || stars != 3 || celebrating) return false
        if (state == null) return true
        if (state.rated || state.version == version) return false
        val gap = daysBetween(state.day, today, clock) ?: return false
        return gap >= gapDays
    }

    /** İki gün anahtarı arasındaki gün farkı (bozuk anahtarda null) */
    internal fun daysBetween(a: String, b: String, clock: DayClock): Int? {
        fun date(k: String): Date? {
            val p = k.split("-").mapNotNull { it.toIntOrNull() }
            return if (p.size == 3) clock.date(p[0], p[1], p[2]) else null
        }
        val da = date(a) ?: return null
        val db = date(b) ?: return null
        return ChronoUnit.DAYS.between(da.atZone(clock.timeZone).toLocalDate(), db.atZone(clock.timeZone).toLocalDate()).toInt()
    }
}

// Puan ver (solvato_reviewAsk; puan-ver.md). Cihaza özel: eşitlemeye girmez, çıkışta silinmez
fun Persistence.reviewAsk(): ReviewAskState? = JSON.parseOrNull(store.read(ReviewAskState.storageKey))?.let { ReviewAskState.from(it) }
fun Persistence.save(r: ReviewAskState) = store.write(ReviewAskState.storageKey, r.json.serialized)
