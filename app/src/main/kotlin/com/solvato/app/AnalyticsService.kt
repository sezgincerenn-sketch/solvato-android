// Kimliksiz kullanım sayımları servisi (iOS Analytics/AnalyticsService.swift + AnalyticsNetwork.swift; analitik.md):
// AppModel'in olaylarını telefondaki sıraya yazar, uygulama açılınca, öne gelince ve arka plana geçerken toplu gönderir,
// anahtarı açıp kapatır, güncellemeyle gelen kullanıcıya Ana sayfada bir kez bildirim gösterir. Kurallar core
// AnalyticsState'te. Uygulama nesnesi kurar, ekranlar LocalAnalytics'ten okur (tanıtımdaki Gizlilik kartı, Ayarlar ›
// Diğer). Ekran testlerinde servis verilmez: anahtar kayıttan okunur, hiçbir şey kaydedilmez ve gitmez. Analitik ağ
// isteği yalnız bu dosyada ve yalnız AnalyticsConfig.serverBase adresine; kullanım verisi kapalıyken hiç çağrılmaz.
// Google Play'in test cihazlarında (lansman öncesi rapor robotu, Firebase Test Lab) hiçbir şey gönderilmez: robotlar
// panelde kurulum gibi görünüyordu (Ceren, 10 Aralık).
package com.solvato.app

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.solvato.app.ui.ToastModel
import com.solvato.core.AnalyticsConfig
import com.solvato.core.AnalyticsEvent
import com.solvato.core.AnalyticsProfile
import com.solvato.core.AnalyticsState
import com.solvato.core.AnalyticsText
import com.solvato.core.AppModel
import com.solvato.core.DeviceForm
import com.solvato.core.JSON
import com.solvato.core.startAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

val LocalAnalytics = staticCompositionLocalOf<AnalyticsService?> { null }

class AnalyticsService(private val context: Context) {
    /** "Kullanım verisi paylaş" */
    var enabled by mutableStateOf(true)
        private set
    /** Güncellemeyle gelen kullanıcıya Ana sayfa bildirimi bekliyor */
    var needsNotice by mutableStateOf(false)
        private set
    /** Ana sayfa bildirimi (iki satıra sığar, 5 sn) */
    val toast = ToastModel(duration = 5.0)

    private var state = AnalyticsState()
    private var model: AppModel? = null
    private val live = AnalyticsConfig.serverBase != null && !testLab(context)
    private var sending = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val tablet: Boolean get() = context.resources.configuration.smallestScreenWidthDp >= 600
    private val form: DeviceForm get() = if (tablet) DeviceForm.tablet else DeviceForm.phone
    private fun today(m: AppModel): String = m.now.let { it.clock.dayKey(it.date) }

    /**
     * Uygulama açıldı: kayıt okunur (yoksa ilk kez: tanıtımı bitirmiş kullanıcı bildirim görecek), günlük
     * sayımlar sıraya girer ve bekleyenler gönderilir
     */
    fun attach(m: AppModel) {
        if (model != null) return
        model = m
        if (!live) return
        state = m.startAnalytics()
        save()
        enabled = state.enabled
        needsNotice = state.needsNotice
        m.onTrack = { e -> record(e) }
        opened()
    }

    /** Açılış ya da öne geliş */
    fun opened() {
        val model = model ?: return
        if (!live) return
        val am = context.getSystemService(AccessibilityManager::class.java)
        state.opened(
            model.now,
            AnalyticsProfile(
                xp = model.stats.totalPoints,
                app = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "",
                os = "android-" + (Build.VERSION.RELEASE ?: ""),
                theme = model.themeMode,
                // Android'in yazı boyutu varsayılandan büyük (iOS: .large üstü)
                largeText = context.resources.configuration.fontScale > 1.0f,
                voiceOver = am?.isEnabled == true && am.isTouchExplorationEnabled,
                turkish = Locale.getDefault().language == "tr",
            ),
        )
        save()
        flush()
    }

    private fun record(e: AnalyticsEvent) {
        val model = model ?: return
        if (!live) return
        state.record(e, today(model))
        if (e is AnalyticsEvent.OnboardingEndEvent) {
            state.onboardingFinished(e.end)
            needsNotice = state.needsNotice
        }
        save()
        // Tanıtım bitince (kullanıcı anahtarı gördü) bekleyen adımlar gider
        if (e is AnalyticsEvent.OnboardingEndEvent) flush()
    }

    private fun save() {
        model?.persistence?.save(state)
    }

    /**
     * Tanıtımdaki kart ya da Ayarlar satırı. Kapatınca bekleyenler silinir; daha önce gönderime izin
     * verilmişse yalnız son olay (`analytics_off`) gider.
     */
    fun setSharing(on: Boolean) {
        enabled = on
        val model = model
        if (!live || model == null) return
        val last = state.setEnabled(on, today(model))
        save()
        if (last != null) scope.launch { send(AnalyticsState.body(last, form)) }
    }

    /** Güncellemeyle gelen kullanıcı Ana sayfaya geldi: bir kez kısa bildirim; ancak bundan sonra gönderilir */
    fun showNotice(announce: (String) -> Unit) {
        if (!live || !needsNotice) return
        toast.show(AnalyticsText.notice)
        // TalkBack da duyursun
        announce(AnalyticsText.notice)
        state.noticeShown()
        needsNotice = false
        save()
        flush()
    }

    /** Bekleyen olaylar partiler hâlinde gönderilir (aynı anda tek gönderim). Arka plana geçerken de çağrılır. */
    fun flush() {
        if (!live || sending || state.batch == null) return
        sending = true
        scope.launch {
            try {
                while (true) {
                    val batch = state.batch ?: break
                    if (!send(AnalyticsState.body(batch.events, form))) break
                    state.acknowledge(batch)
                    save()
                }
            } finally {
                sending = false
            }
        }
    }

    /** Tek HTTPS isteği, çerez ve önbellek yok. true: sunucu aldı (ya da geçersiz buldu: yeniden denenmez) */
    private suspend fun send(body: JSON): Boolean = withContext(Dispatchers.IO) {
        val base = AnalyticsConfig.serverBase ?: return@withContext false
        runCatching {
            val c = URL(base + AnalyticsConfig.path).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 20_000
                c.readTimeout = 20_000
                c.useCaches = false
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.serialized.toByteArray(Charsets.UTF_8)) }
                c.responseCode in 200..299 || c.responseCode in listOf(400, 413, 422)
            } finally {
                c.disconnect()
            }
        }.getOrDefault(false)
    }
}

/** Google'ın test cihazı mı: Firebase Test Lab bu sistem ayarını "true" yapar (Play lansman öncesi raporu da orada koşar) */
private fun testLab(context: Context): Boolean =
    runCatching { Settings.System.getString(context.contentResolver, "firebase.test.lab") == "true" }.getOrDefault(false)

/** Ekranların kullandığı anahtar: servis yoksa (ekran testleri) kayıttan okunur, değiştirilince yalnız ekranda */
fun AnalyticsService?.isEnabled(model: AppModel): Boolean =
    this?.enabled ?: (model.persistence.loadAnalytics()?.get("enabled")?.bool ?: true)
