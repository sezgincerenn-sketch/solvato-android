// Soru ve akor turlarının ortak parçaları (iOS UI/QuizMessageArea.swift, UI/RoundDotsView.swift): kartın altındaki sabit
// mesaj alanı (ipucu amber, "Doğru! …" yeşil, yanlış / süre doldu kırmızı kutu; yüksekliği hep ayrılır, uzun yazı içinde
// kayar), kartın sağ üstündeki "İpucu" düğmesi ve turun üstündeki adım noktaları. İçerik çekirdekte (QuizMessage,
// RoundDots).
package com.solvato.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.compose
import com.solvato.app.design.opacity
import com.solvato.core.AccessibilityText
import com.solvato.core.BoxShadow
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.QuizMessage
import com.solvato.core.Radius
import com.solvato.core.RoundDot
import com.solvato.core.Space
import com.solvato.core.ThemeColor

/** Mesaj alanının ayrılan yüksekliği (yazı boyutuyla büyür; iOS @ScaledMetric 92) */
object MessageMetrics {
    const val height = 92.0
    const val flexibleMin = 44.0
}

@Composable
fun QuizMessageArea(message: QuizMessage, modifier: Modifier = Modifier, flexible: Boolean = false) {
    val scale = LocalDensity.current.fontScale
    val h = (MessageMetrics.height * scale).dp
    Box(
        modifier.fillMaxWidth()
            .then(if (flexible) Modifier.heightIn(min = MessageMetrics.flexibleMin.dp) else Modifier.height(h))
            .verticalScroll(rememberScrollState()),
    ) {
        key(message) { MessageContent(message) }
    }
}

@Composable
private fun MessageContent(message: QuizMessage) {
    val box = rounded(Radius.md)
    when (message) {
        QuizMessage.None -> Unit
        is QuizMessage.Hint -> Text(
            message.text,
            Modifier.slideUpOnAppear().fillMaxWidth()
                .background(PaletteColor.amber500.opacity(0.1), box)
                .border(Hairline, PaletteColor.amber500.opacity(0.25), box)
                .padding(vertical = Space.s2.dp, horizontal = Space.s3_5.dp),
            style = AppText.ui(FontSize.sm, FontWeight.medium),
            color = ThemeColor.amberText.color,
        )
        is QuizMessage.Correct -> Row(
            Modifier.popInOnAppear().fillMaxWidth()
                .background(PaletteColor.green500.opacity(0.12), box)
                .border(Hairline, PaletteColor.green500.opacity(0.35), box)
                .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp)
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(IconName.check, ThemeColor.greenText.color, size = 18.0, strokeWidth = 2.4)
            Text(message.text, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.greenText.color)
        }
        is QuizMessage.Wrong -> RedBox(headline(message.yourAnswer, false, message.correctAnswer), message.octave, message.detail)
        is QuizMessage.Timeout -> RedBox(headline(null, true, message.correctAnswer), null, message.detail)
    }
}

/** "Senin cevabın: Fa · Doğru cevap: Sol": etiketler gri, yanlış cevap kırmızı, doğru cevap yeşil */
@Composable
private fun headline(your: String?, timeout: Boolean, correct: String) = buildAnnotatedString {
    val muted = ThemeColor.textMuted.color
    val red = ThemeColor.redText.color
    val green = ThemeColor.greenText.color
    val semi = FontWeight.semibold.compose
    val bold = FontWeight.bold.compose
    if (timeout) {
        withStyle(SpanStyle(color = red, fontWeight = bold)) { append(QuizMessage.timeoutPrefix) }
        withStyle(SpanStyle(color = muted)) { append(" · ") }
    } else if (your != null) {
        withStyle(SpanStyle(color = muted, fontWeight = semi)) { append(QuizMessage.yourAnswerPrefix) }
        withStyle(SpanStyle(color = red, fontWeight = bold)) { append(your) }
        withStyle(SpanStyle(color = muted)) { append(" · ") }
    }
    withStyle(SpanStyle(color = muted, fontWeight = semi)) { append(QuizMessage.correctPrefix) }
    withStyle(SpanStyle(color = green, fontWeight = bold)) { append(correct) }
}

@Composable
private fun RedBox(head: androidx.compose.ui.text.AnnotatedString, octave: String?, detail: String) {
    val box = rounded(Radius.md)
    Column(
        Modifier.slideUpOnAppear().fillMaxWidth()
            .background(PaletteColor.red500.opacity(0.08), box)
            .border(Hairline, PaletteColor.red500.opacity(0.22), box)
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
    ) {
        Text(head, style = AppText.ui(FontSize.md))
        if (octave != null) Text(octave, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.amberText.color)
        Text(detail, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}

/** Soru kartının sağ üst köşesindeki "İpucu" düğmesi; açıkken amber. TalkBack: "İpucu, kapalı/açık". */
@Composable
fun HintButton(on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pill = rounded(Radius.pill)
    val fg = (if (on) ThemeColor.amberText else ThemeColor.textMuted).color
    Row(
        modifier.plainClick(onClick = onClick)
            .background(if (on) PaletteColor.amber500.opacity(0.2) else ThemeColor.fillStrong.color, pill)
            .border(Hairline, if (on) PaletteColor.amber500.opacity(0.45) else ThemeColor.border.color, pill)
            .padding(vertical = Space.s1_5.dp, horizontal = Space.s3.dp)
            .clearAndSetSemantics {
                contentDescription = "İpucu"
                stateDescription = AccessibilityText.hintState(on)
                role = Role.Button
                onClick { onClick(); true }
            },
        horizontalArrangement = Arrangement.spacedBy(Space.s1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(IconName.bulb, fg, size = Space.s3_5)
        Text("İpucu", style = AppText.ui(FontSize.sm, FontWeight.semibold), color = fg)
    }
}

/** Tur üstündeki adım noktaları (R2): doğru yeşil, yanlış kırmızı, şimdiki uzun mor, kalanlar gri */
@Composable
fun RoundDotsView(
    dots: List<RoundDot>,
    index: Int,
    currentWidth: Double = 18.0,
    width: Double = 6.0,
    spacing: Double = 4.0,
    upcoming: ThemeColor = ThemeColor.fillStronger,
) {
    val upcomingColor = upcoming.color
    Row(
        Modifier.clearAndSetSemantics {
            contentDescription = AccessibilityText.roundPosition(index, dots.size)
            stateDescription = "${dots.count { it == RoundDot.correct }} doğru, ${dots.count { it == RoundDot.wrong }} yanlış"
        },
        horizontalArrangement = Arrangement.spacedBy(spacing.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dots.forEachIndexed { i, d ->
            val now = i == index
            val w by animateDpAsState((if (now) currentWidth else width).dp, tween(300, easing = EaseInOut), label = "nokta")
            val pill = rounded(Radius.pill)
            val glow = when (d) {
                RoundDot.correct -> PaletteColor.green500
                RoundDot.wrong -> PaletteColor.red500
                else -> PaletteColor.violet500
            }
            var m = Modifier.width(w).height(width.dp)
            if (now) m = m.boxShadow(BoxShadow(0.0, 8.0, glow.rgba.opacity(if (d == RoundDot.correct || d == RoundDot.wrong) 0.5 else 0.6)), pill)
            m = when (d) {
                RoundDot.correct -> m.background(PaletteColor.green500.color, pill)
                RoundDot.wrong -> m.background(PaletteColor.red500.color, pill)
                RoundDot.current -> m.background(Brush.horizontalGradient(listOf(PaletteColor.violet500.color, PaletteColor.violet400.color)), pill)
                RoundDot.upcoming -> m.background(upcomingColor, pill)
            }
            Box(m)
        }
    }
}
