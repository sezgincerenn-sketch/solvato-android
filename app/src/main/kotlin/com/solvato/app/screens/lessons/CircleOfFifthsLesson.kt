// Öğren › Akorlar › "Beşliler çemberi" (iOS Screens/Lessons/CircleOfFifthsLesson.swift): 12 dilimli çember (dışta
// majör, içte eş minör) ve seçili tonun kartı (başlık, sol anahtarlı portede donanım ve dizi, "1 diyez: Fa♯",
// Dinle / Minörü dinle). Tablette ve yatayda çember ile kart yan yana. Veri core CircleOfFifths (testli), porte
// Staves.keyScale. Dilime dokunma çizimden hesaplanır; her dilimin adı ayrıca TalkBack öğesi ve dokunulabilir.
package com.solvato.app.screens.lessons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.opacity
import com.solvato.app.notation.DrawingView
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.isTablet
import com.solvato.app.ui.panel
import com.solvato.core.AccessibilityText
import com.solvato.core.CircleOfFifths
import com.solvato.core.FifthsSlot
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.Staves
import com.solvato.core.ThemeColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

// Halka oranları (yarıçapa göre): iç halka 0,30–0,62, dış halka 0,62–1; adlar 0,46 ve 0,81'de
private const val innerR = 0.30
private const val midR = 0.62
private const val innerLabelR = 0.46
private const val outerLabelR = 0.81

@Composable
fun CircleOfFifthsLesson() {
    var selected by remember { mutableIntStateOf(CircleOfFifths.initialSlot) }
    /** Portede gösterilen dizi: majör ya da (Minörü dinle'den sonra) doğal minör */
    var minor by remember { mutableStateOf(false) }
    /** Çalan notanın sırası (portede mor) */
    var playing by remember { mutableStateOf<Int?>(null) }
    // Her Dinle yeni bir döngü; 0 döngü yok
    var loop by remember { mutableIntStateOf(0) }
    var t0 by remember { mutableStateOf(0.0) }

    fun stop() {
        loop = 0
        if (playing != null) Sound.stopAll()
        playing = null
    }

    fun select(i: Int) {
        stop()
        selected = i
        minor = false
    }

    /** Diziyi 8 nota yukarı çalar; çalan nota portede renklenir */
    fun play(m: Boolean) {
        stop()
        minor = m
        val k = CircleOfFifths.slots[selected].keys[0]
        val notes = if (m) k.minorScale else k.majorScale
        t0 = Sound.now + 0.05
        notes.forEachIndexed { i, n -> Sound.play(Sounds.pianoNote(n.pitch.name, n.pitch.octave), at = t0 + i * CircleOfFifths.noteGap) }
        playing = 0
        loop += 1
    }

    LaunchedEffect(loop) {
        if (loop == 0) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val i = floor((Sound.now - Sound.latency - t0) / CircleOfFifths.noteGap).toInt()
            if (i >= 9) break
            playing = if (i < 8) maxOf(0, i) else null
        }
        playing = null
    }
    val current by rememberUpdatedState(playing)
    DisposableEffect(Unit) {
        onDispose { if (current != null) Sound.stopAll() }
    }

    val conf = LocalConfiguration.current
    val wide = isTablet() || conf.screenWidthDp > conf.screenHeightDp
    Column(verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
        MemoSub(CircleOfFifths.intro)
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s4.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { FifthsCircle(selected, ::select) }
                Box(Modifier.weight(1f)) { KeyCard(selected, minor, playing, ::play) }
            }
        } else {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { FifthsCircle(selected, ::select) }
            KeyCard(selected, minor, playing, ::play)
        }
    }
}

/** 12 dilimli çember. Ders ve yenilikler sayfası (ui/WhatsNewSheet, süs olarak) */
@Composable
internal fun FifthsCircle(selected: Int, onSelect: (Int) -> Unit) {
    val bg = ThemeColor.bg.color
    val slots = CircleOfFifths.slots
    val fills = slots.map { s ->
        val on = s.index == selected
        Triple(s.color.opacity(if (on) 0.55 else s.fillOpacity + 0.08), s.color.opacity(if (on) 0.35 else s.fillOpacity), s.color.color)
    }
    val select by rememberUpdatedState(onSelect)
    BoxWithConstraints(
        // ölçekten değil: çember ekran genişliğine göre ölçeklenir, tablette en çok 440 (iOS)
        Modifier.fillMaxWidth().widthIn(max = 440.dp),
    ) {
        // ölçekten değil: tablette en çok 440 (iOS)
        val d: Dp = min(maxWidth, 440.dp)
        Box(Modifier.size(d)) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures { p ->
                        val r = size.width / 2f
                        val dx = p.x - r
                        val dy = p.y - r
                        val dist = hypot(dx, dy) / r
                        if (dist < innerR || dist > 1.0) return@detectTapGestures
                        // Saat 12'den saat yönünde açı; her dilim 30°, ortası slot × 30
                        val deg = (Math.toDegrees(atan2(dx, -dy).toDouble()) + 360 + 15) % 360
                        select((deg / 30).toInt() % 12)
                    }
                },
            ) {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                fun sector(center: Double, inner: Double, outer: Double): Path {
                    val p = Path()
                    val a0 = (center - 15 - 90).toFloat()
                    val ro = (r * outer).toFloat()
                    val ri = (r * inner).toFloat()
                    p.arcTo(androidx.compose.ui.geometry.Rect(c, ro), a0, 30f, true)
                    p.arcTo(androidx.compose.ui.geometry.Rect(c, ri), a0 + 30f, -30f, false)
                    p.close()
                    return p
                }
                val order = slots.filter { it.index != selected } + slots.filter { it.index == selected }
                for (s in order) {
                    val on = s.index == selected
                    val (outerFill, innerFill, edge) = fills[s.index]
                    // Seçili dilim büyür (iOS scaleEffect 1.05)
                    scale(if (on) 1.05f else 1f, pivot = c) {
                        val outerP = sector(s.angle, midR, 1.0)
                        val innerP = sector(s.angle, innerR, midR)
                        drawPath(outerP, outerFill)
                        drawPath(innerP, innerFill)
                        drawPath(outerP, bg, style = Stroke(2 * density))
                        drawPath(innerP, bg, style = Stroke(2 * density))
                        if (on) drawPath(sector(s.angle, innerR, 1.0), edge, style = Stroke(2 * density))
                    }
                }
            }
            // ölçekten değil: küçük çemberde (dar telefon) adlar bir boy küçük (iOS)
            val small = d < 330.dp
            for (s in slots) {
                SliceLabel(s, s.index == selected, d, small) { select(s.index) }
            }
        }
    }
}

/**
 * Dilimin adları (dışta majör, içte minör), yalnız çizim: dokunuş alttaki çembere geçer. TalkBack için dilimin tek
 * öğesi dış adın yerinde (dokununca seçer).
 */
@Composable
private fun SliceLabel(slot: FifthsSlot, on: Boolean, d: Dp, small: Boolean, onClick: () -> Unit) {
    val color = if (on) ThemeColor.text.color else ThemeColor.textSecondary.color
    val outerSize = if (small) FontSize.sm else FontSize.md
    // İç halka adları her boyda küçük: alttaki Re♯/Mi♭ m komşularına değmesin
    val innerSize = FontSize.xs
    val a = (slot.angle - 90) * PI / 180
    val half = d.value.toDouble() / 2
    fun at(radius: Double) = Offset((half + radius * half * cos(a)).toFloat(), (half + radius * half * sin(a)).toFloat())
    val outer = at(outerLabelR)
    val inner = at(innerLabelR)
    // Dış adın yayı (30°) kadar kare: TalkBack odağı
    val arc = 2 * PI * outerLabelR * half / 12
    Box(
        Modifier.centerAt(outer).size(arc.dp).clearAndSetSemantics {
            contentDescription = AccessibilityText.fifthsSlot(slot)
            role = Role.Button
            selected = on
            onClick { onClick(); true }
        },
    )
    Column(Modifier.centerAt(outer).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
        for (n in slot.keys.map { it.major.name }) {
            Text(n, style = AppText.uiFixed(outerSize, FontWeight.bold), color = color, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
        }
    }
    Column(Modifier.centerAt(inner).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
        for (n in slot.keys.map { it.minor.name + " m" }) {
            Text(n, style = AppText.uiFixed(innerSize, FontWeight.semibold), color = color, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
        }
    }
}

/** Öğeyi ortası `p` (dp) noktasına gelecek şekilde yerleştirir */
private fun Modifier.centerAt(p: Offset): Modifier = layout { measurable, constraints ->
    val pl = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(pl.width, pl.height) {
        pl.place((p.x.dp.roundToPx() - pl.width / 2), (p.y.dp.roundToPx() - pl.height / 2))
    }
}

@Composable
private fun KeyCard(selected: Int, minor: Boolean, playing: Int?, onPlay: (Boolean) -> Unit) {
    val slot = CircleOfFifths.slots[selected]
    Column(
        Modifier.fillMaxWidth().panel(radius = Radius.lg).padding(Space.s4.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        for (k in slot.keys) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
                Text(k.title, style = AppText.ui(FontSize.lg, FontWeight.bold), color = ThemeColor.text.color)
                DrawingView(
                    Staves.keyScale(k, if (minor) k.minorScale else k.majorScale, playing),
                    Modifier.fillMaxWidth().clearAndSetSemantics {
                        contentDescription = AccessibilityText.keyStaff(k)
                        role = Role.Image
                    },
                )
                Text(k.signatureText, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.textSecondary.color)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            AppButton(CircleOfFifths.listenMajor, Modifier.weight(1f), variant = ButtonVariant.secondary, block = true) { onPlay(false) }
            AppButton(CircleOfFifths.listenMinor, Modifier.weight(1f), variant = ButtonVariant.secondary, block = true) { onPlay(true) }
        }
    }
}
