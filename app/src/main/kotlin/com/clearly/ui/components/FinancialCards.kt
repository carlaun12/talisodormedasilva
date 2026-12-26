package com.clearly.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.CreditCard
import com.clearly.domain.Loan
import com.clearly.domain.RecurringExpense
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.Payment
import com.clearly.domain.cardIdentifier
import com.clearly.domain.estimateAmount
import com.clearly.domain.normalizeBank
import com.clearly.domain.onDay
import com.clearly.domain.projectPayment
import com.clearly.domain.SourceType
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.theme.ClearlySpacing
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import com.clearly.ui.theme.categoryColor
import com.clearly.ui.theme.fraunces
import java.time.LocalDate
import kotlin.math.roundToLong

data class HeroNumbers(
    val total: Long,
    val due: Long,
    val paid: Long,
    val next: String,
    val trend: String?,
    val forecastNote: String? = null,
)

private fun String.breakableCurrency(): String = replace('\u00A0', ' ').replace('\u202F', ' ')

@Composable
fun SummaryHeroCard(numbers: HeroNumbers, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val isPreview = LocalInspectionMode.current
    var started by remember { mutableStateOf(isPreview) }
    LaunchedEffect(Unit) { started = true }
    val fraction by animateFloatAsState(
        if (started) 1f else 0f, tween(750, easing = FastOutSlowInEasing), label = "Debt count-up",
    )
    val amount = money((numbers.total.toDouble() * fraction).roundToLong())
    val accessibleAmount = money(numbers.total)
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = colors.primary, contentColor = colors.onPrimary) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Total em aberto", style = MaterialTheme.typography.labelLarge)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val amountStyle = if (maxWidth < 260.dp || LocalDensity.current.fontScale > 1.3f) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.displayLarge
                }
                val centsSize = (amountStyle.fontSize.value * 0.6f).sp
                val displayAmount = amount.breakableCurrency()
                Text(
                    text = buildAnnotatedString {
                        append(displayAmount.substringBeforeLast(','))
                        withStyle(SpanStyle(fontSize = centsSize, color = colors.onPrimary.copy(alpha = 0.88f))) {
                            append(',')
                            append(displayAmount.substringAfterLast(','))
                        }
                    },
                    style = amountStyle,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = accessibleAmount },
                )
            }
            numbers.trend?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider(color = colors.onPrimary.copy(alpha = 0.18f))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
                val monthly = listOf(
                    "Vence este mês" to compactMoney(numbers.due).breakableCurrency(),
                    "Pago este mês" to compactMoney(numbers.paid).breakableCurrency(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            monthly.forEach { (label, value) -> HeroStat(label, value, Modifier.fillMaxWidth()) }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            monthly.forEach { (label, value) -> HeroStat(label, value, Modifier.weight(1f)) }
                        }
                    }
                    if (stacked) {
                        HeroStat("Próximo vencimento", numbers.next, Modifier.fillMaxWidth())
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Próximo vencimento",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimary.copy(alpha = 0.78f),
                            )
                            Text(numbers.next, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            numbers.forecastNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier) {
    val foreground = MaterialTheme.colorScheme.onPrimary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = foreground.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = foreground)
    }
}

internal val Loan.hasInstallmentPlan: Boolean
    get() = totalInstallments != null

@Composable
fun LoanCard(loan: Loan, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val installment = loan.hasInstallmentPlan
    val paid = loan.paidInstallments ?: 0
    val total = loan.totalInstallments ?: 0
    val repaid = when {
        installment && total > 0 -> paid.toDouble() / total
        !installment && loan.principal > 0 -> (loan.principal - loan.remaining).toDouble() / loan.principal
        else -> 0.0
    }
    val accent = categoryColor(SourceType.LOAN)
    val icon = if (!installment && (loan.type.equals("Imobiliário", ignoreCase = true) ||
            loan.type.equals("Mortgage", ignoreCase = true))) ClearlyIcon.HOME else sourceIcon(SourceType.LOAN)
    val bank = loan.bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() }
    val settled = loan.amountDue <= 0
    val progressDetail = if (installment) "$paid de $total parcelas pagas" else "${percent(repaid)} pago"
    val remainingDetail = "Saldo restante ${compactMoney(loan.remaining).breakableCurrency()}"
    Surface(modifier.clip(MaterialTheme.shapes.medium).pressable(onClick), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Column(Modifier.padding(ClearlySpacing.card), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 240.dp || LocalDensity.current.fontScale > 1.35f) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconTile(icon, accent)
                        LoanIdentity(loan.displayName, bank)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(icon, accent)
                        LoanIdentity(loan.displayName, bank, Modifier.weight(1f))
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (settled) {
                    Text("Quitado", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                } else {
                    Text(
                        "Próxima prestação",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(money(loan.amountDue).breakableCurrency(), style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Vence em ${loan.dueDate.shortLabel()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedProgress(repaid, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth())
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth < 260.dp || LocalDensity.current.fontScale > 1.3f) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ProgressCaption(progressDetail)
                            ProgressCaption(remainingDetail)
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ProgressCaption(progressDetail, Modifier.weight(1f))
                            ProgressCaption(remainingDetail, Modifier.weight(1f), TextAlign.End)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanIdentity(name: String, bank: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = MaterialTheme.typography.titleMedium)
        if (bank != null) {
            Text(bank, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProgressCaption(text: String, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        textAlign = textAlign,
    )
}

@Composable
fun CreditCardTile(
    card: CreditCard,
    utilization: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    warm: Boolean = false,
) {
    val gradient = if (warm) {
        Brush.linearGradient(listOf(Color(0xFF32132F), Color(0xFF6A2C61)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF082B36), Color(0xFF15566A)))
    }
    val foreground = Color.White
    val muted = Color.White.copy(alpha = 0.78f)
    val track = Color.White.copy(alpha = 0.22f)
    val bank = card.bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() }
    val identifier = cardIdentifier(card.last4)
    val automaticName = card.hasAutomaticName()
    val showIdentifier = !automaticName && !card.name.contains(identifier)
    val firstInvoice = card.invoices.firstOrNull { it.amount > 0 }
    val displayedAmount = firstInvoice?.amount ?: card.balance
    val displayedDueDate = firstInvoice?.let { it.month.onDay(card.dueDay) } ?: card.dueDate
    val hasBalance = displayedAmount > 0
    val totalDebt = card.balance
    val overLimit = (totalDebt - card.limit).coerceAtLeast(0)
    val available = (card.limit - totalDebt).coerceAtLeast(0)
    val totalUtilization = if (card.limit > 0) {
        totalDebt.coerceAtLeast(0).toDouble() / card.limit
    } else {
        utilization
    }
    val progress = totalUtilization.toFloat().coerceIn(0f, 1f)
    Column(
        modifier.clip(MaterialTheme.shapes.large).background(gradient)
            .pressable(onClick).padding(ClearlySpacing.card),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val stacked = maxWidth < 200.dp || LocalDensity.current.fontScale > 1.3f
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Symbol(ClearlyIcon.CREDIT_CARD, null, tint = foreground)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(card.name, color = foreground, style = MaterialTheme.typography.titleMedium)
                        if (bank != null && !automaticName) {
                            Text(bank, color = muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (!stacked && showIdentifier) {
                        Text(identifier, color = foreground, style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (stacked && showIdentifier) {
                    Text(identifier, color = foreground, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (hasBalance) {
                Text("Fatura atual", color = muted, style = MaterialTheme.typography.labelMedium)
                Text(
                    money(displayedAmount).breakableCurrency(),
                    color = foreground,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text("Vence em ${displayedDueDate.shortLabel()}", color = muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Sem fatura atual", color = foreground, style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(track),
            ) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(foreground))
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 220.dp || LocalDensity.current.fontScale > 1.3f
                val percentLabel = "${percent(totalUtilization)} do limite"
                val amountLabel = if (overLimit > 0) {
                    "Excedente ${money(overLimit).breakableCurrency()}"
                } else {
                    "Limite disponível ${money(available).breakableCurrency()}"
                }
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(percentLabel, color = muted, style = MaterialTheme.typography.labelMedium)
                        Text(amountLabel, color = foreground, style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            percentLabel,
                            modifier = Modifier.weight(1f),
                            color = muted,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            amountLabel,
                            color = foreground,
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecurringRow(
    expense: RecurringExpense,
    today: LocalDate,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    payments: List<Payment> = emptyList(),
) {
    val haptics = LocalHapticFeedback.current
    val detail = if (expense.active) "${expense.frequency.label} · ${expense.dueDate.relativeTo(today)}" else "Pausada"
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(MaterialTheme.shapes.medium).pressable(onClick).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(sourceIcon(SourceType.RECURRING), categoryColor(SourceType.RECURRING), circle = true)
            Column(Modifier.weight(1f)) {
                CardText(expense.name, detail)
                if (expense.active || expense.amountMode == RecurringAmountMode.FIXED) {
                    Text(expense.projectPayment(expense.dueDate, expense.estimateAmount(payments)).amountLabel(),
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (LocalClearlyMode.current == ClearlyThemeMode.EDITORIAL) {
            Switch(expense.active, {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggle(it)
            }, modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = "Despesa ativa: ${expense.name}" })
        }
    }
}

@Composable
fun DebtFreeCountdownCard(remaining: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = ClearlyColors.Forest, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("PREVISÃO DE QUITAÇÃO", style = MaterialTheme.typography.labelMedium)
            Text(remaining, style = MaterialTheme.typography.displayLarge.copy(fontFamily = fraunces))
            Button(onOpen, colors = ButtonDefaults.buttonColors(containerColor = ClearlyColors.Mustard,
                contentColor = ClearlyColors.Forest)) { Text("Ver plano de quitação") }
        }
    }
}

@Composable
internal fun IconTile(icon: ClearlyIcon, accent: Color, circle: Boolean = false) {
    Box(Modifier.size(44.dp).clip(if (circle) CircleShape else MaterialTheme.shapes.small)
        .background(accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Symbol(icon, null, tint = accent)
    }
}

@Composable
private fun CardText(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
