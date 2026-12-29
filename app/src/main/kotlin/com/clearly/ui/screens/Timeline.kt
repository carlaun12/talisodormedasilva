package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clearly.domain.FinancialSource
import com.clearly.domain.Portfolio
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.MonthlyProgress
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.DebtFreeCountdownCard
import com.clearly.ui.components.FilterChips
import com.clearly.ui.components.MonthCalendarCard
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistacheSectionTitle
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.TimelineItem
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.components.shortLabel
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.monthYearLabel
import com.clearly.ui.selectionForMonth
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TimelineScreen(
    data: PortfolioContent.Ready,
    debtFree: String,
    onOpen: (FinancialSource) -> Unit,
    onPlan: () -> Unit,
    onPay: (FinancialSource) -> Unit,
    monthProgress: (Portfolio, YearMonth) -> MonthlyProgress,
    upcomingBetween: (Portfolio, LocalDate, LocalDate, Boolean) -> List<UpcomingPayment>,
) {
    val palette = pistachePalette()
    var selectedEpoch by rememberSaveable { mutableStateOf(data.today.toEpochDay()) }
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.from(data.today).toString()) }
    var filterByDay by rememberSaveable { mutableStateOf(false) }
    var lookup by rememberSaveable { mutableStateOf<SourceType?>(null) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpoch)
    val shownMonth = runCatching { YearMonth.parse(monthKey) }
        .getOrDefault(YearMonth.from(selectedDate))
    val monthPayments = remember(data.portfolio, shownMonth, data.today) {
        upcomingBetween(data.portfolio, shownMonth.atDay(1), shownMonth.atEndOfMonth(), true)
            .filter { YearMonth.from(it.date) == shownMonth }
    }
    val markedDates = remember(monthPayments) { monthPayments.map { it.date }.toSet() }
    val progress = remember(data.portfolio, shownMonth, data.today) {
        monthProgress(data.portfolio, shownMonth)
    }
    val sources = remember(data.portfolio) { data.portfolio.sources.associateBy { it.key } }
    val payments = monthPayments.filter { item ->
        (lookup == null || item.source.type == lookup) && (!filterByDay || item.date == selectedDate)
    }

    fun selectDate(date: LocalDate) {
        selectedEpoch = date.toEpochDay()
        monthKey = YearMonth.from(date).toString()
        filterByDay = true
    }

    fun changeMonth(month: YearMonth) {
        selectedEpoch = selectionForMonth(selectedDate, month).toEpochDay()
        monthKey = month.toString()
    }

    PistacheHost {
        ScreenColumn(bottomPadding = 96.dp) {
            MonthCalendarCard(
                month = shownMonth,
                selectedDate = selectedDate,
                markedDates = markedDates,
                progress = progress,
                onMonthChange = ::changeMonth,
                onDateSelect = ::selectDate,
                expanded = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChips(lookup, { lookup = it })
                    if (filterByDay) {
                        PistacheTextButton(
                            text = "Mostrar todas as datas",
                            onClick = { filterByDay = false },
                        )
                    }
                }
            }
            PistacheSectionTitle(
                if (filterByDay) selectedDate.shortLabel() else "Pagamentos de ${monthYearLabel(shownMonth)}",
            )
            if (payments.isEmpty()) {
                ContentMessage(
                    title = "Nenhum pagamento previsto",
                    description = "Escolha outra data ou outro filtro para ver os próximos pagamentos.",
                    icon = ClearlyIcon.CALENDAR_MONTH,
                )
            } else {
                Column {
                    payments.groupBy { it.date }.forEach { (date, items) ->
                        TimelineItem(
                            date = date,
                            payments = items,
                            onOpen = { payment ->
                                sources[payment.source]?.takeUnless { isCardManagementBlocked(it) }?.let(onOpen)
                            },
                            onPay = { payment ->
                                sources[payment.source]?.takeUnless { isCardManagementBlocked(it) }?.let(onPay)
                            },
                            canOpen = { payment ->
                                !isCardManagementBlocked(payment.source.type) && sources.containsKey(payment.source)
                            },
                            canPay = { payment ->
                                !isCardManagementBlocked(payment.source.type) &&
                                    sources[payment.source]?.dueDate == payment.date
                            },
                            today = data.today,
                            sources = sources,
                        )
                    }
                }
            }
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                DebtFreeCountdownCard(
                    remaining = debtFree,
                    onOpen = onPlan,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
        }
    }
}
