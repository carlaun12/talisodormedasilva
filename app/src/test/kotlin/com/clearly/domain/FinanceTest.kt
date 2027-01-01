package com.clearly.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceTest {
    @Test
    fun utilizationSupportsBoundariesAndOverLimitBalances() {
        val utilization = ComputeUtilization()
        assertEquals(0.30, utilization(30_000, 100_000), 0.0001)
        assertEquals(0.60, utilization(60_000, 100_000), 0.0001)
        assertEquals(1.25, utilization(125_000, 100_000), 0.0001)
        assertEquals(0.0, utilization(30_000, 0), 0.0001)
    }

    @Test
    fun monthlyDebtChangeUsesCurrentNewBalancesAndPaymentsOnExistingDebts() {
        val first = LocalDate.of(2027, 3, 1)
        val old = CreditCard(1, "Existing", "Visa", "1234", 90_000, 200_000, 5_000, first.plusDays(10), 0.0)
        val new = old.copy(id = 2, name = "Added", balance = 4_000, trackedSince = first)
        val payments = listOf(
            Payment(1, SourceType.CARD, old.id, 10_000, first, first, 10_000),
            Payment(2, SourceType.CARD, new.id, 1_000, first, first, 1_000),
        )
        assertEquals(-6_000L, GetTotalOwed().changeSince(Portfolio(cards = listOf(old, new), payments = payments), first))
    }

    @Test
    fun payoffDateUsesFirstPaymentAsTheFirstInstallment() {
        val payoff = ComputePayoffDate()
        val first = LocalDate.of(2027, 1, 31)
        val standard = payoff(100_000, 0.0, 25_000, 0, first)
        val accelerated = payoff(100_000, 0.0, 25_000, 25_000, first)
        assertEquals(PayoffEstimate(LocalDate.of(2027, 4, 30), 4), standard)
        assertEquals(PayoffEstimate(LocalDate.of(2027, 2, 28), 2), accelerated)
        assertEquals(PayoffEstimate(first, 0), payoff(0, 0.0, 0, 0, first))
    }

    @Test
    fun payoffIncludesInterestAndReturnsNoDateWhenPaymentCannotReduceDebt() {
        val payoff = ComputePayoffDate()
        val first = LocalDate.of(2027, 1, 10)
        assertNull(payoff(100_000, 12.0, 1_000, 0, first))
        assertEquals(PayoffEstimate(first.plusMonths(2), 3),
            payoff(100_000, 12.0, 50_000, 0, first))
    }

    @Test
    fun upcomingMergesAndSortsLoansCardsAndActiveRecurringOccurrences() {
        val start = LocalDate.of(2027, 3, 1)
        val loan = Loan(1, "Loan", "Auto", 100_000, 50_000, 0.0, 5_000, 8, 10, false, start.plusDays(7))
        val card = CreditCard(1, "Card", "Visa", "1234", 5_000, 20_000, 1_500, start.plusDays(2), 0.0)
        val weekly = RecurringExpense(1, "Weekly", "Service", 500, Frequency.WEEKLY, start, true)
        val paused = weekly.copy(id = 2, name = "Paused", active = false)
        val portfolio = Portfolio(listOf(loan), listOf(card), listOf(weekly, paused))
        val merged = GetUpcomingPayments()(portfolio, start, start.plusDays(7))
        assertEquals(listOf(weekly.key, card.key, loan.key, weekly.key), merged.map { it.source })
        assertEquals(listOf(start, start.plusDays(2), start.plusDays(7), start.plusDays(7)), merged.map { it.date })
        assertEquals(listOf(500L, 1_500L, 5_000L, 500L), merged.map { it.amount })
    }

    @Test
    fun recurringDueDatesKeepTheirOriginalDayAcrossShortMonths() {
        val january = LocalDate.of(2027, 1, 31)
        val expense = RecurringExpense(1, "Monthly", "Service", 500, Frequency.MONTHLY, january, true)
        val portfolio = Portfolio(recurring = listOf(expense))
        val march = LocalDate.of(2027, 3, 31)
        val upcoming = GetUpcomingPayments()
        assertEquals(listOf(january, LocalDate.of(2027, 2, 28), march),
            upcoming(portfolio, january, march).map { it.date })
        assertEquals(500L, GetDueThisMonth(upcoming)(portfolio, YearMonth.from(march)))
    }

    @Test
    fun removingRecurringPaymentReopensOnlyAnUnchangedNextOccurrence() {
        val january = LocalDate.of(2027, 1, 31)
        val expense = RecurringExpense(1, "Água", "Casa", 500, Frequency.MONTHLY, january.plusMonths(1), true,
            anchorDay = 31, amountMode = RecurringAmountMode.AUTOMATIC)
        val payment = Payment(sourceType = SourceType.RECURRING, sourceId = expense.id, amount = 500,
            date = january.minusDays(2), dueDate = january)

        assertTrue(expense.canReopenAfterRemoving(payment, january))
        assertFalse(expense.canReopenAfterRemoving(payment, january.plusDays(1)))
        assertFalse(expense.copy(nextDueDate = expense.dueDate.plusDays(1)).canReopenAfterRemoving(payment, january))
        assertFalse(expense.copy(confirmedAmount = 600).canReopenAfterRemoving(payment, january))
    }

    @Test
    fun automaticRecurringForecastUsesTheThreeMostRecentActualAmounts() {
        val due = LocalDate.of(2027, 5, 15)
        val expense = RecurringExpense(1, "Luz", "Casa", 10_000, Frequency.MONTHLY, due, true,
            amountMode = RecurringAmountMode.AUTOMATIC)
        val history = listOf(18_000L, 16_000L, 14_000L, 9_000L).mapIndexed { index, cents ->
            val pastDue = due.minusMonths(index + 1L)
            Payment(sourceType = SourceType.RECURRING, sourceId = expense.id, amount = cents,
                date = pastDue.plusDays(1), dueDate = pastDue)
        }.reversed()
        val upcoming = GetUpcomingPayments()
        val portfolio = Portfolio(recurring = listOf(expense), payments = history)
        assertEquals(16_000L, upcoming(portfolio, due, due).single().amount)

        val confirmed = expense.copy(confirmedAmount = 17_342)
        val schedule = upcoming(portfolio.copy(recurring = listOf(confirmed)), due, due.plusMonths(1))
        assertEquals(listOf(17_342L, 17_114L), schedule.map { it.amount })
        assertEquals(listOf(AmountStatus.CONFIRMED, AmountStatus.ESTIMATED), schedule.map { it.amountStatus })
    }

    @Test
    fun variableRecurringForecastDistinguishesMissingAmountsFromZeroAndManualEstimates() {
        val due = LocalDate.of(2027, 5, 15)
        val pending = RecurringExpense(1, "Luz", "Casa", 0, Frequency.MONTHLY, due, true,
            amountMode = RecurringAmountMode.AUTOMATIC)
        val manual = pending.copy(id = 2, amount = 15_000, amountMode = RecurringAmountMode.MANUAL)
        val zero = pending.copy(id = 3, confirmedAmount = 0)
        val automaticWithFallback = pending.copy(id = 4, amount = 12_000)
        val schedule = GetUpcomingPayments()(Portfolio(recurring = listOf(pending, manual, zero, automaticWithFallback)),
            due, due)
        assertEquals(listOf(0L, 15_000L, 0L, 12_000L), schedule.map { it.amount })
        assertEquals(listOf(AmountStatus.PENDING, AmountStatus.ESTIMATED,
            AmountStatus.CONFIRMED, AmountStatus.ESTIMATED), schedule.map { it.amountStatus })
    }

    @Test
    fun loanProjectionStopsAtTheFinalPartialPayment() {
        val january = LocalDate.of(2027, 1, 31)
        val loan = Loan(1, "Loan", "Auto", 10_000, 4_500, 0.0, 2_000, 31, 3, false, january)
        val upcoming = GetUpcomingPayments()(Portfolio(loans = listOf(loan)), january, january.plusYears(1))
        assertEquals(listOf(january, LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)),
            upcoming.map { it.date })
        assertEquals(listOf(2_000L, 2_000L, 500L), upcoming.map { it.amount })
    }

    @Test
    fun overdueAddsTheCurrentOccurrenceWithoutCountingEveryMissedOccurrence() {
        val january = LocalDate.of(2027, 1, 1)
        val expense = RecurringExpense(1, "Monthly", "Service", 500, Frequency.MONTHLY, january, true)
        val start = january.plusMonths(2)
        val portfolio = Portfolio(recurring = listOf(expense))
        assertEquals(listOf(january, start),
            GetUpcomingPayments()(portfolio, start, start, includeOverdue = true).map { it.date })
    }
}
