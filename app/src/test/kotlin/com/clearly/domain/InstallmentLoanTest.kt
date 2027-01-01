package com.clearly.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentLoanTest {
    @Test
    fun createsInstallmentLoanWithDerivedInstallmentsAndReadableName() {
        val first = LocalDate.of(2027, 1, 31)
        val loan = installmentLoan(
            received = 100_000,
            payment = 10_000,
            total = 3,
            paid = 1,
            firstDueDate = first,
        )

        assertEquals(100_000L, loan.principal)
        assertEquals(20_000L, loan.remaining)
        assertEquals(10_000L, loan.monthlyPayment)
        assertEquals("Parcelado", loan.type)
        assertEquals(0.0, loan.apr, 0.0)
        assertFalse(loan.autopay)
        assertEquals(3, loan.totalInstallments)
        assertEquals(2, loan.termMonthsLeft)
        assertEquals(1, loan.paidInstallments)
        assertEquals(31, loan.dueDay)
        assertEquals(LocalDate.of(2027, 2, 28), loan.dueDate)
        assertEquals(first, loan.firstDueDate)
        assertTrue(loan.name.contains("R\$ 1.000,00"))
        assertTrue(loan.name.contains("31/01/2027"))
        assertNotEquals(loan.name, installmentLoan(100_000, 10_000, 3, 1, first.plusDays(1)).name)
        assertNotEquals(loan.name, installmentLoan(200_000, 10_000, 3, 1, first).name)
    }

    @Test
    fun anchorsDueDateAdvanceAndMonthlyProjectionAtTheEndOfTheMonth() {
        val january = LocalDate.of(2027, 1, 31)
        val loan = installmentLoan(100_000, 10_000, 3, 0, january)
        val portfolio = Portfolio(loans = listOf(loan))
        val upcoming = GetUpcomingPayments()

        assertEquals(january, loan.dueDate)
        assertEquals(listOf(january, LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)),
            upcoming(portfolio, january, january.plusYears(1)).map { it.date })
        assertEquals(listOf(10_000L, 10_000L, 10_000L), upcoming(portfolio, january, january.plusYears(1)).map { it.amount })

        val alreadyPaid = installmentLoan(100_000, 10_000, 3, 1, january)
        assertEquals(LocalDate.of(2027, 2, 28), alreadyPaid.dueDate)
        assertEquals(january, alreadyPaid.firstDueDate)
        assertEquals(listOf(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)),
            upcoming(Portfolio(loans = listOf(alreadyPaid)), january, january.plusYears(1)).map { it.date })
    }

    @Test
    fun paidOffInstallmentLoanDoesNotInventPaymentsOrFutureOccurrences() {
        val january = LocalDate.of(2027, 1, 31)
        val loan = installmentLoan(100_000, 10_000, 2, 2, january)
        val portfolio = Portfolio(loans = listOf(loan))

        assertEquals(0L, loan.remaining)
        assertEquals(0, loan.termMonthsLeft)
        assertEquals(2, loan.paidInstallments)
        assertEquals(january, loan.firstDueDate)
        assertEquals(LocalDate.of(2027, 3, 31), loan.dueDate)
        assertFalse(loan.canRecordPayment)
        assertTrue(GetUpcomingPayments()(portfolio, january, january.plusYears(1)).isEmpty())
        assertTrue(portfolio.payments.isEmpty())
    }

    @Test
    fun validatesInstallmentLoanInputsAndExactCentsMultiplication() {
        val date = LocalDate.of(2027, 1, 10)
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(0, 100, 1, 0, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(-1, 100, 1, 0, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(100, 0, 1, 0, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(100, -1, 1, 0, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(100, 100, 0, 0, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(100, 100, 1201, 0, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(100, 100, 1, -1, date) }
        assertThrows(IllegalArgumentException::class.java) { installmentLoan(100, 100, 1, 2, date) }
        assertThrows(ArithmeticException::class.java) {
            installmentLoan(100, Long.MAX_VALUE / 2 + 1, 2, 0, date)
        }
        assertEquals(0L, installmentLoan(100, 100, 1200, 1200, date).remaining)
    }

    @Test
    fun usesTrimmedCustomNameAndDisplaysItExactlyEvenAfterTwoInstallmentsArePaid() {
        val customName = "Carro · 1º vencimento 31/01/2027"
        val loan = installmentLoan(
            name = "  $customName  ",
            received = 100_000,
            payment = 10_000,
            total = 3,
            paid = 2,
            firstDueDate = LocalDate.of(2027, 1, 31),
        )

        assertEquals(customName, loan.name)
        assertEquals(customName, loan.displayName)
    }

    @Test
    fun hidesAutomaticFirstDueSuffixOnlyAfterMoreThanOneInstallmentIsPaid() {
        val first = LocalDate.of(2027, 1, 31)
        fun loan(total: Int, paid: Int) = installmentLoan(100_000, 10_000, total, paid, first)
        val baseName = "Parcelado de R\$ 1.000,00"

        val unpaid = loan(total = 3, paid = 0)
        assertEquals(unpaid.name, unpaid.displayName)

        val onePaid = loan(total = 3, paid = 1)
        assertEquals(onePaid.name, onePaid.displayName)

        val twoPaid = loan(total = 3, paid = 2)
        assertEquals(baseName, twoPaid.displayName)
        assertEquals("Parcelado de R\$ 1.000,00 · 1º vencimento 31/01/2027", twoPaid.name)
        assertEquals(first, twoPaid.firstDueDate)

        val advanced = onePaid.copy(termMonthsLeft = 1)
        assertEquals(baseName, advanced.displayName)
        assertEquals(onePaid.name, advanced.name)

        val singlePaid = loan(total = 1, paid = 1)
        assertEquals(singlePaid.name, singlePaid.displayName)

        val legacy = Loan(1, "Legado · 1º vencimento 31/01/2027", "Auto", 10_000, 4_500, 0.0, 2_000, 31, 3,
            false, first)
        assertEquals(legacy.name, legacy.displayName)
    }

    @Test
    fun payoffForecastUsesAnchoredDatesForInstallmentsAndKeepsLegacyCalculation() {
        val today = LocalDate.of(2027, 2, 1)
        val installment = installmentLoan(100_000, 10_000, 3, 1, LocalDate.of(2027, 1, 31))
        val payoff = ComputePayoffDate()
        assertEquals(PayoffEstimate(LocalDate.of(2027, 3, 31), 2),
            payoff.portfolio(Portfolio(loans = listOf(installment)), today))

        val legacy = Loan(1, "Legado", "Auto", 10_000, 4_500, 0.0, 2_000, 31, 3, false,
            LocalDate.of(2027, 1, 31))
        assertNull(legacy.totalInstallments)
        assertNull(legacy.paidInstallments)
        assertNull(legacy.firstDueDate)
        assertEquals(PayoffEstimate(LocalDate.of(2027, 3, 31), 3),
            payoff.portfolio(Portfolio(loans = listOf(legacy)), LocalDate.of(2027, 1, 1)))
        assertEquals(listOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)),
            GetUpcomingPayments()(Portfolio(loans = listOf(legacy)), LocalDate.of(2027, 1, 31),
                LocalDate.of(2027, 4, 1)).map { it.date })
        assertEquals(10_000L, GetDueThisMonth(GetUpcomingPayments())(
            Portfolio(loans = listOf(installment)), YearMonth.of(2027, 2)))
        assertEquals(2_000L, GetDueThisMonth(GetUpcomingPayments())(
            Portfolio(loans = listOf(legacy)), YearMonth.of(2027, 2)))
    }

    @Test
    fun payoffForecastDoesNotPushPartiallyOverdueInstallments() {
        val today = LocalDate.of(2027, 2, 15)
        val loan = installmentLoan(100_000, 10_000, 3, 0, LocalDate.of(2027, 1, 31))

        assertEquals(LocalDate.of(2027, 1, 31), loan.dueDate)
        assertEquals(PayoffEstimate(LocalDate.of(2027, 3, 31), 2),
            ComputePayoffDate().portfolio(Portfolio(loans = listOf(loan)), today))
    }

    @Test
    fun payoffForecastClampsFullyOverdueInstallmentsToToday() {
        val today = LocalDate.of(2027, 4, 15)
        val loan = installmentLoan(100_000, 10_000, 3, 0, LocalDate.of(2027, 1, 31))

        assertEquals(PayoffEstimate(today, 1),
            ComputePayoffDate().portfolio(Portfolio(loans = listOf(loan)), today))
    }

    @Test
    fun payoffForecastKeepsMonthEndAnchorAcrossShortMonths() {
        val today = LocalDate.of(2028, 2, 1)
        val loan = installmentLoan(100_000, 10_000, 3, 1, LocalDate.of(2028, 1, 31))

        assertEquals(LocalDate.of(2028, 2, 29), loan.dueDate)
        assertEquals(PayoffEstimate(LocalDate.of(2028, 3, 31), 2),
            ComputePayoffDate().portfolio(Portfolio(loans = listOf(loan)), today))
    }
}
