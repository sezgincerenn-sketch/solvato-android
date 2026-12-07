// Seçim parçaları (iOS UI/Choice.swift, web src/ui/Choice.tsx): uygulamadaki "birini/birkaçını seç" düğmeleri.
// Tek kural: seçili = mor dolgu + beyaz yazı; seçili değil = açık zemin + ince çerçeve.
//   Chip         hap biçimi, tek satır (filtreler, hazır ayar)
//   Segmented    eşit genişlikte düğme sırası (hedef, seviye, tema, ♯/♭)
//   ChoiceCard   başlık + açıklama satırı olan büyük seçenek (tanıtım)
package com.solvato.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch

/** Seçili / seçili değil renkleri (web: choiceStyle) */
private class ChoiceColors(val background: Color, val foreground: Color, val border: Color)

/** CSS "transition: .15s ease" ile renk geçişi */
@Composable
private fun choiceColors(selected: Boolean): ChoiceColors {
    val spec = tween<Color>(150, easing = bezier(0.25, 0.1, 0.25, 1.0))
    val bg by animateColorAsState(if (selected) PaletteColor.violet600.color else ThemeColor.fillStrong.color, spec, label = "seçim")
    val fg by animateColorAsState(if (selected) PaletteColor.white.color else ThemeColor.textMuted.color, spec, label = "seçim")
    val bd by animateColorAsState(if (selected) PaletteColor.violet500.color else ThemeColor.border.color, spec, label = "seçim")
    return ChoiceColors(bg, fg, bd)
}

/** Seçim düğmesi zemini, çerçevesi ve TalkBack "seçili" durumu */
@Composable
private fun Modifier.choice(selected: Boolean, radius: Double, onClick: () -> Unit): Modifier {
    val c = choiceColors(selected)
    val shape = rounded(radius)
    return this
        .plainClick(role = Role.Button, onClick = onClick)
        .semantics { this.selected = selected }
        .background(c.background, shape)
        .border(Hairline, c.border, shape)
}

/** Seçilebilir hap (web: en az 36 yükseklik, 8/12 iç boşluk) */
@Composable
fun Chip(title: String, selected: Boolean = false, onClick: () -> Unit) {
    val c = choiceColors(selected)
    Box(
        Modifier
            // ölçekten değil: hap en az 36 (web)
            .defaultMinSize(minHeight = 36.dp)
            .choice(selected, Radius.pill, onClick)
            .padding(vertical = Space.s2.dp, horizontal = Space.s3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = c.foreground, maxLines = 1, softWrap = false)
    }
}

enum class SegmentedSize { sm, md }

/** Eşit genişlikte seçenek sırası (tek seçim) */
@Composable
fun <T> Segmented(value: T, options: List<Pair<T, String>>, size: SegmentedSize = SegmentedSize.md, onChange: (T) -> Unit) =
    Segmented(options, { it == value }, size = size, onChange = onChange)

/** Çoklu seçim; `columns` verilirse ızgara (web: grid, 6 aralık) */
@Composable
fun <T> Segmented(
    options: List<Pair<T, String>>,
    isSelected: (T) -> Boolean,
    columns: Int? = null,
    size: SegmentedSize = SegmentedSize.md,
    onChange: (T) -> Unit,
) {
    if (columns == null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            for ((v, label) in options) SegmentButton(label, isSelected(v), size) { onChange(v) }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
        for (row in options.chunked(columns)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
                for ((v, label) in row) SegmentButton(label, isSelected(v), size) { onChange(v) }
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RowScope.SegmentButton(label: String, selected: Boolean, size: SegmentedSize, onClick: () -> Unit) {
    val c = choiceColors(selected)
    Box(
        Modifier.weight(1f)
            .defaultMinSize(minHeight = Touch.min.dp)
            .choice(selected, Radius.md, onClick)
            .padding(
                vertical = (if (size == SegmentedSize.sm) Space.s2 else Space.s2_5).dp,
                horizontal = (if (size == SegmentedSize.sm) Space.s0_5 else Space.s1_5).dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = AppText.ui(if (size == SegmentedSize.sm) FontSize.sm else FontSize.md, FontWeight.bold),
            color = c.foreground, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
        )
    }
}

/** Başlık + açıklamalı büyük seçenek; `leading` soldaki simge (seçilince beyaz) */
@Composable
fun ChoiceCard(
    selected: Boolean,
    title: String,
    sub: String? = null,
    leading: (@Composable (Color) -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .choice(selected, Radius.lg, onClick)
            .padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke(if (selected) PaletteColor.white.color else ThemeColor.violetText.color)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
            Text(
                title, style = AppText.ui(FontSize.md, FontWeight.bold),
                color = if (selected) PaletteColor.white.color else ThemeColor.text.color,
            )
            if (sub != null) {
                Text(
                    sub, style = AppText.ui(FontSize.sm),
                    color = if (selected) PaletteColor.white.color.copy(alpha = 0.82f) else ThemeColor.textMuted.color,
                )
            }
        }
    }
}

/**
 * Tek şerit içinde eşit genişlikte seçenekler; seçili parça mor dolguyla kayar (iOS segmentli denetim gibi). Etkilediği
 * bilgiyle aynı kartın içinde kullanılır (İlerleme'deki Bu hafta / Bu ay / Tümü).
 */
@Composable
fun <T> SegmentTrack(value: T, options: List<Pair<T, String>>, onChange: (T) -> Unit) {
    val outer = Radius.md
    val inset = Space.s1
    val index = options.indexOfFirst { it.first == value }.coerceAtLeast(0)
    val d = if (reduceMotion()) 0 else (com.solvato.core.Motion.base * 1000).toInt()
    val pos by androidx.compose.animation.core.animateFloatAsState(index.toFloat(), tween(d, easing = EaseOut), label = "şerit")
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth()
            .background(ThemeColor.bg.color, rounded(outer))
            .border(Hairline, ThemeColor.border.color, rounded(outer))
            .padding(inset.dp),
    ) {
        val w = maxWidth / options.size
        Box(
            Modifier.offset(x = w * pos).width(w).height(Touch.min.dp)
                .background(PaletteColor.violet500.color, rounded(outer - inset)),
        )
        Row(Modifier.fillMaxWidth()) {
            for ((v, label) in options) {
                val on = v == value
                Box(
                    Modifier.weight(1f).height(Touch.min.dp)
                        .plainClick { onChange(v) }
                        .then(if (on) Modifier.semantics { selected = true } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, style = AppText.ui(FontSize.sm, FontWeight.semibold),
                        color = if (on) PaletteColor.white.color else ThemeColor.textMuted.color, maxLines = 1, softWrap = false,
                    )
                }
            }
        }
    }
}
