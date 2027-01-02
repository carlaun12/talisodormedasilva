package com.clearly.ui.screens

import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.Loan
import com.clearly.domain.Payment
import com.clearly.domain.PaymentMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopTransactionRowsTest {
    private val today = LocalDate.of(2027, 1, 15)

    private val loan = Loan(
        id = 1,
        name = "Financiamento imobiliário",
        type = "Imobiliário",
        principal = 500_000,
        remaining = 400_000,
        apr = 3.8,
        monthlyPayment = 20_000,
        dueDay = 10,
        termMonthsLeft = 24,
        autopay = true,
        dueDate = today.plusDays(5),
    )

    private val recurring = RecurringExpense(
        id = 1,
        name = "Internet",
        category = "Serviços",
        amount = 6_500,
        frequency = Frequency.MONTHLY,
        nextDueDate = today.plusDays(4),
        active = true,
    )

    private val card = CreditCard(
        id = 1,
        name = "Cartão principal",
        network = "Visa",
        last4 = "1234",
        balance = 90_000,
        limit = 500_000,
        minPayment = 9_000,
        dueDate = LocalDate.of(2027, 1, 20),
        apr = 12.0,
        dueDay = 20,
        closingDay = 10,
        invoices = listOf(CardInvoice(YearMonth.of(2027, 1), 90_000)),
    )

    private fun entry(
        id: Long,
        kind: LedgerKind,
        amount: Long,
        account: String = "Conta corrente",
        destination: String? = null,
        method: LedgerMethod = LedgerMethod.PIX,
        settled: Boolean = true,
        date: LocalDate = today,
        description: String = "Lançamento $id",
        category: String = "Outros",
    ) = LedgerEntry(
        id = id,
        description = description,
        amount = amount,
        date = date,
        kind = kind,
        category = category,
        method = method,
        account = account,
        destination = destination,
        settled = settled,
    )

    @Test
    fun balancesUseSettledNonCreditEntriesAndKeepTransfersNeutralConsolidated() {
        val checking = LedgerAccount("Conta corrente", openingBalance = 100_000)
        val wallet = LedgerAccount("Carteira", openingBalance = 20_000)
        val entries = listOf(
            entry(1, LedgerKind.INCOME, 50_000, method = LedgerMethod.PIX),
            entry(2, LedgerKind.EXPENSE, 30_000, method = LedgerMethod.DEBIT),
            entry(3, LedgerKind.EXPENSE, 10_000, settled = false),
            entry(4, LedgerKind.EXPENSE, 80_000, method = LedgerMethod.CREDIT),
            entry(
                5,
                LedgerKind.TRANSFER,
                15_000,
                account = "Conta corrente",
                destination = "Carteira",
                method = LedgerMethod.BANK_TRANSFER,
            ),
        )
        val portfolio = Portfolio(entries = entries, accounts = listOf(checking, wallet))

        val balances = accountBalances(portfolio)
        assertEquals(105_000L, balances["Conta corrente"])
        assertEquals(35_000L, balances["Carteira"])
        assertEquals(140_000L, consolidatedBalance(portfolio))
        assertEquals(accountBalance(checking, entries), balances["Conta corrente"])
        assertEquals(accountBalance(wallet, entries), balances["Carteira"])
        assertFalse(appliesToAccountBalance(entries[2]))
        assertFalse(appliesToAccountBalance(entries[3]))
        assertTrue(appliesToAccountBalance(entries[4]))
    }

    @Test
    fun pendingAndCreditEntriesAreDisplayedButDoNotAffectBalances() {
        val account = LedgerAccount("Conta corrente", openingBalance = 50_000)
        val pending = entry(5, LedgerKind.EXPENSE, 7_000, settled = false)
        val credit = entry(6, LedgerKind.EXPENSE, 12_000, method = LedgerMethod.CREDIT)
        val portfolio = Portfolio(entries = listOf(pending, credit), accounts = listOf(account))

        assertEquals(50_000L, accountBalances(portfolio)["Conta corrente"])
        assertEquals(50_000L, consolidatedBalance(portfolio))

        val rows = transactionRows(portfolio, selectedAccount = null, filter = TransactionsFilter.ALL)
        val pendingRow = rows.single { it.key == "entry-5" }
        val creditRow = rows.single { it.key == "entry-6" }
        assertTrue(pendingRow.pending)
        assertFalse(pendingRow.creditOnly)
        assertTrue(creditRow.creditOnly)
        assertFalse(creditRow.pending)
        assertEquals(2, transactionRows(portfolio, null, TransactionsFilter.EXPENSES).size)
        assertTrue(transactionRows(portfolio, null, TransactionsFilter.INCOMES).isEmpty())
    }

    @Test
    fun transferIsOutgoingAtOriginIncomingAtDestinationAndNeutralConsolidated() {
        val origin = LedgerAccount("Origem", openingBalance = 100_000)
        val destination = LedgerAccount("Destino")
        val transfer = entry(
            id = 10,
            kind = LedgerKind.TRANSFER,
            amount = 25_000,
            account = "Origem",
            destination = "Destino",
            method = LedgerMethod.BANK_TRANSFER,
            description = "Reserva",
            category = "Transferência",
        )
        val portfolio = Portfolio(entries = listOf(transfer), accounts = listOf(origin, destination))

        assertEquals(75_000L, accountBalances(portfolio)["Origem"])
        assertEquals(25_000L, accountBalances(portfolio)["Destino"])
        assertEquals(100_000L, consolidatedBalance(portfolio))

        val consolidated = transactionRows(portfolio, null, TransactionsFilter.ALL).single()
        assertEquals(TransactionFlow.TRANSFER, consolidated.flow)
        assertEquals("Origem → Destino", consolidated.subtitle)
        assertEquals("Origem → Destino", consolidated.accountLabel)
        assertTrue(consolidated.hasAccount)
        assertTrue(transactionRows(portfolio, null, TransactionsFilter.INCOMES).isEmpty())
        assertTrue(transactionRows(portfolio, null, TransactionsFilter.EXPENSES).isEmpty())

        val atOrigin = transactionRows(portfolio, "Origem", TransactionsFilter.ALL).single()
        assertEquals(TransactionFlow.EXPENSE, atOrigin.flow)
        assertEquals("Origem → Destino", atOrigin.subtitle)
        assertEquals("Origem → Destino", atOrigin.accountLabel)
        assertEquals(listOf("entry-10"),
            transactionRows(portfolio, "Origem", TransactionsFilter.EXPENSES).map { it.key })
        assertTrue(transactionRows(portfolio, "Origem", TransactionsFilter.INCOMES).isEmpty())

        val atDestination = transactionRows(portfolio, "Destino", TransactionsFilter.ALL).single()
        assertEquals(TransactionFlow.INCOME, atDestination.flow)
        assertEquals("Origem → Destino", atDestination.subtitle)
        assertEquals("Origem → Destino", atDestination.accountLabel)
        assertEquals(listOf("entry-10"),
            transactionRows(portfolio, "Destino", TransactionsFilter.INCOMES).map { it.key })
        assertTrue(transactionRows(portfolio, "Destino", TransactionsFilter.EXPENSES).isEmpty())
    }

    @Test
    fun legacyItemsShowOnlyRealPaymentsFromAllSourcesWithoutOpenInvoices() {
        val secondCard = CreditCard(
            id = 2,
            name = "Cartão sem pagamento",
            network = "Mastercard",
            last4 = "9999",
            balance = 40_000,
            limit = 200_000,
            minPayment = 4_000,
            dueDate = LocalDate.of(2027, 1, 18),
            apr = 10.0,
            dueDay = 18,
            closingDay = 8,
            invoices = listOf(CardInvoice(YearMonth.of(2027, 1), 40_000)),
        )
        val payments = listOf(
            Payment(
                id = 1,
                sourceType = SourceType.LOAN,
                sourceId = loan.id,
                amount = 20_000,
                date = LocalDate.of(2027, 1, 5),
                dueDate = LocalDate.of(2027, 1, 10),
            ),
            Payment(
                id = 2,
                sourceType = SourceType.RECURRING,
                sourceId = recurring.id,
                amount = 6_500,
                date = LocalDate.of(2027, 1, 6),
                dueDate = LocalDate.of(2027, 1, 6),
                method = PaymentMethod.PIX,
            ),
            Payment(
                id = 3,
                sourceType = SourceType.CARD,
                sourceId = card.id,
                amount = 90_000,
                date = LocalDate.of(2027, 1, 7),
                dueDate = LocalDate.of(2027, 1, 20),
            ),
        )
        val portfolio = Portfolio(
            loans = listOf(loan),
            cards = listOf(card, secondCard),
            recurring = listOf(recurring),
            payments = payments,
        )

        val items = legacyTransactionItems(portfolio)
        assertEquals(listOf("payment-1", "payment-2", "payment-3"), items.map { it.key })
        assertEquals(
            listOf("Financiamento imobiliário", "Internet", "Fatura Cartão principal"),
            items.map { it.description },
        )
        assertEquals(listOf("Empréstimo", "Recorrência", "Fatura"), items.map { it.category })
        assertEquals(
            listOf("Pagamento • Empréstimo", "Pix • Recorrência", "Pagamento • Fatura"),
            items.map { it.subtitle },
        )
        assertEquals(listOf(20_000L, 6_500L, 90_000L), items.map { it.amount })
        assertEquals(
            listOf(LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 6), LocalDate.of(2027, 1, 7)),
            items.map { it.date },
        )
        items.forEach { item ->
            assertEquals(TransactionFlow.EXPENSE, item.flow)
            assertEquals("Sem conta", item.accountLabel)
            assertFalse(item.hasAccount)
            assertTrue(item.readOnly)
            assertFalse(item.pending)
            assertFalse(item.creditOnly)
            assertNull(item.entry)
        }

        val rows = transactionRows(portfolio, selectedAccount = null, filter = TransactionsFilter.ALL)
        assertEquals(3, rows.size)
        assertTrue(rows.none { it.key.startsWith("invoice-") })
        assertTrue(transactionRows(portfolio, selectedAccount = "Conta corrente", filter = TransactionsFilter.ALL).isEmpty())
    }

    @Test
    fun rowsApplyFiltersSortByDateAndHideLegacyItemsWhenAnAccountIsSelected() {
        val account = LedgerAccount("Conta corrente", openingBalance = 10_000)
        val entries = listOf(
            entry(1, LedgerKind.INCOME, 100_000, date = LocalDate.of(2027, 1, 5), description = "Salário"),
            entry(2, LedgerKind.EXPENSE, 20_000, date = LocalDate.of(2027, 1, 10), description = "Mercado"),
            entry(3, LedgerKind.EXPENSE, 3_000, date = LocalDate.of(2027, 1, 12), settled = false, description = "Pendente"),
            entry(4, LedgerKind.EXPENSE, 40_000, date = LocalDate.of(2027, 1, 8), method = LedgerMethod.CREDIT, description = "Compra"),
        )
        val payment = Payment(
            id = 9,
            sourceType = SourceType.RECURRING,
            sourceId = recurring.id,
            amount = 6_500,
            date = LocalDate.of(2027, 1, 7),
            dueDate = LocalDate.of(2027, 1, 7),
            method = PaymentMethod.BOLETO,
        )
        val portfolio = Portfolio(
            recurring = listOf(recurring),
            payments = listOf(payment),
            entries = entries,
            accounts = listOf(account),
        )

        val all = transactionRows(portfolio, null, TransactionsFilter.ALL)
        assertEquals(
            listOf("entry-3", "entry-2", "entry-4", "payment-9", "entry-1"),
            all.map { it.key },
        )
        assertEquals(
            listOf("entry-1"),
            transactionRows(portfolio, null, TransactionsFilter.INCOMES).map { it.key },
        )
        assertEquals(
            listOf("entry-3", "entry-2", "entry-4", "payment-9"),
            transactionRows(portfolio, null, TransactionsFilter.EXPENSES).map { it.key },
        )

        val accountRows = transactionRows(portfolio, "Conta corrente", TransactionsFilter.ALL)
        assertEquals(listOf("entry-3", "entry-2", "entry-4", "entry-1"), accountRows.map { it.key })
        assertTrue(accountRows.all { it.hasAccount })
        assertEquals(
            listOf("entry-3", "entry-2", "entry-4"),
            transactionRows(portfolio, "Conta corrente", TransactionsFilter.EXPENSES).map { it.key },
        )
        assertFalse(transactionRows(portfolio, "Conta corrente", TransactionsFilter.ALL).any { it.readOnly })
    }

    @Test
    fun dayHeadersFormatDateOnceAndGroupItemsInDescendingOrder() {
        val items = listOf(
            entry(1, LedgerKind.EXPENSE, 1_000, date = LocalDate.of(2027, 1, 13)),
            entry(2, LedgerKind.EXPENSE, 2_000, date = LocalDate.of(2027, 1, 15)),
            entry(3, LedgerKind.INCOME, 3_000, date = LocalDate.of(2027, 1, 13)),
        )

        assertEquals("Hoje", transactionDayTitle(today, today))
        assertEquals("Ontem", transactionDayTitle(today.minusDays(1), today))
        assertEquals("Quarta-feira", transactionDayTitle(LocalDate.of(2027, 1, 13), today))
        assertEquals("5 jan", transactionDayChipLabel(LocalDate.of(2027, 1, 5)))
        assertEquals("15 jan", transactionDayChipLabel(today))

        val rows = transactionRows(Portfolio(entries = items), null, TransactionsFilter.ALL)
        val days = groupTransactionsByDay(rows, today)
        assertEquals(listOf(LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 13)), days.map { it.date })
        assertEquals("Hoje", days.first().title)
        assertEquals("15 jan", days.first().chipLabel)
        assertEquals("Quarta-feira", days.last().title)
        assertEquals("13 jan", days.last().chipLabel)
        assertEquals(listOf("entry-1", "entry-3"), days.last().items.map { it.key })

        days.forEach { day ->
            val combined = "${day.title} ${day.chipLabel}"
            val dayOccurrences = Regex("\\b${day.date.dayOfMonth}\\b").findAll(combined).count()
            assertEquals(1, dayOccurrences)
        }
    }
}
