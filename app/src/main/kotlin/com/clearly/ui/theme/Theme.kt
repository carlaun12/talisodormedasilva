package com.clearly.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.clearly.domain.SourceType

enum class ClearlyThemeMode(val label: String) {
    SYSTEM("Do sistema"), LIGHT("Claro"), DARK("Escuro"), EDITORIAL("Editorial")
}

val LocalClearlyMode = staticCompositionLocalOf { ClearlyThemeMode.LIGHT }

@Composable
fun ClearlyTheme(mode: ClearlyThemeMode = ClearlyThemeMode.LIGHT, content: @Composable () -> Unit) {
    val resolved = if (mode == ClearlyThemeMode.SYSTEM) {
        if (isSystemInDarkTheme()) ClearlyThemeMode.DARK else ClearlyThemeMode.LIGHT
    } else mode
    val scheme = when (resolved) {
        ClearlyThemeMode.DARK -> darkColorScheme(
            primary = ClearlyColors.Pistachio,
            onPrimary = ClearlyColors.PistachioInk,
            primaryContainer = ClearlyColors.DarkPrimaryContainer,
            onPrimaryContainer = ClearlyColors.DarkOnPrimaryContainer,
            secondary = ClearlyColors.Mint,
            onSecondary = ClearlyColors.DarkOnMint,
            secondaryContainer = ClearlyColors.DarkSecondaryContainer,
            onSecondaryContainer = ClearlyColors.DarkOnSecondaryContainer,
            tertiary = Color(0xFFF3D58A),
            onTertiary = Color(0xFF3B2E05),
            tertiaryContainer = Color(0xFF4D3F17),
            onTertiaryContainer = Color(0xFFFFE3A3),
            background = ClearlyColors.DarkBackground,
            onBackground = ClearlyColors.DarkOnSurface,
            surface = ClearlyColors.DarkSurface,
            onSurface = ClearlyColors.DarkOnSurface,
            surfaceVariant = ClearlyColors.DarkSurfaceVariant,
            onSurfaceVariant = ClearlyColors.DarkOnSurfaceVariant,
            surfaceDim = Color(0xFF0D0D0F),
            surfaceBright = Color(0xFF353538),
            surfaceContainerLowest = Color(0xFF0D0D0F),
            surfaceContainerLow = Color(0xFF17171A),
            surfaceContainer = Color(0xFF1D1D20),
            surfaceContainerHigh = Color(0xFF242427),
            surfaceContainerHighest = Color(0xFF2E2E31),
            outline = Color(0xFF9B948B),
            outlineVariant = Color(0xFF3D3D40),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            inverseSurface = ClearlyColors.DarkOnSurface,
            inverseOnSurface = Color(0xFF1D1D20),
            inversePrimary = Color(0xFF4F6B00),
            scrim = Color(0xFF000000),
        )
        ClearlyThemeMode.EDITORIAL -> lightColorScheme(
            primary = ClearlyColors.Forest, onPrimary = Color.White,
            primaryContainer = ClearlyColors.Sage, onPrimaryContainer = ClearlyColors.Forest,
            secondary = ClearlyColors.Terracotta, onSecondary = Color.White,
            secondaryContainer = ClearlyColors.Blush, onSecondaryContainer = ClearlyColors.Forest,
            background = ClearlyColors.Cream, onBackground = ClearlyColors.Forest,
            surface = Color(0xFFFFFAF2), onSurface = ClearlyColors.Forest,
            surfaceVariant = ClearlyColors.Sage, onSurfaceVariant = ClearlyColors.EditorialMuted,
            surfaceDim = Color(0xFFE8E3D5),
            surfaceBright = Color(0xFFFFFAF2),
            surfaceContainerLowest = Color(0xFFFFFDF8),
            surfaceContainerLow = Color(0xFFFBF8EF),
            surfaceContainer = Color(0xFFF7F3E8),
            surfaceContainerHigh = Color(0xFFECE8DA),
            surfaceContainerHighest = Color(0xFFE3DFD0),
            outline = ClearlyColors.EditorialMuted, outlineVariant = Color(0xFFC3CEBD),
        )
        else -> lightColorScheme(
            primary = ClearlyColors.ClearlyTeal,
            onPrimary = Color.White,
            primaryContainer = ClearlyColors.ClearlyMintPanel,
            onPrimaryContainer = ClearlyColors.ClearlyInk,
            secondary = ClearlyColors.ClearlyTeal,
            onSecondary = Color.White,
            secondaryContainer = ClearlyColors.ClearlyMintSoft,
            onSecondaryContainer = ClearlyColors.ClearlyInk,
            tertiary = ClearlyColors.ClearlyCoral,
            onTertiary = Color.White,
            tertiaryContainer = ClearlyColors.ClearlyPastelPeach,
            onTertiaryContainer = Color(0xFF682015),
            background = ClearlyColors.ClearlyBackground,
            onBackground = ClearlyColors.ClearlyInk,
            surface = ClearlyColors.ClearlySurface,
            onSurface = ClearlyColors.ClearlyInk,
            surfaceVariant = ClearlyColors.ClearlyMintSoft,
            onSurfaceVariant = ClearlyColors.ClearlyMuted,
            surfaceDim = Color(0xFFE7F1EE),
            surfaceBright = Color.White,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFAFCFB),
            surfaceContainer = Color(0xFFF4F9F7),
            surfaceContainerHigh = Color(0xFFEAF5F2),
            surfaceContainerHighest = Color(0xFFDFF1EC),
            outline = Color(0xFF7A9691),
            outlineVariant = ClearlyColors.ClearlyLine,
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            inverseSurface = ClearlyColors.ClearlyInk,
            inverseOnSurface = ClearlyColors.ClearlyBackground,
            inversePrimary = ClearlyColors.ClearlyMintPanel,
            scrim = Color(0xFF000000),
        )
    }
    ClearlySystemBars(resolved == ClearlyThemeMode.DARK)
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
        SourceType.LOAN -> ClearlyColors.Pistachio
        SourceType.CARD -> ClearlyColors.Sky
        SourceType.RECURRING -> ClearlyColors.Fuchsia
    }
    ClearlyThemeMode.EDITORIAL -> when (type) {
        SourceType.LOAN -> ClearlyColors.Forest
        SourceType.CARD -> ClearlyColors.Mustard
        SourceType.RECURRING -> ClearlyColors.Terracotta
    }
    else -> when (type) {
        SourceType.LOAN -> ClearlyColors.ClearlyTeal
        SourceType.CARD -> Color(0xFFC24E3A)
        SourceType.RECURRING -> Color(0xFF5A50B5)
    }
}
