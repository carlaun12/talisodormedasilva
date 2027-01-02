package com.clearly.ui.screens

import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCalculationsTest {
    private val upcoming = GetUpcomingPayments()
    private val upcomingBetween = { portfolio: Portfolio, from: LocalDate, to: LocalDate, overdue: Boolean ->
        upcoming(portfolio, from, to, overdue)
    }
    private val today = LocalDate.of(2027, 1, 20)

    private fun entry(
        id: Long,
        kind: LedgerKind,
        amount: Long,
        date: LocalDate,
        method: LedgerMethod = LedgerMethod.PIX,
        settled: Boolean = false,
        account: String = "Nubank",
        destination: String? = null,
        description: String = "Lançamento $id",
    ) = LedgerEntry(
        id = id,
        description = description,
        amount = amount,
        date = date,
        kind = kind,
        category = "Outros",
        method = method,
        account = account,
        destination = destination,
        settled = settled,
    )

    @Test
    fun monthCommitmentsUseUpcomingAndPendingManualExpensesWithoutCreditsOrTransfers() {
        val recurring = RecurringExpense(
            id = 1,
            name = "Internet",
            category = "Serviços",
            amount = 5_000,
            frequency = Frequency.MONTHLY,
            nextDueDate = LocalDate.of(2027, 1, 24),
            active = true,
        )
        val card = CreditCard(
            id = 1,
            name = "Cartão Nubank",
            network = "Mastercard",
            last4 = "1234",
            balance = 30_000,
            limit = 500_000,
            minPayment = 3_000,
            dueDate = LocalDate.of(2027, 1, 20),
            apr = 10.0,
            dueDay = 20,
            closingDay = 10,
            invoices = listOf(CardInvoice(YearMonth.of(2027, 1), 30_000)),
        )
        val portfolio = Portfolio(
            cards = listOf(card),
            recurring = listOf(recurring),
            accounts = listOf(
                LedgerAccount("Nubank", openingBalance = 100_000),
                LedgerAccount("Santander", openingBalance = 50_000),
            ),
            entries = listOf(
                entry(1, LedgerKind.INCOME, 20_000, LocalDate.of(2027, 1, 5), settled = true),
                entry(2, LedgerKind.EXPENSE, 4_000, LocalDate.of(2027, 1, 10), settled = true),
                entry(3, LedgerKind.EXPENSE, 10_000, LocalDate.of(2027, 1, 25)),
                entry(4, LedgerKind.EXPENSE, 30_000, LocalDate.of(2027, 1, 26), method = LedgerMethod.CREDIT),
                entry(
                    5,
                    LedgerKind.TRANSFER,
                    5_000,
                    LocalDate.of(2027, 1, 27),
                    method = LedgerMethod.BANK_TRANSFER,
                    destination = "Santander",
                ),
                entry(6, LedgerKind.EXPENSE, 8_000, LocalDate.of(2027, 2, 1)),
            ),
        )

        val commitments = homeMonthCommitments(portfolio, today, upcomingBetween)
        assertEquals(YearMonth.of(2027, 1), commitments.month)
        assertEquals(listOf(3L), commitments.pendingExpenses.map { it.id })
        assertEquals(45_000L, commitments.total)
        assertFalse(commitments.hasPendingAmount)
        assertFalse(commitments.hasEstimatedAmount)

        val consolidated = consolidatedBalance(portfolio)
        assertEquals(166_000L, consolidated)
        val snapshot = homeBalanceSnapshot(consolidated, commitments.total)
        assertEquals(45_000L, snapshot.committed)
        assertEquals(121_000L, snapshot.free)
        assertEquals(27, snapshot.committedPercent)
        assertEquals(73, snapshot.freePercent)
        assertEquals(45_000.0 / 166_000.0, snapshot.committedFraction.toDouble(), 0.0001)
        assertEquals(121_000.0 / 166_000.0, snapshot.freeFraction.toDouble(), 0.0001)
        assertEquals(HomeBalanceStatus.AVAILABLE, snapshot.status)
    }

    @Test
    fun pendingManualExpensesAndUpcomingFlagsAreReported() {
        val pending = RecurringExpense(
            id = 1,
            name = "Energia",
            category = "Casa",
            amount = 0,
            frequency = Frequency.MONTHLY,
            nextDueDate = LocalDate.of(2027, 1, 24),
            active = true,
            amountMode = RecurringAmountMode.AUTOMATIC,
        )
        val estimated = RecurringExpense(
            id = 2,
            name = "Água",
            category = "Casa",
            amount = 5_000,
            frequency = Frequency.MONTHLY,
            nextDueDate = LocalDate.of(2027, 1, 25),
            active = true,
            amountMode = RecurringAmountMode.AUTOMATIC,
        )
        val portfolio = Portfolio(
            recurring = listOf(pending, estimated),
            accounts = listOf(LedgerAccount("Nubank", openingBalance = 50_000)),
        )

        val commitments = homeMonthCommitments(portfolio, today, upcomingBetween)
        assertEquals(5_000L, commitments.total)
        assertTrue(commitments.hasPendingAmount)
        assertTrue(commitments.hasEstimatedAmount)
    }

    @Test
    fun negativeZeroAndOvercommittedBalancesDoNotProduceInvalidFractionsOrPercentages() {
        val negative = homeBalanceSnapshot(-5_000L, 0L)
        assertEquals(-5_000L, negative.free)
        assertEquals(HomeBalanceStatus.NEGATIVE_BALANCE, negative.status)
        assertNull(negative.committedPercent)
        assertNull(negative.freePercent)
        assertEquals(0f, negative.committedFraction)
        assertEquals(0f, negative.freeFraction)

        val zero = homeBalanceSnapshot(0L, 1_000L)
        assertEquals(-1_000L, zero.free)
        assertEquals(HomeBalanceStatus.ZERO_BALANCE, zero.status)
        assertNull(zero.committedPercent)
        assertNull(zero.freePercent)
        assertEquals(0f, zero.committedFraction)
        assertEquals(0f, zero.freeFraction)

        val overcommitted = homeBalanceSnapshot(10_000L, 15_000L)
        assertEquals(-5_000L, overcommitted.free)
        assertEquals(HomeBalanceStatus.OVERCOMMITTED, overcommitted.status)
        assertNull(overcommitted.committedPercent)
        assertNull(overcommitted.freePercent)
        assertEquals(1f, overcommitted.committedFraction)
        assertEquals(0f, overcommitted.freeFraction)

        val zeroFree = homeBalanceSnapshot(10_000L, 10_000L)
        assertEquals(0L, zeroFree.free)
        assertEquals(HomeBalanceStatus.ZERO_FREE, zeroFree.status)
        assertEquals(100, zeroFree.committedPercent)
        assertEquals(0, zeroFree.freePercent)
        assertEquals(1f, zeroFree.committedFraction)
        assertEquals(0f, zeroFree.freeFraction)

        val available = homeBalanceSnapshot(10_000L, 0L)
        assertEquals(HomeBalanceStatus.AVAILABLE, available.status)
        assertEquals(0, available.committedPercent)
        assertEquals(100, available.freePercent)
        assertEquals(0f, available.committedFraction)
        assertEquals(1f, available.freeFraction)

        listOf(negative, zero, overcommitted, zeroFree, available).forEach { snapshot ->
            assertFalse(snapshot.committedFraction.isNaN())
            assertFalse(snapshot.freeFraction.isNaN())
            assertTrue(snapshot.committedFraction in 0f..1f)
            assertTrue(snapshot.freeFraction in 0f..1f)
        }
    }

    @Test
    fun weekNavigationSelectsDestinationMondayAndTodayWhenReturningToCurrentWeek() {
        val friday = LocalDate.of(2027, 4, 2)
        assertEquals(
            LocalDate.of(2027, 3, 22),
            homeWeekSelection(friday, today = friday, weekStep = -1),
        )
        assertEquals(
            LocalDate.of(2027, 4, 5),
            homeWeekSelection(friday, today = friday, weekStep = 1),
        )
        val nextWeekFriday = LocalDate.of(2027, 4, 9)
        assertEquals(
            friday,
            homeWeekSelection(nextWeekFriday, today = friday, weekStep = -1),
        )
    }

    @Test
    fun weekNavigationHandlesYearBoundary() {
        val newYearsDay = LocalDate.of(2027, 1, 1)
        val today = LocalDate.of(2026, 12, 30)
        assertEquals(
            LocalDate.of(2026, 12, 21),
            homeWeekSelection(newYearsDay, today, weekStep = -1),
        )
        assertEquals(
            LocalDate.of(2027, 1, 4),
            homeWeekSelection(newYearsDay, today, weekStep = 1),
        )
        val nextWeek = LocalDate.of(2027, 1, 8)
        assertEquals(
            today,
            homeWeekSelection(nextWeek, today, weekStep = -1),
        )
    }
}
