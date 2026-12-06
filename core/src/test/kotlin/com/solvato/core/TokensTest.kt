// Native tasarım değerleri web'dekiyle birebir aynı mı: Fixtures/tokens.json ile karşılaştırır. Bir renk, ölçü ya da
// yazı değeri ayrışırsa hangi adın farklı olduğunu söyleyerek düşer. iOS: TokensTests.swift.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals

class TokensTest {
    private val web = Golden.fixture("tokens")
    private fun dict(key: String): OrderedMap<JSON> = web[key]?.obj ?: OrderedMap()
    private fun number(group: String, key: String): Double? = dict(group)[key]?.double

    @Test fun palette() {
        val palette = dict("palette")
        assertEquals(PaletteColor.entries.map { it.name }.toSet(), palette.keys.toSet(), "palet adları")
        for (c in PaletteColor.entries) assertEquals(palette[c.name]?.string, c.rgba.hex, "palette.${c.name}")
    }

    @Test fun themeColors() {
        val theme = dict("theme")
        for (a in Appearance.entries) {
            val values = theme[a.name]!!.obj!!
            assertEquals(ThemeColor.entries.map { it.rawValue }.toSet(), values.keys.toSet(), "$a değişken adları")
            for (c in ThemeColor.entries) assertEquals(values[c.rawValue]?.string, c.rgba(a).hex, "$a --${c.rawValue}")
        }
    }

    @Test fun brandCategoryGradient() {
        val brand = dict("brand")
        val native = mapOf(
            "primary" to Brand.primary, "primaryHover" to Brand.primaryHover, "accent" to Brand.accent, "highlight" to Brand.highlight,
            "success" to Brand.success, "danger" to Brand.danger, "warning" to Brand.warning,
        )
        assertEquals(native.keys, brand.keys.toSet())
        for ((k, c) in native) assertEquals(brand[k]?.string, c.rgba.hex, "brand.$k")
        assertEquals(dict("colors")["onPrimary"]?.get("fixed")?.string, Brand.onPrimary.rgba.hex, "colors.onPrimary")

        val category = dict("category")
        assertEquals(CategoryColor.entries.map { it.rawValue }.toSet(), category.keys.toSet(), "konu adları")
        for (c in CategoryColor.entries) {
            val w = category[c.rawValue]!!
            assertEquals(w["base"]?.string, c.base.rgba.hex, "category.${c.rawValue}.base")
            assertEquals(w["light"]?.string, c.light.rgba.hex, "category.${c.rawValue}.light")
            assertEquals(w["text"]?.string, c.text.rawValue, "category.${c.rawValue}.text")
        }

        val gradient = dict("gradient")
        assertEquals(BrandGradient.entries.map { it.rawValue }.toSet(), gradient.keys.toSet(), "gradyan adları")
        for (g in BrandGradient.entries) {
            assertEquals(gradient[g.rawValue]?.strings, listOf(g.stops.first.rgba.hex, g.stops.second.rgba.hex), "gradient.${g.rawValue}")
        }
    }

    @Test fun metrics() {
        val radius = mapOf("xs" to Radius.xs, "sm" to Radius.sm, "md" to Radius.md, "lg" to Radius.lg, "pill" to Radius.pill)
        assertEquals(radius.keys, dict("radius").keys.toSet())
        for ((k, v) in radius) assertEquals(number("radius", k), v, "radius.$k")

        val space = mapOf(
            "0" to Space.s0, "1" to Space.s1, "2" to Space.s2, "3" to Space.s3, "4" to Space.s4, "5" to Space.s5, "6" to Space.s6,
            "8" to Space.s8, "10" to Space.s10, "12" to Space.s12,
        )
        assertEquals(space.keys, dict("space").keys.toSet())
        for ((k, v) in space) assertEquals(number("space", k), v, "space[$k]")

        val size = mapOf("xs" to FontSize.xs, "sm" to FontSize.sm, "md" to FontSize.md, "lg" to FontSize.lg, "xl" to FontSize.xl, "xxl" to FontSize.xxl)
        assertEquals(size.keys, dict("fontSize").keys.toSet())
        for ((k, v) in size) assertEquals(number("fontSize", k), v, "font.size.$k")

        assertEquals(FontWeight.entries.map { it.name }.toSet(), dict("fontWeight").keys.toSet())
        for (w in FontWeight.entries) assertEquals(number("fontWeight", w.name), w.rawValue.toDouble(), "font.weight.$w")

        assertEquals(number("tracking", "tight"), Tracking.tight)
        assertEquals(number("tracking", "label"), Tracking.label)
        assertEquals(web["touchMin"]?.double, Touch.min)
    }

    @Test fun shadowAndMotion() {
        for ((name, s) in listOf("card" to BoxShadow.card, "raised" to BoxShadow.raised)) {
            val w = dict("shadow")[name]!!
            assertEquals(w["y"]?.double, s.y, "shadow.$name.y")
            assertEquals(w["blur"]?.double, s.blur, "shadow.$name.blur")
            assertEquals(w["color"]?.string, s.color.hex, "shadow.$name.color")
        }
        val glow = BoxShadow.glow(PaletteColor.black)
        assertEquals(number("glow", "y"), glow.y)
        assertEquals(number("glow", "blur"), glow.blur)
        assertEquals(dict("glow")["alpha38"]?.string, glow.color.hex, "glow varsayılan güç 0.38")

        assertEquals(number("motion", "fast")!!, Motion.fast * 1000, 0.001)
        assertEquals(number("motion", "base")!!, Motion.base * 1000, 0.001)
        assertEquals(number("motion", "slow")!!, Motion.slow * 1000, 0.001)
        for ((name, c) in listOf("ease" to Motion.ease, "spring" to Motion.spring)) {
            assertEquals(dict("motion")[name]?.array?.map { it.double }, listOf(c.x1, c.y1, c.x2, c.y2), "motion.$name")
        }
    }

    @Test fun rgba() {
        val violet = PaletteColor.violet500.rgba
        assertEquals("#8B5CF61F", violet.opacity(0.12).hex, "web: alpha(palette.violet500, 0.12)")
        assertEquals("#000000FF", RGBA(0x0000_00FFu).hex)
        assertEquals(0x8B / 255.0, violet.red, 1e-9)
        assertEquals(1.0, violet.alpha)
    }

    /** Native'e eklenen ara basamaklar (3 Aralık tasarım düzeni) */
    @Test fun nativeSteps() {
        assertEquals(listOf(2.0, 6.0, 10.0, 14.0, 28.0, 36.0), listOf(Space.s0_5, Space.s1_5, Space.s2_5, Space.s3_5, Space.s7, Space.s9))
        assertEquals(listOf(16.0, 24.0), listOf(Radius.mdPlus, Radius.xl))
        val steps = listOf(
            Space.s0, Space.s0_5, Space.s1, Space.s1_5, Space.s2, Space.s2_5, Space.s3, Space.s3_5, Space.s4, Space.s5, Space.s6, Space.s7,
            Space.s8, Space.s9, Space.s10, Space.s12,
        )
        assertEquals(steps.sorted(), steps, "ölçek sıralı")
    }

    @Test fun themeModeStoredValues() {
        assertEquals("pianote_theme_v1", ThemeMode.storageKey)
        assertEquals(ThemeMode.system, ThemeMode.stored(null))
        assertEquals(ThemeMode.system, ThemeMode.stored("bozuk"))
        assertEquals(ThemeMode.light, ThemeMode.stored("light"))
        assertEquals(ThemeMode.dark, ThemeMode.stored("dark"))
    }

    @Test fun themeModeResolve() {
        assertEquals(Appearance.light, ThemeMode.system.resolve(Appearance.light))
        assertEquals(Appearance.dark, ThemeMode.system.resolve(Appearance.dark))
        assertEquals(Appearance.dark, ThemeMode.dark.resolve(Appearance.light))
        assertEquals(Appearance.light, ThemeMode.light.resolve(Appearance.dark))
    }

    /**
     * Ekranlarda elle yazılmış boşluk ya da köşe yok (iOS testNoRawSpacingInScreens karşılığı): Compose kodunda `16.dp`,
     * `RoundedCornerShape(12` gibi sayılar yerine Space / Radius token'ı. Bilinçli istisnanın üstüne "ölçekten değil" yazılır.
     */
    @Test fun noRawSpacingInScreens() {
        val raw = Regex("""(?<![\w.])[1-9][0-9]*(\.[0-9]+)?\.dp\b|RoundedCornerShape\([0-9]""")
        val found = mutableListOf<String>()
        for (dir in listOf("../app/src/main", "../widget/src/main")) {
            java.io.File(dir).walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.forEach { f ->
                val lines = f.readLines()
                for ((i, l) in lines.withIndex()) {
                    if (!raw.containsMatchIn(l)) continue
                    if (i > 0 && lines[i - 1].contains("ölçekten değil")) continue
                    found += "${f.path}:${i + 1}: ${l.trim()}"
                }
            }
        }
        assertEquals(emptyList(), found, "elle yazılmış boşluk ya da köşe")
    }
}
