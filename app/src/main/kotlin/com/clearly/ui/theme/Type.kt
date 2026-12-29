package com.clearly.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val jakarta = variableFontFamily(ClearlyFont.PLUS_JAKARTA)
private val dmSans = variableFontFamily(ClearlyFont.DM_SANS)
internal val fraunces = variableFontFamily(ClearlyFont.FRAUNCES)

internal fun clearlyTypography(mode: ClearlyThemeMode): Typography {
    val body = if (mode == ClearlyThemeMode.EDITORIAL) dmSans else jakarta
    val heading = if (mode == ClearlyThemeMode.EDITORIAL) fraunces else jakarta
    return Typography(
        displayLarge = TextStyle(fontFamily = heading, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold),
        displayMedium = TextStyle(fontFamily = heading, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold),
        displaySmall = TextStyle(fontFamily = heading, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
        headlineLarge = TextStyle(fontFamily = heading, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold),
        headlineMedium = TextStyle(fontFamily = heading, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
        headlineSmall = TextStyle(fontFamily = heading, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontFamily = heading, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = heading, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
        titleSmall = TextStyle(fontFamily = heading, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
        bodyLarge = TextStyle(fontFamily = body, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = body, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = body, fontSize = 11.sp, lineHeight = 14.sp),
        labelLarge = TextStyle(fontFamily = body, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = body, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontFamily = body, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
    )
}
