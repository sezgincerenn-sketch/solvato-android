// Günlük hatırlatma bildirimi (iOS Reminder.swift; android.md "Bildirim izni"): her gün seçilen saatte yerel bildirim,
// sunucu ve ağ yok. AlarmManager'a bir sonraki an kurulur; alarm çalınca bildirim gösterilir ve ertesi gün yeniden
// kurulur. Telefon yeniden başlayınca, saat ya da saat dilimi değişince ve uygulama güncellenince ayarlardan yeniden
// kurulur. Android 13+'ta izin yalnız hatırlatıcı açılırken sorulur (ReminderEnabler: Ayarlar, tanıtım, tur sonucu).
// Metinler core ReminderText'te.
package com.solvato.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.solvato.core.ReminderText
import java.time.ZonedDateTime

object Reminder {
    private const val ACTION_FIRE = "com.solvato.app.HATIRLATMA"

    /** Bildirim gösterilebilir mi (izin ve uygulamanın bildirimleri açık) */
    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Önceki alarm silinir, sonraki an (bugün ya da yarın, o saatte) kurulur */
    fun schedule(context: Context, hour: Int, minute: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val at = ReminderText.nextFire(ZonedDateTime.now(), hour, minute).toInstant().toEpochMilli()
        // Tam zamanlı alarm izni istenmez: telefon uykudayken birkaç dakika gecikebilir
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context))
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context))
    }

    /** Ayarlardaki duruma göre yeniden kurar (açılışta, yeniden başlatmada, alarm çalınca) */
    fun restore(context: Context) {
        val s = (context.applicationContext as SolvatoApplication).state.model.settings
        if (s.reminder) schedule(context, s.reminderHour, s.reminderMinute) else cancel(context)
    }

    /** Uygulamanın sistem bildirim ayarı (izin kapalı notuna dokununca) */
    fun openSystemSettings(context: Context) {
        val i = Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }
    }

    internal fun show(context: Context) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(ReminderText.channelId, ReminderText.channelName, NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = ReminderText.channelDescription },
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, ReminderText.channelId)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(ReminderText.title)
            .setContentText(ReminderText.body)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ReminderText.id, n) }
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, ReminderText.id,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    internal fun isFire(intent: Intent?) = intent?.action == ACTION_FIRE
}

/** Alarm çalınca bildirim; yeniden başlatma, saat değişikliği ve güncellemede yeniden kurulum (widget'ın da) */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val s = (context.applicationContext as SolvatoApplication).state.model.settings
        if (Reminder.isFire(intent) && s.reminder) Reminder.show(context)
        Reminder.restore(context)
        // Yeniden başlatma ve saat değişikliği: widget da yeniden çizilir ve yenileme alarmını kurar
        if (!Reminder.isFire(intent)) com.solvato.app.widget.WidgetBridge.restore(context)
    }
}

/**
 * Hatırlatıcıyı açma: Android 13+'ta izin yoksa sorulur; izin verilirse o saate kurulur ve `done(true)`, verilmezse hiçbir
 * şey kurulmaz ve `done(false)` (ekran notu gösterir)
 */
class ReminderEnabler internal constructor(private val context: Context) {
    internal var launcher: ActivityResultLauncher<String>? = null
    private var waiting: (() -> Unit)? = null

    fun enable(hour: Int, minute: Int, done: (Boolean) -> Unit) {
        val finish = {
            val ok = Reminder.canNotify(context)
            if (ok) Reminder.schedule(context, hour, minute)
            done(ok)
        }
        val l = launcher
        if (Build.VERSION.SDK_INT >= 33 && l != null &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            waiting = finish
            runCatching { l.launch(Manifest.permission.POST_NOTIFICATIONS) }.onFailure { result() }
            return
        }
        finish()
    }

    internal fun result() {
        val w = waiting
        waiting = null
        w?.invoke()
    }
}

@Composable
fun rememberReminderEnabler(): ReminderEnabler {
    val context = LocalContext.current
    val enabler = remember(context) { ReminderEnabler(context.applicationContext) }
    enabler.launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enabler.result() }
    return enabler
}
