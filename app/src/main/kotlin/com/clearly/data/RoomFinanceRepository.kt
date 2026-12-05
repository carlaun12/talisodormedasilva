package com.clearly.data

import androidx.room.withTransaction
import com.clearly.BuildConfig
import com.clearly.domain.CreditCard
import com.clearly.domain.FinanceRepository
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.onDay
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
            is Loan -> source.copy(trackedSince = today)
            is CreditCard -> source.copy(trackedSince = today)
            is RecurringExpense -> source
        })
    }

    private suspend fun insert(source: FinancialSource) = when (source) {
        is Loan -> dao.insert(LoanEntity(source))
        is CreditCard -> dao.insert(CardEntity(source))
        is RecurringExpense -> dao.insert(RecurringEntity(source))
    }

    override suspend fun markPaid(key: SourceKey, expectedDueDate: LocalDate, date: LocalDate) {
        database.withTransaction {
            val source = find(key) ?: return@withTransaction
            // The due date changes on payment, making a retry of the same occurrence harmless.
            if (source.dueDate != expectedDueDate || source.amountDue <= 0) return@withTransaction
            val payment = source.amountDue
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
                    dao.update(CardEntity(source.copy(
                        balance = source.balance - payment,
                        dueDate = YearMonth.from(expectedDueDate).plusMonths(1).onDay(source.dueDay),
                    )))
                    payment
                }
                is RecurringExpense -> {
                    dao.update(RecurringEntity(source.copy(
                        nextDueDate = source.frequency.next(expectedDueDate, source.anchorDay),
                    )))
                    0L
                }
            }
            dao.insert(PaymentEntity(
                sourceType = key.type, sourceId = key.id, amount = payment,
                date = date, dueDate = expectedDueDate, principalPaid = principalPaid,
            ))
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
            dao.update(expense.copy(active = active, nextDueDate = nextDate))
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

    private suspend fun find(key: SourceKey): FinancialSource? = when (key.type) {
        SourceType.LOAN -> dao.loan(key.id)?.toModel()
        SourceType.CARD -> dao.card(key.id)?.toModel()
        SourceType.RECURRING -> dao.expense(key.id)?.toModel()
    }
}
