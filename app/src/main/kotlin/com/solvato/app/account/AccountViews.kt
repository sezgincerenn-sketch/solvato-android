// Hesap ekranları (iOS Account/AccountViews.swift; hesap.md Revize 1, android.md "Karşılama ekranı"): uygulamanın ilk
// ekranı olan karşılama (Misafir / Google; Apple düğmesi yerine not), Ayarlar › Hesap › "Hesap aç" sayfası ("İlerlemen
// kaybolmasın"), ikisinin ortak yaş sorusu ve Ayarlar › Hesap grubu. Yazılar core AccountText'te; akış
// AccountService'te. Hesap kapalıyken hiçbiri görünmez.
package com.solvato.app.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.solvato.app.R
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.opacity
import com.solvato.app.design.lineHeight
import com.solvato.app.design.tracking
import com.solvato.app.observedModel
import com.solvato.app.screens.PrivacySheet
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.ButtonSize
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.ConfirmDialog
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.LinkRow
import com.solvato.app.ui.LogoMark
import com.solvato.app.ui.SettingsDivider
import com.solvato.app.ui.SettingsGroup
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rounded
import com.solvato.core.AccountAge
import com.solvato.core.AccountText
import com.solvato.core.AppModel
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Metrics
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.SyncStatus
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

enum class AccountChoiceMode {
    /** Karşılama (ilk ekran): ortada logo, "Misafir olarak devam et" ana düğme, sonra Google ve Apple notu */
    welcome,
    /** Ayarlar › Hesap aç: duyuru kutusu, Google, altta "‹ Geri" */
    page,
}

/** Google düğmesi, Misafir ya da Geri, yaş sorusu */
@Composable
fun AccountChoice(
    model: AppModel,
    account: AccountService,
    mode: AccountChoiceMode,
    /** Misafir devam eder (Misafir düğmesi ya da 13 yaş altı "Tamam") */
    onGuest: () -> Unit,
    /** Hesaba girildi ya da hesap açıldı */
    onDone: (AccountService.Outcome) -> Unit,
) {
    observedModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<AccountService.Pending?>(null) }
    var tooYoung by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // Google'ın sayfasından önceki açıklama (Drive kutusu)
    var askDrive by remember { mutableStateOf(false) }
    var driveDenied by remember { mutableStateOf(false) }
    val currentYear = remember { LocalDate.now().year }
    var year by remember { mutableStateOf(currentYear) }
    var showPrivacy by remember { mutableStateOf(false) }

    fun run() {
        message = null
        scope.launch {
            when (val out = account.signIn(context)) {
                AccountService.Outcome.SignedIn, AccountService.Outcome.Created -> onDone(out)
                is AccountService.Outcome.NeedsAge -> pending = out.pending
                // Aynı sayfada kalınır, mesaj yok
                AccountService.Outcome.Cancelled -> Unit
                AccountService.Outcome.DriveDenied -> driveDenied = true
                AccountService.Outcome.Offline -> message = AccountText.offline
                AccountService.Outcome.Failed -> message = AccountText.failed(account.lastErrorCode)
            }
        }
    }

    fun confirmAge() {
        val p = pending ?: return
        // Doğum yılı yalnız burada kontrol edilir; 13 yaş altında Drive'a hiçbir şey yazılmaz
        if (!AccountAge.isOldEnough(year, currentYear)) {
            tooYoung = true
            return
        }
        message = null
        scope.launch {
            when (val out = account.create(p)) {
                AccountService.Outcome.Created, AccountService.Outcome.SignedIn -> onDone(out)
                else -> message = AccountText.failed
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            when {
                tooYoung -> TooYoung(onGuest)
                pending != null -> Age(year, currentYear, { year = it }, message, ::confirmAge)
                mode == AccountChoiceMode.welcome -> Welcome(message, onGuest, { askDrive = true }) { showPrivacy = true }
                else -> Choose(message, onGuest, { askDrive = true }) { showPrivacy = true }
            }
        }
        if (account.busy) {
            Box(Modifier.fillMaxSize().plainClick(enabled = true) {}, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ThemeColor.textMuted.color)
            }
        }
    }
    if (askDrive) {
        Dialog({ askDrive = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            ConfirmDialog(
                AccountText.driveAskTitle, AccountText.driveAskBody, pane = AccountText.driveAskTitle,
                primary = AccountText.driveAskContinue,
                onPrimary = {
                    askDrive = false
                    run()
                },
                secondary = AccountText.cancel, onSecondary = { askDrive = false }, onBack = { askDrive = false },
                primaryLast = true,
            )
        }
    }
    if (driveDenied) {
        Dialog({ driveDenied = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            ConfirmDialog(
                AccountText.driveDenied, "", pane = AccountText.driveDenied,
                primary = AccountText.retry,
                onPrimary = {
                    driveDenied = false
                    run()
                },
                secondary = AccountText.cancel, onSecondary = { driveDenied = false }, onBack = { driveDenied = false },
            )
        }
    }
    if (showPrivacy) PrivacySheet(model) { showPrivacy = false }
}

// MARK: Karşılama
/** Kısa ekranda ve büyük yazıda kayar; yer varsa içerik ekranı doldurur (logo ortada, bağlantı en altta) */
@Composable
private fun ColumnScope.Welcome(message: String?, onGuest: () -> Unit, onGoogle: () -> Unit, onPrivacy: () -> Unit) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val minH = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = minH),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
        ) {
            Spacer(Modifier.weight(1f).heightIn(min = Space.s5.dp))
            LogoMark(72.0, Modifier.padding(bottom = Space.s2.dp).clearAndSetSemantics { })
            Text(
                AccountText.welcomeTitle, Modifier.semantics { heading() },
                style = AppText.ui(FontSize.xxl, FontWeight.heavy).tracking(-0.03), color = ThemeColor.text.color,
                textAlign = TextAlign.Center,
            )
            Text(
                AccountText.welcomeBody,
                style = AppText.ui(FontSize.md).lineHeight(1.5), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f).heightIn(min = Space.s6.dp))
            AppButton(AccountText.guest, size = ButtonSize.lg, block = true, onClick = onGuest)
            Note(AccountText.guestNote, Modifier.padding(bottom = Space.s3.dp))
            ErrorText(message)
            GoogleButton(onGoogle)
            // Apple ile giriş Android'de yok (android.md "Bilinçli farklar")
            Note(AccountText.appleOnlyNote)
            Note(AccountText.mergeNote)
            Spacer(Modifier.weight(1f).heightIn(min = Space.s4.dp))
            Text(
                AccountText.privacyPolicy,
                Modifier.heightIn(min = Touch.min.dp).plainClick(onClick = onPrivacy).padding(vertical = Space.s3.dp),
                style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.violetText.color,
            )
        }
    }
}

@Composable
private fun Note(s: String, modifier: Modifier = Modifier) {
    Text(
        s, modifier.fillMaxWidth(),
        style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
    )
}

@Composable
private fun ErrorText(message: String?) {
    if (message != null) {
        Text(message, Modifier.fillMaxWidth(), style = AppText.ui(FontSize.sm), color = ThemeColor.redText.color)
    }
}

// MARK: Hesap aç
@Composable
private fun ColumnScope.Choose(message: String?, onBack: () -> Unit, onGoogle: () -> Unit, onPrivacy: () -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(top = Space.s2.dp, bottom = Space.s5.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        Heading(AccountText.title)
        Paragraph(AccountText.body)
        PrivacyNotice(onPrivacy)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        ErrorText(message)
        GoogleButton(onGoogle)
        AppButton(
            "‹ Geri", Modifier.semantics { contentDescription = "Geri" },
            variant = ButtonVariant.ghost, size = ButtonSize.lg, block = true, onClick = onBack,
        )
    }
}

/** Gizlilik duyurusu: ne saklandığı ve gizlilik politikasına bağlantı */
@Composable
private fun PrivacyNotice(onPrivacy: () -> Unit) {
    Column(
        Modifier.padding(top = Space.s2.dp).fillMaxWidth().panel(ThemeColor.fill.color).padding(Space.s3.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
    ) {
        Text(AccountText.privacyNote, style = AppText.ui(FontSize.sm).lineHeight(1.45), color = ThemeColor.textMuted.color)
        Text(
            AccountText.privacyLink + " ›",
            Modifier.heightIn(min = Touch.min.dp).plainClick(label = AccountText.privacyLink, onClick = onPrivacy)
                .semantics { contentDescription = AccountText.privacyLink }
                .padding(vertical = Space.s3.dp),
            style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.violetText.color,
        )
    }
}

// MARK: Yaş
@Composable
private fun ColumnScope.Age(year: Int, currentYear: Int, onYear: (Int) -> Unit, message: String?, onContinue: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        Heading(AccountText.ageTitle)
        Paragraph(AccountText.ageBody)
        YearWheel(AccountAge.years(currentYear), year, onYear)
        ErrorText(message)
    }
    AppButton(AccountText.ageContinue, size = ButtonSize.lg, block = true, onClick = onContinue)
}

/** Kaydırmalı yıl seçici (iOS tekerlek): ortadaki satır seçili; TalkBack'te ses tuşlarıyla bir yıl ileri / geri */
@Composable
private fun YearWheel(years: List<Int>, year: Int, onYear: (Int) -> Unit) {
    // ölçekten değil: tekerlek satırı 40, görünen 5 satır (iOS tekerleği)
    val row = 40.dp
    val visible = 5
    val start = years.indexOf(year).coerceAtLeast(0)
    val state = rememberLazyListState(start)
    val scope = rememberCoroutineScope()
    val centered by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: start
        }
    }
    LaunchedEffect(centered) { years.getOrNull(centered)?.let { if (it != year) onYear(it) } }
    val shape = rounded(Radius.md)
    Box(
        Modifier.fillMaxWidth().height(row * visible)
            .semantics {
                contentDescription = AccountText.yearLabel(year)
                progressBarRangeInfo = ProgressBarRangeInfo(year.toFloat(), years.last().toFloat()..years.first().toFloat(), years.size - 2)
                setProgress { v ->
                    val i = years.indexOf(v.toInt().coerceIn(years.last(), years.first()))
                    if (i >= 0) scope.launch { state.scrollToItem(i) }
                    i >= 0
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(row).background(ThemeColor.fill.color, shape).border(Hairline, ThemeColor.border.color, shape))
        LazyColumn(
            Modifier.fillMaxSize().clearAndSetSemantics { },
            state = state,
            contentPadding = PaddingValues(vertical = row * (visible / 2)),
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(years) { i, y ->
                val d = abs(i - centered)
                Box(Modifier.height(row).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        y.toString(),
                        style = AppText.ui(FontSize.lg, FontWeight.semibold),
                        color = if (d == 0) ThemeColor.text.color else ThemeColor.textMuted.color.copy(alpha = if (d == 1) 0.7f else 0.4f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.TooYoung(onOk: () -> Unit) {
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
        Paragraph(AccountText.tooYoung)
    }
    AppButton(AccountText.tooYoungOk, Modifier.padding(top = Space.s4.dp), size = ButtonSize.lg, block = true, onClick = onOk)
}

@Composable
private fun Heading(s: String) {
    Text(
        s, Modifier.semantics { heading() },
        style = AppText.ui(FontSize.xl, FontWeight.heavy).tracking(-0.03), color = ThemeColor.text.color,
    )
}

@Composable
private fun Paragraph(s: String) {
    Text(s, style = AppText.ui(FontSize.md).lineHeight(1.5), color = ThemeColor.textMuted.color)
}

/** "Google ile devam et": çerçeveli düğme, solunda Google'ın renkli "G" logosu (değiştirilmez) */
@Composable
private fun GoogleButton(onClick: () -> Unit) {
    AppButton(
        AccountText.google, variant = ButtonVariant.secondary, size = ButtonSize.lg, block = true,
        icon = {
            // ölçekten değil: Google logosu 20 (Google'ın düğme kuralı)
            Image(painterResource(R.drawable.google_g), null, Modifier.size(20.dp))
        },
        onClick = onClick,
    )
}

// MARK: Hesap aç sayfası ve Ayarlar grubu
/** Ayarlar › Hesap'tan açılan "Hesap aç" sayfası (tam ekran; tablette 680 sütun); sistem geri kapatır */
@Composable
fun AccountPage(model: AppModel, account: AccountService, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(ThemeColor.bg.color).plainClick(enabled = true) {}
            .semantics { paneTitle = AccountText.openTitle },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier.widthIn(max = Metrics.tabletColumn.dp).fillMaxSize().safeDrawingPadding()
                .padding(top = Space.s6.dp, start = Space.s5.dp, end = Space.s5.dp, bottom = Space.s6.dp),
        ) {
            AccountChoice(model, account, AccountChoiceMode.page, onGuest = onClose) { onClose() }
        }
    }
}

/**
 * Ayarlar › Hesap (Diğer'in üstünde): Misafire "Hesap aç"; hesaplıya giriş türü, eşitleme durumu ve ilerlemenin nerede
 * saklandığı, Çıkış yap ve Hesabı sil (onaylı). Onaylar satırın altında açılır (Ayarlar'daki sıfırlama onayı gibi).
 */
@Composable
fun SettingsAccountGroup(account: AccountService, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    SettingsGroup(AccountText.settingsGroup) {
        val r = account.record
        if (r != null) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Space.s3_5.dp, vertical = Space.s3.dp).semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(Space.s1.dp),
            ) {
                Text(AccountText.statusLine(r.provider, account.status), style = AppText.ui(FontSize.md), color = ThemeColor.textSecondary.color)
                for (sub in listOfNotNull(AccountText.storage(r.provider, account.status), account.problem)) {
                    Text(sub, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                }
            }
            if (account.status == SyncStatus.needsMove) {
                SettingsDivider()
                LinkRow(AccountText.moveRow, onClick = account::openMove)
            }
            SettingsDivider()
            LinkRow(AccountText.signOut) { confirm = AccountText.signOut }
            SettingsDivider()
            Text(
                AccountText.delete,
                Modifier.fillMaxWidth().plainClick { confirm = AccountText.delete }
                    // ölçekten değil: ayar satırı en az 50 (iOS)
                    .heightIn(min = 50.dp)
                    .padding(horizontal = Space.s3_5.dp, vertical = Space.s3.dp),
                style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.redText.color,
            )
        } else {
            LinkRow(AccountText.openTitle, onClick = onOpen)
        }
    }
    confirm?.let { action ->
        val signOut = action == AccountText.signOut
        ConfirmBox(
            if (signOut) AccountText.signOutConfirm else AccountText.deleteConfirm, action,
            onCancel = { confirm = null },
        ) {
            confirm = null
            scope.launch {
                error = if (signOut) account.signOut() else account.deleteAccount()
            }
        }
    }
    error?.let {
        Text(
            it, Modifier.padding(start = Space.s1.dp, end = Space.s1.dp, top = Space.s2.dp),
            style = AppText.ui(FontSize.sm), color = ThemeColor.redText.color,
        )
    }
}

/** Kırmızı onay kutusu: soru, Vazgeç ve kırmızı eylem düğmesi */
@Composable
private fun ConfirmBox(text: String, action: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val shape = rounded(Radius.md)
    Column(
        Modifier.padding(top = Space.s2.dp).fillMaxWidth()
            .panel(PaletteColor.red500.opacity(0.08), PaletteColor.red500.opacity(0.25), Radius.md)
            .padding(Space.s3_5.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        Text(text, style = AppText.ui(FontSize.md), color = ThemeColor.redText.color)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
            Text(
                AccountText.cancel,
                Modifier.weight(1f).plainClick(onClick = onCancel)
                    .background(ThemeColor.fillStrong.color, shape).border(Hairline, ThemeColor.border.color, shape)
                    .padding(Space.s3.dp),
                style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.textSecondary.color, textAlign = TextAlign.Center,
            )
            Text(
                action,
                Modifier.weight(1f).plainClick(onClick = onConfirm)
                    .background(PaletteColor.red600.color, shape).padding(Space.s3.dp),
                style = AppText.ui(FontSize.sm, FontWeight.bold), color = PaletteColor.white.color,
                textAlign = TextAlign.Center,
            )
        }
    }
}
