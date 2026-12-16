package com.clearly.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.ui.components.DueDateDigitCount
import com.clearly.ui.components.DueDateMask
import com.clearly.ui.components.SegmentedTabs
import com.clearly.ui.components.dueDateDigits
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.parseDateInput
import com.clearly.ui.theme.ClearlySpacing
import java.time.LocalDate

private enum class Field(val title: String, val keyboard: KeyboardType) {
    NAME("Nome", KeyboardType.Text), TYPE("Tipo de empréstimo", KeyboardType.Text),
    PRINCIPAL("Valor original (R$)", KeyboardType.Decimal), REMAINING("Saldo devedor (R$)", KeyboardType.Decimal),
    APR("Juros anuais (%)", KeyboardType.Decimal), MONTHLY("Parcela mensal (R$)", KeyboardType.Decimal),
    TERM("Meses restantes", KeyboardType.Number), NETWORK("Bandeira do cartão", KeyboardType.Text),
    LAST4("Quatro últimos dígitos", KeyboardType.Number), BALANCE("Saldo (R$)", KeyboardType.Decimal),
    LIMIT("Limite (R$)", KeyboardType.Decimal), MINIMUM("Pagamento mínimo (R$)", KeyboardType.Decimal),
    CATEGORY("Categoria", KeyboardType.Text), AMOUNT("Valor (R$)", KeyboardType.Decimal),
    DUE("Próximo vencimento (dd/mm/aaaa)", KeyboardType.Number),
}

private fun fields(type: SourceType) = when (type) {
    SourceType.LOAN -> listOf(Field.NAME, Field.TYPE, Field.PRINCIPAL, Field.REMAINING, Field.APR,
        Field.MONTHLY, Field.TERM, Field.DUE)
    SourceType.CARD -> listOf(Field.NAME, Field.NETWORK, Field.LAST4, Field.BALANCE, Field.LIMIT,
        Field.MINIMUM, Field.APR, Field.DUE)
    SourceType.RECURRING -> listOf(Field.NAME, Field.CATEGORY, Field.AMOUNT, Field.DUE)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemSheet(
    initialType: SourceType,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (FinancialSource) -> Unit,
    recurringToEdit: RecurringExpense? = null,
    lastPaidDueDate: LocalDate? = null,
) {
    var type by rememberSaveable { mutableStateOf(initialType) }
    ModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = ClearlySpacing.screen, end = ClearlySpacing.screen, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (recurringToEdit == null) "Adicionar item" else "Editar recorrência",
                style = MaterialTheme.typography.titleLarge)
            if (recurringToEdit == null) SegmentedTabs(type, { if (!saving) type = it })
            key(type, recurringToEdit?.id) {
                ItemForm(type, saving, error, onSave, recurringToEdit, lastPaidDueDate)
            }
        }
    }
}

@Composable
private fun ItemForm(
    type: SourceType,
    saving: Boolean,
    error: String?,
    onSave: (FinancialSource) -> Unit,
    recurringToEdit: RecurringExpense?,
    lastPaidDueDate: LocalDate?,
) {
    var values by rememberSaveable {
        mutableStateOf(hashMapOf<String, String>().apply {
            recurringToEdit?.let { expense ->
                put(Field.NAME.name, expense.name)
                put(Field.CATEGORY.name, expense.category)
                put(Field.AMOUNT.name, expense.amount.takeIf { it > 0 }?.let { money(it).removePrefix("R$").trim() }.orEmpty())
                put(Field.DUE.name, expense.dueDate.fullLabel())
            }
        })
    }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var autopay by rememberSaveable { mutableStateOf(false) }
    var frequency by rememberSaveable { mutableStateOf(recurringToEdit?.frequency ?: Frequency.MONTHLY) }
    var amountMode by rememberSaveable { mutableStateOf(recurringToEdit?.amountMode ?: RecurringAmountMode.FIXED) }
    val haptics = LocalHapticFeedback.current
    val form = validate(type, values, autopay, frequency, amountMode, lastPaidDueDate)

    fields(type).forEach { field ->
        if (field == Field.AMOUNT) {
            val variable = amountMode != RecurringAmountMode.FIXED
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!variable, { amountMode = RecurringAmountMode.FIXED }, { Text("Valor fixo") }, enabled = !saving)
                FilterChip(variable, { amountMode = RecurringAmountMode.AUTOMATIC }, { Text("Valor variável") }, enabled = !saving)
            }
            if (variable) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(amountMode == RecurringAmountMode.AUTOMATIC,
                        { amountMode = RecurringAmountMode.AUTOMATIC }, { Text("Automática") }, enabled = !saving)
                    FilterChip(amountMode == RecurringAmountMode.MANUAL,
                        { amountMode = RecurringAmountMode.MANUAL }, { Text("Manual") }, enabled = !saving)
                }
            }
        }
        val message = if (submitted) form.errors[field] else null
        val isDueDate = field == Field.DUE
        val value = values[field.name].orEmpty()
        val label = if (field == Field.AMOUNT) when (amountMode) {
            RecurringAmountMode.FIXED -> field.title
            RecurringAmountMode.AUTOMATIC -> "Estimativa inicial opcional (R$)"
            RecurringAmountMode.MANUAL -> "Estimativa manual (R$)"
        } else field.title
        val help = if (field == Field.AMOUNT && amountMode == RecurringAmountMode.AUTOMATIC) {
            "Usa a média dos últimos 3 valores reais."
        } else null
        OutlinedTextField(
            value = if (isDueDate) dueDateDigits(value).take(DueDateDigitCount) else value,
            onValueChange = { input ->
                val updated = if (isDueDate) dueDateDigits(input).takeIf { it.length <= DueDateDigitCount }
                    else input.take(80)
                if (updated != null) values = HashMap(values).apply { put(field.name, updated) }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            isError = message != null,
            supportingText = (message ?: help)?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = field.keyboard),
            visualTransformation = if (isDueDate) DueDateMask else VisualTransformation.None,
            singleLine = true,
        )
    }
    when (type) {
        SourceType.LOAN -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Débito automático cadastrado", Modifier.weight(1f))
            Switch(autopay, {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                autopay = it
            }, enabled = !saving, modifier = Modifier.semantics { contentDescription = "Débito automático cadastrado" })
        }
        SourceType.RECURRING -> {
            Text("Frequência", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Frequency.entries.forEach { option ->
                    FilterChip(frequency == option, { frequency = option }, label = { Text(option.label) }, enabled = !saving)
                }
            }
        }
        SourceType.CARD -> Unit
    }
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
    Button(
        onClick = {
            submitted = true
            form.source?.let(onSave)
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = !saving,
    ) {
        Text(when {
            saving -> "Salvando…"
            recurringToEdit != null -> "Salvar alterações"
            else -> "Adicionar ${type.singular.lowercase()}"
        })
    }
}

private data class ValidatedForm(val errors: Map<Field, String>, val source: FinancialSource?)

private fun validate(
    type: SourceType,
    values: Map<String, String>,
    autopay: Boolean,
    frequency: Frequency,
    amountMode: RecurringAmountMode,
    lastPaidDueDate: LocalDate?,
): ValidatedForm {
    val errors = mutableMapOf<Field, String>()
    fun text(field: Field): String = values[field.name].orEmpty().trim()
    fun required(field: Field): String = text(field).also {
        if (it.isBlank()) errors[field] = "Campo obrigatório"
    }
    fun cents(field: Field, allowZero: Boolean = false): Long {
        val value = parseBrlCents(text(field))
        if (value == null || (!allowZero && value == 0L)) {
            errors[field] = if (allowZero) "Informe um valor igual ou maior que zero, com até duas casas decimais."
                else "Informe um valor positivo com até duas casas decimais."
        }
        return value ?: 0
    }
    fun apr(): Double = text(Field.APR).replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..100.0 } ?: run {
        errors[Field.APR] = "Informe uma taxa anual entre 0 e 100."
        0.0
    }

    val name = required(Field.NAME)
    val date = parseDateInput(text(Field.DUE))
    if (date == null) errors[Field.DUE] = "Informe uma data válida, como 15/01/2027."
    else if (lastPaidDueDate != null && date <= lastPaidDueDate) {
        errors[Field.DUE] = "Informe uma data após o último vencimento pago (${lastPaidDueDate.fullLabel()})."
    }
    val due = date ?: LocalDate.of(2000, 1, 1)
    val source = when (type) {
        SourceType.LOAN -> {
            val loanType = required(Field.TYPE)
            val principal = cents(Field.PRINCIPAL)
            val remaining = cents(Field.REMAINING, allowZero = true)
            if (remaining > principal && Field.PRINCIPAL !in errors) errors[Field.REMAINING] = "O saldo não pode exceder o valor original."
            val payment = cents(Field.MONTHLY)
            val term = text(Field.TERM).toIntOrNull()?.takeIf { it in 0..1200 }
            if (term == null || (term == 0 && remaining > 0)) errors[Field.TERM] = "Informe quantos meses faltam (de 1 a 1.200)."
            Loan(name = name, type = loanType, principal = principal, remaining = remaining, apr = apr(),
                monthlyPayment = payment, dueDay = due.dayOfMonth, termMonthsLeft = term ?: 0,
                autopay = autopay, dueDate = due)
        }
        SourceType.CARD -> {
            val network = required(Field.NETWORK)
            val last4 = text(Field.LAST4)
            if (!last4.matches(Regex("[0-9]{4}"))) errors[Field.LAST4] = "Informe exatamente quatro dígitos."
            CreditCard(name = name, network = network, last4 = last4, balance = cents(Field.BALANCE, allowZero = true),
                limit = cents(Field.LIMIT), minPayment = cents(Field.MINIMUM), dueDate = due, apr = apr())
        }
        SourceType.RECURRING -> {
            val amount = if (amountMode == RecurringAmountMode.AUTOMATIC && text(Field.AMOUNT).isBlank()) {
                0L
            } else cents(Field.AMOUNT)
            RecurringExpense(name = name, category = required(Field.CATEGORY), amount = amount,
                frequency = frequency, nextDueDate = due, active = true, amountMode = amountMode)
        }
    }
    return ValidatedForm(errors, source.takeIf { errors.isEmpty() })
}
