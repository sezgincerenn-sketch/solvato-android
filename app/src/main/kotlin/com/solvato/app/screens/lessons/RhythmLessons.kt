// Öğren › Ritim dersleri (iOS Screens/Lessons/RhythmLessons.swift): nota değerleri (temel fikir + vuruş çubukları), nota
// ağacı, sus işaretleri, noktalı nota. Aynı dosyada ezber kartlarının ortak çerçevesi (MemoCard, MemoSub; akor dersleri de
// kullanır). Nota ve sus çizimleri NotationView ile (altın tabloyla aynı).
package com.solvato.app.screens.lessons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.NotationView
import com.solvato.app.ui.panel
import com.solvato.app.ui.rounded
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import java.util.Locale

private class NoteValue(
    val kind: String,
    val n: Int,
    val name: String,
    val beats: Double,
    /** Nota ağacı / sus kartındaki yazım */
    val beatsShort: String,
    val rest: String,
    val color: PaletteColor,
)

private val values = listOf(
    NoteValue("whole", 1, "Birlik", 4.0, "4", "wr", PaletteColor.violet500),
    NoteValue("half", 2, "İkilik", 2.0, "2", "hr", PaletteColor.blue500),
    NoteValue("quarter", 4, "Dörtlük", 1.0, "1", "qr", PaletteColor.cyan500),
    NoteValue("eighth", 8, "Sekizlik", 0.5, "½", "er", PaletteColor.amber500),
    NoteValue("sixteenth", 16, "Onaltılık", 0.25, "¼", "sr", PaletteColor.pink500),
)

private val tr = Locale.forLanguageTag("tr")

/** Basit nota simgesi (34×40 görünüm kutusu; web NoteIcon / NoteGlyph) */
@Composable
private fun NoteGlyph(kind: String, color: Color, width: Double = 34.0, head: Float = 2.4f, stem: Float = 2.2f) {
    Canvas(Modifier.size(width.dp, (width * 40 / 34).dp).clearAndSetSemantics {}) {
        scale(size.width / 34f, size.height / 40f, pivot = Offset.Zero) {
            val hollow = kind == "whole" || kind == "half"
            rotate(-20f, pivot = Offset(13f, 31f)) {
                if (!hollow) drawOval(color, Offset(5f, 25.5f), Size(16f, 11f))
                drawOval(color, Offset(5f, 25.5f), Size(16f, 11f), style = Stroke(head))
            }
            if (kind != "whole") drawLine(color, Offset(20.5f, 29f), Offset(20.5f, 4f), stem)
            val flags = when (kind) { "eighth" -> 1; "sixteenth" -> 2; else -> 0 }
            for (i in 0 until flags) {
                val o = i * 7f
                val f = Path().apply {
                    moveTo(20.5f, 4f + o)
                    cubicTo(27f, 10f + o, 29f, 16f + o, 26f, 22f + o)
                }
                drawPath(f, color, style = Stroke(stem))
            }
        }
    }
}

private fun beatText(b: Double): String = when (b) {
    0.5 -> "½ vuruş"
    0.25 -> "¼ vuruş"
    else -> "${b.toInt()} vuruş"
}

/** Küçük başlık (web memo `label`): büyük harf, harf aralıklı */
@Composable
internal fun MemoLabel(t: String) = Text(
    t, style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(0.08), color = ThemeColor.textMuted.color,
)

/** Ders: Nota değerleri (RhythmMemo learn + NoteTree) */
@Composable
fun RhythmValuesLesson() {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
            MemoLabel("NOTA DEĞERLERİ VE VURUŞ SÜRELERİ")
            Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                MemoBox {
                    Text("Temel fikir", style = AppText.ui(FontSize.sm, FontWeight.bold).lineHeight(1.6), color = ThemeColor.textSoft.color)
                    Text(
                        buildAnnotatedString {
                            append("Her nota ne kadar süreceğini söyler. Süre “vuruş” ile sayılır. Her nota bir öncekinin ")
                            withStyle(SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) { append("yarısı") }
                            append(" kadar sürer. Aşağıdaki örneklerde dörtlük nota = 1 vuruş kabul edilir (4/4 ölçüde).")
                        },
                        style = AppText.ui(FontSize.sm).lineHeight(1.6), color = ThemeColor.textSecondary.color,
                    )
                }
                for (v in values) {
                    MemoBox(Modifier.clearAndSetSemantics { contentDescription = "${v.name}, ${beatText(v.beats)}" }) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp), verticalAlignment = Alignment.CenterVertically) {
                            // ölçekten değil: simge sütunu 40 (iOS)
                            Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) { NoteGlyph(v.kind, v.color.color) }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                                    Text(v.name, Modifier.weight(1f), style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.textSoft.color)
                                    Text(beatText(v.beats), style = AppText.ui(FontSize.sm, FontWeight.heavy), color = v.color.color)
                                }
                                BeatBar(v)
                            }
                        }
                    }
                }
            }
        }
        NoteTreeCard()
    }
}

/** Vuruş çubuğu: 4 vuruşun ne kadarı (en az 4) */
@Composable
private fun BeatBar(v: NoteValue) {
    // ölçekten değil: çubuk 8 (iOS)
    Box(Modifier.fillMaxWidth().height(8.dp).panel(PaletteColor.slate400.opacity(0.2), null, Radius.xs)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // ölçekten değil: en kısa çubuk 4 (iOS)
            val w = maxOf(4.dp, maxWidth * (v.beats / 4).toFloat())
            Box(Modifier.width(w).fillMaxHeight().background(v.color.color, rounded(Radius.xs)))
        }
    }
}

/** Nota değerleri kartı (web memoCard): yüzey, orta köşe */
@Composable
private fun MemoBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().panel().padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp),
        content = content,
    )
}

/** Ezber görsellerinin ortak kartı (web MemoVisuals `card`, `title`) */
@Composable
internal fun MemoCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().panel(radius = Radius.lg)
            .padding(start = Space.s3_5.dp, end = Space.s3_5.dp, top = Space.s3_5.dp, bottom = Space.s4.dp),
    ) {
        Text(title, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
        content()
    }
}

/** MemoVisuals açıklama yazısı (sm, soluk, satır yüksekliği 1.5) */
@Composable
internal fun MemoSub(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color)

/** Nota ağacı: her satır bir öncekinin iki katı nota, toplam süre aynı */
@Composable
fun NoteTreeCard() {
    MemoCard("Nota ağacı") {
        MemoSub("Her satırın toplam süresi aynı: 4 vuruş. Aşağı indikçe nota sayısı ikiye katlanır.", Modifier.padding(bottom = Space.s2_5.dp))
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
            for (v in values) {
                val label = "${v.n} ${v.name.lowercase(tr)}"
                Row(
                    Modifier.clearAndSetSemantics { contentDescription = label },
                    horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        // ölçekten değil: ad sütunu en az 74; büyük yazıda genişler (iOS)
                        Modifier.widthIn(min = 74.dp),
                        style = AppText.ui(FontSize.sm, FontWeight.bold), color = v.color.color,
                    )
                    // ölçekten değil: 16'lıkta 1, diğerlerinde 2 aralık (iOS)
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(if (v.n >= 16) 1.dp else 2.dp)) {
                        repeat(v.n) {
                            Box(
                                // ölçekten değil: hücre 34 (iOS)
                                Modifier.weight(1f).height(34.dp).panel(v.color.opacity(0x1F / 255.0), v.color.opacity(0x55 / 255.0), Radius.xs)
                                    .clipToBounds(),
                                contentAlignment = Alignment.Center,
                            ) {
                                NoteGlyph(v.kind, v.color.color, if (v.n >= 16) 11.0 else if (v.n >= 8) 16.0 else 22.0, 2.6f, 2.4f)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Ders: Sus işaretleri */
@Composable
fun RestsCard() {
    MemoCard("Sus işaretleri") {
        MemoSub("Her notanın aynı süren bir susu var.", Modifier.padding(bottom = Space.s1_5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
            for (v in values) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    NotationView(v.rest, maxW = 64.0)
                    Text(v.name, style = AppText.ui(FontSize.xs, FontWeight.bold), color = v.color.color)
                    Text("${v.beatsShort} vuruş", style = AppText.ui(FontSize.xs), color = ThemeColor.textMuted.color)
                }
            }
        }
    }
}

/** Ders: Noktalı notalar */
@Composable
fun DottedCard() {
    MemoCard("Noktalı nota") {
        MemoSub("Nokta, notaya kendi yarısı kadar süre ekler.")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { NotationView("h. = h + q", maxW = 200.0) }
        val violet = ThemeColor.violetText.color
        val bold = SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = violet)
        Text(
            buildAnnotatedString {
                append("Noktalı ikilik = 2 + 1 = ")
                withStyle(bold) { append("3 vuruş") }
                append(" · Noktalı dörtlük = ")
                withStyle(bold) { append("1½ vuruş") }
            },
            // ölçekten değil: çizimin alt boşluğuna 6 yaklaşır (iOS -6)
            Modifier.fillMaxWidth().offsetUp(6),
            style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
        )
    }
}

/** Yukarı kaydırma (iOS negatif dolgu): yerleşimde yer kaplamaz */
private fun Modifier.offsetUp(v: Int): Modifier = layout { m, c ->
    val p = m.measure(c)
    val d = (v * density).toInt()
    layout(p.width, maxOf(0, p.height - d)) { p.place(0, -d) }
}
