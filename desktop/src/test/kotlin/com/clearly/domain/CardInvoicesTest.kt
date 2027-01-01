package com.clearly.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CardInvoicesTest {
    private fun card(): CreditCard = CreditCard(
        id = 1,
        name = "Cartão principal",
        network = "Visa",
        last4 = "4820",
        balance = 99_900,
        limit = 100_000,
        minPayment = 88_800,
        dueDate = LocalDate.of(2027, 1, 1),
        apr = 10.0,
        dueDay = 1,
        bank = "Banco Teste",
    )

    @Test
    fun invoiceMonthTreatsClosingDayAsInclusiveAndDueDayAfterClosingAsSameMonth() {
        val dueAfterClosing = { date: LocalDate -> invoiceMonth(date, closingDay = 20, dueDay = 10) }
        assertEquals(YearMonth.of(2027, 2), dueAfterClosing(LocalDate.of(2027, 1, 19)))
        assertEquals(YearMonth.of(2027, 3), dueAfterClosing(LocalDate.of(2027, 1, 20)))
        assertEquals(YearMonth.of(2027, 3), dueAfterClosing(LocalDate.of(2027, 1, 21)))

        val dueInClosingMonth = { date: LocalDate -> invoiceMonth(date, closingDay = 20, dueDay = 25) }
        assertEquals(YearMonth.of(2027, 1), dueInClosingMonth(LocalDate.of(2027, 1, 19)))
        assertEquals(YearMonth.of(2027, 2), dueInClosingMonth(LocalDate.of(2027, 1, 20)))
        assertEquals(YearMonth.of(2027, 2), dueInClosingMonth(LocalDate.of(2027, 1, 21)))
    }

    @Test
    fun invoiceMonthCrossesYearEndAndTruncatesClosingDayInFebruary() {
        assertEquals(
            YearMonth.of(2028, 1),
            invoiceMonth(LocalDate.of(2027, 12, 19), closingDay = 20, dueDay = 10),
        )
        assertEquals(
            YearMonth.of(2028, 2),
            invoiceMonth(LocalDate.of(2027, 12, 20), closingDay = 20, dueDay = 10),
        )
        assertEquals(
            YearMonth.of(2028, 2),
            invoiceMonth(LocalDate.of(2027, 12, 31), closingDay = 31, dueDay = 5),
        )

        assertEquals(
            YearMonth.of(2027, 3),
            invoiceMonth(LocalDate.of(2027, 2, 27), closingDay = 31, dueDay = 10),
        )
        assertEquals(
            YearMonth.of(2027, 4),
            invoiceMonth(LocalDate.of(2027, 2, 28), closingDay = 31, dueDay = 10),
        )
        assertEquals(
            YearMonth.of(2028, 3),
            invoiceMonth(LocalDate.of(2028, 2, 28), closingDay = 31, dueDay = 10),
        )
        assertEquals(
            YearMonth.of(2028, 4),
            invoiceMonth(LocalDate.of(2028, 2, 29), closingDay = 31, dueDay = 10),
        )
    }

    @Test
    fun withInvoicesSortsDropsZeroAndDerivesBalanceMinimumAndFirstDueDate() {
        val updated = card().withInvoices(
            closingDay = 20,
            dueDay = 31,
            invoices = listOf(
                CardInvoice(YearMonth.of(2027, 3), 25_000),
                CardInvoice(YearMonth.of(2027, 2), 0),
                CardInvoice(YearMonth.of(2027, 1), 10_000),
            ),
        )

        assertEquals(20, updated.closingDay)
        assertEquals(31, updated.dueDay)
        assertEquals(
            listOf(
                CardInvoice(YearMonth.of(2027, 1), 10_000),
                CardInvoice(YearMonth.of(2027, 3), 25_000),
            ),
            updated.invoices,
        )
        assertEquals(35_000L, updated.balance)
        assertEquals(10_000L, updated.minPayment)
        assertEquals(LocalDate.of(2027, 1, 31), updated.dueDate)
    }

    @Test
    fun withInvoicesWithoutPositiveValuesClearsDebtAndPreservesDueDate() {
        val original = card()
        val updated = original.withInvoices(
            closingDay = 10,
            dueDay = 20,
            invoices = listOf(CardInvoice(YearMonth.of(2027, 2), 0)),
        )

        assertTrue(updated.invoices.isEmpty())
        assertEquals(0L, updated.balance)
        assertEquals(0L, updated.minPayment)
        assertEquals(original.dueDate, updated.dueDate)
        assertEquals(10, updated.closingDay)
        assertEquals(20, updated.dueDay)
    }

    @Test
    fun withInvoicesValidatesDaysUniqueMonthsNonNegativeAmountsAndExactSum() {
        val valid = CardInvoice(YearMonth.of(2027, 1), 100)
        assertThrows(IllegalArgumentException::class.java) {
            card().withInvoices(0, 10, listOf(valid))
        }
        assertThrows(IllegalArgumentException::class.java) {
            card().withInvoices(10, 32, listOf(valid))
        }
        assertThrows(IllegalArgumentException::class.java) {
            card().withInvoices(10, 20, listOf(valid, CardInvoice(YearMonth.of(2027, 1), 200)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            card().withInvoices(10, 20, listOf(CardInvoice(YearMonth.of(2027, 1), -1)))
        }
        assertThrows(ArithmeticException::class.java) {
            card().withInvoices(
                10,
                20,
                listOf(
                    CardInvoice(YearMonth.of(2027, 1), Long.MAX_VALUE),
                    CardInvoice(YearMonth.of(2027, 2), 1),
                ),
            )
        }
    }

    @Test
    fun calendarListsEachInvoiceWithItsOwnAmountAndAdjustedDueDate() {
        val invoiceCard = card().withInvoices(
            closingDay = 20,
            dueDay = 10,
            invoices = listOf(
                CardInvoice(YearMonth.of(2027, 1), 10_000),
                CardInvoice(YearMonth.of(2027, 3), 25_000),
            ),
        )
        val portfolio = Portfolio(cards = listOf(invoiceCard))
        val upcoming = GetUpcomingPayments()
        val schedule = upcoming(portfolio, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31))

        assertEquals(listOf(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 3, 10)), schedule.map { it.date })
        assertEquals(listOf(10_000L, 25_000L), schedule.map { it.amount })
        assertEquals(listOf(invoiceCard.key, invoiceCard.key), schedule.map { it.source })

        val dueThisMonth = GetDueThisMonth(upcoming)
        assertEquals(10_000L, dueThisMonth(portfolio, YearMonth.of(2027, 1)))
        assertEquals(0L, dueThisMonth(portfolio, YearMonth.of(2027, 2)))
        assertEquals(25_000L, dueThisMonth(portfolio, YearMonth.of(2027, 3)))

        assertEquals(35_000L, GetTotalOwed()(portfolio))
        assertEquals(0.35, ComputeUtilization()(invoiceCard.balance, invoiceCard.limit), 0.0001)
        assertEquals(
            PayoffEstimate(LocalDate.of(2027, 3, 10), 3),
            ComputePayoffDate().portfolio(portfolio, LocalDate.of(2027, 1, 1)),
        )
    }

    @Test
    fun legacyCardWithoutClosingDayKeepsSingleOccurrenceRules() {
        val legacy = card()
        val portfolio = Portfolio(cards = listOf(legacy))
        val schedule = GetUpcomingPayments()(
            portfolio,
            LocalDate.of(2027, 1, 1),
            LocalDate.of(2027, 12, 31),
        )

        assertEquals(1, schedule.size)
        assertEquals(legacy.dueDate, schedule.single().date)
        assertEquals(legacy.amountDue, schedule.single().amount)
        assertTrue(legacy.canRecordPayment)
    }
}
