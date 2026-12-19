package com.clearly.data

import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.PaymentMethod
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopDatabaseIntegrationTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun recurringCardPaymentPersistsAcrossDatabaseReopen() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("clearly.db")
        val dueDate = LocalDate.of(2027, 1, 15)
        val paymentDate = LocalDate.of(2027, 1, 14)

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            assertTrue(repository.load().sources.isEmpty())

            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 12_345,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = dueDate.plusDays(10),
                apr = 10.0,
            ))
            repository.add(RecurringExpense(
                name = "Internet",
                category = "Serviços",
                amount = 6_500,
                frequency = Frequency.MONTHLY,
                nextDueDate = dueDate,
                active = true,
            ))

            val added = repository.load()
            val card = added.cards.single()
            val expense = added.recurring.single()
            repository.markPaid(
                key = expense.key,
                expectedDueDate = dueDate,
                date = paymentDate,
                method = PaymentMethod.CREDIT_CARD,
                cardId = card.id,
            )

            val paid = repository.load()
            assertEquals(dueDate.plusMonths(1), paid.recurring.single().nextDueDate)
            val payment = paid.payments.single()
            assertEquals(SourceType.RECURRING, payment.sourceType)
            assertEquals(expense.id, payment.sourceId)
            assertEquals(6_500L, payment.amount)
            assertEquals(paymentDate, payment.date)
            assertEquals(dueDate, payment.dueDate)
            assertEquals(PaymentMethod.CREDIT_CARD, payment.method)
            assertEquals(card.id, payment.cardId)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals(dueDate.plusMonths(1), portfolio.recurring.single().nextDueDate)
            val payment = portfolio.payments.single()
            assertEquals(PaymentMethod.CREDIT_CARD, payment.method)
            assertEquals(portfolio.cards.single().id, payment.cardId)
            assertEquals(6_500L, payment.amount)
            assertEquals(12_345L, portfolio.cards.single().balance)
        } finally {
            reopened.close()
        }
    }
}
