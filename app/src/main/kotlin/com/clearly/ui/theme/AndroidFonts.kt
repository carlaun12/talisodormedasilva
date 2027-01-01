package com.clearly.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.clearly.R

@OptIn(ExperimentalTextApi::class)
internal fun variableFontFamily(font: ClearlyFont, heavy: Int = 800): FontFamily = FontFamily(
    *listOf(400, 500, 700, 800).map { weight ->
        Font(font.fontRes, weight = FontWeight(weight), variationSettings = FontVariation.Settings(
            FontVariation.weight(weight.coerceAtMost(heavy)),
        ))
    }.toTypedArray(),
)

private val ClearlyFont.fontRes: Int
    get() = when (this) {
        ClearlyFont.PLUS_JAKARTA -> R.font.plus_jakarta
        ClearlyFont.SPACE_GROTESK -> R.font.space_grotesk
        ClearlyFont.DM_SANS -> R.font.dm_sans
        ClearlyFont.FRAUNCES -> R.font.fraunces
    }
