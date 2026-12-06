// "Telefonu yan çevir, klavye büyüsün" ipucu (iOS UI/Motion.swift RotateHintView, web components/RotateHint.tsx): telefon
// simgesi 2,4 sn'de bir yana yatıp geri döner, sağ üstte amber dönüş oku. Soru ve akor turlarında klavyeyle cevaplarken
// ilk 3 turda mesaj alanında görünür; dokununca kapanır.
package com.solvato.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.opacity
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.SVGPath
import com.solvato.core.Space
import com.solvato.core.ThemeColor

private object RotateHintMetrics {
    /** Simge kutusu (web SVG 34×34) */
    const val icon = 34.0
}

@Composable
fun RotateHintView(inset: Boolean = true, onClose: () -> Unit) {
    val reduce = reduceMotion()
    val box = rounded(Radius.md)
    // 0–%15 dik, %45–70 yan, %100 dik; her aralık ease-in-out
    val angle = if (reduce) 0f else {
        val tr = rememberInfiniteTransition(label = "yan-cevir")
        val a by tr.animateFloat(
            0f, 0f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 2400
                    0f at 0 using EaseInOut
                    0f at 360 using EaseInOut
                    -90f at 1080 using EaseInOut
                    -90f at 1680 using EaseInOut
                },
                RepeatMode.Restart,
            ),
            label = "yan-cevir",
        )
        a
    }
    Row(
        Modifier
            .padding(horizontal = (if (inset) Space.s4 else 0.0).dp)
            .padding(bottom = (if (inset) Space.s2_5 else 0.0).dp)
            .slideUpOnAppear()
            .fillMaxWidth()
            .plainClick(onClick = onClose)
            .background(PaletteColor.violet500.opacity(0.12), box)
            .border(Hairline, PaletteColor.violet500.opacity(0.3), box)
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp)
            .clearAndSetSemantics {
                contentDescription = "Telefonu yan çevirirsen klavye büyür. Kapatmak için dokun."
                role = Role.Button
                onClick { onClose(); true }
            },
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(RotateHintMetrics.icon.dp)) {
            PhoneIcon(Modifier.size(RotateHintMetrics.icon.dp).graphicsLayer { rotationZ = angle })
            ArrowIcon(Modifier.size(RotateHintMetrics.icon.dp))
        }
        Text(
            "Telefonu yan çevir, klavye büyüsün",
            Modifier.weight(1f),
            style = AppText.ui(FontSize.sm, FontWeight.semibold),
            color = ThemeColor.violetTextSoft.color,
        )
        Text("✕", style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color)
    }
}

/** 34×34 SVG: telefon gövdesi ve ekranda küçük klavye (döndürme merkezi 17, 17) */
@Composable
private fun PhoneIcon(modifier: Modifier) {
    val body = PaletteColor.violet400.color
    val screen = PaletteColor.violet400.opacity(0.35)
    val line = PaletteColor.slate900.color
    Canvas(modifier) {
        val k = size.width / RotateHintMetrics.icon.toFloat()
        scale(k, pivot = Offset.Zero) {
            drawRoundRect(body, Offset(10f, 3f), Size(14f, 28f), CornerRadius(3f), style = Stroke(2f))
            drawRoundRect(screen, Offset(12f, 20f), Size(10f, 7f), CornerRadius(1f))
            for (x in listOf(14.5f, 17f, 19.5f)) drawLine(line, Offset(x, 20f), Offset(x, 27f), 0.8f)
        }
    }
}

/** Sağ üstte amber dönüş oku (web'deki yollar) */
@Composable
private fun ArrowIcon(modifier: Modifier) {
    val color = PaletteColor.amber400.color
    val paths = listOf("M27 9 A 12 12 0 0 1 30 17", "M30.5 13.5 L 30 17.2 L 26.6 15.8").map {
        ParsedPaths.path(runCatching { SVGPath.parse(it) }.getOrDefault(emptyList()))
    }
    Canvas(modifier) {
        val k = size.width / RotateHintMetrics.icon.toFloat()
        scale(k, pivot = Offset.Zero) {
            for (p in paths) drawPath(p, color, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
