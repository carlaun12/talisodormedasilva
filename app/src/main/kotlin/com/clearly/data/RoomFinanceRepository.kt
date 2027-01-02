package com.clearly.data

import androidx.room.withTransaction
import com.clearly.BuildConfig
import com.clearly.domain.CreditCard
import com.clearly.domain.CardInvoice
import com.clearly.domain.FinanceRepository
import com.clearly.domain.FinancialSource
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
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
import com.clearly.domain.invoiceMonth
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
        .createFlow("loans", "cards", "recurring", "payments", "ledger_entries", "ledger_accounts")
        .map { load() }

    override suspend fun load(): Portfolio = database.withTransaction {
        Portfolio(
            loans = dao.loans().map(LoanEntity::toModel),
            cards = dao.cards().map(CardEntity::toModel),
            recurring = dao.recurring().map(RecurringEntity::toModel),
            payments = dao.payments().map(PaymentEntity::toModel),
            entries = dao.ledgerEntries().map(LedgerEntryEntity::toModel),
            accounts = dao.accounts().map(LedgerAccountEntity::toModel),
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
            val paidMonths = paidCardMonths(card.id)
            check(updated.invoices.none { it.month in paidMonths }) {
                "Não é possível reabrir faturas de meses já pagos."
            }
            val minimumInvoices = openCreditInvoiceTotals(current, closingDay, paidMonths)
            val updatedAmounts = updated.invoices.associate { it.month to it.amount }
            minimumInvoices.forEach { (month, minimum) ->
                val amount = updatedAmounts[month] ?: 0L
                check(amount >= minimum) {
                    "A fatura de $month não pode ficar abaixo do total das parcelas em aberto."
                }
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

    override suspend fun addAccount(account: LedgerAccount) {
        val name = normalizedName(account.name)
        validateName(name)?.let { throw IllegalArgumentException(it) }
        database.withTransaction {
            require(dao.accounts().none { it.name.equals(name, ignoreCase = true) }) {
                "Já existe uma conta com esse nome."
            }
            dao.insertAccount(LedgerAccountEntity(name = name, openingBalance = account.openingBalance))
        }
    }

    override suspend fun saveEntry(original: LedgerEntry?, entry: LedgerEntry) {
        database.withTransaction {
            val normalized = validateEntry(entry)
            val stored = if (original == null) {
                require(entry.id == 0L) { "Uma nova transação não deve ter identificador." }
                null
            } else {
                require(entry.id == original.id) { "Transação foi alterada." }
                val current = checkNotNull(dao.ledgerEntry(original.id)) { "Transação não encontrada." }
                check(current.toModel() == original) { "Transação foi alterada." }
                current
            }

            val oldCredit = original?.isCreditExpense() == true
            val newCredit = normalized.isCreditExpense()
            val creditPlanChanged = when {
                oldCredit && newCredit -> original!!.let {
                    it.date != normalized.date || it.amount != normalized.amount ||
                        it.cardId != normalized.cardId || it.installments != normalized.installments
                }
                else -> oldCredit != newCredit
            }

            var firstInvoiceMonth = stored?.firstInvoiceMonth
            when {
                creditPlanChanged -> {
                    if (oldCredit) {
                        reverseCreditInvoices(original!!, stored?.firstInvoiceMonth)
                    }
                    if (newCredit) {
                        val card = requireCreditCard(normalized.cardId)
                        val closingDay = requireUsableClosing(card)
                        val firstMonth = invoiceMonth(normalized.date, closingDay, card.dueDay)
                        applyCreditInvoices(normalized, firstMonth)
                        firstInvoiceMonth = firstMonth
                    } else {
                        firstInvoiceMonth = null
                    }
                }
                newCredit -> {
                    if (firstInvoiceMonth == null) {
                        val card = requireCreditCard(normalized.cardId)
                        val closingDay = requireUsableClosing(card)
                        firstInvoiceMonth = invoiceMonth(normalized.date, closingDay, card.dueDay)
                    }
                }
                else -> firstInvoiceMonth = null
            }

            val entity = LedgerEntryEntity(normalized, firstInvoiceMonth)
            if (stored == null) {
                dao.insertLedgerEntry(entity)
            } else {
                dao.updateLedgerEntry(entity)
            }
        }
    }

    override suspend fun deleteEntry(entry: LedgerEntry) {
        database.withTransaction {
            val stored = checkNotNull(dao.ledgerEntry(entry.id)) { "Transação não encontrada." }
            check(stored.toModel() == entry) { "Transação foi alterada." }
            val model = stored.toModel()
            if (model.isCreditExpense()) {
                reverseCreditInvoices(model, stored.firstInvoiceMonth)
            }
            check(dao.deleteLedgerEntry(entry.id) == 1) { "Transação não encontrada." }
        }
    }

    private suspend fun validateEntry(entry: LedgerEntry): LedgerEntry {
        validateName(entry.description)?.let { throw IllegalArgumentException(it) }
        require(entry.amount > 0) { "Informe um valor positivo." }
        val category = entry.category.trim()
        require(category.isNotEmpty()) { "Escolha ou informe uma categoria." }
        require(category.length <= MaxLedgerCategoryLength) {
            "Informe no máximo $MaxLedgerCategoryLength caracteres."
        }
        val note = entry.note.trim()
        require(note.length <= MaxLedgerNoteLength) {
            "Informe no máximo $MaxLedgerNoteLength caracteres."
        }

        val account = normalizedName(entry.account)
        require(account.isNotEmpty()) { "Escolha a conta da transação." }
        val accountNames = dao.accounts().map { it.name }.toSet()
        require(account in accountNames) { "A conta selecionada não existe." }

        val rawDestination = entry.destination?.trim()?.takeIf { it.isNotEmpty() }
        val destination: String? = if (entry.kind == LedgerKind.TRANSFER) {
            val accountDestination = rawDestination
                ?: throw IllegalArgumentException("Informe a conta de destino da transferência.")
            require(accountDestination in accountNames) { "A conta de destino não existe." }
            require(accountDestination != account) {
                "A conta de destino deve ser diferente da conta de origem."
            }
            accountDestination
        } else {
            require(rawDestination == null) { "Informe conta de destino apenas em transferências." }
            null
        }

        val credit = entry.isCreditExpense()
        if (entry.method == LedgerMethod.CREDIT && !credit) {
            throw IllegalArgumentException("Crédito disponível apenas para despesas.")
        }
        if (credit) {
            requireCreditCard(entry.cardId)
            require(entry.installments in 1..MaxLedgerInstallments) {
                "Informe um número de parcelas entre 1 e $MaxLedgerInstallments."
            }
            require(entry.installments <= entry.amount) {
                "Cada parcela deve ter pelo menos R\$ 0,01. Informe no máximo ${entry.amount} parcelas."
            }
        } else {
            require(entry.cardId == null) { "O cartão só se aplica a compras no crédito." }
            require(entry.installments == 1) { "O parcelamento só se aplica a compras no crédito." }
        }

        return entry.copy(
            description = normalizedName(entry.description),
            category = category,
            note = note,
            account = account,
            destination = destination,
        )
    }

    private suspend fun requireCreditCard(cardId: Long?): CreditCard {
        val id = requireNotNull(cardId) { "Escolha o cartão da compra." }
        val card = checkNotNull(dao.card(id)?.toModel()) { "O cartão escolhido não existe no portfólio." }
        requireUsableClosing(card)
        return card
    }

    private fun requireUsableClosing(card: CreditCard): Int {
        val closingDay = card.closingDay
            ?: throw IllegalArgumentException("O cartão selecionado não tem um dia de fechamento válido.")
        require(closingDay in 1..31 && card.dueDay in 1..31) {
            "O cartão selecionado não tem um dia de fechamento válido."
        }
        return closingDay
    }

    private suspend fun paidCardMonths(cardId: Long): Set<YearMonth> = dao.payments()
        .asSequence()
        .filter { it.sourceType == SourceType.CARD && it.sourceId == cardId }
        .map { YearMonth.from(it.dueDate) }
        .toSet()

    private suspend fun openCreditInvoiceTotals(
        card: CreditCard,
        fallbackClosingDay: Int,
        paidMonths: Set<YearMonth>,
    ): Map<YearMonth, Long> {
        val closingDay = card.closingDay ?: fallbackClosingDay
        val totals = mutableMapOf<YearMonth, Long>()
        for (stored in dao.ledgerEntries()) {
            val entry = stored.toModel()
            if (!entry.isCreditExpense() || entry.cardId != card.id) continue
            val firstMonth = stored.firstInvoiceMonth
                ?: invoiceMonth(entry.date, closingDay, card.dueDay)
            for (installment in creditInstallments(entry, firstMonth)) {
                if (installment.month in paidMonths) continue
                totals[installment.month] = Math.addExact(
                    totals[installment.month] ?: 0L,
                    installment.amount,
                )
            }
        }
        return totals
    }

    private suspend fun applyCreditInvoices(entry: LedgerEntry, firstInvoiceMonth: YearMonth) {
        val card = checkNotNull(dao.card(requireNotNull(entry.cardId))?.toModel()) {
            "O cartão da compra não existe no portfólio."
        }
        val closingDay = requireUsableClosing(card)
        val plan = creditInstallments(entry, firstInvoiceMonth)
        val paidMonths = paidCardMonths(card.id)
        val blocked = plan.firstOrNull { it.month in paidMonths }
        check(blocked == null) {
            "Não é possível incluir parcelas em uma fatura já paga (${blocked?.month})."
        }
        val invoices = card.invoices.associate { it.month to it.amount }.toMutableMap()
        plan.forEach { installment ->
            invoices[installment.month] = Math.addExact(invoices[installment.month] ?: 0L, installment.amount)
        }
        val updated = card.withInvoices(
            closingDay,
            card.dueDay,
            invoices.map { CardInvoice(it.key, it.value) },
        )
        if (updated != card) dao.update(CardEntity(updated))
    }

    private suspend fun reverseCreditInvoices(entry: LedgerEntry, firstInvoiceMonth: YearMonth?) {
        val card = checkNotNull(dao.card(requireNotNull(entry.cardId))?.toModel()) {
            "O cartão da compra não existe no portfólio."
        }
        val closingDay = requireUsableClosing(card)
        val firstMonth = firstInvoiceMonth ?: invoiceMonth(entry.date, closingDay, card.dueDay)
        val plan = creditInstallments(entry, firstMonth)
        val paidMonths = paidCardMonths(card.id)
        val invoices = card.invoices.associate { it.month to it.amount }.toMutableMap()
        var changed = false
        plan.forEach { installment ->
            if (installment.month in paidMonths) return@forEach
            val current = checkNotNull(invoices[installment.month]) {
                "A fatura de ${installment.month} está ausente e não contém a parcela em aberto desta compra."
            }
            check(current >= installment.amount) {
                "A fatura de ${installment.month} foi alterada e não contém o valor desta compra."
            }
            val remaining = current - installment.amount
            if (remaining == 0L) invoices.remove(installment.month) else invoices[installment.month] = remaining
            changed = true
        }
        if (!changed) return
        val updated = card.withInvoices(
            closingDay,
            card.dueDay,
            invoices.map { CardInvoice(it.key, it.value) },
        )
        if (updated != card) dao.update(CardEntity(updated))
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
