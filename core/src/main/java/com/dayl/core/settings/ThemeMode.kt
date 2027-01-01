package com.dayl.core.settings

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    fun resolvesToDark(systemDarkTheme: Boolean): Boolean = when (this) {
        SYSTEM -> systemDarkTheme
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
