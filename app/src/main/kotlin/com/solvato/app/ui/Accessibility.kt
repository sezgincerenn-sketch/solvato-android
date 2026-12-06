// TalkBack duyuruları (iOS UI/Accessibility.swift, erisilebilirlik-ipad.md §2): cevap sonucu, süre, Ritmi Tut sonucu.
// TalkBack kapalıyken hiçbir şey yapmaz. Metinler çekirdekte AccessibilityText'te (testli).
package com.solvato.app.ui

import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalView

class Announcer(private val view: View) {
    fun post(text: String) {
        if (text.isEmpty()) return
        val am = view.context.getSystemService(AccessibilityManager::class.java) ?: return
        if (!am.isEnabled || !am.isTouchExplorationEnabled) return
        @Suppress("DEPRECATION")
        view.announceForAccessibility(text)
    }
}

@Composable
fun rememberAnnouncer(): Announcer = Announcer(LocalView.current)

/** TalkBack (dokunarak keşfet) açık mı: açılış beklemeden geçer (erisilebilirlik-ipad.md) */
@Composable
fun screenReaderOn(): Boolean {
    val view = LocalView.current
    val am = view.context.getSystemService(AccessibilityManager::class.java) ?: return false
    return am.isEnabled && am.isTouchExplorationEnabled
}
