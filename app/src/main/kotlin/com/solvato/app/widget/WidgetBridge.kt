// Uygulama tarafı (iOS Widget/WidgetBridge.swift; widget.md): widget'ın gösterdiği özeti (core WidgetSnapshot) modelden
// hesaplar ve değiştiyse widget'ı yeniler. Çağıranlar: AppRoot (istatistik, günlük hedef ya da tanıtım değişince) ve
// MainActivity (arka plana geçerken, zorla). Widget kendisi de 18:00, 22:00, 23:00 ve gece yarısı için uyanma alarmı
// olmayan bir alarm kurar (WidgetContent.refreshDates); telefon yeniden başlayınca ve saat değişince yeniden kurulur.
package com.solvato.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.solvato.core.AppModel
import com.solvato.core.DayClock
import com.solvato.core.WidgetContent
import com.solvato.core.WidgetSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant

object WidgetBridge {
    internal const val ACTION_REFRESH = "com.solvato.app.WIDGET_YENILE"
    private var last: WidgetSnapshot? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Modelin şu anki özeti */
    fun snapshot(model: AppModel): WidgetSnapshot = WidgetSnapshot.make(model.stats, model.settings, model.now)

    /** Ana ekranda en az bir Solfado widget'ı var mı (widget önerisi bunu sorar) */
    fun installed(context: Context): Boolean = ids(context).isNotEmpty()

    private fun ids(context: Context): IntArray = runCatching {
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, SolfadoWidgetReceiver::class.java))
    }.getOrNull() ?: IntArray(0)

    /** Özet değiştiyse (ya da `force`) widget yeniden çizilir; widget yoksa bir şey yapmaz */
    fun update(context: Context, model: AppModel, force: Boolean = false) {
        val s = snapshot(model)
        if (!force && s == last) return
        last = s
        if (!installed(context)) return
        reloadAll(context.applicationContext) {}
    }

    internal fun reloadAll(context: Context, done: () -> Unit) {
        scope.launch {
            try {
                runCatching { SolfadoWidget().updateAll(context) }
            } finally {
                done()
            }
        }
    }

    /** Sonraki yenileme anı için alarm (telefonu uyandırmaz; o an uyanıksa ya da uyanınca çalışır) */
    internal fun scheduleRefresh(context: Context) {
        val next = WidgetContent.refreshDates(Instant.now(), DayClock()).firstOrNull() ?: return
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, SolfadoWidgetReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        am.set(AlarmManager.RTC, next.toEpochMilli(), pi)
    }

    /** Yeniden başlatma ve saat değişikliğinde (ReminderReceiver çağırır) */
    fun restore(context: Context) {
        if (installed(context)) reloadAll(context.applicationContext) {}
    }
}
