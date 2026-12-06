// Ortak animasyonlar (iOS UI/Motion.swift, G-06, web src/index.css): sallanma (yanlış, 0,44 sn), doğru nabzı (0,52 sn),
// aşağıdan kayarak belirme (0,38 sn), büyüyerek belirme (0,3 sn), ekranın belirmesi (0,32 sn), seri alevi (1,1 sn),
// nota zıplaması (0,55 sn) ve titremesi (0,45 sn). Anahtar kareler CSS'teki gibi: eğri her iki kare arasına ayrı
// uygulanır (`keys`). "Animasyonları kaldır" açıksa (Android erişilebilirlik) hiçbiri oynamaz, son hâl görünür.
package com.solvato.app.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.solvato.app.design.opacity
import com.solvato.core.PaletteColor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** CSS cubic-bezier */
fun bezier(x1: Double, y1: Double, x2: Double, y2: Double): Easing =
    CubicBezierEasing(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat())

val EaseOut: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
val EaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
val SpringCurve: Easing = bezier(0.34, 1.56, 0.64, 1.0)

/** "Animasyonları kaldır" (Android: animasyon ölçeği 0) */
@Composable
fun reduceMotion(): Boolean {
    val c = LocalContext.current
    return remember { Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Bir anahtar kare: bu değere `seconds` saniyede, `easing` eğrisiyle */
data class Key(val value: Float, val seconds: Double, val easing: Easing = LinearEasing)

/** Kareleri sırayla oynatır (SwiftUI KeyframeTrack / LinearKeyframe) */
suspend fun Animatable<Float, *>.keys(vararg k: Key) {
    for (x in k) {
        val ms = (x.seconds * 1000).toInt()
        if (ms <= 0) snapTo(x.value) else animateTo(x.value, tween(ms, easing = x.easing))
    }
}

/** Yanlış cevapta sallanma (web .animate-shake): `trigger` her artışta bir kez; 0 ise oynamaz */
fun Modifier.shake(trigger: Int): Modifier = composed {
    val reduce = reduceMotion()
    val x = remember { Animatable(0f) }
    val r = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0 || reduce) return@LaunchedEffect
        val c = bezier(0.36, 0.07, 0.19, 0.97)
        val d = 0.44 * 0.15
        coroutineScope {
            launch { x.keys(Key(-9f, d, c), Key(8f, d, c), Key(-7f, d, c), Key(6f, d, c), Key(-4f, d, c), Key(0f, 0.44 * 0.25, c)) }
            launch { r.keys(Key(-1f, d, c), Key(1f, d, c), Key(-0.8f, d, c), Key(0.5f, d, c), Key(0f, d, c), Key(0f, 0.44 * 0.25, c)) }
        }
    }
    val density = LocalDensity.current.density
    graphicsLayer {
        translationX = x.value * density
        rotationZ = r.value
    }
}

/** Doğru cevapta yeşil halka dışa yayılıp kaybolur (web .animate-correct-pulse: 0 → 22, %55'te biter) */
fun Modifier.correctPulse(trigger: Int, cornerRadius: Double): Modifier = composed {
    val reduce = reduceMotion()
    val p = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger == 0 || reduce) return@LaunchedEffect
        p.snapTo(0f)
        p.keys(Key(1f, 0.52 * 0.55, EaseOut))
    }
    val density = LocalDensity.current.density
    drawWithContent {
        drawContent()
        val v = p.value
        if (v < 1f) {
            val s = 22f * v * density
            val color = PaletteColor.green500.opacity(0.75 * (1 - v))
            val r = (cornerRadius * density).toFloat() + s / 2
            drawRoundRect(
                color, topLeft = Offset(-s / 2, -s / 2), size = Size(size.width + s, size.height + s),
                cornerRadius = CornerRadius(r), style = Stroke(s),
            )
        }
    }
}

/** Görünürken aşağıdan kayarak belirir (web .animate-slide-up: 44 aşağıdan, saydamdan, 0,38 sn) */
fun Modifier.slideUpOnAppear(): Modifier = appearFrom(44f, 0.38, bezier(0.16, 1.0, 0.3, 1.0))

/** Görünürken 16 aşağıdan belirir (web .animate-fade-in-up: 0,32 sn ease-out; tur sonucu ekranı) */
fun Modifier.fadeInUpOnAppear(): Modifier = appearFrom(16f, 0.32, EaseOut)

private fun Modifier.appearFrom(dy: Float, seconds: Double, easing: Easing): Modifier = composed {
    val reduce = reduceMotion()
    val t = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween((seconds * 1000).toInt(), easing = easing)) }
    val density = LocalDensity.current.density
    graphicsLayer {
        alpha = t.value
        translationY = (1 - t.value) * dy * density
    }
}

/**
 * Görünürken büyüyerek belirir (web @keyframes popIn: 0,82 → %65'te 1,05 → 1, saydamdan). Varsayılan 0,3 sn ease-out;
 * yıldızlarda 0,45 sn yaylı eğri ve gecikme.
 */
fun Modifier.popInOnAppear(seconds: Double = 0.3, easing: Easing = EaseOut, delay: Double = 0.0): Modifier = composed {
    val reduce = reduceMotion()
    val scale = remember { Animatable(if (reduce) 1f else 0.82f) }
    val alpha = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        coroutineScope {
            launch { scale.keys(Key(0.82f, delay), Key(1.05f, seconds * 0.65, easing), Key(1f, seconds * 0.35, easing)) }
            launch { alpha.keys(Key(0f, delay), Key(1f, seconds, easing)) }
        }
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
    }
}

/** Yıldızların belirmesi (web Stars animate: 0,45 sn, yaylı eğri, `delay` sn sonra) */
fun Modifier.starPopIn(delay: Double): Modifier = popInOnAppear(0.45, SpringCurve, delay)

/** Seri alevi titrer (web .flame-live: 1,1 sn, ölçek 1 → 1,12, dönüş −2° → 3°, alt-orta eksende, sürekli) */
fun Modifier.flameFlicker(on: Boolean): Modifier = composed {
    if (!on || reduceMotion()) return@composed this
    val tr = rememberInfiniteTransition(label = "alev")
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(550, easing = EaseInOut), RepeatMode.Reverse), label = "alev")
    graphicsLayer {
        transformOrigin = TransformOrigin(0.5f, 0.9f)
        scaleX = 1f + 0.12f * t
        scaleY = 1f + 0.12f * t
        rotationZ = -2f + 5f * t
    }
}

/** Üç doğruda skorun üstünde yükselip kaybolan alev (web .animate-streak-flare) */
fun Modifier.streakFlare(): Modifier = composed {
    val reduce = reduceMotion()
    val o = remember { Animatable(0f) }
    val s = remember { Animatable(0.5f) }
    val y = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        coroutineScope {
            launch { o.keys(Key(1f, 0.42, EaseOut), Key(0f, 0.28, EaseOut)) }
            launch { s.keys(Key(1.3f, 0.42, EaseOut), Key(1f, 0.28, EaseOut)) }
            launch { y.keys(Key(-12f, 0.42, EaseOut), Key(-24f, 0.28, EaseOut)) }
        }
    }
    val density = LocalDensity.current.density
    graphicsLayer {
        alpha = o.value
        scaleX = s.value
        scaleY = s.value
        translationY = y.value * density
    }
}

/** Portedeki nota grubunun hareketi (web .note-bounce / .note-wobble): ölçek, x, y (çizim birimi) */
data class GroupMotion(val scale: Double = 1.0, val x: Double = 0.0, val y: Double = 0.0)

/**
 * Cevaptan sonra nota zıplar (doğru) ya da titrer (yanlış). `feedback` null'dan true/false'a geçince bir kez.
 * Doğru: ölçek + y, 0,55 sn yaylı; yanlış: x, 5 × 0,09 sn.
 */
@Composable
fun rememberNoteMotion(feedback: Boolean?): GroupMotion {
    val reduce = reduceMotion()
    val scale = remember { Animatable(1f) }
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    LaunchedEffect(feedback) {
        val f = feedback ?: return@LaunchedEffect
        if (reduce) return@LaunchedEffect
        val c = SpringCurve
        coroutineScope {
            if (f) {
                launch { scale.keys(Key(1.28f, 0.55 * 0.35, c), Key(0.96f, 0.55 * 0.3, c), Key(1f, 0.55 * 0.35, c)) }
                launch { y.keys(Key(-6f, 0.55 * 0.35, c), Key(1f, 0.55 * 0.3, c), Key(0f, 0.55 * 0.35, c)) }
            } else {
                launch { x.keys(Key(-4f, 0.09, EaseInOut), Key(4f, 0.09, EaseInOut), Key(-3f, 0.09, EaseInOut), Key(2f, 0.09, EaseInOut), Key(0f, 0.09, EaseInOut)) }
            }
        }
    }
    return GroupMotion(scale.value.toDouble(), x.value.toDouble(), y.value.toDouble())
}
