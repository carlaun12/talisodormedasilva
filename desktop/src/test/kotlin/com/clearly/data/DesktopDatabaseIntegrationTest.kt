package com.clearly.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.PaymentMethod
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.domain.canRecordPayment
import com.clearly.domain.installmentLoan
import java.nio.file.Path
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun installmentLoanPaymentsAndPayoffPersistAcrossDatabaseReopen() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("clearly.db")
        val firstDueDate = LocalDate.of(2027, 1, 31)

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(installmentLoan(
                received = 100_000,
                payment = 10_000,
                total = 3,
                paid = 0,
                firstDueDate = firstDueDate,
            ))
            val added = repository.load().loans.single()
            assertEquals(3, added.totalInstallments)
            assertEquals(0, added.paidInstallments)
            assertEquals(firstDueDate, added.firstDueDate)

            repository.markPaid(added.key, firstDueDate, firstDueDate)
            repository.markPaid(added.key, LocalDate.of(2027, 2, 28), LocalDate.of(2027, 2, 28))
            repository.markPaid(added.key, LocalDate.of(2027, 3, 31), LocalDate.of(2027, 3, 31))
            val paidOff = repository.load()
            val loan = paidOff.loans.single()
            assertEquals(0L, loan.remaining)
            assertEquals(0, loan.termMonthsLeft)
            assertEquals(3, loan.paidInstallments)
            assertEquals(firstDueDate, loan.firstDueDate)
            assertEquals(LocalDate.of(2027, 4, 30), loan.dueDate)
            assertFalse(loan.canRecordPayment)
            assertEquals(3, paidOff.payments.size)

            repository.markPaid(loan.key, loan.dueDate, loan.dueDate)
            assertEquals(3, repository.load().payments.size)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val loan = RoomFinanceRepository(reopened).load().loans.single()
            assertEquals(3, loan.totalInstallments)
            assertEquals(3, loan.paidInstallments)
            assertEquals(firstDueDate, loan.firstDueDate)
            assertEquals(0L, loan.remaining)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun migratesVersion3DatabasePreservingLegacyLoans() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("legacy.db")
        val legacyDueDate = LocalDate.of(2027, 1, 10)
        createVersion3Database(path, legacyDueDate)

        val migrated = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(migrated)
            val legacy = repository.load().loans.single()
            assertEquals("Legado", legacy.name)
            assertEquals(100_000L, legacy.principal)
            assertEquals(50_000L, legacy.remaining)
            assertEquals(10, legacy.termMonthsLeft)
            assertEquals(LocalDate.of(2027, 1, 10), legacy.dueDate)
            assertNull(legacy.totalInstallments)
            assertNull(legacy.paidInstallments)
            assertNull(legacy.firstDueDate)
        } finally {
            migrated.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            assertNull(RoomFinanceRepository(reopened).load().loans.single().totalInstallments)
        } finally {
            reopened.close()
        }
    }

    private fun createVersion3Database(path: Path, dueDate: LocalDate) {
        val connection = BundledSQLiteDriver().open(path.toString())
        try {
            listOf(
                "CREATE TABLE IF NOT EXISTS `loans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `principal` INTEGER NOT NULL, `remaining` INTEGER NOT NULL, `apr` REAL NOT NULL, `monthlyPayment` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL, `termMonthsLeft` INTEGER NOT NULL, `autopay` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `network` TEXT NOT NULL, `last4` TEXT NOT NULL, `balance` INTEGER NOT NULL, `creditLimit` INTEGER NOT NULL, `minPayment` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `apr` REAL NOT NULL, `dueDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` INTEGER NOT NULL, `frequency` TEXT NOT NULL, `nextDueDate` INTEGER NOT NULL, `active` INTEGER NOT NULL, `anchorDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `amountMode` TEXT NOT NULL DEFAULT 'FIXED', `confirmedAmount` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sourceType` TEXT NOT NULL, `sourceId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `date` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `principalPaid` INTEGER NOT NULL, `method` TEXT, `cardId` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `setup` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'c80dadbaa857681bab84130effee2e65')",
                "INSERT INTO loans (id, name, type, principal, remaining, apr, monthlyPayment, dueDay, termMonthsLeft, autopay, dueDate, muted, trackedSince) VALUES (1, 'Legado', 'Auto', 100000, 50000, 5.0, 5000, 10, 10, 0, ${dueDate.toEpochDay()}, 0, NULL)",
                "PRAGMA user_version = 3",
            ).forEach { connection.execSQL(it) }
        } finally {
            connection.close()
        }
    }
}
