package com.clearly.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.clearly.R

@OptIn(ExperimentalTextApi::class)
private fun variableFamily(font: Int, heavy: Int = 800) = FontFamily(
    *listOf(400, 500, 700, 800).map { weight ->
        Font(font, weight = FontWeight(weight), variationSettings = FontVariation.Settings(
            FontVariation.weight(weight.coerceAtMost(heavy)),
        ))
    }.toTypedArray(),
)

private val jakarta = variableFamily(R.font.plus_jakarta)
private val space = variableFamily(R.font.space_grotesk, heavy = 700)
private val dmSans = variableFamily(R.font.dm_sans)
internal val fraunces = variableFamily(R.font.fraunces)

internal fun clearlyTypography(mode: ClearlyThemeMode): Typography {
    val body = when (mode) {
        ClearlyThemeMode.DARK -> space
        ClearlyThemeMode.EDITORIAL -> dmSans
        else -> jakarta
    }
    val heading = if (mode == ClearlyThemeMode.EDITORIAL) fraunces else body
    return Typography(
        displayLarge = TextStyle(fontFamily = heading, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold),
        titleLarge = TextStyle(fontFamily = heading, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = heading, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
        bodyLarge = TextStyle(fontFamily = body, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = body, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = body, fontSize = 11.sp, lineHeight = 14.sp),
        labelLarge = TextStyle(fontFamily = body, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontFamily = body, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontFamily = body, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
    )
}
