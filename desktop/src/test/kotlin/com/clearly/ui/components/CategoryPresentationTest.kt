package com.clearly.ui.components

import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.RecurringExpense
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPresentationTest {
    @Test
    fun nextLoanInstallmentSkipsSettledLoansAndPicksEarliestPending() {
        fun loan(id: Long, remaining: Long, dueDate: LocalDate, termMonthsLeft: Int = 2) = Loan(
            id = id,
            name = "Empréstimo $id",
            type = "Parcelado",
            principal = remaining,
            remaining = remaining,
            apr = 0.0,
            monthlyPayment = 10_000,
            dueDay = dueDate.dayOfMonth,
            termMonthsLeft = termMonthsLeft,
            autopay = false,
            dueDate = dueDate,
            totalInstallments = 4,
        )

        val settled = loan(1, 0, LocalDate.of(2027, 1, 5), termMonthsLeft = 0)
        val later = loan(2, 50_000, LocalDate.of(2027, 3, 10))
        val earlier = loan(3, 20_000, LocalDate.of(2027, 2, 5))

        val next = nextLoanInstallment(listOf(settled, later, earlier))

        assertEquals(3L, next?.loan?.id)
        assertEquals(10_000L, next?.amount)
        assertEquals(LocalDate.of(2027, 2, 5), next?.dueDate)
        assertNull(nextLoanInstallment(listOf(settled)))
        assertNull(nextLoanInstallment(emptyList()))
    }

    @Test
    fun loanProgressHandlesInstallmentPlansAndLegacyLoans() {
        val installment = Loan(
            id = 1,
            name = "Parcelado",
            type = "Parcelado",
            principal = 100_000,
            remaining = 60_000,
            apr = 0.0,
            monthlyPayment = 10_000,
            dueDay = 10,
            termMonthsLeft = 6,
            autopay = false,
            dueDate = LocalDate.of(2027, 1, 10),
            totalInstallments = 10,
        )

        assertEquals(0.4, loanProgressFraction(installment), 0.0)
        assertEquals("4 de 10 parcelas pagas", loanProgressCaption(installment))

        val legacy = installment.copy(id = 2, totalInstallments = null, termMonthsLeft = 0)
        assertEquals(0.4, loanProgressFraction(legacy), 0.0)
        assertTrue(loanProgressCaption(legacy).endsWith("pago"))
    }

    @Test
    fun bankMonogramUsesInitialsOrFallbackNull() {
        assertEquals("BÍ", bankMonogram("Banco Íris"))
        assertEquals("NU", bankMonogram("Nubank"))
        assertNull(bankMonogram("   "))
        assertNull(bankMonogram(null))
    }

    @Test
    fun installmentCaptionUsesSingularPluralAndLegacyFallback() {
        fun loan(total: Int, paid: Int) = Loan(
            id = 1,
            name = "Empréstimo",
            type = "Parcelado",
            principal = 100_000,
            remaining = 60_000,
            apr = 0.0,
            monthlyPayment = 10_000,
            dueDay = 10,
            termMonthsLeft = total - paid,
            autopay = false,
            dueDate = LocalDate.of(2027, 1, 10),
            totalInstallments = total,
        )

        assertEquals("0 de 1 paga", loanInstallmentCaption(loan(total = 1, paid = 0)))
        assertEquals("1 de 1 paga", loanInstallmentCaption(loan(total = 1, paid = 1)))
        assertEquals("1 de 12 pagas", loanInstallmentCaption(loan(total = 12, paid = 1)))
        assertEquals("0 de 12 pagas", loanInstallmentCaption(loan(total = 12, paid = 0)))
        val legacy = loan(total = 10, paid = 4).copy(totalInstallments = null)
        assertTrue(loanInstallmentCaption(legacy).endsWith("pago"))
    }

    @Test
    fun progressSegmentsKeepExactInstallmentsOrProportionalCapForLongPlans() {
        fun loan(total: Int?, paid: Int) = Loan(
            id = 1,
            name = "Empréstimo",
            type = "Parcelado",
            principal = 100_000,
            remaining = 60_000,
            apr = 0.0,
            monthlyPayment = 10_000,
            dueDay = 10,
            termMonthsLeft = (total ?: 10) - paid,
            autopay = false,
            dueDate = LocalDate.of(2027, 1, 10),
            totalInstallments = total,
        )

        val twelve = loanProgressSegments(loan(total = 12, paid = 1))
        assertEquals(12, twelve.segmentCount)
        assertEquals(1.0, twelve.filledSegments, 0.0)

        val longPlan = loanProgressSegments(loan(total = 120, paid = 1))
        assertEquals(MaxLoanProgressSegments, longPlan.segmentCount)
        assertEquals(MaxLoanProgressSegments / 120.0, longPlan.filledSegments, 0.0001)

        val legacy = loanProgressSegments(loan(total = null, paid = 0))
        assertEquals(MaxLoanProgressSegments, legacy.segmentCount)
        assertEquals(0.4 * MaxLoanProgressSegments, legacy.filledSegments, 0.0001)
    }

    @Test
    fun loanBankBrandUsesRealBankWithBrandMonogramsAndFallbacks() {
        assertEquals(LoanBankBrand.MERCADO_PAGO, loanBankBrand("Mercado Pago"))
        assertEquals(LoanBankBrand.MERCADO_PAGO, loanBankBrand("  mercado   pago "))
        assertEquals("MP", loanBankMonogram("Mercado Pago"))

        assertEquals(LoanBankBrand.NEON, loanBankBrand("Neon"))
        assertEquals(LoanBankBrand.NEON, loanBankBrand("Banco Neon"))
        assertEquals("N", loanBankMonogram("Neon"))
        assertEquals("N", loanBankMonogram("banco neon"))

        assertEquals(LoanBankBrand.OTHER, loanBankBrand("Banco Íris"))
        assertEquals("BÍ", loanBankMonogram("Banco Íris"))
        assertEquals(LoanBankBrand.OTHER, loanBankBrand(null))
        assertNull(loanBankMonogram(null))
    }

    @Test
    fun recurringServiceMatchesEverySupportedServiceAndFallsBack() {
        fun expense(name: String, category: String = "Outros") = RecurringExpense(
            id = 1,
            name = name,
            category = category,
            amount = 2_000,
            frequency = Frequency.MONTHLY,
            nextDueDate = LocalDate.of(2027, 1, 10),
            active = true,
        )

        assertEquals(RecurringService.INTERNET, recurringService(expense("Internet", "Serviços")))
        assertEquals(RecurringService.GYM, recurringService(expense("Academia", "Bem-estar")))
        assertEquals(RecurringService.MUSIC, recurringService(expense("Música", "Entretenimento")))
        assertEquals(RecurringService.STREAMING, recurringService(expense("Streaming", "Entretenimento")))
        assertEquals(RecurringService.OTHER, recurringService(expense("Seguro residencial", "Casa")))
    }

    @Test
    fun recurringScheduleSupportsEveryFrequency() {
        fun label(frequency: Frequency, date: LocalDate) = recurringScheduleLabel(
            RecurringExpense(
                id = 1,
                name = "Serviço",
                category = "Outros",
                amount = 2_000,
                frequency = frequency,
                nextDueDate = date,
                active = true,
            ),
        )

        val monday = LocalDate.of(2027, 1, 11)
        assertEquals("Dia 11", label(Frequency.MONTHLY, monday))
        assertEquals("Semanal · Segunda-feira", label(Frequency.WEEKLY, monday))
        assertEquals("Trimestral · Dia 11", label(Frequency.QUARTERLY, monday))
        assertEquals("Anual · Dia 11", label(Frequency.YEARLY, monday))
        assertEquals("0 despesas ativas", activeRecurringLabel(0))
        assertEquals("1 despesa ativa", activeRecurringLabel(1))
        assertEquals("3 despesas ativas", activeRecurringLabel(3))
    }
}
