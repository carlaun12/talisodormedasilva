package com.clearly.ui

import com.clearly.domain.Payment
import com.clearly.domain.SourceType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MonthlyProgressTest {
    @Test
    fun computesPaidProgressAndRemainingByDueMonth() {
        val progress = monthlyProgress(due = 100_000, paid = 25_000)

        assertEquals(0.25, progress.ratio, 0.0)
        assertEquals(75_000L, progress.remaining)
        assertEquals(100_000L, progress.due)
        assertEquals(25_000L, progress.paid)
    }

    @Test
    fun zeroDueDoesNotProduceNaN() {
        val progress = monthlyProgress(due = 0, paid = 0)

        assertEquals(0.0, progress.ratio, 0.0)
        assertFalse(progress.ratio.isNaN())
        assertEquals(0L, progress.remaining)
    }

    @Test
    fun nonPositiveDueWithPaymentsStillReturnsZeroRatio() {
        val progress = monthlyProgress(due = 0, paid = 5_000)

        assertEquals(0.0, progress.ratio, 0.0)
        assertFalse(progress.ratio.isNaN())
        assertEquals(0L, progress.remaining)
    }

    @Test
    fun clampsProgressAtOneWhenPaidExceedsDue() {
        val progress = monthlyProgress(due = 10_000, paid = 12_000)

        assertEquals(1.0, progress.ratio, 0.0)
        assertEquals(0L, progress.remaining)
    }

    @Test
    fun paidTotalUsesDueDateInsteadOfPaymentDate() {
        val month = YearMonth.of(2027, 6)
        val payments = listOf(
            Payment(
                sourceType = SourceType.RECURRING,
                sourceId = 1,
                amount = 10_000,
                date = LocalDate.of(2027, 5, 30),
                dueDate = LocalDate.of(2027, 6, 5),
            ),
            Payment(
                sourceType = SourceType.RECURRING,
                sourceId = 2,
                amount = 20_000,
                date = LocalDate.of(2027, 6, 1),
                dueDate = LocalDate.of(2027, 5, 31),
            ),
        )

        assertEquals(10_000L, paidDueInMonth(payments, month))
    }
}
