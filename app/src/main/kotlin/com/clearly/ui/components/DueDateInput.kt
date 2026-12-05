package com.clearly.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

internal const val DueDateDigitCount = 8
private val dateSeparators = listOf(2, 4)
private val isoDate = Regex("""([0-9]{4})-([0-9]{2})-([0-9]{2})""")

internal fun dueDateDigits(input: String): String {
    val date = input.trim()
    val iso = isoDate.matchEntire(date)
    if (iso == null) return date.filter { it in '0'..'9' }
    val (year, month, day) = iso.destructured
    return day + month + year
}

internal val DueDateMask = VisualTransformation { text ->
    val separators = dateSeparators.filter { it <= text.length }
    val masked = buildString {
        text.forEachIndexed { index, digit ->
            append(digit)
            if (index + 1 in separators) append('/')
        }
    }
    val slashPositions = separators.mapIndexed { index, offset -> offset + index }
    val offsets = object : OffsetMapping {
        override fun originalToTransformed(offset: Int) = offset + separators.count { it <= offset }
        override fun transformedToOriginal(offset: Int) = offset - slashPositions.count { it < offset }
    }
    TransformedText(AnnotatedString(masked), offsets)
}
