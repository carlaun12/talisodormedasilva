package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearly.domain.ComputePayoffDate
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.MaxNameLength
import com.clearly.domain.Payment
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.domain.canRecordPayment
import com.clearly.domain.estimateAmount
import com.clearly.domain.normalizeBank
import com.clearly.domain.normalizedName
import com.clearly.domain.onDay
import com.clearly.domain.projectPayment
import com.clearly.domain.validateBank
import com.clearly.domain.validateName
import com.clearly.ui.PortfolioContent
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.components.BankInput
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.CreditCardTile
import com.clearly.ui.components.FittedAmountText
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.LoanCard
import com.clearly.ui.components.PistacheDangerButton
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheSecondaryButton
import com.clearly.ui.components.PistacheSectionTitle
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.Symbol
import com.clearly.ui.components.amountLabel
import com.clearly.ui.components.aprLabel
import com.clearly.ui.components.bankActionLabel
import com.clearly.ui.components.bankLabel
import com.clearly.ui.components.breakableCurrency
import com.clearly.ui.components.compactMoney
import com.clearly.ui.components.durationLabel
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.hasInstallmentPlan
import com.clearly.ui.components.methodLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.percent
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.components.sourceIcon
import java.time.LocalDate
import java.time.YearMonth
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
    onRenameLoan: () -> Unit,
    onDeleteLoan: () -> Unit,
    onEditBank: () -> Unit,
    onRemovePayment: (Payment) -> Unit,
    onEditInvoices: () -> Unit = {},
) {
    val palette = pistachePalette()
    val haptics = LocalHapticFeedback.current
    val recurring = source as? RecurringExpense
    val variable = recurring?.amountMode?.let { it != RecurringAmountMode.FIXED } == true
    val bank = sourceBank(source)
    val hasManagementActions = recurring != null || source is Loan || source is CreditCard
    PistacheHost {
        ScreenColumn(bottomPadding = 32.dp) {
            SectionTitle(if (source is Loan) source.displayName else source.name)
            SourceSummaryPanel(source, data, variable)
            if (source is CreditCard) {
                CardInvoiceSummary(source)
            }
            if (source.canRecordPayment || hasManagementActions) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (source.canRecordPayment) {
                        if (variable) {
                            PistacheSecondaryButton(
                                text = "Informar valor da conta",
                                onClick = onEditAmount,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !saving,
                            )
                        }
                        PistachePrimaryButton(
                            text = "Marcar como pago",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPay()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !saving,
                        )
                    }
                    if (source.canRecordPayment && hasManagementActions) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 2.dp),
                            color = palette.outlineVariant,
                        )
                    }
                    if (recurring != null) {
                        PistacheSecondaryButton(
                            text = "Editar recorrência",
                            onClick = onEditRecurring,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !saving,
                        )
                    }
                    if (source is Loan) {
                        PistacheSecondaryButton(
                            text = "Renomear empréstimo",
                            onClick = onRenameLoan,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !saving,
                        )
                    }
                    if (source is CreditCard) {
                        PistacheSecondaryButton(
                            text = "Editar faturas",
                            onClick = onEditInvoices,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !saving,
                        )
                    }
                    if (source is Loan || source is CreditCard) {
                        PistacheSecondaryButton(
                            text = bankActionLabel(bank),
                            onClick = onEditBank,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !saving,
                        )
                    }
                }
            }
            if (source is Loan) {
                PistacheDangerButton(
                    text = "Excluir empréstimo",
                    onClick = onDeleteLoan,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                )
            }
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    DetailSwitch(
                        icon = ClearlyIcon.NOTIFICATIONS,
                        label = "Lembretes de pagamento",
                        checked = !source.muted,
                        enabled = !saving,
                    ) { onMute(!it) }
                    if (source is RecurringExpense) {
                        HorizontalDivider(color = palette.outlineVariant)
                        DetailSwitch(
                            icon = ClearlyIcon.AUTORENEW,
                            label = "Despesa recorrente ativa",
                            checked = source.active,
                            enabled = !saving,
                            onChange = onToggle,
                        )
                    }
                }
            }
            when (source) {
                is Loan -> if (!source.hasInstallmentPlan) {
                    PayoffPanel(
                        id = source.key.id,
                        balance = source.remaining,
                        apr = source.apr,
                        monthlyPayment = source.monthlyPayment,
                        firstPayment = maxOf(data.today, source.dueDate),
                        payoff = payoff,
                    )
                }
                is CreditCard -> LimitUsagePanel(utilization(source))
                is RecurringExpense -> Unit
            }
            PaymentHistory(
                payments = data.portfolio.payments.filter { it.key == source.key },
                cards = data.portfolio.cards,
                saving = saving,
                onRemove = onRemovePayment.takeIf { recurring != null },
            )
        }
    }
}

@Composable
private fun SourceSummaryPanel(
    source: FinancialSource,
    data: PortfolioContent.Ready,
    variable: Boolean,
) {
    val palette = pistachePalette()
    val recurring = source as? RecurringExpense
    val projected = recurring?.takeIf { variable && it.active }?.let {
        it.projectPayment(it.dueDate, it.estimateAmount(data.portfolio.payments))
    }
    val status = when {
        source.canRecordPayment -> "Vence em ${source.dueDate.fullLabel()}"
        source is RecurringExpense -> "Pausada"
        else -> "Quitado"
    }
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
        is CreditCard -> if (source.closingDay != null || source.invoices.isNotEmpty()) {
            "Total das faturas: ${money(source.balance)}"
        } else {
            "Saldo de ${money(source.balance)}"
        }
        is RecurringExpense -> "${source.category} · ${source.frequency.label}"
    }
    Surface(
        shape = PistachePanelShape,
        color = palette.mintPanel,
        contentColor = palette.onSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                PistacheIconCircle(
                    icon = when (source) {
                        is Loan -> ClearlyIcon.HAND_COIN
                        is CreditCard -> ClearlyIcon.CREDIT_CARD
                        is RecurringExpense -> sourceIcon(SourceType.RECURRING, source.name)
                    },
                    size = 48.dp,
                    containerColor = palette.mintDeep,
                    tint = palette.accent,
                )
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        source.key.type.singular,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onSurface.copy(alpha = 0.78f),
                    )
                    if (projected != null) {
                        Text(
                            projected.amountLabel().breakableCurrency(),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = palette.onSurface,
                        )
                    } else {
                        FittedAmountText(
                            amount = source.amountDue,
                            color = palette.onSurface,
                            maxFontSizeSp = 32f,
                        )
                    }
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onSurface.copy(alpha = 0.82f),
                    )
                }
            }
            HorizontalDivider(color = palette.onSurface.copy(alpha = 0.12f))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurface.copy(alpha = 0.82f),
            )
            val bank = sourceBank(source)
            if (source is Loan || source is CreditCard) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Symbol(ClearlyIcon.ACCOUNT_BALANCE, null, tint = palette.accent, size = 18.dp)
                    Text(
                        bankLabel(bank),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LimitUsagePanel(usage: Double) {
    val palette = pistachePalette()
    Surface(
        shape = PistachePanelShape,
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PistacheIconCircle(
                icon = ClearlyIcon.CREDIT_CARD,
                size = 44.dp,
                containerColor = palette.mintPanel,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Uso do limite",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurfaceVariant,
                )
                Text(
                    percent(usage),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.onSurface,
                )
            }
        }
    }
}

@Composable
fun RenameLoanDialog(
    loan: Loan,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val palette = pistachePalette()
    var input by rememberSaveable { mutableStateOf(loan.displayName) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val validationError = if (submitted) validateName(input) else null
    PistacheDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = "Renomear empréstimo",
        icon = ClearlyIcon.HAND_COIN,
        dismissEnabled = !saving,
        content = {
            FormTextField(
                value = input,
                onValueChange = { input = it.take(MaxNameLength) },
                enabled = !saving,
                label = "Nome do empréstimo",
                error = validationError ?: error,
            )
        },
        actions = {
            PistachePrimaryButton(
                text = if (saving) "Salvando…" else "Salvar",
                onClick = {
                    submitted = true
                    if (validateName(input) == null) onSave(normalizedName(input))
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            PistacheTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
        },
    )
}

@Composable
fun BankDialog(
    source: FinancialSource,
    suggestions: List<String>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val currentBank = sourceBank(source)
    var input by rememberSaveable { mutableStateOf(currentBank.orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val validationError = if (submitted) validateBank(input) else null
    PistacheDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = bankActionLabel(currentBank),
        icon = ClearlyIcon.ACCOUNT_BALANCE,
        dismissEnabled = !saving,
        content = {
            BankInput(
                value = input,
                onValueChange = { input = it },
                suggestions = suggestions,
                enabled = !saving,
                error = validationError ?: error,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        actions = {
            PistachePrimaryButton(
                text = if (saving) "Salvando…" else "Salvar",
                onClick = {
                    submitted = true
                    if (validateBank(input) == null) onSave(normalizeBank(input))
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            PistacheTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
        },
    )
}

private fun sourceBank(source: FinancialSource): String? = when (source) {
    is Loan -> source.bank
    is CreditCard -> source.bank
    else -> null
}

@Composable
private fun CardInvoiceSummary(card: CreditCard) {
    val palette = pistachePalette()
    val invoices = card.invoices.sortedBy { it.month }
    val hasLegacySingleInvoice = invoices.isEmpty() && card.balance > 0
    if (invoices.isEmpty() && !hasLegacySingleInvoice && card.closingDay == null) return
    Surface(
        shape = PistachePanelShape,
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Faturas pendentes",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = palette.onSurface,
            )
            val days = if (card.closingDay != null) {
                "Fechamento dia ${card.closingDay} · Vencimento dia ${card.dueDay}"
            } else {
                "Vencimento dia ${card.dueDay}"
            }
            Text(
                days,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceVariant,
            )
            if (invoices.isNotEmpty()) {
                invoices.forEachIndexed { index, invoice ->
                    if (index > 0) HorizontalDivider(color = palette.outlineVariant)
                    InvoiceSummaryRow(
                        month = formatInvoiceMonth(invoice.month),
                        detail = "Vence em ${invoice.month.onDay(card.dueDay).fullLabel()}",
                        amount = invoice.amount,
                    )
                }
                HorizontalDivider(color = palette.outlineVariant)
                Column(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Total comprometido",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                    FittedAmountText(
                        amount = card.balance,
                        color = palette.onSurface,
                        maxFontSizeSp = 24f,
                    )
                }
            } else if (hasLegacySingleInvoice) {
                InvoiceSummaryRow(
                    month = formatInvoiceMonth(YearMonth.from(card.dueDate)),
                    detail = "Vence em ${card.dueDate.fullLabel()}",
                    amount = card.balance,
                )
            } else {
                Text(
                    "Nenhuma fatura pendente.",
                    modifier = Modifier.padding(top = 6.dp),
                    color = palette.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InvoiceSummaryRow(month: String, detail: String, amount: Long) {
    val palette = pistachePalette()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f
        val monthBlock: @Composable (Modifier) -> Unit = { modifier ->
            Row(
                modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PistacheIconCircle(
                    icon = ClearlyIcon.CALENDAR_MONTH,
                    size = 40.dp,
                    containerColor = palette.mintPanel,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        month,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                    )
                    Text(
                        detail,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
        }
        if (stacked) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                monthBlock(Modifier.fillMaxWidth())
                Text(
                    money(amount).breakableCurrency(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.onSurface,
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                monthBlock(Modifier.weight(1f))
                Text(
                    money(amount).breakableCurrency(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun DetailSwitch(
    icon: ClearlyIcon,
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val palette = pistachePalette()
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PistacheIconCircle(
            icon = icon,
            size = 40.dp,
            containerColor = palette.mintPanel,
        )
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onChange(it)
            },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = label },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = palette.accent,
                checkedBorderColor = palette.accent,
                uncheckedThumbColor = palette.outline,
                uncheckedTrackColor = palette.outlineVariant,
                uncheckedBorderColor = palette.outline,
            ),
        )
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
    val palette = pistachePalette()
    var extraReais by rememberSaveable(id) { mutableFloatStateOf(0f) }
    val extraCents = extraReais.roundToLong() * 100
    val estimate = payoff(balance, apr, monthlyPayment, extraCents, firstPayment)
    val regular = rememberBaseline(balance, apr, monthlyPayment, firstPayment, payoff)
    Surface(
        shape = PistachePanelShape,
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PistacheIconCircle(
                    icon = ClearlyIcon.CALENDAR_MONTH,
                    size = 40.dp,
                    containerColor = palette.mintPanel,
                )
                Text(
                    "Estimativa de quitação",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.onSurface,
                )
            }
            if (balance == 0L) {
                Text("Este saldo está quitado.", color = palette.onSurface)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Valor extra por mês",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                    Text(
                        compactMoney(extraCents),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.onSurface,
                    )
                }
                Slider(
                    value = extraReais,
                    onValueChange = { extraReais = it },
                    valueRange = 0f..1000f,
                    steps = 39,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.outlineVariant,
                        activeTickColor = palette.onPrimary.copy(alpha = 0.4f),
                        inactiveTickColor = palette.outline.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.semantics {
                        contentDescription = "Valor extra por mês em reais"
                    },
                )
                if (estimate == null) {
                    Text(
                        "Com este valor, a quitação não ocorre em até 100 anos. Tente aumentar o pagamento mensal.",
                        color = palette.onSurfaceVariant,
                    )
                } else {
                    Surface(
                        shape = PistachePanelShape,
                        color = palette.mintPanel,
                        contentColor = palette.onSurface,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "${estimate.date.fullLabel()} · ${durationLabel(estimate.months)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = palette.onSurface,
                            )
                            if (regular != null && regular > estimate.months) {
                                Text(
                                    "${durationLabel(regular - estimate.months)} a menos",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = palette.accent,
                                )
                            }
                        }
                    }
                }
                Text(
                    "Considera juros anuais fixos, pagamentos mensais e nenhuma nova cobrança.",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurfaceVariant,
                )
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
): Int? = remember(balance, apr, monthly, first, payoff) {
    payoff(balance, apr, monthly, 0, first)?.months
}

@Composable
private fun PaymentHistory(
    payments: List<Payment>,
    cards: List<CreditCard>,
    saving: Boolean,
    onRemove: ((Payment) -> Unit)?,
) {
    val palette = pistachePalette()
    SectionTitle("Histórico de pagamentos")
    if (payments.isEmpty()) {
        ContentMessage(
            title = "Nenhum pagamento registrado",
            description = "Os pagamentos registrados aparecem aqui.",
            icon = ClearlyIcon.CALENDAR_MONTH,
        )
    } else {
        Surface(
            shape = PistachePanelShape,
            color = palette.mintSoft,
            contentColor = palette.onSurface,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                payments.forEachIndexed { index, payment ->
                    if (index > 0) HorizontalDivider(color = palette.outlineVariant)
                    PaymentHistoryRow(
                        payment = payment,
                        method = payment.methodLabel(cards),
                        saving = saving,
                        onRemove = onRemove,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentHistoryRow(
    payment: Payment,
    method: String?,
    saving: Boolean,
    onRemove: ((Payment) -> Unit)?,
) {
    val palette = pistachePalette()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f
        val details: @Composable (Modifier) -> Unit = { modifier ->
            Row(
                modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PistacheIconCircle(
                    icon = ClearlyIcon.CALENDAR_MONTH,
                    size = 40.dp,
                    containerColor = palette.mintPanel,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        payment.date.fullLabel(),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                    )
                    if (method != null) {
                        Text(
                            method,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        val amount: @Composable () -> Unit = {
            Text(
                money(payment.amount).breakableCurrency(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = palette.onSurface,
                textAlign = if (stacked) TextAlign.Start else TextAlign.End,
                maxLines = 2,
            )
        }
        val removeButton: @Composable () -> Unit = {
            if (onRemove != null) {
                TextButton(
                    onClick = { onRemove(payment) },
                    enabled = !saving,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.danger),
                ) {
                    Text("Excluir")
                }
            }
        }
        if (stacked) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                details(Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    amount()
                    removeButton()
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                details(Modifier.weight(1f))
                amount()
                removeButton()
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
    val palette = pistachePalette()
    PistacheHost {
        ScreenColumn(bottomPadding = 32.dp) {
            Surface(
                shape = PistachePanelShape,
                color = palette.mintPanel,
                contentColor = palette.onSurface,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PistacheIconCircle(
                        icon = ClearlyIcon.WALLET,
                        size = 48.dp,
                        containerColor = palette.mintDeep,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Previsão de quitação das dívidas",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.onSurface.copy(alpha = 0.78f),
                        )
                        Text(
                            overview,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = palette.onSurface,
                        )
                    }
                }
            }
            Text(
                if (isCardManagementBlocked(SourceType.CARD)) {
                    "Abra um empréstimo para ver como um valor extra por mês muda a previsão."
                } else {
                    "Abra um empréstimo ou cartão para ver como um valor extra por mês muda a previsão."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
            if (data.portfolio.loans.isNotEmpty()) {
                PistacheSectionTitle("Empréstimos")
                Column(Modifier.fillMaxWidth()) {
                    data.portfolio.loans.forEachIndexed { index, loan ->
                        if (index > 0) HorizontalDivider(color = palette.outlineVariant)
                        LoanCard(loan, { onOpen(loan) }, Modifier.fillMaxWidth())
                    }
                }
            }
            if (!isCardManagementBlocked(SourceType.CARD) && data.portfolio.cards.isNotEmpty()) {
                PistacheSectionTitle("Cartões")
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    data.portfolio.cards.forEach { card ->
                        CreditCardTile(card, utilization(card), { onOpen(card) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
