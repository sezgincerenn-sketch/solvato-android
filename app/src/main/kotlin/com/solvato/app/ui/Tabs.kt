// Alt menü (iOS UI/SystemTabs.swift, gezinme.md R13): dört sekme. Telefonda altta iPhone'un sekme çubuğu düzeni (simge +
// küçük ad, seçili sekme mor ve dolu simge); tablette (en kısa kenar ≥ 600 dp) iPad'deki gibi üstte ortada sekme
// kapsülü. Açık sekmeye tekrar dokununca sayfa en üste kayar (AppModel.selectTab). Simgeler Apple'ın ev, sütun grafiği,
// kitap ve kişi simgelerinin karşılığı. Kullanıldığı yer: AppRoot (yalnız sekme köklerinde; alt ekranlarda ve turlarda yok).
package com.solvato.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.core.BoxShadow
import com.solvato.core.FontWeight
import com.solvato.core.PathCommand
import com.solvato.core.Radius
import com.solvato.core.SVGPath
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch

/** Alt menünün dört sekmesi (gezinme.md R13) */
enum class NavTab(val label: String, val path: String) {
    home("Ana sayfa", "M3 10.5L12 3l9 7.5V21h-6.5v-6.5h-5V21H3z"),
    dashboard("İlerleme", "M4 13h4v8H4zM10 8h4v13h-4zM16 3h4v18h-4z"),
    study("Öğren", "M12 6.5C10 4.8 7.3 4 4 4v14c3.3 0 6 .8 8 2.5 2-1.7 4.7-2.5 8-2.5V4c-3.3 0-6 .8-8 2.5zM12 6.5v14"),
    profile("Profil", "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 21c0-4 3.6-6.5 8-6.5s8 2.5 8 6.5z");

    val rawValue: String get() = name

    val shape: Path by lazy { ParsedPaths.path(runCatching { SVGPath.parse(path) }.getOrDefault(emptyList<PathCommand>())) }

    companion object {
        fun from(raw: String): NavTab? = entries.firstOrNull { it.name == raw }
    }
}

/** Tablet: en kısa kenar ≥ 600 dp (android.md "Tablet") */
@Composable
fun isTablet(): Boolean = LocalConfiguration.current.smallestScreenWidthDp >= 600

@Composable
private fun TabSymbol(tab: NavTab, selected: Boolean, size: Double) {
    val c = if (selected) ThemeColor.violetText.color else ThemeColor.textMuted.color
    SvgShape(tab.shape, Modifier.size(size.dp), fill = if (selected) c else null, stroke = c, strokeWidth = 1.8)
}

/** Telefon: altta sekme çubuğu (iPhone sekme çubuğu ölçüleri: 49 yükseklik, 10 punto ad) */
@Composable
fun BottomTabs(active: NavTab, onSelect: (NavTab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(ThemeColor.surface.color).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(Hairline).background(ThemeColor.border.color))
        Row(Modifier.fillMaxWidth().height(TabMetrics.barHeight.dp).coachTarget("nav")) {
            for (t in NavTab.entries) {
                val on = t == active
                Column(
                    Modifier.weight(1f).height(TabMetrics.barHeight.dp)
                        .plainClick(role = Role.Tab) { onSelect(t) }
                        .semantics { selected = on; contentDescription = t.label }
                        .padding(top = Space.s1_5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
                ) {
                    TabSymbol(t, on, TabMetrics.icon)
                    Text(
                        t.label,
                        style = AppText.uiFixed(TabMetrics.label, FontWeight.medium),
                        color = if (on) ThemeColor.violetText.color else ThemeColor.textMuted.color,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Tablet: üstte ortada sekme kapsülü (iPad sekme çubuğu) */
@Composable
fun TopTabs(active: NavTab, onSelect: (NavTab) -> Unit) {
    val pill = rounded(Radius.pill)
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = Space.s2.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.coachTarget("nav").boxShadow(BoxShadow.card, pill)
                .background(ThemeColor.surface.color, pill)
                .border(Hairline, ThemeColor.border.color, pill)
                .padding(Space.s1.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
        ) {
            for (t in NavTab.entries) {
                val on = t == active
                Row(
                    Modifier.height(TabMetrics.capsuleItem.dp)
                        .plainClick(role = Role.Tab) { onSelect(t) }
                        .background(if (on) ThemeColor.fillStronger.color else ThemeColor.fill.color.copy(alpha = 0f), pill)
                        .semantics { selected = on; contentDescription = t.label }
                        .padding(horizontal = Space.s4.dp),
                    horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        t.label,
                        style = AppText.ui(TabMetrics.capsuleLabel, if (on) FontWeight.semibold else FontWeight.medium),
                        color = if (on) ThemeColor.violetText.color else ThemeColor.text.color,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Sekme çubuğu ölçüleri (iOS sistem çubuğu: 49 pt çubuk, 25 pt simge, 10 pt ad; iPad kapsülü 36 pt, 15 pt ad) */
object TabMetrics {
    const val barHeight = 49.0
    const val icon = 24.0
    const val label = 10.0
    const val capsuleItem = 36.0
    const val capsuleLabel = 15.0
    /** Tablette içeriğin kapsülün altında başladığı yükseklik */
    const val capsuleSpace = Touch.min + Space.s2 * 2
}
