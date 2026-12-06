// Tasarım sisteminin renkleri: sabit palet (temadan bağımsız) ve temaya göre değişen anlamsal renkler.
// iOS karşılığı SolvatoCore/Colors.swift; değerler birebir aynı (TokensTests, Fixtures/tokens.json ile doğrular).
package com.solvato.core

/** sRGB renk: 0xRRGGBBAA. Arayüz katmanı (Compose) bunu Color'a çevirir; burada yalnızca değer tutulur. */
@JvmInline
value class RGBA(val value: UInt) {
    val red: Double get() = ((value shr 24) and 0xFFu).toDouble() / 255
    val green: Double get() = ((value shr 16) and 0xFFu).toDouble() / 255
    val blue: Double get() = ((value shr 8) and 0xFFu).toDouble() / 255
    val alpha: Double get() = (value and 0xFFu).toDouble() / 255

    /** Aynı renk, başka saydamlıkla. Web'deki alpha(hex, a) ile aynı yuvarlama: round(a * 255). */
    fun opacity(a: Double): RGBA = RGBA((value and 0xFFFFFF00u) or swiftRound(a * 255).toUInt())

    /** "#RRGGBBAA" (büyük harf) */
    val hex: String get() = "#" + value.toString(16).uppercase().padStart(8, '0')

    /** Android'in 0xAARRGGBB sıralı renk sayısı (Compose Color(Int)) */
    val argb: Int get() = ((value shl 24) or (value shr 8)).toInt()
}

/** Sabit palet: dolgu, gradyan, gölge, piyano tuşu. Temadan bağımsız. */
enum class PaletteColor(val rgba: RGBA) {
    white(RGBA(0xFFFFFFFFu)),
    black(RGBA(0x000000FFu)),
    slate50(RGBA(0xF8FAFCFFu)),
    slate100(RGBA(0xF1F5F9FFu)),
    slate200(RGBA(0xE2E8F0FFu)),
    slate300(RGBA(0xCBD5E1FFu)),
    slate400(RGBA(0x94A3B8FFu)),
    slate500(RGBA(0x64748BFFu)),
    slate600(RGBA(0x475569FFu)),
    slate700(RGBA(0x334155FFu)),
    slate800(RGBA(0x1E293BFFu)),
    slate900(RGBA(0x0F172AFFu)),
    slate950(RGBA(0x080F1EFFu)),
    violet50(RGBA(0xF5F3FFFFu)),
    violet100(RGBA(0xEDE9FEFFu)),
    violet200(RGBA(0xDDD6FEFFu)),
    violet300(RGBA(0xC4B5FDFFu)),
    violet400(RGBA(0xA78BFAFFu)),
    violet500(RGBA(0x8B5CF6FFu)),
    violet600(RGBA(0x7C3AEDFFu)),
    violet700(RGBA(0x6D28D9FFu)),
    violet800(RGBA(0x5B21B6FFu)),
    violet900(RGBA(0x4C1D95FFu)),
    violet950(RGBA(0x2E1065FFu)),
    purple500(RGBA(0xA855F7FFu)),
    purple950(RGBA(0x3B0764FFu)),
    blue300(RGBA(0x93C5FDFFu)),
    blue400(RGBA(0x60A5FAFFu)),
    blue500(RGBA(0x3B82F6FFu)),
    blue600(RGBA(0x2563EBFFu)),
    blue700(RGBA(0x1D4ED8FFu)),
    lime400(RGBA(0x4ADE80FFu)),
    lime300(RGBA(0xBEF264FFu)),
    lime500(RGBA(0x84CC16FFu)),
    green300(RGBA(0x6EE7B7FFu)),
    green400(RGBA(0x34D399FFu)),
    green500(RGBA(0x10B981FFu)),
    green600(RGBA(0x059669FFu)),
    green700(RGBA(0x047857FFu)),
    teal400(RGBA(0x2DD4BFFFu)),
    teal500(RGBA(0x14B8A6FFu)),
    teal600(RGBA(0x0D9488FFu)),
    teal700(RGBA(0x0F766EFFu)),
    cyan400(RGBA(0x22D3EEFFu)),
    cyan500(RGBA(0x06B6D4FFu)),
    amber300(RGBA(0xFCD34DFFu)),
    amber400(RGBA(0xFBBF24FFu)),
    amber500(RGBA(0xF59E0BFFu)),
    amber600(RGBA(0xD97706FFu)),
    amber800(RGBA(0x92400EFFu)),
    orange300(RGBA(0xFDBA74FFu)),
    orange400(RGBA(0xFB923CFFu)),
    orange500(RGBA(0xF97316FFu)),
    red300(RGBA(0xFCA5A5FFu)),
    red400(RGBA(0xF87171FFu)),
    red500(RGBA(0xEF4444FFu)),
    red600(RGBA(0xDC2626FFu)),
    red700(RGBA(0xB91C1CFFu)),
    pink400(RGBA(0xF472B6FFu)),
    pink500(RGBA(0xEC4899FFu)),
    indigo400(RGBA(0x818CF8FFu)),
    indigo500(RGBA(0x6366F1FFu));

    val rawValue: String get() = name
}

/** Görünüm: koyu ya da açık. */
enum class Appearance {
    dark, light;

    val rawValue: String get() = name
}

/** Temaya göre değişen renkler. Ham değer web'deki CSS değişkeninin adıdır (--c-bg → "c-bg"). */
enum class ThemeColor(val rawValue: String, private val dark: RGBA, private val light: RGBA) {
    bg("c-bg", RGBA(0x0F172AFFu), RGBA(0xF8FAFCFFu)),
    bgDeep("c-bg-deep", RGBA(0x080F1EFFu), RGBA(0xE2E8F0FFu)),
    surface("c-surface", RGBA(0x1E293BFFu), RGBA(0xFFFFFFFFu)),
    overlay("c-overlay", RGBA(0x0F172AEBu), RGBA(0xF8FAFCF0u)),
    scrim("c-scrim", RGBA(0x020617B3u), RGBA(0x0F172A73u)),
    fill("c-fill", RGBA(0xFFFFFF0Au), RGBA(0x0F172A0Au)),
    fillStrong("c-fill-strong", RGBA(0xFFFFFF12u), RGBA(0x0F172A0Fu)),
    fillStronger("c-fill-stronger", RGBA(0xFFFFFF1Fu), RGBA(0x0F172A1Au)),
    border("c-border", RGBA(0xFFFFFF14u), RGBA(0x0F172A24u)),
    borderStrong("c-border-strong", RGBA(0xFFFFFF26u), RGBA(0x0F172A38u)),
    text("c-text", RGBA(0xF1F5F9FFu), RGBA(0x0F172AFFu)),
    textSoft("c-text-soft", RGBA(0xE2E8F0FFu), RGBA(0x1E293BFFu)),
    textSecondary("c-text-secondary", RGBA(0xCBD5E1FFu), RGBA(0x334155FFu)),
    textMuted("c-text-muted", RGBA(0x94A3B8FFu), RGBA(0x475569FFu)),
    textSubtle("c-text-subtle", RGBA(0x8294AEFFu), RGBA(0x475569FFu)),
    textFaint("c-text-faint", RGBA(0x7D8CA3FFu), RGBA(0x5F6F86FFu)),
    textDisabled("c-text-disabled", RGBA(0x475569FFu), RGBA(0x94A3B8FFu)),
    violetText("c-violet-text", RGBA(0xA78BFAFFu), RGBA(0x6D28D9FFu)),
    violetTextSoft("c-violet-text-soft", RGBA(0xC4B5FDFFu), RGBA(0x6D28D9FFu)),
    blueText("c-blue-text", RGBA(0x60A5FAFFu), RGBA(0x1D4ED8FFu)),
    greenText("c-green-text", RGBA(0x34D399FFu), RGBA(0x065F46FFu)),
    tealText("c-teal-text", RGBA(0x2DD4BFFFu), RGBA(0x0F766EFFu)),
    cyanText("c-cyan-text", RGBA(0x22D3EEFFu), RGBA(0x0E7490FFu)),
    amberText("c-amber-text", RGBA(0xFCD34DFFu), RGBA(0x92400EFFu)),
    orangeText("c-orange-text", RGBA(0xFB923CFFu), RGBA(0x9A3412FFu)),
    limeText("c-lime-text", RGBA(0xA3E635FFu), RGBA(0x4D7C0FFFu)),
    redText("c-red-text", RGBA(0xF87171FFu), RGBA(0xB91C1CFFu)),
    pinkText("c-pink-text", RGBA(0xF472B6FFu), RGBA(0xBE185DFFu)),
    indigoText("c-indigo-text", RGBA(0x818CF8FFu), RGBA(0x4338CAFFu)),
    highlightTitle("c-highlight-title", RGBA(0xEDE9FEFFu), RGBA(0x4C1D95FFu)),
    highlightBody("c-highlight-body", RGBA(0xB4A9D6FFu), RGBA(0x5B21B6FFu)),
    paper("c-paper", RGBA(0xFFFFFF0Au), RGBA(0xFFFFFFFFu)),
    staffLine("staff-line", RGBA(0xD4D8E8FFu), RGBA(0x64748BFFu)),
    notation("notation", RGBA(0xF0F0FFFFu), RGBA(0x0F172AFFu)),
    staffLabel("staff-label", RGBA(0xA0A0C8B3u), RGBA(0x475569FFu)),
    termSymbol("term-symbol", RGBA(0xC4B5FDFFu), RGBA(0x6D28D9FFu)),
    staffPanel("staff-panel", RGBA(0x00000040u), RGBA(0xFFFFFFFFu)),
    focusRing("focus-ring", RGBA(0xA78BFAFFu), RGBA(0x6D28D9FFu));

    fun rgba(appearance: Appearance): RGBA = if (appearance == Appearance.dark) dark else light
}
