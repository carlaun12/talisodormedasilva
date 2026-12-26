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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.clearly.domain.installmentLoan
import com.clearly.domain.normalizeBank
import com.clearly.domain.validateBank
import com.clearly.domain.validateName
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.components.BankInput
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

internal enum class Field(val title: String, val keyboard: KeyboardType) {
    LOAN_NAME("Nome do empréstimo", KeyboardType.Text),
    NAME("Nome", KeyboardType.Text),
    BANK("Banco", KeyboardType.Text),
    RECEIVED("Valor recebido (R$)", KeyboardType.Decimal),
    PAYMENT("Valor da parcela (R$)", KeyboardType.Decimal),
    TOTAL("Quantidade total de parcelas", KeyboardType.Number),
    PAID("Quantidade de parcelas pagas", KeyboardType.Number),
    FIRST_DUE("Data do primeiro vencimento", KeyboardType.Number),
    LAST4("Quatro últimos dígitos", KeyboardType.Number), BALANCE("Saldo (R$)", KeyboardType.Decimal),
    LIMIT("Limite (R$)", KeyboardType.Decimal),
    CATEGORY("Categoria", KeyboardType.Text), AMOUNT("Valor (R$)", KeyboardType.Decimal),
    DUE("Próximo vencimento (dd/mm/aaaa)", KeyboardType.Number),
}

internal fun fields(type: SourceType) = when (type) {
    SourceType.LOAN -> listOf(Field.LOAN_NAME, Field.BANK, Field.RECEIVED, Field.PAYMENT, Field.TOTAL, Field.PAID, Field.FIRST_DUE)
    SourceType.CARD -> listOf(Field.NAME, Field.BANK, Field.LAST4, Field.BALANCE, Field.LIMIT, Field.DUE)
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
    bankSuggestions: List<String> = emptyList(),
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
                if (isCardManagementBlocked(type)) {
                    CardsUnavailableNotice()
                } else {
                    ItemForm(type, saving, error, onSave, recurringToEdit, lastPaidDueDate, bankSuggestions)
                }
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
    bankSuggestions: List<String>,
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
    var frequency by rememberSaveable { mutableStateOf(recurringToEdit?.frequency ?: Frequency.MONTHLY) }
    var amountMode by rememberSaveable { mutableStateOf(recurringToEdit?.amountMode ?: RecurringAmountMode.FIXED) }
    val form = validate(type, values, frequency, amountMode, lastPaidDueDate)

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
        val isDueDate = field == Field.DUE || field == Field.FIRST_DUE
        val value = values[field.name].orEmpty()
        if (field == Field.BANK) {
            BankInput(
                value = value,
                onValueChange = { input -> values = HashMap(values).apply { put(field.name, input) } },
                suggestions = bankSuggestions,
                enabled = !saving,
                error = message,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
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
    }
    if (type == SourceType.RECURRING) {
        Text("Frequência", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Frequency.entries.forEach { option ->
                FilterChip(frequency == option, { frequency = option }, label = { Text(option.label) }, enabled = !saving)
            }
        }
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

internal data class LoanFormValidation(val errors: Map<Field, String>, val loan: Loan?)

internal data class CardFormValidation(val errors: Map<Field, String>, val card: CreditCard?)

private class FormValidator(private val values: Map<String, String>) {
    val errors = linkedMapOf<Field, String>()

    fun text(field: Field): String = values[field.name].orEmpty().trim()

    fun required(field: Field): String = text(field).also {
        if (it.isBlank()) errors[field] = "Campo obrigatório"
    }

    fun name(field: Field): String = text(field).also {
        validateName(it)?.let { message -> errors[field] = message }
    }

    fun bank(): String {
        val value = normalizeBank(text(Field.BANK))
        validateBank(value)?.let { errors[Field.BANK] = it }
        return value
    }

    fun cents(field: Field, allowZero: Boolean = false): Long {
        val value = parseBrlCents(text(field))
        if (value == null || (!allowZero && value == 0L)) {
            errors[field] = if (allowZero) "Informe um valor igual ou maior que zero, com até duas casas decimais."
            else "Informe um valor positivo com até duas casas decimais."
        }
        return value ?: 0
    }

    fun positiveCents(field: Field): Long {
        val value = parseBrlCents(text(field))
        if (value == null || value <= 0) {
            errors[field] = "Informe um valor positivo com até duas casas decimais."
        }
        return value?.takeIf { it > 0 } ?: 0
    }

    fun integer(field: Field, range: IntRange, message: String): Int? {
        val raw = text(field)
        if (raw.isBlank()) {
            errors[field] = "Campo obrigatório"
            return null
        }
        val value = raw.toIntOrNull()
        if (value == null || value !in range) errors[field] = message
        return value?.takeIf { it in range }
    }

    fun date(field: Field, rejectThrough: LocalDate? = null): LocalDate {
        val parsed = parseDateInput(text(field))
        when {
            parsed == null -> errors[field] = "Informe uma data válida, como 15/01/2027."
            rejectThrough != null && parsed <= rejectThrough ->
                errors[field] = "Informe uma data após o último vencimento pago (${rejectThrough.fullLabel()})."
        }
        return parsed ?: LocalDate.of(2000, 1, 1)
    }

}

internal fun validateLoanForm(values: Map<String, String>): LoanFormValidation {
    val validator = FormValidator(values)
    val name = validator.name(Field.LOAN_NAME)
    val bank = validator.bank()
    val received = validator.positiveCents(Field.RECEIVED)
    val payment = validator.positiveCents(Field.PAYMENT)
    val total = validator.integer(Field.TOTAL, 1..1200, "Informe a quantidade total de parcelas (de 1 a 1.200).")
    val paid = validator.integer(
        Field.PAID,
        0..(total ?: 1200),
        if (total != null) "Informe a quantidade de parcelas pagas (de 0 a $total)."
        else "Informe a quantidade de parcelas pagas.",
    )
    val firstDueDate = validator.date(Field.FIRST_DUE)
    val loan = if (validator.errors.isEmpty()) {
        installmentLoan(name, received, payment, requireNotNull(total), requireNotNull(paid), firstDueDate)
            .copy(bank = bank)
    } else null
    return LoanFormValidation(validator.errors, loan)
}

internal fun validateCardForm(values: Map<String, String>): CardFormValidation {
    val validator = FormValidator(values)
    val name = validator.required(Field.NAME)
    val bank = validator.bank()
    val due = validator.date(Field.DUE)
    val last4 = validator.text(Field.LAST4)
    if (!last4.matches(Regex("[0-9]{4}"))) validator.errors[Field.LAST4] = "Informe exatamente quatro dígitos."
    val balance = validator.cents(Field.BALANCE, allowZero = true)
    val card = CreditCard(
        name = name,
        bank = bank,
        network = "",
        last4 = last4,
        balance = balance,
        limit = validator.cents(Field.LIMIT),
        minPayment = balance,
        dueDate = due,
        apr = 0.0,
    )
    return CardFormValidation(validator.errors, card.takeIf { validator.errors.isEmpty() })
}

private fun validate(
    type: SourceType,
    values: Map<String, String>,
    frequency: Frequency,
    amountMode: RecurringAmountMode,
    lastPaidDueDate: LocalDate?,
): ValidatedForm = when (type) {
    SourceType.LOAN -> validateLoanForm(values).let { ValidatedForm(it.errors, it.loan) }
    SourceType.CARD -> validateCardForm(values).let { ValidatedForm(it.errors, it.card) }
    SourceType.RECURRING -> {
        val validator = FormValidator(values)
        val name = validator.required(Field.NAME)
        val due = validator.date(Field.DUE, lastPaidDueDate)
        val amount = if (amountMode == RecurringAmountMode.AUTOMATIC && validator.text(Field.AMOUNT).isBlank()) {
            0L
        } else validator.cents(Field.AMOUNT)
        val source = RecurringExpense(name = name, category = validator.required(Field.CATEGORY), amount = amount,
            frequency = frequency, nextDueDate = due, active = true, amountMode = amountMode)
        ValidatedForm(validator.errors, source.takeIf { validator.errors.isEmpty() })
    }
}
