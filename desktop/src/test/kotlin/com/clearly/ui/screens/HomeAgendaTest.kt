package com.clearly.ui.screens

import com.clearly.domain.Frequency
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeAgendaTest {
    private val upcoming = GetUpcomingPayments()
    private val upcomingBetween = { portfolio: Portfolio, from: LocalDate, to: LocalDate, overdue: Boolean ->
        upcoming(portfolio, from, to, overdue)
    }

    private fun entry(
        id: Long,
        amount: Long,
        date: LocalDate,
        method: LedgerMethod = LedgerMethod.PIX,
        kind: LedgerKind = LedgerKind.EXPENSE,
        settled: Boolean = false,
        description: String = "Manual $id",
    ) = LedgerEntry(
        id = id,
        description = description,
        amount = amount,
        date = date,
        kind = kind,
        category = "Outros",
        method = method,
        account = "Nubank",
        settled = settled,
    )

    @Test
    fun weekAgendaSpansMonthBoundaryAndSelectedDayFiltersTheList() {
        val today = LocalDate.of(2027, 3, 31)
        val recurring = RecurringExpense(
            id = 1,
            name = "Internet",
            category = "Serviços",
            amount = 7_000,
            frequency = Frequency.MONTHLY,
            nextDueDate = LocalDate.of(2027, 3, 30),
            active = true,
        )
        val portfolio = Portfolio(
            recurring = listOf(recurring),
            accounts = listOf(LedgerAccount("Nubank", openingBalance = 100_000)),
            entries = listOf(
                entry(1, 1_000, LocalDate.of(2027, 3, 29), description = "Segunda"),
                entry(2, 2_000, LocalDate.of(2027, 3, 31), description = "Quarta"),
                entry(3, 3_000, LocalDate.of(2027, 4, 1), description = "Quinta"),
                entry(4, 9_000, LocalDate.of(2027, 3, 31), method = LedgerMethod.CREDIT, description = "Crédito"),
                entry(5, 9_000, LocalDate.of(2027, 4, 2), kind = LedgerKind.TRANSFER, description = "Transferência"),
            ),
        )

        val month = homeMonthCommitments(portfolio, today, upcomingBetween)
        assertEquals(7_000L + 1_000L + 2_000L, month.total)
        assertEquals(listOf(1L, 2L), month.pendingExpenses.map { it.id })

        val weekItems = homeWeekAgenda(portfolio, today, upcomingBetween)
        assertEquals(
            listOf("Segunda", "Internet", "Quarta", "Quinta"),
            weekItems.map { it.title },
        )
        assertEquals(
            setOf(
                LocalDate.of(2027, 3, 29),
                LocalDate.of(2027, 3, 30),
                LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 1),
            ),
            homeAgendaMarkedDates(weekItems),
        )
        val fromSelected = homeAgendaFromSelected(weekItems, today)
        assertEquals(listOf("Quarta", "Quinta"), fromSelected.map { it.title })
        assertTrue(fromSelected.any { it.target is HomeAgendaTarget.Entry })
        assertTrue(weekItems.any { it.target is HomeAgendaTarget.Source })
        assertFalse(fromSelected.any { it.target is HomeAgendaTarget.Source })
        assertFalse(weekItems.any { it.title == "Crédito" || it.title == "Transferência" })

        val anotherWeek = homeWeekAgenda(portfolio, LocalDate.of(2027, 4, 7), upcomingBetween)
        assertTrue(anotherWeek.isEmpty())
        assertEquals(10_000L, homeMonthCommitments(portfolio, today, upcomingBetween).total)
    }

    @Test
    fun settledManualExpenseStaysOutOfAgendaAndMonthCommitments() {
        val today = LocalDate.of(2027, 1, 20)
        val portfolio = Portfolio(
            accounts = listOf(LedgerAccount("Nubank", openingBalance = 10_000)),
            entries = listOf(
                entry(1, 2_500, LocalDate.of(2027, 1, 21), settled = true),
                entry(2, 3_500, LocalDate.of(2027, 1, 22), settled = false),
            ),
        )

        val week = homeWeekAgenda(portfolio, today, upcomingBetween)
        assertEquals(listOf("Manual 2"), week.map { it.title })
        assertEquals(3_500L, homeMonthCommitments(portfolio, today, upcomingBetween).total)
    }
}
