// Ana sayfa ilk kullanım ipuçları (iOS UI/Coachmark.swift, web src/ui/Coachmark.tsx): ekrandaki öğeleri sırayla
// aydınlatır (çevresi kararır, mor çerçeve), altında ya da üstünde açıklama balonu; adım sayısı mor hapta; "Atla" (son
// adımda yok) / "Geri" (ilk adımda yok) / "Sıradaki" / "Anladım". Metinler çekirdekte (CoachStep.home).
// Hedefler `Modifier.coachTarget("today")` ile işaretlenir; konumlar kök koordinatında CoachState'e yazılır. Katman
// AppRoot'ta, tam ekran.
package com.solvato.app.ui

import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.core.BoxShadow
import com.solvato.core.CoachStep
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor

/** Tanıtım durumu: aydınlatılan öğenin adı (kapalıyken null) ve hedeflerin kökteki konumları (px) */
class CoachState {
    var target by mutableStateOf<String?>(null)
    val frames = mutableStateMapOf<String, Rect>()
}

val LocalCoach = staticCompositionLocalOf<CoachState?> { null }

/** Tanıtımda aydınlatılacak öğe */
fun Modifier.coachTarget(name: String): Modifier = composed {
    val c = LocalCoach.current ?: return@composed this
    onGloballyPositioned {
        val r = Rect(it.positionInRoot(), it.size.toSize())
        if (c.frames[name] != r) c.frames[name] = r
    }
}

private object CoachMetrics {
    const val holePad = 6.0
    const val gap = 12.0
    const val bubbleMax = 420.0
}

@Composable
fun CoachmarkView(
    steps: List<CoachStep>,
    index: Int,
    rect: Rect?,
    onNext: () -> Unit,
    onBack: (() -> Unit)?,
    onDone: () -> Unit,
) {
    val density = LocalDensity.current
    val pad = with(density) { CoachMetrics.holePad.dp.toPx() }
    val curve = bezier(0.2, 0.8, 0.2, 1.0)
    val target = rect?.inflate(pad)
    val hole by animateRectAsState(target ?: Rect.Zero, tween(220, easing = curve), label = "delik")
    val dim = PaletteColor.slate950.opacity(0.72)
    val frame = PaletteColor.violet400.color
    BoxWithConstraints(
        Modifier.fillMaxSize()
            // Bütün dokunuşları tutar: aydınlatılan alana dokunulup turdan çıkılamaz
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .semantics { paneTitle = "Kısa tanıtım" },
    ) {
        val h = with(density) { maxHeight.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val r = Radius.lg.dp.toPx()
            val p = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(Offset.Zero, size))
                if (target != null) addRoundRect(RoundRect(hole, CornerRadius(r)))
            }
            drawPath(p, dim)
            if (target != null) {
                // ölçekten değil: çerçeve 2 (web)
                val sw = 2.dp.toPx()
                drawRoundRect(
                    frame, Offset(hole.left - sw / 2, hole.top - sw / 2),
                    androidx.compose.ui.geometry.Size(hole.width + sw, hole.height + sw), CornerRadius(r), style = Stroke(sw),
                )
            }
        }
        val below = target?.let { it.center.y < h / 2 } ?: true
        val gap = with(density) { CoachMetrics.gap.dp.toPx() }
        val align = when {
            target == null -> Alignment.Center
            below -> Alignment.TopCenter
            else -> Alignment.BottomCenter
        }
        val top = if (target != null && below) with(density) { (target.bottom + gap).toDp() } else 0.dp
        val bottom = if (target != null && !below) with(density) { (h - target.top + gap).toDp() } else 0.dp
        Box(
            Modifier.fillMaxSize().padding(top = top, bottom = bottom, start = Space.s4.dp, end = Space.s4.dp),
            contentAlignment = align,
        ) {
            key(index) { Bubble(steps, index, onNext, onBack, onDone) }
        }
    }
}

@Composable
private fun Bubble(steps: List<CoachStep>, index: Int, onNext: () -> Unit, onBack: (() -> Unit)?, onDone: () -> Unit) {
    val step = steps[index]
    val shape = rounded(Radius.lg)
    val last = index == steps.size - 1
    Column(
        Modifier.popInOnAppear()
            .widthIn(max = CoachMetrics.bubbleMax.dp)
            .fillMaxWidth()
            .boxShadow(BoxShadow.raised, shape)
            .background(ThemeColor.surface.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(Space.s4.dp),
    ) {
        // "1/5", başlık ve metin tek öğe; Atla / Sıradaki ayrı düğmeler
        Column(Modifier.semantics(mergeDescendants = true) { }) {
            // Adım sayısı başlıktan ayrışsın: mor hap (Ceren, 2 Aralık)
            Text(
                "${index + 1}/${steps.size}",
                Modifier.background(PaletteColor.violet500.opacity(0.14), rounded(Radius.pill))
                    .padding(vertical = Space.s0_5.dp, horizontal = Space.s2.dp)
                    .clearAndSetSemantics { contentDescription = CoachStep.position(index, steps.size) },
                style = AppText.mono(FontSize.xs, FontWeight.bold),
                color = ThemeColor.violetText.color,
            )
            Text(
                step.title, Modifier.padding(top = Space.s2.dp),
                style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color,
            )
            Text(
                step.text, Modifier.padding(top = Space.s1.dp),
                style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color,
            )
        }
        // Son adımda "Atla" yok; ilk adım dışında "Geri"
        Row(
            Modifier.fillMaxWidth().padding(top = Space.s3.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!last) AppButton("Atla", variant = ButtonVariant.ghost, onClick = onDone)
            Box(Modifier.weight(1f))
            if (index > 0 && onBack != null) AppButton("Geri", variant = ButtonVariant.secondary, onClick = onBack)
            AppButton(if (last) "Anladım" else "Sıradaki", onClick = if (last) onDone else onNext)
        }
    }
}
