// Ayarlar › Yardım ve destek › Bize yaz (iOS Screens/ContactScreen.swift + Support/SupportNetwork.swift;
// kullanici-testi-revize-2.md §4): uygulama içinde mesaj formu; adresimiz hiçbir yerde görünmez. Mesaj kutusu (en çok
// 1000 karakter, sayaç), isteğe bağlı e-posta ve 13 yaş notu, "Gönder" (mesaj boşken pasif). Gönderilince teşekkür ve
// form temizlenir; internet yoksa metin kalır. Metinler ve denetim core SupportContent'te (testli). Ağ isteği yalnız
// kullanıcı "Gönder"e basınca, yalnız SupportConfig.serverBase adresine.
package com.solvato.app.screens

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.opacity
import com.solvato.app.observedModel
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.app.ui.rounded
import com.solvato.core.AppModel
import com.solvato.core.DeviceForm
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.SupportConfig
import com.solvato.core.SupportContent
import com.solvato.core.SupportSendResult
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import com.solvato.core.graphemeCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun ContactScreen(model: AppModel) {
    observedModel()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val announcer = rememberAnnouncer()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SupportSendResult?>(null) }
    val emailOK = SupportContent.isValidEmail(email)
    val canSend = SupportContent.canSend(message, email) && !sending

    fun send() {
        if (!SupportContent.canSend(message, email) || sending) return
        focus.clearFocus()
        sending = true
        result = null
        scope.launch {
            val r = SupportNetwork.send(context, message, email)
            sending = false
            result = r
            if (SupportContent.clearsForm(r)) {
                message = ""
                email = ""
            }
            announcer.post(SupportContent.resultText(r))
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = Space.s8.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
    ) {
        Text(SupportContent.intro, style = AppText.ui(FontSize.md), color = ThemeColor.textSecondary.color)

        Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            Label(SupportContent.messageLabel)
            Field(
                message, SupportContent.messageLabel, SupportContent.messagePlaceholder, error = false, multiline = true,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            ) { v ->
                message = SupportContent.limited(v)
                if (result != null && !(result == SupportSendResult.sent && message.isEmpty())) result = null
            }
            Text(
                SupportContent.counter(message),
                Modifier.fillMaxWidth().semantics {
                    contentDescription = "${graphemeCount(message)} karakter, en çok ${SupportContent.maxLength}"
                },
                style = AppText.mono(FontSize.xs), color = ThemeColor.textSubtle.color, textAlign = TextAlign.End,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            Label(SupportContent.emailLabel)
            Field(
                email, SupportContent.emailLabel, SupportContent.emailPlaceholder, error = !emailOK, multiline = false,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            ) { v -> email = v.take(SupportContent.emailMaxLength) }
            if (!emailOK) Text(SupportContent.emailInvalid, style = AppText.ui(FontSize.sm), color = ThemeColor.redText.color)
            Text(SupportContent.emailNote, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
        }

        AppButton(if (sending) SupportContent.sending else SupportContent.send, block = true, disabled = !canSend, onClick = ::send)

        val r = result
        AnimatedVisibility(r != null, enter = fadeIn(), exit = fadeOut()) {
            if (r != null) {
                val ok = r == SupportSendResult.sent
                Text(
                    SupportContent.resultText(r),
                    Modifier.fillMaxWidth()
                        .background((if (ok) PaletteColor.green500 else PaletteColor.red500).opacity(0.1), rounded(Radius.md))
                        .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp),
                    style = AppText.ui(FontSize.sm, FontWeight.semibold),
                    color = (if (ok) ThemeColor.greenText else ThemeColor.redText).color,
                )
            }
        }
    }
}

@Composable
private fun Label(t: String) {
    Text(t, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.textSecondary.color)
}

/** Form kutusu: dolgu, köşe ve çerçeve (hatalıysa kırmızı) */
@Composable
private fun Field(
    value: String,
    label: String,
    placeholder: String,
    error: Boolean,
    multiline: Boolean,
    keyboard: KeyboardOptions,
    onChange: (String) -> Unit,
) {
    val shape = rounded(Radius.md)
    val style = AppText.ui(FontSize.md)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = style.copy(color = ThemeColor.text.color),
        singleLine = !multiline,
        minLines = if (multiline) 6 else 1,
        maxLines = if (multiline) 12 else 1,
        cursorBrush = SolidColor(PaletteColor.violet500.color),
        keyboardOptions = keyboard,
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = Touch.min.dp)
                    .background(ThemeColor.fillStrong.color, shape)
                    // ölçekten değil: form kutusu çerçevesi 1,5 (iOS)
                    .border(1.5.dp, if (error) PaletteColor.red500.color else ThemeColor.borderStrong.color, shape)
                    .padding(vertical = Space.s3.dp, horizontal = Space.s3_5.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = style, color = ThemeColor.textFaint.color)
                inner()
            }
        },
    )
}

/** "Bize yaz" gönderimi: kendi sunucumuza tek HTTPS isteği, çerez ve önbellek yok */
private object SupportNetwork {
    suspend fun send(context: Context, message: String, email: String): SupportSendResult = withContext(Dispatchers.IO) {
        val base = SupportConfig.serverBase ?: return@withContext SupportSendResult.failed
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        @Suppress("DEPRECATION")
        val code = info?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() } ?: 0
        val version = "${info?.versionName ?: ""} ($code)"
        val tablet = context.resources.configuration.smallestScreenWidthDp >= 600
        val body = SupportContent.body(
            message, email, version, Build.VERSION.RELEASE ?: "", if (tablet) DeviceForm.tablet else DeviceForm.phone,
        )
        try {
            val c = URL(base + SupportConfig.path).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 20_000
                c.readTimeout = 20_000
                c.useCaches = false
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.serialized.toByteArray(Charsets.UTF_8)) }
                SupportContent.result(c.responseCode)
            } finally {
                c.disconnect()
            }
        } catch (e: IOException) {
            // Bağlantı yok: metin kalır, "bağlanınca yeniden gönder"
            SupportSendResult.offline
        } catch (e: Exception) {
            SupportSendResult.failed
        }
    }
}
