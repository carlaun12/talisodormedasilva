package com.clearly.domain

import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

interface FinanceRepository {
    fun observe(): Flow<Portfolio>
    suspend fun load(): Portfolio
    suspend fun seedIfNeeded()
    suspend fun add(source: FinancialSource)
    suspend fun markPaid(key: SourceKey, expectedDueDate: LocalDate, date: LocalDate)
    suspend fun setRecurringActive(id: Long, active: Boolean)
    suspend fun setMuted(key: SourceKey, muted: Boolean)
}

class MarkPaid @Inject constructor(private val repository: FinanceRepository) {
    suspend operator fun invoke(key: SourceKey, dueDate: LocalDate, date: LocalDate) =
        repository.markPaid(key, dueDate, date)
}

class ToggleRecurring @Inject constructor(private val repository: FinanceRepository) {
    suspend operator fun invoke(id: Long, active: Boolean) = repository.setRecurringActive(id, active)
}
