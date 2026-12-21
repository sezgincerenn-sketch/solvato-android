// Düğme ve kart: tüm ekranlarda aynı boy, köşe ve renk kuralları (iOS UI/AppButton.swift, UI/AppCard.swift; web
// src/ui/Button.tsx, Card.tsx). Paylaşım düğmesi Android paylaşım penceresini açar (metne mağaza satırı eklenir).
package com.solvato.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.core.AppStoreLink
import com.solvato.core.BoxShadow
import com.solvato.core.Brand
import com.solvato.core.BrandGradient
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch

enum class ButtonVariant { primary, success, secondary, ghost }
enum class ButtonSize { md, lg }

fun rounded(r: Double) = RoundedCornerShape(r.dp)

/** Basınca hafif saydamlaşan, dalgasız tıklama (iOS düz düğme gibi) */
fun Modifier.plainClick(enabled: Boolean = true, role: Role = Role.Button, label: String? = null, onClick: () -> Unit): Modifier =
    this.then(
        Modifier.clickable(
            interactionSource = null,
            indication = PressDim,
            enabled = enabled,
            onClickLabel = label,
            role = role,
            onClick = onClick,
        ),
    )

@Composable
fun AppButton(
    title: String,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.primary,
    size: ButtonSize = ButtonSize.md,
    block: Boolean = false,
    disabled: Boolean = false,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val shape = rounded(if (size == ButtonSize.lg) Radius.lg else Radius.md)
    val fg = when (variant) {
        ButtonVariant.primary -> Brand.onPrimary.color
        ButtonVariant.success -> PaletteColor.white.color
        ButtonVariant.secondary -> ThemeColor.textSecondary.color
        ButtonVariant.ghost -> ThemeColor.textMuted.color
    }
    var m = modifier
        .plainClick(enabled = !disabled, onClick = onClick)
        .alpha(if (disabled) 0.5f else 1f)
        .then(if (variant == ButtonVariant.primary) Modifier.boxShadow(BoxShadow.glow(Brand.primary, 0.45), shape) else Modifier)
    m = when (variant) {
        ButtonVariant.primary -> m.cssGradient(BrandGradient.primaryFlat, shape)
        ButtonVariant.success -> m.cssGradient(BrandGradient.success, shape)
        ButtonVariant.secondary -> m.background(ThemeColor.fillStrong.color, shape).border(Hairline, ThemeColor.border.color, shape)
        ButtonVariant.ghost -> m
    }
    Row(
        m.then(if (block) Modifier.fillMaxWidth() else Modifier)
            .defaultMinSize(minHeight = Touch.min.dp)
            .padding(
                vertical = (if (size == ButtonSize.lg) Space.s4 else Space.s3).dp,
                horizontal = (if (size == ButtonSize.lg) Space.s5 else Space.s4).dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(Space.s2.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.invoke()
        // Web: düğme satır yüksekliği 1,5 (md düğme 48)
        Text(title, style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = fg)
    }
}

/** Paylaşım düğmesi: Android paylaşım penceresini açar (web shareWithToast) */
@Composable
fun AppShareButton(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.primary,
    block: Boolean = false,
    /** Paylaşım metninin son satırı: meydan okumayı uygulamada açan bağlantı (meydan-okuma-baglantisi.md) */
    link: String? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    AppButton(title, modifier, variant, block = block, icon = icon) { shareText(context, text, link) }
}

/** Android paylaşım penceresi; metnin sonuna mağaza satırı (meydan okumalarda en sona uygulamayı açan bağlantı) eklenir */
fun shareText(context: android.content.Context, text: String, link: String? = null) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, AppStoreLink.appended(text, link))
    context.startActivity(Intent.createChooser(send, null))
}

/** Kart: hafif dolgulu yüzey. `tone` verilirse o rengin açık tonuyla çerçevelenir. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    tone: PaletteColor? = null,
    padding: Double = Space.s4,
    content: @Composable () -> Unit,
) {
    val shape = rounded(Radius.lg)
    Box(
        modifier.fillMaxWidth()
            .background(tone?.opacity(0.06) ?: ThemeColor.fill.color, shape)
            .border(Hairline, tone?.opacity(0.3) ?: ThemeColor.border.color, shape)
            .padding(padding.dp),
    ) { content() }
}
