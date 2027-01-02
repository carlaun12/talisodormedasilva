package com.clearly.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.GetTotalOwed
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.Loan
import com.clearly.domain.PaymentMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.canRecordPayment
import com.clearly.domain.installmentLoan
import java.nio.file.Path
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
                bank = "Banco Teste",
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
            ).copy(bank = "Banco Teste"))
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
    fun renamesLoanWithoutChangingOtherDataAndPersistsAcrossReopen() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("rename.db")
        val firstDueDate = LocalDate.of(2027, 1, 31)

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 12_345,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = LocalDate.of(2027, 2, 10),
                apr = 10.0,
                bank = "Banco Teste",
            ))
            repository.add(installmentLoan(
                name = "Nome antigo",
                received = 100_000,
                payment = 10_000,
                total = 3,
                paid = 0,
                firstDueDate = firstDueDate,
            ).copy(bank = "Banco Teste"))
            val addedLoan = repository.load().loans.single()
            repository.markPaid(addedLoan.key, firstDueDate, firstDueDate)
            repository.markPaid(addedLoan.key, LocalDate.of(2027, 2, 28), LocalDate.of(2027, 2, 28))
            val before = repository.load()

            repository.renameLoan(addedLoan.id, "  Carro novo  ")
            val after = repository.load()
            val renamed = after.loans.single()

            assertEquals("Carro novo", renamed.name)
            assertEquals("Carro novo", renamed.displayName)
            assertEquals(before.loans.single().copy(name = "Carro novo"), renamed)
            assertEquals(before.cards, after.cards)
            assertEquals(before.recurring, after.recurring)
            assertEquals(before.payments, after.payments)
            assertEquals(2, after.payments.size)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals("Carro novo", portfolio.loans.single().name)
            assertEquals(2, portfolio.payments.size)
            assertEquals(2, portfolio.loans.single().paidInstallments)
            assertEquals(10_000L, portfolio.loans.single().remaining)
            assertEquals(12_345L, portfolio.cards.single().balance)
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
            assertNull(legacy.bank)
        } finally {
            migrated.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val legacy = RoomFinanceRepository(reopened).load().loans.single()
            assertNull(legacy.totalInstallments)
            assertNull(legacy.bank)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun deletesOnlyTheSelectedLoanAndItsPaymentsPreservingSameIdPaymentsAndReopening() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("delete-loan.db")
        val dueDate = LocalDate.of(2027, 1, 15)
        val firstLoanId: Long
        val secondLoanId: Long
        var expectedTotal: Long
        var expectedPaymentTotal: Long

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 12_345,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = dueDate,
                apr = 0.0,
                bank = "Banco Teste",
            ))
            repository.add(RecurringExpense(
                name = "Internet",
                category = "Serviços",
                amount = 6_500,
                frequency = Frequency.MONTHLY,
                nextDueDate = dueDate,
                active = true,
            ))
            repository.add(installmentLoan(
                name = "Primeiro",
                received = 100_000,
                payment = 10_000,
                total = 3,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Teste"))
            repository.add(installmentLoan(
                name = "Segundo",
                received = 50_000,
                payment = 5_000,
                total = 2,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Teste"))

            val added = repository.load()
            val card = added.cards.single()
            val expense = added.recurring.single()
            val first = added.loans.first { it.name == "Primeiro" }
            val second = added.loans.first { it.name == "Segundo" }
            firstLoanId = first.id
            secondLoanId = second.id
            assertEquals(card.id, first.id)
            assertEquals(expense.id, first.id)
            assertEquals(card.id, expense.id)
            assertEquals(first.id + 1, second.id)

            repository.markPaid(first.key, dueDate, dueDate)
            repository.markPaid(card.key, dueDate, dueDate)
            repository.markPaid(expense.key, dueDate, dueDate, method = PaymentMethod.PIX)
            repository.markPaid(second.key, dueDate, dueDate)

            val before = repository.load()
            assertEquals(4, before.payments.size)
            val firstBefore = before.loans.first { it.id == first.id }
            val secondBefore = before.loans.first { it.id == second.id }
            val paymentsToKeep = before.payments.filter { it.key != first.key }
            assertEquals(3, paymentsToKeep.size)

            repository.deleteLoan(firstBefore, before.payments.count { it.key == firstBefore.key })
            val after = repository.load()

            assertTrue(after.loans.none { it.id == first.id })
            assertEquals(listOf(secondBefore), after.loans)
            assertEquals(before.cards, after.cards)
            assertEquals(before.recurring, after.recurring)
            assertEquals(paymentsToKeep, after.payments)
            assertTrue(after.payments.none { it.sourceType == SourceType.LOAN && it.sourceId == first.id })
            assertTrue(after.payments.any { it.sourceType == SourceType.CARD && it.sourceId == card.id })
            assertTrue(after.payments.any { it.sourceType == SourceType.RECURRING && it.sourceId == expense.id })
            assertTrue(after.payments.any { it.sourceType == SourceType.LOAN && it.sourceId == second.id })

            val beforeTotal = GetTotalOwed()(before)
            val afterTotal = GetTotalOwed()(after)
            assertEquals(beforeTotal - firstBefore.remaining, afterTotal)
            assertEquals(afterTotal, secondBefore.remaining + before.cards.single().balance)

            expectedTotal = afterTotal
            expectedPaymentTotal = paymentsToKeep.sumOf { it.amount }
            assertEquals(expectedPaymentTotal, after.payments.sumOf { it.amount })
            assertTrue(after.payments.sumOf { it.amount } < before.payments.sumOf { it.amount })

            val upcomingAfter = GetUpcomingPayments()(after, dueDate, dueDate.plusMonths(3), includeOverdue = true)
            assertTrue(upcomingAfter.none { it.source == first.key })
            assertTrue(upcomingAfter.any { it.source == second.key })
            assertTrue(upcomingAfter.any { it.source == card.key })
            assertTrue(upcomingAfter.any { it.source == expense.key })
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertTrue(portfolio.loans.none { it.id == firstLoanId })
            assertEquals(listOf(secondLoanId), portfolio.loans.map { it.id })
            assertEquals(3, portfolio.payments.size)
            assertTrue(portfolio.payments.none { it.sourceType == SourceType.LOAN && it.sourceId == firstLoanId })
            assertTrue(portfolio.payments.any { it.sourceType == SourceType.CARD && it.sourceId == firstLoanId })
            assertTrue(portfolio.payments.any { it.sourceType == SourceType.RECURRING && it.sourceId == firstLoanId })
            assertEquals(1, portfolio.cards.size)
            assertEquals(1, portfolio.recurring.size)
            assertEquals(expectedTotal, GetTotalOwed()(portfolio))
            assertEquals(expectedPaymentTotal, portfolio.payments.sumOf { it.amount })
        } finally {
            reopened.close()
        }
    }

    @Test
    fun deletesLoanWithoutPaymentsAndRejectsStaleDeletion() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("delete-empty.db")
        val dueDate = LocalDate.of(2027, 3, 10)
        val loanToDeleteId: Long
        val loanToKeepId: Long
        val deletedLoan: Loan

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(installmentLoan(
                name = "Sem pagamentos",
                received = 20_000,
                payment = 5_000,
                total = 4,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Teste"))
            repository.add(Loan(
                name = "Antigo",
                type = "Financiamento",
                principal = 80_000,
                remaining = 60_000,
                apr = 10.0,
                monthlyPayment = 6_000,
                dueDay = dueDate.dayOfMonth,
                termMonthsLeft = 10,
                autopay = false,
                dueDate = dueDate,
                bank = "Banco Teste",
            ))
            val loans = repository.load().loans
            deletedLoan = loans.first { it.name == "Sem pagamentos" }
            loanToDeleteId = deletedLoan.id
            loanToKeepId = loans.first { it.name == "Antigo" }.id

            repository.deleteLoan(deletedLoan, 0)
            val after = repository.load()
            assertEquals(listOf(loanToKeepId), after.loans.map { it.id })
            assertTrue(after.payments.isEmpty())

            var failed = false
            try {
                repository.deleteLoan(deletedLoan, 0)
            } catch (_: IllegalStateException) {
                failed = true
            }
            assertTrue(failed)
            assertEquals(after, repository.load())

            failed = false
            try {
                repository.deleteLoan(deletedLoan.copy(id = 99_999), 0)
            } catch (_: IllegalStateException) {
                failed = true
            }
            assertTrue(failed)
            assertEquals(after, repository.load())
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals(listOf(loanToKeepId), portfolio.loans.map { it.id })
            assertEquals("Antigo", portfolio.loans.single().name)
            assertTrue(portfolio.payments.isEmpty())
        } finally {
            reopened.close()
        }
    }

    @Test
    fun failedPaymentDeleteRollsBackLoanDeletionAtomically() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("delete-transaction.db")
        val dueDate = LocalDate.of(2027, 4, 20)
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(installmentLoan(
                name = "Transação",
                received = 30_000,
                payment = 10_000,
                total = 3,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Teste"))
            val loan = repository.load().loans.single()
            repository.markPaid(loan.key, dueDate, dueDate)
            val before = repository.load()
            val expectedLoan = before.loans.single()
            val expectedPaymentCount = before.payments.count { it.key == expectedLoan.key }

            val connection = BundledSQLiteDriver().open(path.toString())
            try {
                connection.execSQL("PRAGMA busy_timeout = 5000")
                connection.execSQL(
                    "CREATE TRIGGER fail_loan_payment_delete BEFORE DELETE ON payments " +
                        "WHEN OLD.sourceType = 'LOAN' BEGIN SELECT RAISE(ABORT, 'falha'); END",
                )
            } finally {
                connection.close()
            }

            var failed = false
            try {
                repository.deleteLoan(expectedLoan, expectedPaymentCount)
            } catch (_: Exception) {
                failed = true
            }
            assertTrue(failed)
            assertEquals(before, repository.load())

            val cleanup = BundledSQLiteDriver().open(path.toString())
            try {
                cleanup.execSQL("PRAGMA busy_timeout = 5000")
                cleanup.execSQL("DROP TRIGGER fail_loan_payment_delete")
            } finally {
                cleanup.close()
            }
            repository.deleteLoan(expectedLoan, expectedPaymentCount)
            val after = repository.load()
            assertTrue(after.loans.isEmpty())
            assertTrue(after.payments.isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun rejectsChangedPaymentCountOrLoanAndRollsBackDeletion() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("delete-stale.db")
        val dueDate = LocalDate.of(2027, 3, 10)
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(installmentLoan(
                name = "Alterável",
                received = 30_000,
                payment = 10_000,
                total = 3,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Teste"))
            val loan = repository.load().loans.single()
            repository.markPaid(loan.key, dueDate, dueDate)
            val paid = repository.load()
            val expected = paid.loans.single()
            val expectedPaymentCount = paid.payments.count { it.key == expected.key }
            assertEquals(1, expectedPaymentCount)

            database.financeDao().insert(PaymentEntity(
                sourceType = SourceType.LOAN,
                sourceId = expected.id,
                amount = 1_000,
                date = dueDate,
                dueDate = dueDate,
                principalPaid = 1_000,
            ))
            val withExtraPayment = repository.load()
            assertEquals(2, withExtraPayment.payments.count { it.key == expected.key })

            var failed = false
            try {
                repository.deleteLoan(expected, expectedPaymentCount)
            } catch (_: IllegalStateException) {
                failed = true
            }
            assertTrue(failed)
            assertEquals(withExtraPayment, repository.load())

            repository.renameLoan(expected.id, "Alterado")
            val afterRename = repository.load()
            val currentCount = afterRename.payments.count { it.key == expected.key }
            failed = false
            try {
                repository.deleteLoan(expected, currentCount)
            } catch (_: IllegalStateException) {
                failed = true
            }
            assertTrue(failed)
            assertEquals(afterRename, repository.load())

            repository.deleteLoan(afterRename.loans.single(), currentCount)
            val after = repository.load()
            assertTrue(after.loans.isEmpty())
            assertTrue(after.payments.isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun deletionNotifiesObservedPortfolioForDashboardAndTimeline() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("delete-observed.db")
        val dueDate = LocalDate.of(2027, 5, 5)
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(installmentLoan(
                name = "Observado",
                received = 20_000,
                payment = 5_000,
                total = 4,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Teste"))
            val loan = repository.load().loans.single()
            repository.markPaid(loan.key, dueDate, dueDate)
            val expectedLoan = repository.load().loans.single()
            val emissions = Channel<Portfolio>(Channel.UNLIMITED)
            val collector = launch { repository.observe().collect { emissions.send(it) } }
            try {
                val initial = withTimeout(5_000) { emissions.receive() }
                assertTrue(initial.loans.any { it.id == loan.id })
                assertTrue(initial.payments.any { it.key == loan.key })

                repository.deleteLoan(expectedLoan, 1)
                val updated = withTimeout(5_000) {
                    var emission = emissions.receive()
                    while (emission.loans.any { it.id == loan.id }) emission = emissions.receive()
                    emission
                }
                assertTrue(updated.loans.isEmpty())
                assertTrue(updated.payments.none { it.key == loan.key })
                assertEquals(0L, GetTotalOwed()(updated))
                assertTrue(GetUpcomingPayments()(updated, dueDate, dueDate.plusYears(1)).isEmpty())
            } finally {
                collector.cancel()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun addRequiresAndNormalizesIssuerBankWhileAcceptingRecurringExpenses() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("bank-add.db")
        val dueDate = LocalDate.of(2027, 6, 10)

        suspend fun assertRejected(action: suspend () -> Unit) {
            var rejected = false
            try {
                action()
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
        }

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            val loan = Loan(
                name = "Empréstimo pessoal",
                type = "Pessoal",
                principal = 100_000,
                remaining = 100_000,
                apr = 0.0,
                monthlyPayment = 10_000,
                dueDay = dueDate.dayOfMonth,
                termMonthsLeft = 10,
                autopay = false,
                dueDate = dueDate,
            )
            val card = CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 12_345,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = dueDate,
                apr = 0.0,
            )

            assertRejected { repository.add(loan) }
            assertRejected { repository.add(loan.copy(bank = "   ")) }
            assertRejected { repository.add(loan.copy(bank = "a".repeat(81))) }
            assertTrue(repository.load().sources.isEmpty())

            repository.add(loan.copy(bank = "  Banco   Ágil  "))
            assertRejected { repository.add(card) }
            assertRejected { repository.add(card.copy(bank = " \t ")) }
            assertRejected { repository.add(card.copy(bank = "a".repeat(81))) }
            assertEquals(listOf("Banco Ágil"), repository.load().loans.map { it.bank })

            repository.add(card.copy(bank = " Cooperativa  São   João "))
            repository.add(RecurringExpense(
                name = "Internet",
                category = "Serviços",
                amount = 6_500,
                frequency = Frequency.MONTHLY,
                nextDueDate = dueDate,
                active = true,
            ))

            val added = repository.load()
            assertEquals("Banco Ágil", added.loans.single().bank)
            assertEquals("Cooperativa São João", added.cards.single().bank)
            assertEquals("Internet", added.recurring.single().name)
            assertEquals(6_500L, added.recurring.single().amount)
            assertEquals(dueDate, added.recurring.single().dueDate)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals("Banco Ágil", portfolio.loans.single().bank)
            assertEquals("Cooperativa São João", portfolio.cards.single().bank)
            assertEquals(1, portfolio.recurring.size)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun setBankUpdatesOnlyBankPreservesHistoryAndRejectsInvalidTargets() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("bank-update.db")
        val dueDate = LocalDate.of(2027, 7, 15)

        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 12_345,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = dueDate,
                apr = 0.0,
                bank = "Banco Inicial",
            ))
            repository.add(installmentLoan(
                name = "Parcelado",
                received = 100_000,
                payment = 10_000,
                total = 3,
                paid = 0,
                firstDueDate = dueDate,
            ).copy(bank = "Banco Inicial"))
            repository.add(RecurringExpense(
                name = "Internet",
                category = "Serviços",
                amount = 6_500,
                frequency = Frequency.MONTHLY,
                nextDueDate = dueDate,
                active = true,
            ))

            val added = repository.load()
            val loan = added.loans.single()
            val card = added.cards.single()
            repository.markPaid(loan.key, dueDate, dueDate)
            repository.markPaid(loan.key, LocalDate.of(2027, 8, 15), LocalDate.of(2027, 8, 15))
            repository.markPaid(card.key, dueDate, dueDate)
            val before = repository.load()
            assertEquals(3, before.payments.size)

            repository.setBank(before.loans.single().key, "  Banco   Atualizado  ")
            repository.setBank(before.cards.single().key, "Cooperativa Nova")
            val after = repository.load()
            assertEquals(before.loans.single().copy(bank = "Banco Atualizado"), after.loans.single())
            assertEquals(before.cards.single().copy(bank = "Cooperativa Nova"), after.cards.single())
            assertEquals(before.recurring, after.recurring)
            assertEquals(before.payments, after.payments)

            var rejected = false
            try {
                repository.setBank(after.loans.single().key, "   ")
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)

            rejected = false
            try {
                repository.setBank(after.cards.single().key, "a".repeat(81))
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)

            rejected = false
            try {
                repository.setBank(after.recurring.single().key, "Banco Indevido")
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)

            rejected = false
            try {
                repository.setBank(SourceKey(SourceType.LOAN, 99_999), "Banco Inexistente")
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)

            rejected = false
            try {
                repository.setBank(SourceKey(SourceType.CARD, 99_999), "Banco Inexistente")
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(after, repository.load())
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals("Banco Atualizado", portfolio.loans.single().bank)
            assertEquals("Cooperativa Nova", portfolio.cards.single().bank)
            assertEquals(3, portfolio.payments.size)
            assertEquals(2, portfolio.loans.single().paidInstallments)
            assertEquals(10_000L, portfolio.loans.single().remaining)
            assertEquals(11_345L, portfolio.cards.single().balance)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun setBankUpdatesGeneratedCardNameAndPreservesCustomName() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("bank-card-name.db")
        val dueDate = LocalDate.of(2027, 7, 15)
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
                name = "Banco Inicial •••• 0012",
                network = "Visa",
                last4 = "0012",
                balance = 10_000,
                limit = 100_000,
                minPayment = 1_000,
                dueDate = dueDate,
                apr = 0.0,
                bank = "Banco Inicial",
            ))
            repository.add(CreditCard(
                name = "Cartão personalizado",
                network = "Mastercard",
                last4 = "4820",
                balance = 20_000,
                limit = 200_000,
                minPayment = 2_000,
                dueDate = dueDate,
                apr = 0.0,
                bank = "Banco Inicial",
            ))

            val cards = repository.load().cards.associateBy { it.last4 }
            repository.setBank(cards.getValue("0012").key, "  Cooperativa   Nova  ")
            repository.setBank(cards.getValue("4820").key, "Cooperativa Nova")

            val updated = repository.load().cards.associateBy { it.last4 }
            assertEquals("Cooperativa Nova", updated.getValue("0012").bank)
            assertEquals("Cooperativa Nova •••• 0012", updated.getValue("0012").name)
            assertEquals("Cooperativa Nova", updated.getValue("4820").bank)
            assertEquals("Cartão personalizado", updated.getValue("4820").name)
        } finally {
            database.close()
        }
    }

    @Test
    fun migratesVersion4DatabasePreservingLegacyDataAndLinksBanks() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("legacy-v4.db")
        val dueDate = LocalDate.of(2027, 8, 10)
        createVersion4Database(path, dueDate)

        val migrated = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(migrated)
            val loaded = repository.load()
            val legacyLoan = loaded.loans.single()
            val legacyCard = loaded.cards.single()
            assertNull(legacyLoan.bank)
            assertNull(legacyCard.bank)
            assertEquals("Legado", legacyLoan.name)
            assertEquals(12, legacyLoan.totalInstallments)
            assertEquals("Cartão legado", legacyCard.name)
            assertEquals(1, loaded.payments.size)
            assertEquals(SourceType.LOAN, loaded.payments.single().sourceType)
            assertEquals(legacyLoan.id, loaded.payments.single().sourceId)

            repository.setBank(legacyLoan.key, "  Banco   Legado  ")
            repository.setBank(legacyCard.key, "Cooperativa Ágil")
            val after = repository.load()
            assertEquals(loaded.loans.single().copy(bank = "Banco Legado"), after.loans.single())
            assertEquals(loaded.cards.single().copy(bank = "Cooperativa Ágil"), after.cards.single())
            assertEquals(loaded.payments, after.payments)
            assertEquals(loaded.recurring, after.recurring)
        } finally {
            migrated.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals("Banco Legado", portfolio.loans.single().bank)
            assertEquals("Cooperativa Ágil", portfolio.cards.single().bank)
            assertEquals(1, portfolio.payments.size)
            assertEquals(dueDate, portfolio.payments.single().dueDate)
            assertEquals("Legado", portfolio.loans.single().name)
            assertEquals("Cartão legado", portfolio.cards.single().name)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun cardInvoicesPersistDistinctPaymentsGapsAndZeroedBalanceAcrossReopen() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("card-invoices.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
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
            val legacy = repository.load().cards.single()
            repository.updateCardInvoices(
                card = legacy,
                closingDay = 20,
                dueDay = 10,
                invoices = listOf(
                    CardInvoice(YearMonth.of(2027, 3), 25_000),
                    CardInvoice(YearMonth.of(2027, 1), 10_000),
                ),
            )
            val updated = repository.load().cards.single()
            assertEquals(20, updated.closingDay)
            assertEquals(10, updated.dueDay)
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 1), 10_000),
                    CardInvoice(YearMonth.of(2027, 3), 25_000),
                ),
                updated.invoices,
            )
            assertEquals(35_000L, updated.balance)
            assertEquals(10_000L, updated.minPayment)
            assertEquals(LocalDate.of(2027, 1, 10), updated.dueDate)

            repository.markPaid(updated.key, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 5))
            val afterFirst = repository.load()
            val cardAfterFirst = afterFirst.cards.single()
            assertEquals(listOf(CardInvoice(YearMonth.of(2027, 3), 25_000)), cardAfterFirst.invoices)
            assertEquals(25_000L, cardAfterFirst.balance)
            assertEquals(25_000L, cardAfterFirst.minPayment)
            assertEquals(LocalDate.of(2027, 3, 10), cardAfterFirst.dueDate)
            val firstPayment = afterFirst.payments.single()
            assertEquals(10_000L, firstPayment.amount)
            assertEquals(LocalDate.of(2027, 1, 10), firstPayment.dueDate)
            assertEquals(10_000L, firstPayment.principalPaid)

            repository.markPaid(updated.key, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 6))
            assertEquals(1, repository.load().payments.size)

            repository.markPaid(cardAfterFirst.key, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 8))
            val afterSecond = repository.load()
            val paidCard = afterSecond.cards.single()
            assertTrue(paidCard.invoices.isEmpty())
            assertEquals(0L, paidCard.balance)
            assertEquals(0L, paidCard.minPayment)
            assertEquals(LocalDate.of(2027, 3, 10), paidCard.dueDate)
            assertEquals(listOf(10_000L, 25_000L), afterSecond.payments.sortedBy { it.dueDate }.map { it.amount })

            repository.markPaid(paidCard.key, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 9))
            assertEquals(2, repository.load().payments.size)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            val card = portfolio.cards.single()
            assertEquals(20, card.closingDay)
            assertEquals(10, card.dueDay)
            assertTrue(card.invoices.isEmpty())
            assertEquals(0L, card.balance)
            assertEquals(0L, card.minPayment)
            assertEquals(LocalDate.of(2027, 3, 10), card.dueDate)
            assertEquals(listOf(10_000L,25_000L), portfolio.payments.sortedBy { it.dueDate }.map { it.amount })
        } finally {
            reopened.close()
        }
    }

    @Test
    fun updateCardInvoicesChecksVersionAndRejectsPaidMonths() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("card-invoices-update.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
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
            val initial = repository.load().cards.single()
            repository.updateCardInvoices(
                initial,
                closingDay = 20,
                dueDay = 10,
                invoices = listOf(
                    CardInvoice(YearMonth.of(2027, 1), 10_000),
                    CardInvoice(YearMonth.of(2027, 2), 20_000),
                ),
            )
            val withTwoInvoices = repository.load().cards.single()
            repository.markPaid(withTwoInvoices.key, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 9))
            val current = repository.load().cards.single()

            var rejected = false
            try {
                repository.updateCardInvoices(
                    withTwoInvoices,
                    closingDay = 20,
                    dueDay = 10,
                    invoices = listOf(CardInvoice(YearMonth.of(2027, 2), 15_000)),
                )
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(current, repository.load().cards.single())

            rejected = false
            try {
                repository.updateCardInvoices(
                    current,
                    closingDay = 20,
                    dueDay = 10,
                    invoices = listOf(
                        CardInvoice(YearMonth.of(2027, 1), 5_000),
                        CardInvoice(YearMonth.of(2027, 2), 15_000),
                    ),
                )
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(current, repository.load().cards.single())

            repository.updateCardInvoices(
                current,
                closingDay = 15,
                dueDay = 25,
                invoices = listOf(
                    CardInvoice(YearMonth.of(2027, 2), 15_000),
                    CardInvoice(YearMonth.of(2027, 4), 30_000),
                ),
            )
            val updated = repository.load().cards.single()
            assertEquals(15, updated.closingDay)
            assertEquals(25, updated.dueDay)
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 2), 15_000),
                    CardInvoice(YearMonth.of(2027, 4), 30_000),
                ),
                updated.invoices,
            )
            assertEquals(45_000L, updated.balance)
            assertEquals(15_000L, updated.minPayment)
            assertEquals(LocalDate.of(2027, 2, 25), updated.dueDate)
            assertEquals(1, repository.load().payments.size)
        } finally {
            database.close()
        }
    }

    @Test
    fun migratesVersion5DatabasePreservingLegacyCardsAndRules() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("legacy-v5.db")
        val dueDate = LocalDate.of(2027, 8, 10)
        createVersion5Database(path, dueDate)

        val migrated = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(migrated)
            val legacy = repository.load().cards.single()
            assertNull(legacy.closingDay)
            assertTrue(legacy.invoices.isEmpty())
            assertEquals("Cartão legado", legacy.name)
            assertEquals(20_000L, legacy.balance)
            assertEquals(2_000L, legacy.minPayment)
            assertEquals(dueDate, legacy.dueDate)
            assertEquals("Banco Legado", legacy.bank)

            repository.markPaid(legacy.key, dueDate, dueDate)
            val afterPayment = repository.load()
            val paidCard = afterPayment.cards.single()
            assertEquals(18_000L, paidCard.balance)
            assertEquals(LocalDate.of(2027, 9, 10), paidCard.dueDate)
            assertNull(paidCard.closingDay)
            assertTrue(paidCard.invoices.isEmpty())
            assertEquals(2_000L, afterPayment.payments.single().amount)
        } finally {
            migrated.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            val card = portfolio.cards.single()
            assertNull(card.closingDay)
            assertTrue(card.invoices.isEmpty())
            assertEquals(18_000L, card.balance)
            assertEquals(LocalDate.of(2027, 9, 10), card.dueDate)
            assertEquals(1, portfolio.payments.size)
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

    private fun createVersion4Database(path: Path, dueDate: LocalDate) {
        val connection = BundledSQLiteDriver().open(path.toString())
        try {
            listOf(
                "CREATE TABLE IF NOT EXISTS `loans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `principal` INTEGER NOT NULL, `remaining` INTEGER NOT NULL, `apr` REAL NOT NULL, `monthlyPayment` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL, `termMonthsLeft` INTEGER NOT NULL, `autopay` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER, `totalInstallments` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `network` TEXT NOT NULL, `last4` TEXT NOT NULL, `balance` INTEGER NOT NULL, `creditLimit` INTEGER NOT NULL, `minPayment` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `apr` REAL NOT NULL, `dueDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` INTEGER NOT NULL, `frequency` TEXT NOT NULL, `nextDueDate` INTEGER NOT NULL, `active` INTEGER NOT NULL, `anchorDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `amountMode` TEXT NOT NULL DEFAULT 'FIXED', `confirmedAmount` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sourceType` TEXT NOT NULL, `sourceId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `date` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `principalPaid` INTEGER NOT NULL, `method` TEXT, `cardId` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `setup` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'ab45e67846fcd2f4aea12d855a5f031d')",
                "INSERT INTO loans (id, name, type, principal, remaining, apr, monthlyPayment, dueDay, termMonthsLeft, autopay, dueDate, muted, trackedSince, totalInstallments) VALUES (1, 'Legado', 'Auto', 100000, 50000, 5.0, 5000, 10, 10, 0, ${dueDate.toEpochDay()}, 0, NULL, 12)",
                "INSERT INTO cards (id, name, network, last4, balance, creditLimit, minPayment, dueDate, apr, dueDay, muted, trackedSince) VALUES (1, 'Cartão legado', 'Visa', '1234', 20000, 100000, 2000, ${dueDate.toEpochDay()}, 10.0, 10, 0, NULL)",
                "INSERT INTO payments (id, sourceType, sourceId, amount, date, dueDate, principalPaid, method, cardId) VALUES (1, 'LOAN', 1, 5000, ${dueDate.toEpochDay()}, ${dueDate.toEpochDay()}, 4500, NULL, NULL)",
                "PRAGMA user_version = 4",
            ).forEach { connection.execSQL(it) }
        } finally {
            connection.close()
        }
    }

    private fun createVersion5Database(path: Path, dueDate: LocalDate) {
        val connection = BundledSQLiteDriver().open(path.toString())
        try {
            listOf(
                "CREATE TABLE IF NOT EXISTS `loans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `principal` INTEGER NOT NULL, `remaining` INTEGER NOT NULL, `apr` REAL NOT NULL, `monthlyPayment` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL, `termMonthsLeft` INTEGER NOT NULL, `autopay` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER, `totalInstallments` INTEGER, `bank` TEXT)",
                "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `network` TEXT NOT NULL, `last4` TEXT NOT NULL, `balance` INTEGER NOT NULL, `creditLimit` INTEGER NOT NULL, `minPayment` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `apr` REAL NOT NULL, `dueDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER, `bank` TEXT)",
                "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` INTEGER NOT NULL, `frequency` TEXT NOT NULL, `nextDueDate` INTEGER NOT NULL, `active` INTEGER NOT NULL, `anchorDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `amountMode` TEXT NOT NULL DEFAULT 'FIXED', `confirmedAmount` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sourceType` TEXT NOT NULL, `sourceId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `date` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `principalPaid` INTEGER NOT NULL, `method` TEXT, `cardId` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `setup` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '3e0111e2eb2300846299ee870df2aef6')",
                "INSERT INTO cards (id, name, network, last4, balance, creditLimit, minPayment, dueDate, apr, dueDay, muted, trackedSince, bank) VALUES (1, 'Cartão legado', 'Visa', '1234', 20000, 100000, 2000, ${dueDate.toEpochDay()}, 10.0, 10, 0, NULL, 'Banco Legado')",
                "PRAGMA user_version = 5",
            ).forEach { connection.execSQL(it) }
        } finally {
            connection.close()
        }
    }
}
