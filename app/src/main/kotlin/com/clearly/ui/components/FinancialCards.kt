package com.clearly.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.CreditCard
import com.clearly.domain.Loan
import com.clearly.domain.RecurringExpense
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.Payment
import com.clearly.domain.estimateAmount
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
        Box {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(colors.onPrimary.copy(alpha = 0.10f), 101.dp.toPx(), Offset(size.width - 13.dp.toPx(), 15.dp.toPx()))
            }
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Total em aberto", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = buildAnnotatedString {
                        append(amount.substringBeforeLast(','))
                        withStyle(SpanStyle(fontSize = 24.sp, color = colors.onPrimary.copy(alpha = 0.88f))) {
                            append(',')
                            append(amount.substringAfterLast(','))
                        }
                    },
                    style = MaterialTheme.typography.displayLarge,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = accessibleAmount },
                )
                numbers.trend?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val stats = listOf("Vence este mês" to compactMoney(numbers.due),
                        "Pago este mês" to compactMoney(numbers.paid), "Próximo vencimento" to numbers.next)
                    if (maxWidth < 275.dp || LocalDensity.current.fontScale > 1.3f) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            stats.forEach { (label, value) -> HeroStat(label, value, Modifier.fillMaxWidth()) }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            stats.forEach { (label, value) -> HeroStat(label, value, Modifier.weight(1f)) }
                        }
                    }
                }
                numbers.forecastNote?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier) {
    val foreground = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier.clip(MaterialTheme.shapes.small).background(foreground.copy(alpha = .08f)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium)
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
    Surface(modifier.clip(MaterialTheme.shapes.medium).pressable(onClick), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Column(Modifier.padding(ClearlySpacing.card), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val detail = if (installment) {
                    "$paid de $total parcelas pagas"
                } else {
                    "${aprLabel(loan.apr)} a.a. · faltam ${durationLabel(loan.termMonthsLeft)}"
                }
                val due = if (loan.amountDue > 0) "Vence em ${loan.dueDate.shortLabel()}" else "Quitado"
                if (maxWidth < 250.dp || LocalDensity.current.fontScale > 1.35f) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconTile(icon, accent)
                        CardText(loan.displayName, detail)
                        CardText(money(loan.amountDue), due)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(icon, accent)
                        Column(Modifier.weight(1f)) { CardText(loan.displayName, detail) }
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 115.dp)) {
                            CardText(compactMoney(loan.amountDue), due)
                        }
                    }
                }
            }
            AnimatedProgress(repaid, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth())
            Text(
                if (installment) "Saldo restante ${compactMoney(loan.remaining)}"
                else "${percent(repaid)} pago · faltam ${compactMoney(loan.remaining)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium,
            )
            Text(
                bankLabel(loan.bank),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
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
        Brush.linearGradient(listOf(ClearlyColors.Rose, ClearlyColors.Orange))
    } else Brush.linearGradient(listOf(ClearlyColors.DarkCard, Color(0xFF263655)))
    val utilizationColor = when {
        utilization < 0.30 -> ClearlyColors.Success
        utilization <= 0.60 -> ClearlyColors.Warning
        else -> ClearlyColors.Danger
    }
    val rate = when {
        utilization < 0.30 -> "Baixo"
        utilization <= 0.60 -> "Médio"
        else -> "Alto"
    }
    Column(
        modifier.clip(MaterialTheme.shapes.large).background(gradient)
            .background(Color.Black.copy(alpha = if (warm) 0.48f else 0f))
            .pressable(onClick).padding(ClearlySpacing.card),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Symbol(ClearlyIcon.CREDIT_CARD, null, tint = Color.White)
        Text(card.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(
            bankLabel(card.bank),
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelMedium,
        )
        Text(money(card.balance), color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text("•••• ${card.last4}", color = Color.White, style = MaterialTheme.typography.labelMedium)
        AnimatedProgress(utilization, utilizationColor, Modifier.fillMaxWidth())
        Text("${percent(utilization)} do limite · $rate", color = Color.White, style = MaterialTheme.typography.labelMedium)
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
