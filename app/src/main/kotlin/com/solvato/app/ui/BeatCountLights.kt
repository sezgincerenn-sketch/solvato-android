// Metronom sayma ışıkları (1–4): o anki vuruş renkli ve biraz büyük. Ritmi Tut ve Kelimelerle ritim dersindeki
// "Birlikte vur" kullanır. TalkBack'te okunmaz (tıklar zaten duyuluyor). iOS karşılığı UI/BeatCountLights.swift.
package com.solvato.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.CategoryColor
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Space
import com.solvato.core.ThemeColor

@Composable
fun BeatCountLights(count: Int?, accent: PaletteColor = CategoryColor.rhythm.base, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp, Alignment.CenterHorizontally),
    ) {
        for (n in 1..4) {
            val on = count == n
            Box(
                // ölçekten değil: sayma ışığı 40 (iOS)
                Modifier.scale(if (on) 1.15f else 1f).size(40.dp)
                    .background(if (on) accent.color else ThemeColor.fillStrong.color, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$n", style = AppText.monoFixed(FontSize.md, FontWeight.heavy),
                    color = if (on) PaletteColor.white.color else ThemeColor.textMuted.color,
                )
            }
        }
    }
}
