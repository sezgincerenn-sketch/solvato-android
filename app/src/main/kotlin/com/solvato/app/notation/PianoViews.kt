// Piyano klavyeleri (iOS Notation/PianoViews.swift): soru turu klavyesi (QuizPianoView) ve akor klavyesi
// (MultiPianoView). Tuş listesi, konumlar, renkler ve yazılar çekirdekteki Piano'dan gelir (web'le aynı olduğu testli);
// burada yalnız çizilir ve dokunma iletilir. Tuşa basınca notası çalar (soru klavyesinde hafif titreşim de).
package com.solvato.app.notation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.Haptics
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.ui.plainClick
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.KeyLabel
import com.solvato.core.KeyLook
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.PianoKey
import com.solvato.core.Space
import com.solvato.core.stateAccessibilityValue

/** Bir tuşun yüzeyi: gradyan, iç basma gölgeleri (bulanıksız şerit), kenarlık, dış parıltı; alt köşeler yuvarlak */
private fun Modifier.keyFace(look: KeyLook, radius: Double): Modifier = drawBehind {
    val r = radius.dp.toPx()
    val shape = RoundedCornerShape(bottomStart = r, bottomEnd = r)
    val outline = shape.createOutline(size, layoutDirection, this)
    // Dış parıltı (CSS box-shadow, bulanık)
    for (s in look.shadows.filter { !it.inset }) {
        drawIntoCanvas { c ->
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer((s.blur / 2).dp.toPx().coerceAtLeast(0.1f), s.x.dp.toPx(), s.y.dp.toPx(), s.color.color.toArgb())
            }
            c.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint.apply { color = s.color.color.toArgb() })
        }
    }
    drawOutline(outline, Brush.verticalGradient(listOf(look.top.color, look.bottom.color)))
    // İç gölge: kenarda düz bir şerit
    for (s in look.shadows.filter { it.inset }) {
        val c = s.color.color
        if (s.y != 0.0) {
            val h = kotlin.math.abs(s.y).dp.toPx()
            drawRect(c, Offset(0f, if (s.y < 0) size.height - h else 0f), Size(size.width, h))
        }
        if (s.x != 0.0) {
            val w = kotlin.math.abs(s.x).dp.toPx()
            drawRect(c, Offset(if (s.x < 0) size.width - w else 0f, 0f), Size(w, size.height))
        }
    }
    look.border?.let { drawOutline(outline, it.color, style = Stroke(com.solvato.app.ui.Hairline.toPx())) }
}

/** Tuş yazıları: yalnız boşlukta alt satıra geçer ("Orta Do" → "Orta / Do"), kelimenin ortasında bölünmez */
@Composable
private fun KeyLabels(labels: List<KeyLabel>) {
    for (l in labels) {
        BoxWithConstraints {
            val style = AppText.uiFixed(l.size, FontWeight.entries.firstOrNull { it.rawValue == l.weight } ?: FontWeight.regular)
            val words = l.text.split(' ', '\n').filter { it.isNotEmpty() }
            // Tek satıra sığmıyorsa kelime kelime alt alta (ViewThatFits)
            val oneLine = l.text.replace('\n', ' ')
            val fits = androidx.compose.ui.text.rememberTextMeasurer().measure(oneLine, style).size.width <= constraints.maxWidth
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (fits || words.size < 2) {
                    Text(oneLine, style = style, color = l.color.color, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                } else {
                    for (w in words) Text(w, style = style, color = l.color.color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private fun Modifier.keySemantics(k: PianoKey, label: String, disabled: Boolean, testId: String?, onTap: () -> Unit) =
    clearAndSetSemantics {
        contentDescription = label
        role = Role.Button
        k.stateAccessibilityValue?.let { stateDescription = it }
        if (disabled) this.disabled()
        if (testId != null) testTag = testId
        onClick { onTap(); true }
    }

/** Soru turu klavyesi (web QuizPiano): 1–3 oktav, oktavlı cevap, ipucu / doğru / yanlış / gösterilen doğru tuş */
@Composable
fun QuizPianoView(
    keys: List<PianoKey>,
    height: Double,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    /** Yalnız UI test senaryosunda: doğru tuş "dogru-cevap" test etiketi alır */
    isCorrect: ((String) -> Boolean)? = null,
    onTap: (PianoKey) -> Unit,
) {
    fun press(k: PianoKey) {
        if (disabled) return
        Sound.note(k.note, k.octave)
        Haptics.tap()
        onTap(k)
    }
    val whites = keys.filter { !it.isBlack }
    val blacks = keys.filter { it.isBlack }
    BoxWithConstraints(modifier.fillMaxWidth().height(height.dp)) {
        val w = maxWidth
        Row(Modifier.fillMaxSize()) {
            for (k in whites) {
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .plainClick(enabled = !disabled) { press(k) }
                        .keyFace(k.look, KeyRadius.white)
                        .keySemantics(k, k.accessibilityLabel ?: k.note, disabled, if (isCorrect?.invoke(k.answer) == true) "dogru-cevap" else null) { press(k) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        Modifier.padding(bottom = (if (k.labels.firstOrNull()?.weight == 800) Space.s1_5 else Space.s2).dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { KeyLabels(k.labels) }
                }
            }
        }
        for (k in blacks) {
            Box(
                Modifier.offset(x = w * ((k.leftPct ?: 0.0) / 100).toFloat())
                    .width(w * ((k.widthPct ?: 0.0) / 100).toFloat())
                    .height(maxHeight * 0.62f)
                    .plainClick(enabled = !disabled) { press(k) }
                    .keyFace(k.look, KeyRadius.black)
                    .keySemantics(k, k.accessibilityLabel ?: k.note, disabled, if (isCorrect?.invoke(k.answer) == true) "dogru-cevap" else null) { press(k) },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(Modifier.padding(bottom = Space.s1_5.dp), horizontalAlignment = Alignment.CenterHorizontally) { KeyLabels(k.labels) }
            }
        }
    }
}

/** Akor klavyesi (web MultiPiano): Do3–Si4, çoklu seçim ya da yalnız gösterim, altında oktav adları */
@Composable
fun MultiPianoView(
    keys: List<PianoKey>,
    modifier: Modifier = Modifier,
    disabled: Boolean = false,
    height: Double = Piano.multiHeight,
    onTap: (PianoKey) -> Unit,
) {
    fun press(k: PianoKey) {
        if (disabled) return
        Sound.note(k.note, k.octave)
        onTap(k)
    }
    val whites = keys.filter { !it.isBlack }
    val blacks = keys.filter { it.isBlack }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height.dp)) {
            val w = maxWidth
            Row(Modifier.fillMaxSize()) {
                for (k in whites) {
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .plainClick(enabled = !disabled) { press(k) }
                            .keyFace(k.look, KeyRadius.white)
                            .keySemantics(k, "${k.note}${k.octave}", disabled, null) { press(k) },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (k.dot) {
                            Box(
                                // ölçekten değil: etiketin tuş dibinden yüksekliği 8 + 18, nokta 8
                                Modifier.padding(bottom = 26.dp).size(8.dp).clip(CircleShape)
                                    .drawBehind { drawCircle(PaletteColor.violet500.color) },
                            )
                        }
                        Column(Modifier.padding(bottom = Space.s1.dp), horizontalAlignment = Alignment.CenterHorizontally) { KeyLabels(k.labels) }
                    }
                }
            }
            for (k in blacks) {
                Box(
                    Modifier.offset(x = w * ((k.leftPct ?: 0.0) / 100).toFloat())
                        .width(w * ((k.widthPct ?: 0.0) / 100).toFloat())
                        .height(maxHeight * 0.62f)
                        .plainClick(enabled = !disabled) { press(k) }
                        .keyFace(k.look, KeyRadius.blackMulti)
                        .keySemantics(k, "${k.note}${k.octave}", disabled, null) { press(k) },
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            for (m in Piano.octaveMarkers) {
                Text(
                    m, Modifier.weight(1f), style = AppText.monoFixed(FontSize.xs), color = PaletteColor.slate700.color,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Tuş köşeleri (web: beyaz 8, siyah 6, akor klavyesinde siyah 5) */
private object KeyRadius {
    const val white = 8.0
    const val black = 6.0
    const val blackMulti = 5.0
}
