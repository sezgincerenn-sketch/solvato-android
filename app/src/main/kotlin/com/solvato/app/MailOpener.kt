// "Bize yaz" (solvato-ios docs/ozellikler/veri-kullanici-hesabinda.md): telefonun e-posta uygulamasını hazır alıcı, konu ve
// sürüm satırıyla açar (core SupportContent). Uygulama hiçbir şey göndermez. iOS karşılığı Support/MailOpener.swift.
// Yardım ve destek ekranı kullanır.
package com.solvato.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.solvato.core.DeviceForm
import com.solvato.core.SupportContent

object MailOpener {
    /** false: e-posta uygulaması yok */
    fun open(context: Context): Boolean {
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        @Suppress("DEPRECATION")
        val code = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() } ?: 0
        val tablet = context.resources.configuration.smallestScreenWidthDp >= 600
        val line = SupportContent.versionLine(
            "${info?.versionName ?: ""} ($code)", "Android ${Build.VERSION.RELEASE ?: ""}", if (tablet) DeviceForm.tablet else DeviceForm.phone,
        )
        return try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(SupportContent.mailURL(line))))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
