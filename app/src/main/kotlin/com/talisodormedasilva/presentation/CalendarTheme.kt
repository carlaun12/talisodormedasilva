package com.talisodormedasilva.presentation

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color

private val LightCalendarColors = lightColorScheme(
    primary = Color(0xFF6E4AA1),
    onPrimary = Color.White,
    background = Color(0xFFFFF8FF),
    onBackground = Color(0xFF211D25),
    surface = Color(0xFFFFF8FF),
    onSurface = Color(0xFF211D25),
    surfaceVariant = Color(0xFFF3E6F5),
    onSurfaceVariant = Color(0xFF7B6C80),
    secondaryContainer = Color(0xFFF1EBF8),
    onSecondaryContainer = Color(0xFF6E4AA1),
    outlineVariant = Color(0xFFD9C9E1),
)

private val DarkCalendarColors = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE7E0E8),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE7E0E8),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFEADDFF),
    outlineVariant = Color(0xFF49454F),
)

@Composable
fun CalendarTheme(
    dynamicColor: Boolean = true,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkCalendarColors
        else -> LightCalendarColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
