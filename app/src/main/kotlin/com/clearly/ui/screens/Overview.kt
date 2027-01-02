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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.Loan
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.LoanCategoryCard
import com.clearly.ui.components.LoansSummaryPanel
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistacheSectionTitle
import com.clearly.ui.components.RecurringGroupCard
import com.clearly.ui.components.RecurringSummaryPanel
import com.clearly.ui.components.StackedCardsWallet
import com.clearly.ui.components.buildRecurringOverview
import com.clearly.ui.components.isCompactLoanLayout
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.theme.ClearlyColors
import java.time.LocalDate

@Composable
fun OverviewScreen(
    data: PortfolioContent.Ready,
    onOpenSource: (FinancialSource) -> Unit,
    onEditEntry: (LedgerEntry) -> Unit,
    onTimeline: () -> Unit,
    onAddTransaction: () -> Unit,
    onAddAccount: () -> Unit,
    onOpenAccount: (LedgerAccount) -> Unit,
    onSeeAllTransactions: () -> Unit,
    upcomingBetween: (Portfolio, LocalDate, LocalDate, Boolean) -> List<UpcomingPayment>,
) {
    HomeScreen(
        data = data,
        onOpenSource = onOpenSource,
        onEditEntry = onEditEntry,
        onTimeline = onTimeline,
        onAddTransaction = onAddTransaction,
        onAddAccount = onAddAccount,
        onOpenAccount = onOpenAccount,
        onSeeAllTransactions = onSeeAllTransactions,
        upcomingBetween = upcomingBetween,
    )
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
