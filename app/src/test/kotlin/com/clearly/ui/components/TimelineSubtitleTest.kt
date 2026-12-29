package com.clearly.ui.components

import com.clearly.domain.Loan
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineSubtitleTest {
    private val payment = UpcomingPayment(
        source = SourceKey(SourceType.LOAN, 1),
        name = "Financiamento",
        amount = 142_000,
        date = LocalDate.of(2027, 1, 10),
    )

    @Test
    fun loanSubtitleIncludesDateAndCurrentInstallment() {
        val loan = Loan(
            id = 1,
            name = "Financiamento",
            type = "Imobiliário",
            principal = 100_000,
            remaining = 80_000,
            apr = 0.0,
            monthlyPayment = 10_000,
            dueDay = 10,
            termMonthsLeft = 7,
            autopay = false,
            dueDate = LocalDate.of(2027, 1, 10),
            totalInstallments = 10,
        )

        val subtitle = paymentTimelineSubtitle(payment, loan)

        assertEquals("${payment.date.shortLabel()} · Parcela 4 de 10", subtitle)
    }

    @Test
    fun subtitleFallsBackToShortDateWhenSourceIsMissingOrHasNoInstallments() {
        val loanWithoutPlan = Loan(
            id = 1,
            name = "Financiamento",
            type = "Veículo",
            principal = 100_000,
            remaining = 80_000,
            apr = 0.0,
            monthlyPayment = 10_000,
            dueDay = 10,
            termMonthsLeft = 7,
            autopay = false,
            dueDate = LocalDate.of(2027, 1, 10),
        )

        assertEquals(payment.date.shortLabel(), paymentTimelineSubtitle(payment, null))
        assertEquals(payment.date.shortLabel(), paymentTimelineSubtitle(payment, loanWithoutPlan))
        assertTrue(paymentTimelineSubtitle(payment, null).isNotBlank())
    }
}
