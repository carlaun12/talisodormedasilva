package com.clearly.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.ui.PortfolioContent
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.CreditCardTile
import com.clearly.ui.components.DebtFreeCountdownCard
import com.clearly.ui.components.LoanCard
import com.clearly.ui.components.RecurringRow
import com.clearly.ui.components.SegmentedTabs
import com.clearly.ui.components.StackedCardsWallet
import com.clearly.ui.components.SummaryHeroCard
import com.clearly.ui.components.Symbol
import com.clearly.ui.components.money
import com.clearly.ui.theme.ClearlySpacing
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode

@Composable
fun OverviewScreen(
    data: PortfolioContent.Ready,
    utilization: (CreditCard) -> Double,
    debtFree: String,
    onOpen: (FinancialSource) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
    onTimeline: () -> Unit,
    onReminders: () -> Unit,
    onTheme: () -> Unit,
    onPlan: () -> Unit,
    onAdd: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(SourceType.LOAN) }
    val editorial = LocalClearlyMode.current == ClearlyThemeMode.EDITORIAL
    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Clearly", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Olá", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onTimeline) { Symbol(ClearlyIcon.CALENDAR_MONTH, "Calendário de pagamentos") }
            IconButton(onReminders) { Symbol(ClearlyIcon.NOTIFICATIONS, "Configurações de notificações") }
            IconButton(onTheme) {
                Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Symbol(ClearlyIcon.PERSON, "Configurações",
                        modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        SummaryHeroCard(data.hero, Modifier.fillMaxWidth())
        SegmentedTabs(selected, { selected = it })
        when (selected) {
            SourceType.LOAN -> {
                if (data.portfolio.loans.isEmpty()) EmptyCategory(selected, onAdd)
                data.portfolio.loans.forEach { LoanCard(it, { onOpen(it) }, Modifier.fillMaxWidth()) }
            }
            SourceType.CARD -> {
                if (isCardManagementBlocked(SourceType.CARD)) {
                    CardsUnavailableNotice()
                } else {
                    if (data.portfolio.cards.isEmpty()) EmptyCategory(selected, onAdd)
                    CardStrip(data.portfolio.cards, utilization, onOpen)
                }
            }
            SourceType.RECURRING -> {
                if (data.portfolio.recurring.isEmpty()) EmptyCategory(selected, onAdd)
                else RecurringSection(data, onOpen, onToggle)
            }
        }

        if (!isCardManagementBlocked(SourceType.CARD) && selected != SourceType.CARD &&
            data.portfolio.cards.isNotEmpty()) {
            SectionTitle("Cartões de crédito")
            CardStrip(data.portfolio.cards, utilization, onOpen)
        }
        if (selected != SourceType.RECURRING && data.portfolio.recurring.isNotEmpty()) {
            RecurringSection(data, onOpen, onToggle)
        }
        if (editorial || data.portfolio.loans.isNotEmpty() || data.portfolio.cards.isNotEmpty()) {
            DebtFreeCountdownCard(debtFree, onPlan, Modifier.fillMaxWidth())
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
    onAdd: () -> Unit,
) {
    ScreenColumn {
        SectionTitle(if (type == SourceType.CARD) "Cartões de crédito" else type.label)
        if (isCardManagementBlocked(type)) {
            CardsUnavailableNotice()
        } else if (data.portfolio.sources.none { it.key.type == type }) {
            EmptyCategory(type, onAdd)
        } else when (type) {
            SourceType.LOAN -> data.portfolio.loans.forEach { LoanCard(it, { onOpen(it) }, Modifier.fillMaxWidth()) }
            SourceType.CARD -> {
                StackedCardsWallet(data.portfolio.cards, utilization, onOpen)
                if (data.portfolio.cards.size > 1) CardStrip(data.portfolio.cards, utilization, onOpen)
            }
            SourceType.RECURRING -> RecurringSection(data, onOpen, onToggle)
        }
    }
}

@Composable
private fun EmptyCategory(type: SourceType, onAdd: () -> Unit) {
    ContentMessage("${type.label} · nenhum item", "Adicione um item para acompanhar o próximo vencimento.", "Adicionar item", onAdd)
}

@Composable
private fun CardStrip(cards: List<CreditCard>, utilization: (CreditCard) -> Double, onOpen: (CreditCard) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = if (LocalDensity.current.fontScale > 1.3f) minOf(maxWidth, 340.dp) else minOf(maxWidth, 220.dp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(ClearlySpacing.gap)) {
            itemsIndexed(cards, key = { _, card -> card.id }) { index, card ->
                CreditCardTile(card, utilization(card), { onOpen(card) }, Modifier.width(width), warm = index % 2 == 1)
            }
        }
    }
}

@Composable
private fun RecurringSection(
    data: PortfolioContent.Ready,
    onOpen: (RecurringExpense) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Próximas despesas recorrentes")
        Text("${money(data.recurringThisMonth)} neste mês", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        data.recurringForecastNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        RecurringList(data, onOpen, onToggle)
    }
}

@Composable
private fun RecurringList(
    data: PortfolioContent.Ready,
    onOpen: (RecurringExpense) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            data.portfolio.recurring.forEachIndexed { index, expense ->
                if (index > 0) HorizontalDivider()
                RecurringRow(expense, data.today, { onOpen(expense) }, { onToggle(expense, it) },
                    payments = data.portfolio.payments)
            }
        }
    }
}
