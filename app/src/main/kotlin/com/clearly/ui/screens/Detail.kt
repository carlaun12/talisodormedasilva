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
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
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
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.canRecordPayment
import com.clearly.domain.estimateAmount
import com.clearly.domain.projectPayment
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.CreditCardTile
import com.clearly.ui.components.LoanCard
import com.clearly.ui.components.amountLabel
import com.clearly.ui.components.aprLabel
import com.clearly.ui.components.compactMoney
import com.clearly.ui.components.durationLabel
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.hasInstallmentPlan
import com.clearly.ui.components.methodLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.percent
import java.time.LocalDate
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
    onEditAmount: () -> Unit,
    onEditRecurring: () -> Unit,
    onRemovePayment: (Payment) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val recurring = source as? RecurringExpense
    val variable = recurring?.amountMode?.let { it != RecurringAmountMode.FIXED } == true
    ScreenColumn {
        SectionTitle(if (source is Loan) source.displayName else source.name)
        Surface(shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(source.key.type.singular, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val projected = recurring?.takeIf { variable && it.active }?.let {
                    it.projectPayment(it.dueDate, it.estimateAmount(data.portfolio.payments))
                }
                Text(projected?.amountLabel() ?: money(source.amountDue),
                    style = if (projected == null) MaterialTheme.typography.displayLarge else MaterialTheme.typography.headlineMedium)
                Text(if (source.canRecordPayment) "Vence em ${source.dueDate.fullLabel()}"
                    else if (source is RecurringExpense) "Pausada" else "Quitado")
                val description = when (source) {
                    is Loan -> if (source.hasInstallmentPlan) {
                        val paid = source.paidInstallments ?: 0
                        val total = source.totalInstallments ?: 0
                        buildString {
                            append("Recebido ${money(source.principal)} · Parcela ${money(source.monthlyPayment)}")
                            append("\n$paid de $total parcelas pagas · Restante ${money(source.remaining)}")
                            source.firstDueDate?.let { append("\nPrimeiro vencimento em ${it.fullLabel()}") }
                        }
                    } else {
                        "Restam ${money(source.remaining)} · ${aprLabel(source.apr)} a.a." +
                            if (source.autopay) " · Débito automático" else ""
                    }
                    is CreditCard -> "Saldo de ${money(source.balance)} · ${aprLabel(source.apr)} a.a."
                    is RecurringExpense -> "${source.category} · ${source.frequency.label}"
                }
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (source.canRecordPayment) {
            if (variable) {
                OutlinedButton(onClick = onEditAmount, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                    Text("Informar valor da conta")
                }
            }
            Button(onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onPay()
            }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("Marcar como pago") }
        }
        if (recurring != null) {
            OutlinedButton(onClick = onEditRecurring, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                Text("Editar recorrência")
            }
        }
        Surface(shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                DetailSwitch("Lembretes de pagamento", !source.muted, !saving) { onMute(!it) }
                if (source is RecurringExpense) {
                    HorizontalDivider()
                    DetailSwitch("Despesa recorrente ativa", source.active, !saving, onToggle)
                }
            }
        }
        when (source) {
            is Loan -> if (!source.hasInstallmentPlan) {
                PayoffPanel(source.key.id, source.remaining, source.apr, source.monthlyPayment,
                    maxOf(data.today, source.dueDate), payoff)
            }
            is CreditCard -> {
                val usage = utilization(source)
                Text("Uso do limite: ${percent(usage)}")
                PayoffPanel(source.key.id, source.balance, source.apr, source.minPayment,
                    maxOf(data.today, source.dueDate), payoff)
            }
            is RecurringExpense -> Unit
        }
        PaymentHistory(data.portfolio.payments.filter { it.key == source.key }, data.portfolio.cards, saving,
            onRemovePayment.takeIf { recurring != null })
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
    var extraReais by rememberSaveable(id) { mutableFloatStateOf(0f) }
    val extraCents = extraReais.roundToLong() * 100
    val estimate = payoff(balance, apr, monthlyPayment, extraCents, firstPayment)
    val regular = rememberBaseline(balance, apr, monthlyPayment, firstPayment, payoff)
    Surface(shape = MaterialTheme.shapes.medium) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Estimativa de quitação")
            if (balance == 0L) {
                Text("Este saldo está quitado.")
            } else {
                Text("Valor extra por mês: ${compactMoney(extraCents)}")
                Slider(extraReais, { extraReais = it }, valueRange = 0f..1000f, steps = 39,
                    modifier = Modifier.semantics { contentDescription = "Valor extra por mês em reais" })
                if (estimate == null) {
                    Text("Com este valor, a quitação não ocorre em até 100 anos. Tente aumentar o pagamento mensal.")
                } else {
                    Text("${estimate.date.fullLabel()} · ${durationLabel(estimate.months)}",
                        style = MaterialTheme.typography.titleMedium)
                    if (regular != null && regular > estimate.months) {
                        Text("${durationLabel(regular - estimate.months)} a menos")
                    }
                }
                Text("Considera juros anuais fixos, pagamentos mensais e nenhuma nova cobrança.",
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
private fun PaymentHistory(
    payments: List<Payment>,
    cards: List<CreditCard>,
    saving: Boolean,
    onRemove: ((Payment) -> Unit)?,
) {
    SectionTitle("Histórico de pagamentos")
    if (payments.isEmpty()) {
        ContentMessage("Nenhum pagamento registrado", "Os pagamentos registrados aparecem aqui.")
    } else {
        Surface(shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                payments.forEachIndexed { index, payment ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = if (onRemove == null) 12.dp else 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(payment.date.fullLabel())
                            payment.methodLabel(cards)?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(money(payment.amount), style = MaterialTheme.typography.labelLarge)
                        if (onRemove != null) TextButton({ onRemove(payment) }, enabled = !saving) {
                            Text("Excluir")
                        }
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
        ContentMessage("Previsão de quitação das dívidas", overview)
        Text("Abra um empréstimo ou cartão para ver como um valor extra por mês muda a previsão.")
        data.portfolio.loans.forEach { loan -> LoanCard(loan, { onOpen(loan) }, Modifier.fillMaxWidth()) }
        data.portfolio.cards.forEach { card ->
            CreditCardTile(card, utilization(card), { onOpen(card) }, Modifier.fillMaxWidth())
        }
    }
}
