// Tema tercihi: sistem / koyu / açık. iOS karşılığı ThemeMode.swift; aynı depolama anahtarı ve aynı varsayılan (sistem).
package com.solvato.core

enum class ThemeMode {
    system, dark, light;

    val rawValue: String get() = name

    /** Ekranda kullanılacak görünüm */
    fun resolve(system: Appearance): Appearance = when (this) {
        ThemeMode.system -> system
        dark -> Appearance.dark
        light -> Appearance.light
    }

    companion object {
        /** Depolama anahtarı (web ile aynı ad; eski adlar bilerek korunuyor) */
        const val storageKey = "pianote_theme_v1"

        /** Kayıtlı değer okunamaz ya da tanınmazsa "sistem" */
        fun stored(stored: String?): ThemeMode = entries.firstOrNull { it.name == stored } ?: system
    }
}
