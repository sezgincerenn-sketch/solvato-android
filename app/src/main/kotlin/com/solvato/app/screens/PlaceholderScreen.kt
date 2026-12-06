// GEÇİCİ (A2): gerçek ekranlar A3–A5'te yazılana kadar gezinmeyi ve geri tuşunu denemek için yer tutucu. Ekranın adını
// ve birkaç geçiş düğmesini gösterir; turda çarpı ve sistem geri tuşu çıkış onayını açar. Ekranlar geldikçe silinir.
package com.solvato.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.observedModel
import com.solvato.app.design.color
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.ExitConfirm
import com.solvato.app.ui.RoundCloseButton
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.FilterCategory
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Space
import com.solvato.core.ThemeColor

@Composable
fun PlaceholderScreen(model: AppModel, v: AppView) {
    observedModel()
    if (v.confirmsExit) {
        RoundPlaceholder(model, v)
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.s4.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        if (v == AppView.home) {
            Text("Ana sayfa", style = AppText.ui(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color)
        }
        AppCard {
            Text("Bu ekran hazırlanıyor.", style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color)
        }
        when (v) {
            AppView.home -> {
                AppButton("Soru turu", block = true) { model.startQuiz(FilterCategory.all) }
                AppButton("Ritmi Tut", block = true, variant = ButtonVariant.secondary) { model.go(AppView.rhythmtap) }
                AppButton("Oyunlar", block = true, variant = ButtonVariant.secondary) { model.go(AppView.games) }
            }
            AppView.profile -> AppButton("Ayarlar", block = true, variant = ButtonVariant.secondary) { model.go(AppView.settings) }
            AppView.settings -> AppButton("Yardım ve destek", block = true, variant = ButtonVariant.secondary) { model.go(AppView.help) }
            AppView.help -> AppButton("Bize yaz", block = true, variant = ButtonVariant.secondary) { model.go(AppView.contact) }
            AppView.games -> AppButton("Günün meydan okuması", block = true, variant = ButtonVariant.secondary) { model.go(AppView.gameDaily) }
            AppView.study -> AppButton("Ders", block = true, variant = ButtonVariant.secondary) { model.openLesson(model.lessonId) }
            else -> Unit
        }
    }
}

/** Tur yer tutucusu: "Cevap ver" turda cevap varmış gibi yapar; çarpı ya da geri tuşu o zaman onay sorar */
@Composable
private fun RoundPlaceholder(model: AppModel, v: AppView) {
    observedModel()
    var confirm by remember { mutableStateOf(false) }
    var answered by remember { mutableIntStateOf(0) }
    val start = remember { model.exitRequest }
    LaunchedEffect(model.exitRequest) { if (model.exitRequest != start) confirm = true }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(Space.s4.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
        ) {
            RoundCloseButton { model.exitRound() }
            Text(v.title, style = AppText.ui(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color)
            AppButton("Cevap ver", Modifier.fillMaxWidth()) {
                model.roundHasAnswers = true
                answered += 1
                model.roundAnswered = answered
            }
            Text(
                "Cevap: $answered",
                style = AppText.mono(FontSize.sm),
                color = ThemeColor.textMuted.color,
            )
        }
        if (confirm) {
            ExitConfirm(onStay = { confirm = false }, onExit = {
                confirm = false
                model.back()
            })
        }
    }
}
