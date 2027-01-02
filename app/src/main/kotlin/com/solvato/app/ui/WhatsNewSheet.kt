// "Solfado'da yenilikler" (yenilikler.md): güncellemeden sonra Ana sayfada alttan açılan sayfa. Her yenilik kendi
// sayfasında (yana kaydırılır): çizim, ad, bir cümle; "Dene" o özelliği açar. Kullanan: AppRoot. Metinler ve hedefler
// core WhatsNew; aşağı çekmek, dışına dokunmak ve sistem geri tuşu "Kapat" gibi. iOS: UI/WhatsNewSheet.swift.
package com.solvato.app.ui

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.notation.DrawingView
import com.solvato.app.screens.lessons.FifthsCircle
import com.solvato.core.CategoryColor
import com.solvato.core.CircleOfFifths
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.NotationLayout
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.WhatsNew
import com.solvato.core.WhatsNewItem
import com.solvato.core.WhatsNewTarget
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(onClose: () -> Unit, onTry: (WhatsNewItem) -> Unit) {
    val items = WhatsNew.items
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pager = rememberPagerState { items.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    // Önce aşağı kayar, sonra kapanır
    fun hide(then: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { then() }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = ThemeColor.bg.color) {
        Column(Modifier.padding(bottom = Space.s4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Büyük yazıda sığmazsa içerik kayar, düğmeler ekranda kalır
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = Space.s4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
            ) {
                Text(
                    WhatsNew.title, Modifier.semantics { heading() },
                    style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.violetText.color,
                )
                // Üç sayfa da kurulu: yüksekliği en uzunu belirler, sayfa çevrilince pencere oynamaz
                HorizontalPager(pager, beyondViewportPageCount = items.size, verticalAlignment = Alignment.Top) { Page(items[it]) }
                Dots(page, items.size)
            }
            Row(Modifier.padding(horizontal = Space.s5.dp), horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
                AppButton(WhatsNew.leftTitle(page), Modifier.weight(1f), variant = ButtonVariant.secondary, block = true) {
                    if (WhatsNew.isLast(page)) hide(onClose) else scope.launch { pager.animateScrollToPage(page + 1) }
                }
                AppButton(
                    WhatsNew.tryIt, Modifier.weight(1f).semantics { contentDescription = WhatsNew.tryLabel(items[page]) }, block = true,
                ) { hide { onTry(items[page]) } }
            }
        }
    }
}

@Composable
private fun Page(item: WhatsNewItem) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Space.s5.dp).semantics(mergeDescendants = true) { },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
    ) {
        Art(item.target)
        Text(
            item.title, Modifier.padding(top = Space.s2.dp),
            style = AppText.ui(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color, textAlign = TextAlign.Center,
        )
        Text(item.text, style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Dots(page: Int, count: Int) {
    Row(
        Modifier.clearAndSetSemantics { contentDescription = WhatsNew.position(page) },
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
    ) {
        repeat(count) { i ->
            // ölçekten değil: açık sayfanın noktası 18, ötekiler 6 (iOS)
            val w by animateDpAsState(if (i == page) 18.dp else 6.dp, tween(300, easing = EaseInOut), label = "nokta")
            Box(
                // ölçekten değil: nokta yüksekliği 6 (iOS)
                Modifier.width(w).height(6.dp)
                    .background(if (i == page) PaletteColor.violet500.color else ThemeColor.fillStronger.color, rounded(Radius.pill)),
            )
        }
    }
}

/** Yeniliğin çizimi: uygulamadaki gerçek parçalardan (nota grupları, çember, paylaşılan mesaj); süs, okunmaz */
@Composable
private fun Art(target: WhatsNewTarget) {
    val tint = when (target) {
        WhatsNewTarget.rhythm -> CategoryColor.rhythm.base
        WhatsNewTarget.fifths -> PaletteColor.violet500
        WhatsNewTarget.challenge -> PaletteColor.green500
    }
    val shape = rounded(Radius.lg)
    Box(
        Modifier.fillMaxWidth()
            // ölçekten değil: çizim alanı üç sayfada aynı (iOS 190)
            .height(190.dp)
            .background(tint.opacity(0.1), shape)
            .border(Hairline, tint.opacity(0.25), shape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        when (target) {
            WhatsNewTarget.rhythm -> Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                for (p in WhatsNew.samplePatterns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
                        val drawing = remember(p.beat) { NotationLayout.rhythmFigure(p.beat) }
                        // ölçekten değil: nota grubu sütunu (CityRhythmLesson, iOS 64)
                        Box(Modifier.width(64.dp), contentAlignment = Alignment.Center) { DrawingView(drawing) }
                        Text(
                            p.syllables.joinToString("·"),
                            style = AppText.uiFixed(FontSize.lg, FontWeight.bold), color = ThemeColor.text.color,
                        )
                    }
                }
            }
            // Dersteki çember, küçültülmüş (yazıları orantılı kalsın)
            // ölçekten değil: 300 çizilip 171'e iner (iOS)
            WhatsNewTarget.fifths -> Box(Modifier.size(171.dp), contentAlignment = Alignment.Center) {
                // ölçekten değil: 300 çizilip 171'e iner (iOS)
                Box(Modifier.requiredSize(300.dp).scale(0.57f)) { FifthsCircle(CircleOfFifths.initialSlot) { } }
            }
            WhatsNewTarget.challenge -> Text(
                WhatsNew.sampleMessage,
                Modifier.background(ThemeColor.surface.color, shape).border(Hairline, ThemeColor.border.color, shape).padding(Space.s4.dp),
                style = AppText.uiFixed(FontSize.sm, FontWeight.semibold).lineHeight(1.7), color = ThemeColor.text.color,
            )
        }
    }
}
