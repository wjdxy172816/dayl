package com.dayl.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BrandBlue = Color(0xFF2563EB)
private val BrandBlueDark = Color(0xFF93B4FF)
private val Success = Color(0xFF16A34A)
private val Danger = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    secondary = Color(0xFF4F46E5),
    tertiary = Success,
    error = Danger
)

private val DarkColors = darkColorScheme(
    primary = BrandBlueDark,
    secondary = Color(0xFFA5B4FC),
    tertiary = Color(0xFF4ADE80),
    error = Color(0xFFF87171)
)

@Composable
fun DaylTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content
    )
}