package com.clearly.ui.theme

import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import com.clearly.domain.SourceType

enum class ClearlyThemeMode(val label: String) {
    SYSTEM("Do sistema"), LIGHT("Claro"), DARK("Escuro"), EDITORIAL("Editorial")
}

val LocalClearlyMode = staticCompositionLocalOf { ClearlyThemeMode.LIGHT }

@Composable
fun ClearlyTheme(mode: ClearlyThemeMode = ClearlyThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val resolved = if (mode == ClearlyThemeMode.SYSTEM) {
        if (isSystemInDarkTheme()) ClearlyThemeMode.DARK else ClearlyThemeMode.LIGHT
    } else mode
    val scheme = when (resolved) {
        ClearlyThemeMode.DARK -> darkColorScheme(
            primary = ClearlyColors.Lime, onPrimary = ClearlyColors.DarkBackground,
            primaryContainer = ClearlyColors.DarkTrack, onPrimaryContainer = ClearlyColors.Lime,
            secondaryContainer = ClearlyColors.DarkTrack, onSecondaryContainer = Color.White,
            background = ClearlyColors.DarkBackground, onBackground = Color.White,
            surface = ClearlyColors.DarkSurface, onSurface = Color.White,
            surfaceVariant = ClearlyColors.DarkTrack, onSurfaceVariant = Color(0xFFA1A1AA),
            outline = Color(0xFF8A8A93), outlineVariant = Color(0xFF3F3F46),
        )
        ClearlyThemeMode.EDITORIAL -> lightColorScheme(
            primary = ClearlyColors.Forest, onPrimary = Color.White,
            primaryContainer = ClearlyColors.Sage, onPrimaryContainer = ClearlyColors.Forest,
            secondaryContainer = ClearlyColors.Blush, onSecondaryContainer = ClearlyColors.Forest,
            background = ClearlyColors.Cream, onBackground = ClearlyColors.Forest,
            surface = Color(0xFFFFFAF2), onSurface = ClearlyColors.Forest,
            surfaceVariant = ClearlyColors.Sage, onSurfaceVariant = ClearlyColors.EditorialMuted,
            outline = ClearlyColors.EditorialMuted, outlineVariant = Color(0xFFC3CEBD),
        )
        else -> lightColorScheme(
            primary = ClearlyColors.Indigo, onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E7FF), onPrimaryContainer = Color(0xFF3730A3),
            secondaryContainer = Color(0xFFE0E7FF), onSecondaryContainer = ClearlyColors.Text,
            background = ClearlyColors.Background, onBackground = ClearlyColors.Text,
            surface = ClearlyColors.Surface, onSurface = ClearlyColors.Text,
            surfaceVariant = ClearlyColors.SlateTrack, onSurfaceVariant = ClearlyColors.MutedText,
            outline = ClearlyColors.MutedText, outlineVariant = Color(0xFFCBD5E1),
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? androidx.activity.ComponentActivity)?.let { activity ->
                val bar = if (resolved == ClearlyThemeMode.DARK) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                activity.enableEdgeToEdge(bar, bar)
            }
        }
    }
    CompositionLocalProvider(LocalClearlyMode provides resolved) {
        MaterialTheme(
            colorScheme = scheme,
            typography = clearlyTypography(resolved),
            shapes = ClearlyShapes,
            content = content,
        )
    }
}

@Composable
fun categoryColor(type: SourceType): Color = when (LocalClearlyMode.current) {
    ClearlyThemeMode.DARK -> when (type) {
        SourceType.LOAN -> ClearlyColors.Lime
        SourceType.CARD -> ClearlyColors.Sky
        SourceType.RECURRING -> ClearlyColors.Fuchsia
    }
    ClearlyThemeMode.EDITORIAL -> when (type) {
        SourceType.LOAN -> ClearlyColors.Forest
        SourceType.CARD -> ClearlyColors.Mustard
        SourceType.RECURRING -> ClearlyColors.Terracotta
    }
    else -> when (type) {
        SourceType.LOAN -> ClearlyColors.Indigo
        SourceType.CARD -> Color(0xFF0369A1)
        SourceType.RECURRING -> Color(0xFFA21CAF)
    }
}

@Preview(name = "Claro", showBackground = true, widthDp = 390)
@Preview(name = "Escuro", showBackground = true, widthDp = 390, uiMode = 0x20)
annotation class ClearlyPreviews
