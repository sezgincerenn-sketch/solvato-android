// Öğren › Terimler dersleri (iOS Screens/Lessons/TermsLesson.swift): tek bir terim grubunun listesi (sembol eğik ve kalın
// serif, ad, anlamı). Veri core Terms.
package com.solvato.app.screens.lessons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.tracking
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.panel
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Space
import com.solvato.core.TermGroup
import com.solvato.core.ThemeColor

@Composable
fun TermsLesson(group: TermGroup) {
    val border = ThemeColor.border.color
    Column(Modifier.fillMaxWidth().panel(), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
        for (item in group.items) {
            Row(
                Modifier.fillMaxWidth()
                    .drawBehind {
                        val y = size.height - Hairline.toPx() / 2
                        drawLine(border, Offset(0f, y), Offset(size.width, y), Hairline.toPx())
                    }
                    .semantics(mergeDescendants = true) {}
                    .padding(vertical = Space.s2_5.dp, horizontal = Space.s4.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    item.symbol,
                    // ölçekten değil: sembol sütunu en az 52 (iOS)
                    Modifier.widthIn(min = 52.dp),
                    style = AppText.term(FontSize.md, FontWeight.bold).tracking(0.01).lineHeight(1.5), color = group.color.color,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
                    if (item.name.lowercase() != item.symbol.lowercase()) {
                        Text(item.name, style = AppText.ui(FontSize.sm, FontWeight.semibold).lineHeight(1.5), color = ThemeColor.textSecondary.color)
                    }
                    Text(item.meaning, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color)
                }
            }
        }
    }
}
