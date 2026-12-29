package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.MonthlyProgress
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.LoanCategoryCard
import com.clearly.ui.components.LoansSummaryPanel
import com.clearly.ui.components.MonthCalendarCard
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistacheSectionTitle
import com.clearly.ui.components.RecurringGroupCard
import com.clearly.ui.components.RecurringSummaryPanel
import com.clearly.ui.components.StackedCardsWallet
import com.clearly.ui.components.buildRecurringOverview
import com.clearly.ui.components.SummaryHeroCard
import com.clearly.ui.components.TimelineItem
import com.clearly.ui.components.isCompactLoanLayout
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.selectionForMonth
import com.clearly.ui.weekAround
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun OverviewScreen(
    data: PortfolioContent.Ready,
    onOpen: (FinancialSource) -> Unit,
    onTimeline: () -> Unit,
    onAdd: () -> Unit,
    monthProgress: (Portfolio, YearMonth) -> MonthlyProgress,
    upcomingBetween: (Portfolio, LocalDate, LocalDate, Boolean) -> List<UpcomingPayment>,
) {
    val today = data.today
    var selectedEpoch by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpoch)
    val displayedMonth = runCatching { YearMonth.parse(monthKey) }
        .getOrDefault(YearMonth.from(selectedDate))
    val progress = remember(data.portfolio, displayedMonth, today) {
        monthProgress(data.portfolio, displayedMonth)
    }
    val weekStart = remember(selectedEpoch) { weekAround(selectedDate).first() }
    val weekEnd = remember(selectedEpoch) { weekAround(selectedDate).last() }
    val markedDates = remember(data.portfolio, weekStart, weekEnd, today) {
        upcomingBetween(data.portfolio, weekStart, weekEnd, true)
            .filter { !it.date.isBefore(weekStart) && !it.date.isAfter(weekEnd) }
            .map { it.date }
            .toSet()
    }
    val upcoming = remember(data.portfolio, selectedEpoch, today) {
        if (selectedDate == today) {
            data.timeline
        } else {
            upcomingBetween(data.portfolio, selectedDate, selectedDate.plusDays(90), false)
        }
    }
    val selectDate: (LocalDate) -> Unit = { date ->
        selectedEpoch = date.toEpochDay()
        monthKey = YearMonth.from(date).toString()
    }
    val changeMonth: (YearMonth) -> Unit = { month ->
        selectedEpoch = selectionForMonth(selectedDate, month).toEpochDay()
        monthKey = month.toString()
    }

    PistacheHost {
        ScreenColumn(bottomPadding = 96.dp) {
            SummaryHeroCard(
                numbers = data.hero,
                modifier = Modifier.fillMaxWidth(),
            )
            MonthCalendarCard(
                month = displayedMonth,
                selectedDate = selectedDate,
                markedDates = markedDates,
                progress = progress,
                onMonthChange = changeMonth,
                onDateSelect = selectDate,
                onMonthTitleClick = onTimeline,
                modifier = Modifier.fillMaxWidth(),
            )
            UpcomingDueSection(
                data = data,
                upcoming = upcoming,
                onOpen = onOpen,
                onAdd = onAdd,
            )
        }
    }
}

@Composable
fun CategoryScreen(
    type: SourceType,
    data: PortfolioContent.Ready,
    utilization: (CreditCard) -> Double,
    onOpen: (FinancialSource) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
    onEditInvoices: (CreditCard) -> Unit = {},
    onAdd: () -> Unit,
) {
    val hasLoansFooter = type == SourceType.LOAN && data.portfolio.loans.isNotEmpty()
    val hasPinnedFooter = hasLoansFooter || type == SourceType.RECURRING
    val bottomPadding = when {
        type == SourceType.RECURRING -> 8.dp
        hasPinnedFooter -> 20.dp
        else -> 96.dp
    }
    PistacheHost {
        ScreenColumn(bottomPadding = bottomPadding) {
            if (isCardManagementBlocked(type)) {
                CardsUnavailableNotice()
            } else if (data.portfolio.sources.none { it.key.type == type }) {
                EmptyCategory(type, onAdd)
            } else when (type) {
                SourceType.LOAN -> LoansCategoryContent(data.portfolio.loans, onOpen)
                SourceType.CARD -> StackedCardsWallet(
                    cards = data.portfolio.cards,
                    utilization = utilization,
                    onOpen = onOpen,
                    onEditInvoices = onEditInvoices,
                )
                SourceType.RECURRING -> RecurringCategoryContent(data, onOpen, onToggle)
            }
        }
    }
}

@Composable
private fun UpcomingDueSection(
    data: PortfolioContent.Ready,
    upcoming: List<UpcomingPayment>,
    onOpen: (FinancialSource) -> Unit,
    onAdd: () -> Unit,
) {
    val palette = pistachePalette()
    val shown = upcoming.take(3)
    val sources = remember(data.portfolio) { data.portfolio.sources.associateBy { it.key } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Próximos vencimentos",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = palette.onSurface,
        )
        if (shown.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Nenhum vencimento próximo",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Text(
                    "Seus próximos pagamentos aparecerão aqui quando houver algo em aberto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
                TextButton(
                    onClick = onAdd,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                ) {
                    Text(
                        "Adicionar item",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                shown.groupBy { it.date }.forEach { (date, items) ->
                    TimelineItem(
                        date = date,
                        payments = items,
                        onOpen = { payment ->
                            sources[payment.source]?.takeUnless { isCardManagementBlocked(it) }?.let(onOpen)
                        },
                        onPay = {},
                        canPay = { false },
                        canOpen = { payment ->
                            !isCardManagementBlocked(payment.source.type) && sources.containsKey(payment.source)
                        },
                        today = data.today,
                        sources = sources,
                    )
                }
            }
        }
    }
}

@Composable
private fun LoansCategoryContent(
    loans: List<Loan>,
    onOpen: (FinancialSource) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = isCompactLoanLayout(maxWidth, LocalDensity.current.fontScale)
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 20.dp),
        ) {
            LoansSummaryPanel(loans, Modifier.fillMaxWidth())
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
                PistacheSectionTitle("Meus empréstimos")
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                ) {
                    loans.forEach { loan ->
                        LoanCategoryCard(loan, { onOpen(loan) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
internal fun LoansPlanButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = ClearlyColors.Pistachio,
            contentColor = ClearlyColors.PistachioInk,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            "Plano de quitação →",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RecurringCategoryContent(
    data: PortfolioContent.Ready,
    onOpen: (RecurringExpense) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
) {
    val palette = pistachePalette()
    val overview = remember(data.portfolio.recurring, data.portfolio.payments) {
        buildRecurringOverview(data.portfolio.recurring, data.portfolio.payments)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RecurringSummaryPanel(
            overview = overview,
            modifier = Modifier.fillMaxWidth(),
        )
        if (overview.groups.isEmpty()) {
            Text(
                "Nenhuma despesa ativa.",
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                overview.groups.forEach { group ->
                    key(group.title) {
                        RecurringGroupCard(
                            group = group,
                            today = data.today,
                            onOpen = onOpen,
                            onToggle = onToggle,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCategory(type: SourceType, onAdd: () -> Unit) {
    val palette = pistachePalette()
    Surface(
        Modifier.fillMaxWidth(),
        shape = PistachePanelShape,
        color = palette.mintPanel,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "${type.label} · nenhum item",
                style = MaterialTheme.typography.titleMedium,
                color = palette.onSurface,
            )
            Text(
                "Adicione um item para acompanhar o próximo vencimento.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurface.copy(alpha = 0.76f),
            )
            TextButton(onClick = onAdd) {
                Text(
                    "Adicionar item",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent,
                )
            }
        }
    }
}
