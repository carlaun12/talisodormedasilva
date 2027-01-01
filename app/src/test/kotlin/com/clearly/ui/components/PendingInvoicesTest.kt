package com.clearly.ui.components

import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingInvoicesTest {
    private val dueDate = LocalDate.of(2027, 6, 10)

    @Test
    fun listsPositiveInvoicesWithTheirDueDate() {
        val card = CreditCard(
            id = 1,
            name = "Visa",
            network = "",
            last4 = "1234",
            balance = 30_000,
            limit = 100_000,
            minPayment = 10_000,
            dueDate = dueDate,
            apr = 0.0,
            dueDay = 10,
            invoices = listOf(
                CardInvoice(YearMonth.of(2027, 7), 20_000),
                CardInvoice(YearMonth.of(2027, 6), 10_000),
                CardInvoice(YearMonth.of(2027, 8), 0),
            ),
        )

        val pending = pendingInvoices(card)

        assertEquals(listOf(10_000L, 20_000L), pending.map { it.amount })
        assertEquals(listOf(LocalDate.of(2027, 6, 10), LocalDate.of(2027, 7, 10)), pending.map { it.dueDate })
    }

    @Test
    fun keepsLegacySingleInvoiceForCardsWithoutInvoiceList() {
        val legacy = CreditCard(
            id = 2,
            name = "Legado",
            network = "",
            last4 = "5678",
            balance = 15_000,
            limit = 100_000,
            minPayment = 5_000,
            dueDate = dueDate,
            apr = 0.0,
        )

        val pending = pendingInvoices(legacy)

        assertEquals(1, pending.size)
        assertEquals(YearMonth.of(2027, 6), pending.single().month)
        assertEquals(dueDate, pending.single().dueDate)
        assertEquals(15_000L, pending.single().amount)
    }

    @Test
    fun zeroedCardHasNoPendingInvoices() {
        val zeroed = CreditCard(
            id = 3,
            name = "Zerado",
            network = "",
            last4 = "0000",
            balance = 0,
            limit = 100_000,
            minPayment = 0,
            dueDate = dueDate,
            apr = 0.0,
            invoices = emptyList(),
        )

        assertTrue(pendingInvoices(zeroed).isEmpty())
    }
}
