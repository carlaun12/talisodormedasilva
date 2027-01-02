package com.clearly.ui.screens

import com.clearly.domain.AmountStatus
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.SourceKey
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.weekAround
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

internal data class HomeMonthCommitments(
    val month: YearMonth,
    val upcoming: List<UpcomingPayment>,
    val pendingExpenses: List<LedgerEntry>,
    val total: Long,
    val hasPendingAmount: Boolean,
    val hasEstimatedAmount: Boolean,
)

/**
 * Manual expenses that are still owed. Credit purchases are excluded because they belong to the
 * card invoice schedule, and transfers never change consolidated net worth.
 */
internal fun isPendingManualExpense(entry: LedgerEntry): Boolean =
    entry.kind == LedgerKind.EXPENSE &&
        !entry.settled &&
        entry.method != LedgerMethod.CREDIT

internal fun homeMonthCommitments(
    portfolio: Portfolio,
    today: LocalDate,
    upcomingBetween: (Portfolio, LocalDate, LocalDate, Boolean) -> List<UpcomingPayment>,
): HomeMonthCommitments {
    val month = YearMonth.from(today)
    val monthStart = month.atDay(1)
    val monthEnd = month.atEndOfMonth()
    val upcoming = upcomingBetween(portfolio, monthStart, monthEnd, true)
        .filter { YearMonth.from(it.date) == month }
    val pendingExpenses = portfolio.entries
        .filter(::isPendingManualExpense)
        .filter { YearMonth.from(it.date) == month }
        .sortedWith(compareBy<LedgerEntry> { it.date }.thenBy { it.id }.thenBy { it.description })
    return HomeMonthCommitments(
        month = month,
        upcoming = upcoming,
        pendingExpenses = pendingExpenses,
        total = upcoming.sumOf(UpcomingPayment::amount) + pendingExpenses.sumOf(LedgerEntry::amount),
        hasPendingAmount = upcoming.any { it.amountStatus == AmountStatus.PENDING },
        hasEstimatedAmount = upcoming.any { it.amountStatus == AmountStatus.ESTIMATED },
    )
}

internal enum class HomeBalanceStatus {
    AVAILABLE,
    ZERO_FREE,
    OVERCOMMITTED,
    ZERO_BALANCE,
    NEGATIVE_BALANCE,
}

internal data class HomeBalanceSnapshot(
    val consolidatedBalance: Long,
    val committed: Long,
    val free: Long,
    val committedFraction: Float,
    val freeFraction: Float,
    val committedPercent: Int?,
    val freePercent: Int?,
    val status: HomeBalanceStatus,
)

internal fun homeBalanceSnapshot(
    consolidatedBalance: Long,
    commitmentsTotal: Long,
): HomeBalanceSnapshot {
    val committed = commitmentsTotal.coerceAtLeast(0L)
    val free = consolidatedBalance - committed
    val positiveBalance = consolidatedBalance > 0L
    val committedFraction = if (positiveBalance) {
        (committed.toDouble() / consolidatedBalance.toDouble()).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val freeFraction = if (positiveBalance) {
        (1f - committedFraction).coerceAtLeast(0f)
    } else {
        0f
    }
    val percentagesApplicable = positiveBalance && free >= 0L
    val committedPercent = if (percentagesApplicable) {
        ((committed.toDouble() / consolidatedBalance.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    } else {
        null
    }
    val freePercent = committedPercent?.let { (100 - it).coerceIn(0, 100) }
    val status = when {
        consolidatedBalance < 0L -> HomeBalanceStatus.NEGATIVE_BALANCE
        consolidatedBalance == 0L -> HomeBalanceStatus.ZERO_BALANCE
        free < 0L -> HomeBalanceStatus.OVERCOMMITTED
        free == 0L && committed > 0L -> HomeBalanceStatus.ZERO_FREE
        else -> HomeBalanceStatus.AVAILABLE
    }
    return HomeBalanceSnapshot(
        consolidatedBalance = consolidatedBalance,
        committed = committed,
        free = free,
        committedFraction = committedFraction,
        freeFraction = freeFraction,
        committedPercent = committedPercent,
        freePercent = freePercent,
        status = status,
    )
}

internal sealed interface HomeAgendaTarget {
    data class Source(val key: SourceKey) : HomeAgendaTarget
    data class Entry(val entry: LedgerEntry) : HomeAgendaTarget
}

internal data class HomeAgendaItem(
    val key: String,
    val date: LocalDate,
    val title: String,
    val amount: Long,
    val amountStatus: AmountStatus,
    val target: HomeAgendaTarget,
)

internal fun homeWeekAgenda(
    portfolio: Portfolio,
    selectedDate: LocalDate,
    upcomingBetween: (Portfolio, LocalDate, LocalDate, Boolean) -> List<UpcomingPayment>,
): List<HomeAgendaItem> {
    val week = weekAround(selectedDate)
    val weekStart = week.first()
    val weekEnd = week.last()
    val upcomingItems = upcomingBetween(portfolio, weekStart, weekEnd, true)
        .filter { !it.date.isBefore(weekStart) && !it.date.isAfter(weekEnd) }
        .map { payment ->
            HomeAgendaItem(
                key = "source-${payment.source.type.name}-${payment.source.id}-${payment.date}",
                date = payment.date,
                title = payment.name,
                amount = payment.amount,
                amountStatus = payment.amountStatus,
                target = HomeAgendaTarget.Source(payment.source),
            )
        }
    val pendingItems = portfolio.entries
        .asSequence()
        .filter(::isPendingManualExpense)
        .filter { !it.date.isBefore(weekStart) && !it.date.isAfter(weekEnd) }
        .map { entry ->
            HomeAgendaItem(
                key = "entry-${entry.id}",
                date = entry.date,
                title = entry.description,
                amount = entry.amount,
                amountStatus = AmountStatus.CONFIRMED,
                target = HomeAgendaTarget.Entry(entry),
            )
        }
        .toList()
    return (upcomingItems + pendingItems)
        .sortedWith(compareBy<HomeAgendaItem> { it.date }.thenBy { it.title }.thenBy { it.key })
}

internal fun homeAgendaMarkedDates(items: List<HomeAgendaItem>): Set<LocalDate> =
    items.mapTo(LinkedHashSet()) { it.date }

internal fun homeAgendaFromSelected(
    items: List<HomeAgendaItem>,
    selectedDate: LocalDate,
): List<HomeAgendaItem> = items.filter { !it.date.isBefore(selectedDate) }

internal fun homeWeekSelection(
    selectedDate: LocalDate,
    today: LocalDate,
    weekStep: Int,
): LocalDate {
    val targetWeekStart = weekAround(selectedDate).first().plusWeeks(weekStep.toLong())
    val currentWeekStart = weekAround(today).first()
    return if (targetWeekStart == currentWeekStart) today else targetWeekStart
}

private val HomeWeekdayLabels = listOf("seg", "ter", "qua", "qui", "sex", "sáb", "dom")

internal fun homeWeekdayLabel(date: LocalDate): String =
    HomeWeekdayLabels[date.dayOfWeek.value - 1]
