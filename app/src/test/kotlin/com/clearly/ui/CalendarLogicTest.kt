package com.clearly.ui

import com.clearly.ui.theme.ClearlyThemeMode
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarLogicTest {
    @Test
    fun formatsMonthYearInPortugueseWithCapitalizedMonth() {
        assertEquals("Janeiro 2027", monthYearLabel(YearMonth.of(2027, 1)))
        assertEquals("Fevereiro 2027", monthYearLabel(YearMonth.of(2027, 2)))
    }

    @Test
    fun weekAroundStartsOnMondayAndHasSevenDays() {
        val week = weekAround(LocalDate.of(2027, 1, 21))

        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2027, 1, 18), week.first())
        assertEquals(LocalDate.of(2027, 1, 24), week.last())
    }

    @Test
    fun monthCalendarWeeksCoverWholeMonthInMondayFirstWeeks() {
        val weeks = monthCalendarWeeks(YearMonth.of(2027, 1))

        assertEquals(5, weeks.size)
        assertEquals(LocalDate.of(2026, 12, 28), weeks.first().first())
        assertEquals(LocalDate.of(2027, 1, 31), weeks.last().last())
        assertEquals((1..31).map { LocalDate.of(2027, 1, it) },
            weeks.flatten().filter { it.monthValue == 1 && it.year == 2027 })
        assertEquals(setOf(7), weeks.map { it.size }.toSet())
    }

    @Test
    fun selectionForMonthClampsDayToTargetMonthLength() {
        val selected = LocalDate.of(2027, 1, 31)

        assertEquals(LocalDate.of(2027, 2, 28), selectionForMonth(selected, YearMonth.of(2027, 2)))
        assertEquals(LocalDate.of(2028, 2, 29), selectionForMonth(LocalDate.of(2028, 1, 31), YearMonth.of(2028, 2)))
        assertEquals(LocalDate.of(2027, 3, 31), selectionForMonth(selected, YearMonth.of(2027, 3)))
    }

    @Test
    fun shortMonthAndDateDescriptionUseBrazilianPortuguese() {
        val date = LocalDate.of(2027, 1, 5)

        assertEquals("jan", shortMonthLabel(date))
        assertEquals("5 de janeiro de 2027", dateDescription(date))
    }

    @Test
    fun defaultThemeStateIsLight() {
        assertEquals(ClearlyThemeMode.LIGHT, ClearlyUiState().theme)
    }
}
