package com.clearly.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clearly.data.demoPortfolio
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.theme.ClearlyPreviews
import com.clearly.ui.theme.ClearlyTheme
import java.time.LocalDate

private val demoDate = LocalDate.of(2027, 6, 1)
private val sample = demoPortfolio(demoDate)
private val loan = sample.loans.first()
private val card = sample.cards.first()
private val expense = sample.recurring.first()

@Composable
private fun PreviewFrame(content: @Composable (Modifier) -> Unit) {
    ClearlyTheme { Surface { content(Modifier.fillMaxWidth().padding(16.dp)) } }
}

@ClearlyPreviews
@Composable
private fun SummaryHeroCardPreview() = PreviewFrame { modifier ->
    SummaryHeroCard(HeroNumbers(5_652_000, 194_099, 142_000, "4 jun",
        "↓ R$ 1.240 a menos que no mês passado"), modifier)
}

@ClearlyPreviews
@Composable
private fun SegmentedTabsPreview() = PreviewFrame { SegmentedTabs(SourceType.LOAN, {}, it) }

@ClearlyPreviews
@Composable
private fun LoanCardPreview() = PreviewFrame { LoanCard(loan, {}, it) }

@ClearlyPreviews
@Composable
private fun CreditCardTilePreview() = PreviewFrame { CreditCardTile(card, 0.28, {}, Modifier.padding(16.dp).width(220.dp)) }

@ClearlyPreviews
@Composable
private fun RecurringRowPreview() = PreviewFrame { RecurringRow(expense, demoDate, {}, {}, it) }

@ClearlyPreviews
@Composable
private fun TimelineItemPreview() = PreviewFrame {
    TimelineItem(expense.dueDate, listOf(UpcomingPayment(expense.key, expense.name, expense.amount, expense.dueDate)),
        onOpen = {}, onPay = {}, canPay = { true }, modifier = it)
}

@ClearlyPreviews
@Composable
private fun StackedCardsWalletPreview() = PreviewFrame {
    StackedCardsWallet(sample.cards + card.copy(id = 3, name = "Cartão de viagem"),
        { item -> item.balance.toDouble() / item.limit }, {}, it)
}

@ClearlyPreviews
@Composable
private fun DebtFreeCountdownCardPreview() = PreviewFrame { DebtFreeCountdownCard("6 anos e 4 meses", {}, it) }

@ClearlyPreviews
@Composable
private fun WeekStripPreview() = PreviewFrame { WeekStrip(demoDate, demoDate.plusDays(3), {}, it) }

@ClearlyPreviews
@Composable
private fun BottomNavBarPreview() = ClearlyTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        BottomNavBar(Destination.LOANS, {})
    }
}

@ClearlyPreviews
@Composable
private fun FilterChipsPreview() = PreviewFrame { FilterChips(null, {}, it) }
