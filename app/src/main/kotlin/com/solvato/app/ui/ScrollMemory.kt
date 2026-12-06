// Kaydırma hafızası (iOS UI/ScrollMemoryProbe.swift, web utils/scrollMemory.ts): ileri gidip geri dönünce ekran kalınan
// yerden açılır; alt menüde açık sekmeye tekrar dokununca ilk kaydırma alanı en üste kayar. Kurallar çekirdekte
// (AppModel.scroll, testli). Kullanım: Column(Modifier.verticalScroll(rememberMemoryScroll(model, AppView.profile))).
package com.solvato.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import com.solvato.core.AppModel
import com.solvato.core.AppView
import kotlin.math.roundToInt

@Composable
fun rememberMemoryScroll(model: AppModel, view: AppView, slot: Int = 0): ScrollState {
    val density = LocalDensity.current.density
    // Geri dönülen ya da kaydırırken altta görünen ekran: saklanan konumdan başlar (dp olarak saklanır)
    val start = remember { model.scroll.restore(view, slot, model.nav.current)?.let { (it * density).roundToInt() } ?: 0 }
    val state = rememberScrollState(start)
    LaunchedEffect(state) {
        snapshotFlow { state.value }.collect { y ->
            // Yalnız görünen ekranın konumu saklanır
            if (model.nav.current == view) model.scroll.report(view, slot, y / density.toDouble())
        }
    }
    val request = model.scrollTopRequest
    val first = remember { request }
    LaunchedEffect(request) {
        if (request != first && slot == 0 && model.nav.current == view) state.animateScrollTo(0)
    }
    return state
}
