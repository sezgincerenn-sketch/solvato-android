// Küçük gösterim parçaları (iOS UI/Badges.swift; web src/ui/IconBadge.tsx, StatTile.tsx, StatPill.tsx): renkli kare
// zeminde ikon, istatistik kutusu ve üst bardaki gösterge hapı. Yıldızlar Shell.kt'de (Stars). Ölçüler web'dekiyle aynı;
// tasarım basamağı dışındaki sayılar (36, 26, 6…) web'den birebir.
package com.solvato.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.opacity
import com.solvato.core.BoxShadow
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor

/** Renkli kare zemin üstünde ikon (kart başlıkları, sonuç rozetleri) */
enum class BadgeSize(val box: Double, val icon: Double) { sm(36.0, 19.0), md(44.0, 22.0), lg(72.0, 36.0) }

@Composable
fun IconBadge(name: IconName, color: PaletteColor, size: BadgeSize = BadgeSize.md, glow: Boolean = false) {
    val shape = rounded(if (size == BadgeSize.lg) Radius.lg else Radius.md)
    var m = Modifier.size(size.box.dp).clearAndSetSemantics { }
    // web: box-shadow 0 0 28px
    if (glow) m = m.boxShadow(BoxShadow(0.0, 28.0, color.rgba.opacity(0.27)), shape)
    m = if (size == BadgeSize.lg) {
        m.cssGradient(listOf(color.opacity(0.25), color.opacity(0.08)), shape).border(Hairline, color.opacity(0.33), shape)
    } else {
        m.background(color.opacity(0.14), shape)
    }
    Box(m, contentAlignment = Alignment.Center) { Icon(name, color.color, size = size.icon) }
}

/** Küçük istatistik kutusu: büyük değer + altında etiket. Yan yana kutular eşit boyda olsun diye satır IntrinsicSize.Min ile sarılır. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null) {
    val shape = rounded(Radius.lg)
    Column(
        modifier.fillMaxHeight()
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(vertical = Space.s3.dp, horizontal = Space.s2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) Box(Modifier.padding(bottom = Space.s1.dp)) { icon() }
        Text(
            value, style = AppText.mono(FontSize.lg, FontWeight.heavy), color = ThemeColor.text.color,
            maxLines = 1, overflow = TextOverflow.Clip, textAlign = TextAlign.Center,
        )
        Text(
            label,
            Modifier.padding(top = Space.s0_5.dp),
            style = AppText.ui(FontSize.xs),
            color = ThemeColor.textSubtle.color,
            textAlign = TextAlign.Center,
        )
    }
}

/** Üst bardaki gösterge hapı: seri, XP. Renk anlamı sabit: seri = turuncu, XP = amber, henüz yok = soluk. */
enum class PillTone(val base: PaletteColor, val text: ThemeColor) {
    orange(PaletteColor.orange500, ThemeColor.orangeText),
    amber(PaletteColor.amber500, ThemeColor.amberText),
    muted(PaletteColor.slate400, ThemeColor.textMuted),
}

@Composable
fun StatPill(
    tone: PillTone,
    /** Sayı (mono yazılır), ör. "12" ya da "180 XP" */
    value: String,
    /** Ekran okuyucu için tam cümle, ör. "12 gün seri. Haftanı gör" */
    label: String,
    /** Verilmezse hap basılmaz, yalnız bilgi verir */
    onClick: (() -> Unit)? = null,
    /** TalkBack eylem adı (ör. "Seri hakkında bilgi") */
    hint: String? = null,
    leading: @Composable () -> Unit,
) {
    val shape = rounded(Radius.pill)
    Row(
        Modifier
            // ölçekten değil: hap en az 36 (web)
            .heightIn(min = 36.dp)
            .then(if (onClick != null) Modifier.plainClick(label = hint, onClick = onClick) else Modifier)
            .background(tone.base.opacity(0.12), shape)
            .border(Hairline, tone.base.opacity(0.3), shape)
            .padding(start = Space.s1_5.dp, end = Space.s3.dp)
            .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ölçekten değil: ikon kutusu 26 (web)
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { leading() }
        Text(value, style = AppText.mono(FontSize.sm, FontWeight.bold), color = tone.text.color, maxLines = 1, softWrap = false)
    }
}
