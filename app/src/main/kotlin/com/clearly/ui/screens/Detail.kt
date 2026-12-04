package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clearly.domain.ComputePayoffDate
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.Payment
import com.clearly.domain.RecurringExpense
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.CreditCardTile
import com.clearly.ui.components.LoanCard
import com.clearly.ui.components.RecurringRow
import com.clearly.ui.components.aprLabel
import com.clearly.ui.components.compactMoney
import com.clearly.ui.components.durationLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.percent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun DetailScreen(
    source: FinancialSource,
    data: PortfolioContent.Ready,
    utilization: (CreditCard) -> Double,
    payoff: ComputePayoffDate,
    saving: Boolean,
    onPay: () -> Unit,
    onMute: (Boolean) -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    ScreenColumn {
        SectionTitle(source.name)
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(source.key.type.singular, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(money(source.amountDue), style = MaterialTheme.typography.displayLarge)
                Text(if (source.amountDue > 0) "Due ${source.dueDate.fullLabel()}"
                    else if (source is RecurringExpense) "Paused" else "Paid off")
                val description = when (source) {
                    is Loan -> "${money(source.remaining)} remaining · ${aprLabel(source.apr)} APR" +
                        if (source.autopay) " · Autopay" else ""
                    is CreditCard -> "${money(source.balance)} balance · ${aprLabel(source.apr)} APR"
                    is RecurringExpense -> "${source.category} · ${source.frequency.label}"
                }
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (source.amountDue > 0) {
            Button(onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onPay()
            }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Mark as paid") }
        }
        Surface(shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                DetailSwitch("Payment reminders", !source.muted, !saving) { onMute(!it) }
                if (source is RecurringExpense) {
                    HorizontalDivider()
                    DetailSwitch("Recurring expense active", source.active, !saving, onToggle)
                }
            }
        }
        when (source) {
            is Loan -> PayoffPanel(source.key.id, source.remaining, source.apr, source.monthlyPayment,
                maxOf(data.today, source.dueDate), payoff)
            is CreditCard -> {
                val usage = utilization(source)
                Text("Credit utilization: ${percent(usage)}")
                PayoffPanel(source.key.id, source.balance, source.apr, source.minPayment,
                    maxOf(data.today, source.dueDate), payoff)
            }
            is RecurringExpense -> Unit
        }
        PaymentHistory(data.portfolio.payments.filter { it.key == source.key })
    }
}

@Composable
private fun DetailSwitch(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Switch(checked, {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onChange(it)
        }, enabled = enabled, modifier = Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun PayoffPanel(
    id: Long,
    balance: Long,
    apr: Double,
    monthlyPayment: Long,
    firstPayment: LocalDate,
    payoff: ComputePayoffDate,
) {
    var extraDollars by rememberSaveable(id) { mutableFloatStateOf(0f) }
    val extraCents = extraDollars.roundToLong() * 100
    val estimate = payoff(balance, apr, monthlyPayment, extraCents, firstPayment)
    val regular = rememberBaseline(balance, apr, monthlyPayment, firstPayment, payoff)
    Surface(shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Payoff estimate")
            if (balance == 0L) {
                Text("This balance is paid off.")
            } else {
                Text("Extra per month: ${compactMoney(extraCents)}")
                Slider(extraDollars, { extraDollars = it }, valueRange = 0f..1000f, steps = 39,
                    modifier = Modifier.semantics { contentDescription = "Extra monthly payment in dollars" })
                if (estimate == null) {
                    Text("No payoff within 100 years at this payment amount. Try a higher monthly payment.")
                } else {
                    Text("${estimate.date.fullLabel()} · ${durationLabel(estimate.months)}",
                        style = MaterialTheme.typography.titleMedium)
                    if (regular != null && regular > estimate.months) {
                        Text("${durationLabel(regular - estimate.months)} sooner")
                    }
                }
                Text("Assumes a fixed APR, monthly payments and no new charges.",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun rememberBaseline(
    balance: Long,
    apr: Double,
    monthly: Long,
    first: LocalDate,
    payoff: ComputePayoffDate,
): Int? = androidx.compose.runtime.remember(balance, apr, monthly, first, payoff) {
    payoff(balance, apr, monthly, 0, first)?.months
}

@Composable
private fun PaymentHistory(payments: List<Payment>) {
    SectionTitle("Payment history")
    if (payments.isEmpty()) {
        ContentMessage("No payments recorded", "Recorded payments will appear here.")
    } else {
        Surface(shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                payments.forEachIndexed { index, payment ->
                    if (index > 0) HorizontalDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(payment.date.fullLabel(), Modifier.weight(1f))
                        Text(money(payment.amount), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun PayoffPlanScreen(
    data: PortfolioContent.Ready,
    overview: String,
    utilization: (CreditCard) -> Double,
    onOpen: (FinancialSource) -> Unit,
) {
    ScreenColumn {
        ContentMessage("Estimated debt-free timeline", overview)
        Text("Open a loan or card to see how an extra monthly payment changes the estimate.")
        data.portfolio.loans.forEach { loan -> LoanCard(loan, { onOpen(loan) }, Modifier.fillMaxWidth()) }
        data.portfolio.cards.forEach { card ->
            CreditCardTile(card, utilization(card), { onOpen(card) }, Modifier.fillMaxWidth())
        }
    }
}

private fun LocalDate.fullLabel(): String = format(DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.US))
