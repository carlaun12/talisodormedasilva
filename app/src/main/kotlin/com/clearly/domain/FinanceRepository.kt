package com.clearly.domain

import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun observe(): Flow<Portfolio>
    suspend fun load(): Portfolio
    suspend fun seedIfNeeded()
    suspend fun add(source: FinancialSource)
    suspend fun renameLoan(id: Long, name: String)
    suspend fun deleteLoan(expected: Loan, expectedPaymentCount: Int)
    suspend fun setBank(key: SourceKey, bank: String)
    suspend fun updateCardInvoices(card: CreditCard, closingDay: Int, dueDay: Int, invoices: List<CardInvoice>)
    suspend fun updateRecurring(original: RecurringExpense, edited: RecurringExpense)
    suspend fun markPaid(
        key: SourceKey,
        expectedDueDate: LocalDate,
        date: LocalDate,
        actualAmount: Long? = null,
        method: PaymentMethod? = null,
        cardId: Long? = null,
    )
    suspend fun removeRecurringPayment(paymentId: Long, reopenDueDate: Boolean)
    suspend fun confirmRecurringAmount(id: Long, expectedDueDate: LocalDate, amount: Long)
    suspend fun setRecurringActive(id: Long, active: Boolean)
    suspend fun setMuted(key: SourceKey, muted: Boolean)
    suspend fun addAccount(account: LedgerAccount)
    suspend fun saveEntry(original: LedgerEntry?, entry: LedgerEntry)
    suspend fun deleteEntry(entry: LedgerEntry)
}

class MarkPaid @Inject constructor(private val repository: FinanceRepository) {
    suspend operator fun invoke(
        key: SourceKey,
        dueDate: LocalDate,
        date: LocalDate,
        actualAmount: Long? = null,
        method: PaymentMethod? = null,
        cardId: Long? = null,
    ) = repository.markPaid(key, dueDate, date, actualAmount, method, cardId)
}

class ToggleRecurring @Inject constructor(private val repository: FinanceRepository) {
    suspend operator fun invoke(id: Long, active: Boolean) = repository.setRecurringActive(id, active)
}
