package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.PaymentMethod
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.DueDateDigitCount
import com.clearly.ui.components.DueDateMask
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.dueDateDigits
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.parseDateInput
import com.clearly.ui.components.pistachePalette
import java.time.LocalDate

internal enum class PaymentField { AMOUNT, DATE, METHOD, CARD }

internal data class ValidatedPayment(
    val amount: Long?,
    val date: LocalDate?,
    val method: PaymentMethod?,
    val cardId: Long?,
    val errors: Map<PaymentField, String>,
) {
    val isValid: Boolean get() = errors.isEmpty() && amount != null && date != null && method != null
}

internal fun validateRecurringPayment(
    expense: RecurringExpense,
    amountInput: String,
    dateInput: String,
    method: PaymentMethod?,
    cardId: Long?,
    cards: List<CreditCard>,
    today: LocalDate,
): ValidatedPayment {
    val errors = mutableMapOf<PaymentField, String>()
    val amount = if (expense.amountMode == RecurringAmountMode.FIXED) expense.amountDue else {
        parseBrlCents(amountInput).also { parsed ->
            if (parsed == null) errors[PaymentField.AMOUNT] = "Informe um valor igual ou maior que zero."
        }
    }
    val date = parseDateInput(dateInput)
    when {
        date == null -> errors[PaymentField.DATE] = "Informe uma data válida, como 15/01/2027."
        date.isAfter(today) -> errors[PaymentField.DATE] = "A data do pagamento não pode ser futura."
    }
    if (method == null) errors[PaymentField.METHOD] = "Escolha a forma de pagamento."
    val linkedCardId = if (method?.requiresCard == true) {
        val card = cards.find { it.id == cardId }
        if (card == null) {
            errors[PaymentField.CARD] = if (cards.isEmpty()) "Nenhum cartão cadastrado no portfólio."
            else "Escolha o cartão usado no pagamento."
        }
        card?.id
    } else null
    return ValidatedPayment(amount, date, method, linkedCardId, errors)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringPaymentDialog(
    expense: RecurringExpense,
    cards: List<CreditCard>,
    today: LocalDate,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (amount: Long, date: LocalDate, method: PaymentMethod, cardId: Long?) -> Unit,
) {
    var amountInput by rememberSaveable {
        mutableStateOf(expense.confirmedAmount?.let { money(it).removePrefix("R$").trim() }.orEmpty())
    }
    var dateInput by rememberSaveable { mutableStateOf(today.fullLabel()) }
    var method by rememberSaveable { mutableStateOf<PaymentMethod?>(null) }
    var cardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val palette = pistachePalette()
    val validation = validateRecurringPayment(expense, amountInput, dateInput, method, cardId, cards, today)
    fun error(field: PaymentField) = if (submitted) validation.errors[field] else null

    PistacheDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = "Registrar pagamento",
        icon = ClearlyIcon.WALLET,
        dismissEnabled = !saving,
        content = {
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        expense.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.onSurface,
                    )
                    Text(
                        "Vencimento em ${expense.dueDate.fullLabel()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                    )
                    if (expense.amountMode == RecurringAmountMode.FIXED) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Valor", color = palette.onSurfaceVariant)
                            Text(
                                money(expense.amountDue),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = palette.onSurface,
                            )
                        }
                    }
                }
            }
            if (expense.amountMode != RecurringAmountMode.FIXED) {
                FormTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.take(80) },
                    enabled = !saving,
                    label = "Valor pago (R$)",
                    error = error(PaymentField.AMOUNT),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            FormTextField(
                value = dueDateDigits(dateInput).take(DueDateDigitCount),
                onValueChange = { input ->
                    dueDateDigits(input).takeIf { it.length <= DueDateDigitCount }?.let { dateInput = it }
                },
                enabled = !saving,
                label = "Data do pagamento",
                error = error(PaymentField.DATE),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = DueDateMask,
            )
            Text(
                "Forma de pagamento",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.onSurface,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.entries.forEach { option ->
                    FilterChip(
                        selected = method == option,
                        onClick = {
                            method = option
                            if (!option.requiresCard) cardId = null
                        },
                        label = { Text(option.label) },
                        enabled = !saving && (!option.requiresCard || cards.isNotEmpty()),
                    )
                }
            }
            error(PaymentField.METHOD)?.let { Text(it, color = palette.danger) }
            if (cards.isEmpty()) {
                Text(
                    "Nenhum cartão cadastrado no portfólio. Cadastre um cartão para usar o cartão de crédito.",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurfaceVariant,
                )
            }
            if (method?.requiresCard == true && cards.isNotEmpty()) {
                Text(
                    "Cartão usado",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cards.forEach { card ->
                        FilterChip(
                            selected = cardId == card.id,
                            onClick = { cardId = card.id },
                            label = { Text(card.nameWithIdentifier()) },
                            enabled = !saving,
                        )
                    }
                }
                error(PaymentField.CARD)?.let { Text(it, color = palette.danger) }
            }
        },
        actions = {
            PistachePrimaryButton(
                text = "Registrar",
                onClick = {
                    submitted = true
                    if (validation.isValid) {
                        onSave(validation.amount!!, validation.date!!, validation.method!!, validation.cardId)
                    }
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
