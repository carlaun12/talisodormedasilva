package com.clearly.data

import androidx.room.withTransaction
import com.clearly.BuildConfig
import com.clearly.domain.CreditCard
import com.clearly.domain.CardInvoice
import com.clearly.domain.FinanceRepository
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.PaymentMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.automaticCardName
import com.clearly.domain.canRecordPayment
import com.clearly.domain.canReopenAfterRemoving
import com.clearly.domain.isAutomaticCardName
import com.clearly.domain.normalizeBank
import com.clearly.domain.normalizedName
import com.clearly.domain.onDay
import com.clearly.domain.validateBank
import com.clearly.domain.validateName
import com.clearly.domain.withInvoices
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.map

class RoomFinanceRepository @Inject constructor(private val database: ClearlyDatabase) : FinanceRepository {
    private val dao = database.financeDao()

    override fun observe() = database.invalidationTracker
        .createFlow("loans", "cards", "recurring", "payments")
        .map { load() }

    override suspend fun load(): Portfolio = database.withTransaction {
        Portfolio(
            loans = dao.loans().map(LoanEntity::toModel),
            cards = dao.cards().map(CardEntity::toModel),
            recurring = dao.recurring().map(RecurringEntity::toModel),
            payments = dao.payments().map(PaymentEntity::toModel),
        )
    }

    override suspend fun seedIfNeeded() = database.withTransaction {
        if (!BuildConfig.DEMO_DATA) return@withTransaction
        if (!dao.isSeeded()) {
            val portfolio = demoPortfolio(LocalDate.now())
            portfolio.sources.forEach { insert(it) }
            portfolio.payments.forEach { payment ->
                dao.insert(PaymentEntity(
                    sourceType = payment.sourceType, sourceId = payment.sourceId, amount = payment.amount,
                    date = payment.date, dueDate = payment.dueDate, principalPaid = payment.principalPaid,
                ))
            }
            dao.insert(SetupEntity())
        }
    }

    override suspend fun add(source: FinancialSource) {
        val today = LocalDate.now()
        insert(when (source) {
            is Loan -> source.copy(bank = requireUsableBank(source.bank), trackedSince = today)
            is CreditCard -> source.copy(bank = requireUsableBank(source.bank), trackedSince = today)
            is RecurringExpense -> source
        })
    }

    override suspend fun setBank(key: SourceKey, bank: String) {
        require(key.type != SourceType.RECURRING) { "Bancos só se aplicam a empréstimos e cartões." }
        val error = validateBank(bank)
        require(error == null) { error.orEmpty() }
        val normalized = normalizeBank(bank)
        database.withTransaction {
            when (key.type) {
                SourceType.LOAN -> check(dao.updateLoanBank(key.id, normalized) == 1) { "Empréstimo não encontrado." }
                SourceType.CARD -> {
                    val card = checkNotNull(dao.card(key.id)) { "Cartão não encontrado." }
                    val updatedName = if (isAutomaticCardName(card.name, card.bank, card.last4)) {
                        automaticCardName(normalized, card.last4)
                    } else card.name
                    dao.update(card.copy(bank = normalized, name = updatedName))
                }
                SourceType.RECURRING -> error("Bancos só se aplicam a empréstimos e cartões.")
            }
        }
    }

    override suspend fun updateCardInvoices(
        card: CreditCard,
        closingDay: Int,
        dueDay: Int,
        invoices: List<CardInvoice>,
    ) {
        database.withTransaction {
            val stored = checkNotNull(dao.card(card.id)) { "Cartão não encontrado." }
            val current = stored.toModel()
            check(current == card) { "Cartão foi alterado." }
            val updated = current.withInvoices(closingDay, dueDay, invoices)
            val paidMonths = dao.payments()
                .filter { it.sourceType == SourceType.CARD && it.sourceId == card.id }
                .map { YearMonth.from(it.dueDate) }
                .toSet()
            check(updated.invoices.none { it.month in paidMonths }) {
                "Não é possível reabrir faturas de meses já pagos."
            }
            dao.update(CardEntity(updated))
        }
    }

    private fun requireUsableBank(bank: String?): String {
        val value = bank.orEmpty()
        val error = validateBank(value)
        require(error == null) { error.orEmpty() }
        return normalizeBank(value)
    }

    override suspend fun renameLoan(id: Long, name: String) {
        val nameError = validateName(name)
        require(nameError == null) { nameError.orEmpty() }
        val normalized = normalizedName(name)
        database.withTransaction {
            check(dao.updateLoanName(id, normalized) == 1) { "Empréstimo não encontrado." }
        }
    }

    override suspend fun deleteLoan(expected: Loan, expectedPaymentCount: Int) {
        database.withTransaction {
            check(dao.loan(expected.id)?.toModel() == expected) { "Empréstimo foi alterado." }
            check(dao.deleteLoan(expected.id) == 1) { "Empréstimo não encontrado." }
            check(dao.deleteLoanPayments(expected.id) == expectedPaymentCount) {
                "Não foi possível excluir todos os pagamentos do empréstimo."
            }
        }
    }

    override suspend fun updateRecurring(original: RecurringExpense, edited: RecurringExpense) {
        database.withTransaction {
            val expense = checkNotNull(dao.expense(original.id))
            check(expense.nextDueDate == original.dueDate)
            val lastPaidDueDate = dao.lastPaidRecurringDueDate(expense.id)
            check(lastPaidDueDate == null || edited.dueDate > lastPaidDueDate)
            val sameDueDate = edited.dueDate == expense.nextDueDate
            dao.update(expense.copy(
                name = edited.name,
                category = edited.category,
                amount = edited.amount,
                frequency = edited.frequency,
                nextDueDate = edited.dueDate,
                anchorDay = if (sameDueDate && edited.frequency == expense.frequency) expense.anchorDay else edited.anchorDay,
                amountMode = edited.amountMode,
                confirmedAmount = expense.confirmedAmount.takeIf {
                    sameDueDate && edited.amountMode != RecurringAmountMode.FIXED
                },
            ))
        }
    }

    private suspend fun insert(source: FinancialSource) = when (source) {
        is Loan -> dao.insert(LoanEntity(source))
        is CreditCard -> dao.insert(CardEntity(source))
        is RecurringExpense -> dao.insert(RecurringEntity(source))
    }

    override suspend fun markPaid(
        key: SourceKey,
        expectedDueDate: LocalDate,
        date: LocalDate,
        actualAmount: Long?,
        method: PaymentMethod?,
        cardId: Long?,
    ) {
        database.withTransaction {
            val source = find(key) ?: return@withTransaction
            // The due date changes on payment, making a retry of the same occurrence harmless.
            if (source.dueDate != expectedDueDate || !source.canRecordPayment) return@withTransaction
            val paymentMethod: PaymentMethod?
            val paymentCardId: Long?
            if (source is RecurringExpense) {
                paymentMethod = requireNotNull(method) { "A forma de pagamento é obrigatória para recorrências." }
                paymentCardId = validatePaymentCard(paymentMethod, cardId)
            } else {
                paymentMethod = null
                paymentCardId = null
            }
            val payment = if (source is RecurringExpense && source.amountMode != RecurringAmountMode.FIXED) {
                requireNotNull(actualAmount ?: source.confirmedAmount).also { require(it >= 0) }
            } else source.amountDue
            val principalPaid = when (source) {
                is Loan -> {
                    val principal = source.principalPaid()
                    dao.update(LoanEntity(source.copy(
                        remaining = source.remaining - principal,
                        dueDate = YearMonth.from(expectedDueDate).plusMonths(1).onDay(source.dueDay),
                        termMonthsLeft = (source.termMonthsLeft - 1).coerceAtLeast(0),
                    )))
                    principal
                }
                is CreditCard -> {
                    val updated = if (source.closingDay != null) {
                        val firstInvoice = source.invoices.firstOrNull() ?: return@withTransaction
                        check(firstInvoice.month.onDay(source.dueDay) == expectedDueDate)
                        source.withInvoices(source.closingDay, source.dueDay, source.invoices.drop(1))
                    } else {
                        source.copy(
                            balance = source.balance - payment,
                            dueDate = YearMonth.from(expectedDueDate).plusMonths(1).onDay(source.dueDay),
                        )
                    }
                    dao.update(CardEntity(updated))
                    payment
                }
                is RecurringExpense -> {
                    dao.update(RecurringEntity(source.copy(
                        nextDueDate = source.frequency.next(expectedDueDate, source.anchorDay),
                        confirmedAmount = null,
                    )))
                    0L
                }
            }
            dao.insert(PaymentEntity(
                sourceType = key.type, sourceId = key.id, amount = payment,
                date = date, dueDate = expectedDueDate, principalPaid = principalPaid,
                method = paymentMethod, cardId = paymentCardId,
            ))
        }
    }

    override suspend fun confirmRecurringAmount(id: Long, expectedDueDate: LocalDate, amount: Long) {
        require(amount >= 0)
        database.withTransaction {
            val expense = dao.expense(id) ?: return@withTransaction
            check(expense.active && expense.amountMode != RecurringAmountMode.FIXED &&
                expense.nextDueDate == expectedDueDate)
            dao.update(expense.copy(confirmedAmount = amount))
        }
    }

    override suspend fun removeRecurringPayment(paymentId: Long, reopenDueDate: Boolean) {
        database.withTransaction {
            val payment = dao.payment(paymentId) ?: return@withTransaction
            require(payment.sourceType == SourceType.RECURRING)
            val expense = checkNotNull(dao.expense(payment.sourceId))
            val lastPaidDueDate = dao.lastPaidRecurringDueDate(expense.id)
            check(reopenDueDate == expense.toModel().canReopenAfterRemoving(payment.toModel(), lastPaidDueDate))
            if (reopenDueDate) dao.update(expense.copy(nextDueDate = payment.dueDate))
            dao.deletePayment(paymentId)
        }
    }

    override suspend fun setRecurringActive(id: Long, active: Boolean) {
        database.withTransaction {
            val expense = dao.expense(id) ?: return@withTransaction
            if (expense.active == active) return@withTransaction
            var nextDate = expense.nextDueDate
            val today = LocalDate.now()
            if (active) {
                while (nextDate < today) nextDate = expense.frequency.next(nextDate, expense.anchorDay)
            }
            dao.update(expense.copy(
                active = active,
                nextDueDate = nextDate,
                confirmedAmount = expense.confirmedAmount.takeIf { nextDate == expense.nextDueDate },
            ))
        }
    }

    override suspend fun setMuted(key: SourceKey, muted: Boolean) {
        database.withTransaction {
            when (key.type) {
                SourceType.LOAN -> dao.loan(key.id)?.let { dao.update(it.copy(muted = muted)) }
                SourceType.CARD -> dao.card(key.id)?.let { dao.update(it.copy(muted = muted)) }
                SourceType.RECURRING -> dao.expense(key.id)?.let { dao.update(it.copy(muted = muted)) }
            }
        }
    }

    private suspend fun validatePaymentCard(method: PaymentMethod, cardId: Long?): Long? {
        if (!method.requiresCard) return null
        val linkedCardId = requireNotNull(cardId) { "Escolha o cartão usado no pagamento." }
        requireNotNull(dao.card(linkedCardId)) { "O cartão escolhido não existe no portfólio." }
        return linkedCardId
    }

    private suspend fun find(key: SourceKey): FinancialSource? = when (key.type) {
        SourceType.LOAN -> dao.loan(key.id)?.toModel()
        SourceType.CARD -> dao.card(key.id)?.toModel()
        SourceType.RECURRING -> dao.expense(key.id)?.toModel()
    }
}
