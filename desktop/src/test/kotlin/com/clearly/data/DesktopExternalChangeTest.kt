package com.clearly.data

import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.Loan
import com.clearly.domain.Portfolio
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopExternalChangeTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun observesChangesCommittedByAnotherConnection() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("clearly.db")
        val database = clearlyDatabase(path)
        val external = clearlyDatabase(path)
        try {
            val repository = DesktopFinanceRepository(RoomFinanceRepository(database), path)
            val emissions = Channel<Portfolio>(Channel.UNLIMITED)
            val collector = launch { repository.observe().collect { emissions.send(it) } }
            try {
                withTimeout(5_000) { emissions.receive() }
                delay(1_500)
                RoomFinanceRepository(external).add(Loan(
                    name = "Externo",
                    type = "Teste",
                    principal = 10_000,
                    remaining = 10_000,
                    apr = 0.0,
                    monthlyPayment = 1_000,
                    dueDay = 10,
                    termMonthsLeft = 10,
                    autopay = false,
                    dueDate = LocalDate.now().plusDays(5),
                    bank = "Banco Externo",
                ))
                val updated = withTimeout(5_000) { emissions.receive() }
                assertTrue(updated.loans.any { it.name == "Externo" })
            } finally {
                collector.cancel()
            }
        } finally {
            external.close()
            database.close()
        }
    }

    @Test
    fun notifiesCardInvoiceUpdatesAndPaymentsThroughDesktopRepository() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("card-invoices-notify.db")
        val database = clearlyDatabase(path)
        try {
            val delegate = RoomFinanceRepository(database)
            delegate.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 12_345,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = LocalDate.of(2027, 1, 10),
                apr = 0.0,
                bank = "Banco Teste",
            ))
            val card = delegate.load().cards.single()
            val repository = DesktopFinanceRepository(delegate, path)
            val emissions = Channel<Portfolio>(Channel.UNLIMITED)
            val collector = launch { repository.observe().collect { emissions.send(it) } }
            try {
                withTimeout(5_000) { emissions.receive() }
                val invoice = CardInvoice(YearMonth.of(2027, 1), 10_000)
                repository.updateCardInvoices(card, 20, 10, listOf(invoice))
                val updated = withTimeout(5_000) {
                    var emission = emissions.receive()
                    while (emission.cards.single().invoices != listOf(invoice)) emission = emissions.receive()
                    emission
                }
                assertEquals(20, updated.cards.single().closingDay)
                assertEquals(10, updated.cards.single().dueDay)

                repository.markPaid(card.key, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 5))
                val paid = withTimeout(5_000) {
                    var emission = emissions.receive()
                    while (emission.payments.isEmpty()) emission = emissions.receive()
                    emission
                }
                assertEquals(0L, paid.cards.single().balance)
                assertEquals(1, paid.payments.size)
            } finally {
                collector.cancel()
            }
        } finally {
            database.close()
        }
    }
}
