// Bugün kartındaki günlük hedef çubuğu (iOS UI/PercentRing.swift GoalBar, web src/ui/GoalBar.tsx): hedef kadar bölme,
// her bölme bir soru; dolu bölme mor, hedef tamamsa hepsi yeşil. Kutu sayısı arttıkça aralık daralır.
package com.solvato.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.solvato.app.design.color
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.ThemeColor

@Composable
fun GoalBar(
    /** Dolu bölme (HomeContent.goalSegments) */
    filled: Int,
    /** Bölme sayısı (HomeContent.goalBoxes) */
    total: Int,
    done: Boolean,
    /** "20 soruluk hedefin 12 sorusu çözüldü" */
    label: String,
) {
    // Aralık: 10 → 4, 20 → 3, 30 → 2, daha çok → 1,5
    val gap = if (total <= 10) 4.0 else if (total <= 20) 3.0 else if (total <= 30) 2.0 else 1.5
    val on = (if (done) PaletteColor.green500 else PaletteColor.violet500).color
    val off = ThemeColor.fillStronger.color
    val shape = rounded(Radius.xs)
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(gap.dp),
    ) {
        repeat(total) { i ->
            val c by animateColorAsState(if (i < filled) on else off, tween(300, easing = EaseOut), label = "hedef")
            // ölçekten değil: bölme yüksekliği 10 (web)
            Box(Modifier.weight(1f).height(10.dp).background(c, shape))
        }
    }
}
