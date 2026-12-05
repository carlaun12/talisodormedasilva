package com.clearly.ui.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class DueDateInputTest {
    @Test
    fun displaysSlashesAsDayAndMonthAreCompleted() {
        val digits = "27031972"
        val masked = listOf("", "2", "27/", "27/0", "27/03/", "27/03/1",
            "27/03/19", "27/03/197", "27/03/1972")
        masked.forEachIndexed { length, expected ->
            val result = DueDateMask.filter(AnnotatedString(digits.take(length)))
            assertEquals(expected, result.text.text)
            for (offset in 0..length) {
                assertEquals(offset,
                    result.offsetMapping.transformedToOriginal(result.offsetMapping.originalToTransformed(offset)))
            }
        }
    }

    @Test
    fun putsCursorOnTheSameDigitOnEitherSideOfASlash() {
        val offsets = DueDateMask.filter(AnnotatedString("27031972")).offsetMapping
        assertEquals(2, offsets.transformedToOriginal(2))
        assertEquals(2, offsets.transformedToOriginal(3))
        assertEquals(4, offsets.transformedToOriginal(5))
        assertEquals(4, offsets.transformedToOriginal(6))
    }

    @Test
    fun convertsPastedBrazilianAndIsoDatesToDayMonthYearDigits() {
        assertEquals("27031972", dueDateDigits("27/03/1972"))
        assertEquals("27031972", dueDateDigits("1972-03-27"))
        assertEquals("27381928", dueDateDigits("27381928"))
    }
}
