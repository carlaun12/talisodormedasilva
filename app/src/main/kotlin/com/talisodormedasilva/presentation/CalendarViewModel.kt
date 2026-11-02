package com.talisodormedasilva.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.talisodormedasilva.domain.FinancialItem
import com.talisodormedasilva.domain.FinancialDirection
import com.talisodormedasilva.domain.FinancialItemRepository
import com.talisodormedasilva.domain.groupItemsByDate
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CalendarViewModel(
    private val repository: FinancialItemRepository,
    private val savedState: SavedStateHandle,
    initialDate: LocalDate = LocalDate.now(),
) : ViewModel() {
    private val restoredDate = savedState.get<String>("selectedDate")?.let(LocalDate::parse) ?: initialDate
    private val restoredIsAdding = savedState[KEY_IS_ADDING] ?: false
    private val restoredIsDayItemsOpen = (savedState[KEY_IS_DAY_ITEMS_OPEN] ?: false) && !restoredIsAdding
    private val mutableState = MutableStateFlow(
        CalendarState(
            month = YearMonth.from(restoredDate),
            selectedDate = restoredDate,
            isAdding = restoredIsAdding,
            isDayItemsOpen = restoredIsDayItemsOpen,
        ),
    )
    val state = mutableState.asStateFlow()
    private var observation: Job? = null
    private var upcomingObservation: Job? = null
    private var upcomingFromDate = LocalDate.now()

    init {
        observeMonth()
        observeUpcoming()
        scheduleUpcomingDateRefresh()
    }

    fun selectDate(date: LocalDate) {
        if (state.value.isSaving || YearMonth.from(date) != state.value.month) return
        savedState["selectedDate"] = date.toString()
        saveSheetVisibility(isDayItemsOpen = true, isAdding = false)
        mutableState.update { it.copy(selectedDate = date, isDayItemsOpen = true, isAdding = false) }
    }

    fun openUpcomingDate(date: LocalDate) {
        if (state.value.isSaving) return
        if (YearMonth.from(date) == state.value.month) {
            selectDate(date)
            return
        }
        savedState["selectedDate"] = date.toString()
        saveSheetVisibility(isDayItemsOpen = true, isAdding = false)
        mutableState.update {
            it.copy(
                month = YearMonth.from(date),
                selectedDate = date,
                itemsByDate = emptyMap(),
                isLoading = true,
                loadError = null,
                isDayItemsOpen = true,
                isAdding = false,
            )
        }
        observeMonth()
    }

    fun closeDayItems() {
        saveSheetVisibility(isDayItemsOpen = false, isAdding = false)
        mutableState.update { it.copy(isDayItemsOpen = false, isAdding = false) }
    }

    fun openAddItem() {
        if (state.value.isSaving) return
        saveSheetVisibility(isDayItemsOpen = false, isAdding = true)
        mutableState.update { it.copy(isAdding = true, isDayItemsOpen = false, saveError = false) }
    }

    fun closeAddItem() {
        if (state.value.isSaving) return
        saveSheetVisibility(isDayItemsOpen = true, isAdding = false)
        mutableState.update { it.copy(isAdding = false, isDayItemsOpen = true, saveError = false) }
    }

    fun addItem(label: String, direction: FinancialDirection, amountCents: Long, date: LocalDate) {
        if (state.value.isSaving || label.trim().isEmpty() || label.trim().length > 90 || amountCents <= 0) return
        mutableState.update { it.copy(isSaving = true, saveError = false) }
        viewModelScope.launch {
            try {
                repository.add(FinancialItem(0, date, label.trim(), direction, amountCents))
                savedState["selectedDate"] = date.toString()
                saveSheetVisibility(isDayItemsOpen = true, isAdding = false)
                val monthChanged = YearMonth.from(date) != state.value.month
                mutableState.update {
                    if (monthChanged) CalendarState(YearMonth.from(date), date, isDayItemsOpen = true)
                    else it.copy(selectedDate = date, isAdding = false, isSaving = false, saveError = false, isDayItemsOpen = true)
                }
                if (monthChanged) observeMonth()
                observeUpcoming()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(isSaving = false, saveError = true) }
            }
        }
    }

    fun previousMonth() = moveMonth(-1)
    fun nextMonth() = moveMonth(1)

    private fun moveMonth(offset: Long) {
        if (state.value.isSaving) return
        val month = state.value.month.plusMonths(offset)
        val date = month.atDay(minOf(state.value.selectedDate.dayOfMonth, month.lengthOfMonth()))
        savedState["selectedDate"] = date.toString()
        saveSheetVisibility(isDayItemsOpen = false, isAdding = false)
        mutableState.update {
            it.copy(
                month = month,
                selectedDate = date,
                itemsByDate = emptyMap(),
                isLoading = true,
                loadError = null,
                isDayItemsOpen = false,
                isAdding = false,
            )
        }
        observeMonth()
    }

    private fun observeMonth() {
        observation?.cancel()
        val month = state.value.month
        observation = viewModelScope.launch {
            repository.observeMonth(month)
                .catch { failure -> mutableState.update { it.copy(isLoading = false, loadError = failure) } }
                .collect { items ->
                    mutableState.update {
                        it.copy(itemsByDate = groupItemsByDate(items, month), isLoading = false, loadError = null)
                    }
                }
        }
    }

    private fun observeUpcoming() {
        upcomingObservation?.cancel()
        mutableState.update { it.copy(isUpcomingLoading = true, upcomingLoadError = null) }
        val fromDate = LocalDate.now()
        upcomingFromDate = fromDate
        upcomingObservation = viewModelScope.launch {
            repository.observeUpcoming(fromDate)
                .catch { failure ->
                    mutableState.update { it.copy(isUpcomingLoading = false, upcomingLoadError = failure) }
                }
                .collect { items ->
                    mutableState.update {
                        it.copy(upcomingItems = items.sortedWith(compareBy({ item -> item.date }, { item -> item.id })),
                            isUpcomingLoading = false, upcomingLoadError = null)
                    }
                }
        }
    }

    private fun scheduleUpcomingDateRefresh() {
        viewModelScope.launch {
            while (isActive) {
                val now = LocalDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
                val millisUntilMidnight = Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1L)
                delay(millisUntilMidnight)
                val today = LocalDate.now()
                if (today != upcomingFromDate) observeUpcoming()
            }
        }
    }

    private fun saveSheetVisibility(isDayItemsOpen: Boolean, isAdding: Boolean) {
        savedState[KEY_IS_DAY_ITEMS_OPEN] = isDayItemsOpen
        savedState[KEY_IS_ADDING] = isAdding
    }

    private companion object {
        const val KEY_IS_DAY_ITEMS_OPEN = "isDayItemsOpen"
        const val KEY_IS_ADDING = "isAdding"
    }
}
