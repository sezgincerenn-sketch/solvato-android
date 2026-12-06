// Kullanım verisi anahtarı (analitik.md): tanıtımın Gizlilik kartı ve Ayarlar buradan okur ve yazar. Kayıt core
// AnalyticsState (`solvato_analytics_v1`). Olay toplama ve gönderim A5'te (hesap ve kullanım verisi) bu dosyaya eklenir.
package com.solvato.app

import android.content.Context
import com.solvato.core.AnalyticsContext
import com.solvato.core.AnalyticsState
import com.solvato.core.AppModel
import com.solvato.core.DeviceForm
import java.time.Instant

object AnalyticsStore {
    private fun state(model: AppModel): AnalyticsState =
        model.persistence.loadAnalytics() ?: AnalyticsState.initial(model.settings.onboarded)

    fun enabled(model: AppModel): Boolean = state(model).enabled

    /** Anahtar değişti: hemen kaydedilir (kapatıp "Atla"ya basılsa da geçerli) */
    fun setEnabled(context: Context, model: AppModel, on: Boolean, tablet: Boolean) {
        val s = state(model)
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
        s.setEnabled(on, Instant.now(), AnalyticsContext(version, if (tablet) DeviceForm.tablet else DeviceForm.phone))
        model.persistence.save(s)
    }
}
