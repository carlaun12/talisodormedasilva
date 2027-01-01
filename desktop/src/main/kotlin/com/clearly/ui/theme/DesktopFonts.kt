package com.clearly.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

@OptIn(ExperimentalTextApi::class)
internal fun variableFontFamily(font: ClearlyFont, heavy: Int = 800): FontFamily = FontFamily(
    *listOf(400, 500, 700, 800).map { weight ->
        Font("font/${font.fileName}.ttf", weight = FontWeight(weight), variationSettings = FontVariation.Settings(
            FontVariation.weight(weight.coerceAtMost(heavy)),
        ))
    }.toTypedArray(),
)
