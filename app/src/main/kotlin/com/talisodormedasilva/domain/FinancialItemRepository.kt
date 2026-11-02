package com.talisodormedasilva.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

interface FinancialItemRepository {
    suspend fun add(item: FinancialItem)
    fun observeMonth(month: YearMonth): Flow<List<FinancialItem>>
    fun observeUpcoming(fromDate: LocalDate): Flow<List<FinancialItem>>
}
