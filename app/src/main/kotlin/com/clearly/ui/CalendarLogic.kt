package com.clearly.ui

import com.clearly.ui.components.BrazilianLocale
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

val CalendarWeekdayInitials = listOf("S", "T", "Q", "Q", "S", "S", "D")

private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", BrazilianLocale)
private val shortMonthFormatter = DateTimeFormatter.ofPattern("MMM", BrazilianLocale)
private val dateDescriptionFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", BrazilianLocale)

fun monthYearLabel(month: YearMonth): String =
    month.format(monthYearFormatter).replaceFirstChar { it.uppercaseChar() }

fun shortMonthLabel(date: LocalDate): String =
    date.format(shortMonthFormatter).removeSuffix(".").lowercase(BrazilianLocale)

fun dateDescription(date: LocalDate): String = date.format(dateDescriptionFormatter)

fun weekAround(date: LocalDate): List<LocalDate> {
    val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..6L).map { monday.plusDays(it) }
}

fun monthCalendarWeeks(month: YearMonth): List<List<LocalDate>> {
    val firstWeek = weekAround(month.atDay(1))
    val lastDay = month.atEndOfMonth()
    val weeks = mutableListOf(firstWeek)
    while (weeks.last().last() < lastDay) {
        weeks += weeks.last().map { it.plusWeeks(1) }
    }
    return weeks
}

fun selectionForMonth(selected: LocalDate, month: YearMonth): LocalDate =
    month.atDay(selected.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
