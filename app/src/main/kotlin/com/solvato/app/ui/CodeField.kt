// Kod giriş satırı (iOS UI/CodeField.swift): büyük harfli, harf aralıklı kod kutusu ve yanında düğme; hatalıysa kırmızı
// çerçeve ve altta açıklama. Yazılırken tire kendiliğinden eklenir (R31, `sanitize`); altta "Kodu yapıştır" (R30):
// panodaki mesajdan kodu bulup kutuya yazar. Öğretmen kodu (Uygula) ve Arkadaşına meydan oku (Kabul et) ekranlarında.
package com.solvato.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.core.FontSize
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch

@Composable
fun CodeField(
    code: String,
    onCode: (String) -> Unit,
    error: String,
    onError: (String) -> Unit,
    placeholder: String,
    label: String,
    button: String,
    /** Yazılanı düzelt (büyük harf, en çok N karakter) */
    sanitize: (String) -> String,
    /** Panodaki metinden kod */
    pasted: (String) -> String,
    onSubmit: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    fun submit() {
        onSubmit()
        focus.clearFocus()
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
            val shape = rounded(Radius.md)
            // iOS: harf aralığı 2 pt
            val style = AppText.mono(FontSize.md).lineHeight(1.5).copy(color = ThemeColor.text.color, letterSpacing = 2.sp)
            BasicTextField(
                code,
                {
                    onCode(sanitize(it))
                    onError("")
                },
                Modifier.weight(1f).semantics { contentDescription = label },
                textStyle = style,
                singleLine = true,
                cursorBrush = SolidColor(PaletteColor.violet500.color),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                decorationBox = { inner ->
                    Box(
                        Modifier.heightIn(min = Touch.min.dp)
                            .background(ThemeColor.fillStrong.color, shape)
                            .border(Hairline * 1.5f, if (error.isEmpty()) ThemeColor.borderStrong.color else PaletteColor.red500.color, shape)
                            .padding(vertical = Space.s3.dp, horizontal = Space.s3_5.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (code.isEmpty()) Text(placeholder, style = style, color = ThemeColor.textFaint.color)
                        inner()
                    }
                },
            )
            AppButton(button, variant = ButtonVariant.secondary, disabled = code.isBlank()) { submit() }
        }
        if (error.isNotEmpty()) Text(error, style = AppText.ui(FontSize.sm), color = ThemeColor.redText.color)
        Chip("Kodu yapıştır") {
            val text = clipboard.getText()?.text
            if (!text.isNullOrEmpty()) onCode(pasted(text))
        }
    }
}
