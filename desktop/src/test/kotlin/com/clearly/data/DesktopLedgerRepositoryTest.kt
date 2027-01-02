package com.clearly.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.withInvoices
import java.nio.file.Path
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

class DesktopLedgerRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun persistsAccountsAndEntriesCrudAcrossReopen() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-crud.db")
        val entryDate = LocalDate.of(2027, 1, 5)
        val database = clearlyDatabase(path)
        val entryId: Long
        val transferId: Long
        try {
            val repository = RoomFinanceRepository(database)
            repository.addAccount(LedgerAccount("  Conta corrente  ", 150_000))
            repository.addAccount(LedgerAccount("Carteira"))

            var rejected = false
            try {
                repository.addAccount(LedgerAccount("Conta corrente"))
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)

            val saved = LedgerEntry(
                description = "  Salário  ",
                amount = 350_000,
                date = entryDate,
                kind = LedgerKind.INCOME,
                category = "Salário",
                method = LedgerMethod.PIX,
                account = "Conta corrente",
                settled = false,
                note = "  adiantamento  ",
            )
            repository.saveEntry(null, saved)
            val created = repository.load()
            assertEquals(
                setOf("Conta corrente" to 150_000L, "Carteira" to 0L),
                created.accounts.map { it.name to it.openingBalance }.toSet(),
            )
            val income = created.entries.single()
            entryId = income.id
            assertTrue(entryId > 0)
            assertEquals("Salário", income.description)
            assertEquals("adiantamento", income.note)
            assertEquals("Conta corrente", income.account)
            assertEquals(false, income.settled)
            assertNull(income.destination)

            repository.saveEntry(
                null,
                LedgerEntry(
                    description = "Reserva",
                    amount = 50_000,
                    date = entryDate.plusDays(1),
                    kind = LedgerKind.TRANSFER,
                    category = "Transferência",
                    method = LedgerMethod.BANK_TRANSFER,
                    account = "Conta corrente",
                    destination = "Carteira",
                ),
            )
            val withTransfer = repository.load()
            assertEquals(2, withTransfer.entries.size)
            val transfer = withTransfer.entries.first { it.description == "Reserva" }
            transferId = transfer.id
            assertEquals("Carteira", transfer.destination)

            val edited = income.copy(
                description = "Salário atualizado",
                amount = 360_000,
                settled = true,
            )
            repository.saveEntry(income, edited)
            assertEquals(edited, repository.load().entries.first { it.id == entryId })

            rejected = false
            try {
                repository.saveEntry(income, income.copy(description = "Concorrente"))
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(edited, repository.load().entries.first { it.id == entryId })

            repository.deleteEntry(transfer)
            assertEquals(listOf(entryId), repository.load().entries.map { it.id })

            rejected = false
            try {
                repository.deleteEntry(transfer)
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            val income = portfolio.entries.single()
            assertEquals(entryId, income.id)
            assertEquals("Salário atualizado", income.description)
            assertEquals(360_000L, income.amount)
            assertTrue(income.settled)
            assertTrue(portfolio.entries.none { it.id == transferId })
            assertEquals(2, portfolio.accounts.size)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun validatesEntryAndAccountIntegrity() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-validation.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.add(CreditCard(
                name = "Cartão sem fechamento",
                network = "Visa",
                last4 = "1111",
                balance = 0,
                limit = 100_000,
                minPayment = 0,
                dueDate = LocalDate.of(2027, 1, 10),
                apr = 0.0,
                bank = "Banco Teste",
            ))
            val card = repository.load().cards.single()
            repository.addAccount(LedgerAccount("Banco"))
            repository.addAccount(LedgerAccount("Carteira"))

            suspend fun assertRejected(action: suspend () -> Unit) {
                var rejected = false
                try {
                    action()
                } catch (_: IllegalArgumentException) {
                    rejected = true
                }
                assertTrue(rejected)
            }

            val base = LedgerEntry(
                description = "Compra",
                amount = 1_000,
                date = LocalDate.of(2027, 1, 5),
                kind = LedgerKind.EXPENSE,
                category = "Compras",
                method = LedgerMethod.PIX,
                account = "Banco",
            )
            assertRejected { repository.addAccount(LedgerAccount("   ")) }
            assertRejected { repository.saveEntry(null, base.copy(description = "   ")) }
            assertRejected { repository.saveEntry(null, base.copy(amount = 0)) }
            assertRejected { repository.saveEntry(null, base.copy(category = " ")) }
            assertRejected { repository.saveEntry(null, base.copy(account = "Inexistente")) }
            assertRejected {
                repository.saveEntry(
                    null,
                    base.copy(kind = LedgerKind.TRANSFER, method = LedgerMethod.BANK_TRANSFER),
                )
            }
            assertRejected {
                repository.saveEntry(
                    null,
                    base.copy(
                        kind = LedgerKind.TRANSFER,
                        method = LedgerMethod.BANK_TRANSFER,
                        destination = "Banco",
                    ),
                )
            }
            assertRejected {
                repository.saveEntry(
                    null,
                    base.copy(
                        kind = LedgerKind.TRANSFER,
                        method = LedgerMethod.BANK_TRANSFER,
                        destination = "Desconhecida",
                    ),
                )
            }
            assertRejected { repository.saveEntry(null, base.copy(destination = "Carteira")) }
            assertRejected {
                repository.saveEntry(
                    null,
                    base.copy(kind = LedgerKind.INCOME, method = LedgerMethod.CREDIT),
                )
            }
            assertRejected {
                repository.saveEntry(null, base.copy(method = LedgerMethod.CREDIT))
            }
            assertRejected {
                repository.saveEntry(
                    null,
                    base.copy(
                        method = LedgerMethod.CREDIT,
                        cardId = card.id,
                        installments = 2,
                    ),
                )
            }
            assertRejected {
                repository.saveEntry(
                    null,
                    base.copy(
                        method = LedgerMethod.CREDIT,
                        cardId = null,
                        installments = 1,
                    ),
                )
            }
            assertRejected { repository.saveEntry(null, base.copy(installments = 2)) }
            assertTrue(repository.load().entries.isEmpty())
        } finally {
            database.close()
        }
    }

    @Test
    fun concurrentDuplicateAccountsOnlyPersistOne() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-account-race.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            val results = listOf(
                async(Dispatchers.Default) {
                    runCatching { repository.addAccount(LedgerAccount("Conta única", 100)) }
                },
                async(Dispatchers.Default) {
                    runCatching { repository.addAccount(LedgerAccount("Conta única", 100)) }
                },
            ).awaitAll()
            assertEquals(1, results.count { it.isSuccess })
            assertEquals(1, results.count { it.isFailure })
            assertEquals(listOf("Conta única"), repository.load().accounts.map { it.name })
        } finally {
            database.close()
        }
    }

    @Test
    fun rejectsDuplicateAccountNamesIgnoringCase() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-account-case.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.addAccount(LedgerAccount("Conta corrente", 150_000))
            var rejected = false
            try {
                repository.addAccount(LedgerAccount("  conta CORRENTE  ", 0))
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(listOf("Conta corrente"), repository.load().accounts.map { it.name })
        } finally {
            database.close()
        }
    }

    @Test
    fun rejectsCardInvoiceUpdateBelowOpenInstallmentsPreservingPaidInvoices() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-credit-invoice-guard.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.addAccount(LedgerAccount("Banco"))
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 0,
                limit = 500_000,
                minPayment = 0,
                dueDate = LocalDate.of(2027, 2, 10),
                apr = 0.0,
                dueDay = 10,
                bank = "Banco Teste",
                closingDay = 20,
            ))
            val card = repository.load().cards.single()
            repository.saveEntry(
                null,
                LedgerEntry(
                    description = "Notebook",
                    amount = 10_000,
                    date = LocalDate.of(2027, 1, 5),
                    kind = LedgerKind.EXPENSE,
                    category = "Compras",
                    method = LedgerMethod.CREDIT,
                    cardId = card.id,
                    installments = 3,
                    account = "Banco",
                ),
            )
            repository.markPaid(card.key, LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 9))
            val current = repository.load().cards.single()
            val payment = repository.load().payments.single()
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 3), 3_333),
                    CardInvoice(YearMonth.of(2027, 4), 3_334),
                ),
                current.invoices,
            )

            suspend fun assertRejectedUpdate(invoices: List<CardInvoice>) {
                var rejected = false
                var message: String? = null
                try {
                    repository.updateCardInvoices(current, 20, 10, invoices)
                } catch (error: IllegalStateException) {
                    rejected = true
                    message = error.message
                }
                assertTrue(rejected)
                assertTrue(message?.contains("parcelas em aberto") == true)
                assertEquals(current, repository.load().cards.single())
                assertEquals(listOf(payment), repository.load().payments)
            }

            assertRejectedUpdate(
                listOf(
                    CardInvoice(YearMonth.of(2027, 3), 3_333),
                    CardInvoice(YearMonth.of(2027, 4), 3_333),
                ),
            )
            assertRejectedUpdate(listOf(CardInvoice(YearMonth.of(2027, 3), 3_333)))
            assertRejectedUpdate(emptyList())

            val updatedInvoices = listOf(
                CardInvoice(YearMonth.of(2027, 3), 3_333),
                CardInvoice(YearMonth.of(2027, 4), 3_334),
                CardInvoice(YearMonth.of(2027, 5), 1_000),
            )
            repository.updateCardInvoices(current, 20, 10, updatedInvoices)
            val updated = repository.load().cards.single()
            assertEquals(updatedInvoices, updated.invoices)
            assertEquals(listOf(payment), repository.load().payments)
        } finally {
            database.close()
        }
    }

    @Test
    fun rejectsMissingOpenInstallmentWhenReversingCreditEntryAtomically() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-credit-reverse-guard.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.addAccount(LedgerAccount("Banco"))
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 0,
                limit = 500_000,
                minPayment = 0,
                dueDate = LocalDate.of(2027, 2, 10),
                apr = 0.0,
                dueDay = 10,
                bank = "Banco Teste",
                closingDay = 20,
            ))
            val card = repository.load().cards.single()
            repository.saveEntry(
                null,
                LedgerEntry(
                    description = "Notebook",
                    amount = 10_000,
                    date = LocalDate.of(2027, 1, 5),
                    kind = LedgerKind.EXPENSE,
                    category = "Compras",
                    method = LedgerMethod.CREDIT,
                    cardId = card.id,
                    installments = 3,
                    account = "Banco",
                ),
            )
            repository.markPaid(card.key, LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 9))
            val paid = repository.load()
            val entry = paid.entries.single()
            val payment = paid.payments.single()
            val storedCard = paid.cards.single()
            val corrupted = storedCard.withInvoices(
                20,
                10,
                storedCard.invoices.filterNot { it.month == YearMonth.of(2027, 4) },
            )
            database.financeDao().update(CardEntity(corrupted))
            val before = repository.load()
            assertEquals(
                listOf(CardInvoice(YearMonth.of(2027, 3), 3_333)),
                before.cards.single().invoices,
            )

            var message: String? = null
            try {
                repository.deleteEntry(entry)
            } catch (error: IllegalStateException) {
                message = error.message
            }
            assertTrue(message?.contains("2027-04") == true)
            assertTrue(message?.contains("parcela em aberto") == true)
            val after = repository.load()
            assertEquals(before, after)
            assertEquals(entry, after.entries.single())
            assertEquals(listOf(payment), after.payments)
        } finally {
            database.close()
        }
    }

    @Test
    fun creditExpenseCreatesAndReversesExactInvoicesWithoutDuplicates() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-credit.db")
        val database = clearlyDatabase(path)
        val cardId: Long
        val entryId: Long
        try {
            val repository = RoomFinanceRepository(database)
            repository.addAccount(LedgerAccount("Banco"))
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 0,
                limit = 500_000,
                minPayment = 0,
                dueDate = LocalDate.of(2027, 2, 10),
                apr = 0.0,
                dueDay = 10,
                bank = "Banco Teste",
                closingDay = 20,
            ))
            val card = repository.load().cards.single()
            cardId = card.id
            val purchase = LedgerEntry(
                description = "Notebook",
                amount = 10_000,
                date = LocalDate.of(2027, 1, 5),
                kind = LedgerKind.EXPENSE,
                category = "Compras",
                method = LedgerMethod.CREDIT,
                cardId = cardId,
                installments = 3,
                account = "Banco",
            )
            repository.saveEntry(null, purchase)

            val created = repository.load()
            val purchaseSaved = created.entries.single()
            entryId = purchaseSaved.id
            assertEquals(cardId, purchaseSaved.cardId)
            assertEquals(3, purchaseSaved.installments)
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 2), 3_333),
                    CardInvoice(YearMonth.of(2027, 3), 3_333),
                    CardInvoice(YearMonth.of(2027, 4), 3_334),
                ),
                created.cards.single().invoices,
            )
            assertEquals(10_000L, created.cards.single().balance)
            assertEquals(LocalDate.of(2027, 2, 10), created.cards.single().dueDate)

            val edited = purchaseSaved.copy(
                description = "Notebook atualizado",
                amount = 12_000,
            )
            repository.saveEntry(purchaseSaved, edited)
            val afterEdit = repository.load()
            assertEquals(edited, afterEdit.entries.single())
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 2), 4_000),
                    CardInvoice(YearMonth.of(2027, 3), 4_000),
                    CardInvoice(YearMonth.of(2027, 4), 4_000),
                ),
                afterEdit.cards.single().invoices,
            )
            assertEquals(12_000L, afterEdit.cards.single().balance)
            assertEquals(1, afterEdit.entries.size)
        } finally {
            database.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(reopened)
            val portfolio = repository.load()
            val entry = portfolio.entries.single()
            assertEquals(entryId, entry.id)
            assertEquals(12_000L, entry.amount)
            assertEquals(12_000L, portfolio.cards.single().balance)
            assertEquals(3, portfolio.cards.single().invoices.size)

            repository.deleteEntry(entry)
            val afterDelete = repository.load()
            assertTrue(afterDelete.entries.isEmpty())
            assertTrue(afterDelete.cards.single().invoices.isEmpty())
            assertEquals(0L, afterDelete.cards.single().balance)
            assertEquals(0L, afterDelete.cards.single().minPayment)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun paidInvoicesAreNeverModifiedOnEditOrDelete() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-credit-paid.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            repository.addAccount(LedgerAccount("Banco"))
            repository.add(CreditCard(
                name = "Cartão principal",
                network = "Visa",
                last4 = "4820",
                balance = 0,
                limit = 500_000,
                minPayment = 0,
                dueDate = LocalDate.of(2027, 2, 10),
                apr = 0.0,
                dueDay = 10,
                bank = "Banco Teste",
                closingDay = 20,
            ))
            val card = repository.load().cards.single()
            repository.saveEntry(
                null,
                LedgerEntry(
                    description = "Celular",
                    amount = 10_000,
                    date = LocalDate.of(2027, 1, 5),
                    kind = LedgerKind.EXPENSE,
                    category = "Compras",
                    method = LedgerMethod.CREDIT,
                    cardId = card.id,
                    installments = 3,
                    account = "Banco",
                ),
            )
            repository.markPaid(
                card.key,
                LocalDate.of(2027, 2, 10),
                LocalDate.of(2027, 2, 9),
            )
            val paid = repository.load()
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 3), 3_333),
                    CardInvoice(YearMonth.of(2027, 4), 3_334),
                ),
                paid.cards.single().invoices,
            )
            val payment = paid.payments.single()
            val entry = paid.entries.single()

            val metadataEdit = entry.copy(description = "Celular novo")
            repository.saveEntry(entry, metadataEdit)
            val afterMetadata = repository.load()
            assertEquals(metadataEdit, afterMetadata.entries.single())
            assertEquals(paid.cards.single(), afterMetadata.cards.single())
            assertEquals(listOf(payment), afterMetadata.payments)

            var rejected = false
            try {
                repository.saveEntry(metadataEdit, metadataEdit.copy(amount = 12_000))
            } catch (_: IllegalStateException) {
                rejected = true
            }
            assertTrue(rejected)
            assertEquals(afterMetadata, repository.load())

            repository.deleteEntry(metadataEdit)
            val afterDelete = repository.load()
            assertTrue(afterDelete.entries.isEmpty())
            assertTrue(afterDelete.cards.single().invoices.isEmpty())
            assertEquals(0L, afterDelete.cards.single().balance)
            assertEquals(listOf(payment), afterDelete.payments)
            assertFalse(afterDelete.payments.single().dueDate == LocalDate.of(2027, 3, 10))
        } finally {
            database.close()
        }
    }

    @Test
    fun ledgerWritesNotifyObservedPortfolio() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("ledger-observed.db")
        val database = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(database)
            val emissions = Channel<Portfolio>(Channel.UNLIMITED)
            val collector = launch { repository.observe().collect { emissions.send(it) } }
            try {
                withTimeout(5_000) { emissions.receive() }
                repository.addAccount(LedgerAccount("Carteira", 500))
                val withAccount = withTimeout(5_000) {
                    var emission = emissions.receive()
                    while (emission.accounts.isEmpty()) emission = emissions.receive()
                    emission
                }
                assertEquals(listOf(LedgerAccount("Carteira", 500)), withAccount.accounts)
                val entry = LedgerEntry(
                    description = "Café",
                    amount = 1_200,
                    date = LocalDate.of(2027, 1, 5),
                    kind = LedgerKind.EXPENSE,
                    category = "Alimentação",
                    method = LedgerMethod.CASH,
                    account = "Carteira",
                )
                repository.saveEntry(null, entry)
                val withEntry = withTimeout(5_000) {
                    var emission = emissions.receive()
                    while (emission.entries.isEmpty()) emission = emissions.receive()
                    emission
                }
                assertEquals("Café", withEntry.entries.single().description)
                repository.deleteEntry(withEntry.entries.single())
                val withoutEntries = withTimeout(5_000) {
                    var emission = emissions.receive()
                    while (emission.entries.isNotEmpty()) emission = emissions.receive()
                    emission
                }
                assertTrue(withoutEntries.entries.isEmpty())
            } finally {
                collector.cancel()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun migratesVersion6DatabaseAndSupportsLedgerWithLegacyCard() = runBlocking {
        val path = temporaryFolder.root.toPath().resolve("legacy-v6.db")
        val dueDate = LocalDate.of(2027, 2, 10)
        createVersion6Database(path, dueDate)

        val migrated = clearlyDatabase(path)
        try {
            val repository = RoomFinanceRepository(migrated)
            val legacyCard = repository.load().cards.single()
            assertEquals("Cartão legado", legacyCard.name)
            assertEquals(20, legacyCard.closingDay)
            assertTrue(legacyCard.invoices.isEmpty())

            repository.addAccount(LedgerAccount("Conta migrada", 10_000))
            repository.saveEntry(
                null,
                LedgerEntry(
                    description = "Compra migrada",
                    amount = 5_000,
                    date = LocalDate.of(2027, 1, 5),
                    kind = LedgerKind.EXPENSE,
                    category = "Compras",
                    method = LedgerMethod.CREDIT,
                    cardId = legacyCard.id,
                    installments = 2,
                    account = "Conta migrada",
                ),
            )
            val portfolio = repository.load()
            assertEquals(
                listOf(
                    CardInvoice(YearMonth.of(2027, 2), 2_500),
                    CardInvoice(YearMonth.of(2027, 3), 2_500),
                ),
                portfolio.cards.single().invoices,
            )
            assertEquals(5_000L, portfolio.cards.single().balance)
            assertEquals(listOf(LedgerAccount("Conta migrada", 10_000)), portfolio.accounts)
            assertEquals("Compra migrada", portfolio.entries.single().description)
        } finally {
            migrated.close()
        }

        val reopened = clearlyDatabase(path)
        try {
            val portfolio = RoomFinanceRepository(reopened).load()
            assertEquals("Compra migrada", portfolio.entries.single().description)
            assertEquals(5_000L, portfolio.cards.single().balance)
            assertEquals(1, portfolio.accounts.size)
        } finally {
            reopened.close()
        }
    }

    private fun createVersion6Database(path: Path, dueDate: LocalDate) {
        val connection = BundledSQLiteDriver().open(path.toString())
        try {
            listOf(
                "CREATE TABLE IF NOT EXISTS `loans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `principal` INTEGER NOT NULL, `remaining` INTEGER NOT NULL, `apr` REAL NOT NULL, `monthlyPayment` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL, `termMonthsLeft` INTEGER NOT NULL, `autopay` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER, `totalInstallments` INTEGER, `bank` TEXT)",
                "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `network` TEXT NOT NULL, `last4` TEXT NOT NULL, `balance` INTEGER NOT NULL, `creditLimit` INTEGER NOT NULL, `minPayment` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `apr` REAL NOT NULL, `dueDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `trackedSince` INTEGER, `bank` TEXT, `closingDay` INTEGER, `invoices` TEXT)",
                "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` INTEGER NOT NULL, `frequency` TEXT NOT NULL, `nextDueDate` INTEGER NOT NULL, `active` INTEGER NOT NULL, `anchorDay` INTEGER NOT NULL, `muted` INTEGER NOT NULL, `amountMode` TEXT NOT NULL DEFAULT 'FIXED', `confirmedAmount` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sourceType` TEXT NOT NULL, `sourceId` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `date` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, `principalPaid` INTEGER NOT NULL, `method` TEXT, `cardId` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `setup` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'c8e483f7c9bde6e0787a70aa37c2ad2b')",
                "INSERT INTO cards (id, name, network, last4, balance, creditLimit, minPayment, dueDate, apr, dueDay, muted, trackedSince, bank, closingDay, invoices) VALUES (1, 'Cartão legado', 'Visa', '1234', 0, 500000, 0, ${dueDate.toEpochDay()}, 0.0, 10, 0, NULL, 'Banco Legado', 20, NULL)",
                "PRAGMA user_version = 6",
            ).forEach { connection.execSQL(it) }
        } finally {
            connection.close()
        }
    }
}
