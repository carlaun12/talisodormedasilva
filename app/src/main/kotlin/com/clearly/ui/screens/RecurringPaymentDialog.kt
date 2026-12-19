package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.PaymentMethod
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.ui.components.DueDateDigitCount
import com.clearly.ui.components.DueDateMask
import com.clearly.ui.components.dueDateDigits
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.parseDateInput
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
    val validation = validateRecurringPayment(expense, amountInput, dateInput, method, cardId, cards, today)
    fun error(field: PaymentField) = if (submitted) validation.errors[field] else null

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Registrar pagamento") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("${expense.name} · Vencimento em ${expense.dueDate.fullLabel()}")
                if (expense.amountMode == RecurringAmountMode.FIXED) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Valor", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(money(expense.amountDue), style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.take(80) },
                        enabled = !saving,
                        label = { Text("Valor pago (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = error(PaymentField.AMOUNT) != null,
                        supportingText = error(PaymentField.AMOUNT)?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = dueDateDigits(dateInput).take(DueDateDigitCount),
                    onValueChange = { input ->
                        dueDateDigits(input).takeIf { it.length <= DueDateDigitCount }?.let { dateInput = it }
                    },
                    enabled = !saving,
                    label = { Text("Data do pagamento") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = DueDateMask,
                    singleLine = true,
                    isError = error(PaymentField.DATE) != null,
                    supportingText = error(PaymentField.DATE)?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Forma de pagamento", style = MaterialTheme.typography.labelLarge)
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
                error(PaymentField.METHOD)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (cards.isEmpty()) {
                    Text("Nenhum cartão cadastrado no portfólio. Cadastre um cartão para usar o cartão de crédito.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (method?.requiresCard == true && cards.isNotEmpty()) {
                    Text("Cartão usado", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cards.forEach { card ->
                            FilterChip(
                                selected = cardId == card.id,
                                onClick = { cardId = card.id },
                                label = { Text("${card.name} •••• ${card.last4}") },
                                enabled = !saving,
                            )
                        }
                    }
                    error(PaymentField.CARD)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton({
                submitted = true
                if (validation.isValid) {
                    onSave(validation.amount!!, validation.date!!, validation.method!!, validation.cardId)
                }
            }, enabled = !saving) { Text("Registrar") }
        },
        dismissButton = { TextButton(onDismiss, enabled = !saving) { Text("Cancelar") } },
    )
}
