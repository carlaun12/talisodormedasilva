package com.clearly.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
import com.clearly.domain.automaticCardName
import com.clearly.domain.installmentLoan
import com.clearly.domain.normalizeBank
import com.clearly.domain.onDay
import com.clearly.domain.validateBank
import com.clearly.domain.validateName
import com.clearly.domain.withInvoices
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.components.BankInput
import com.clearly.ui.components.DueDateDigitCount
import com.clearly.ui.components.DueDateMask
import com.clearly.ui.components.FormFieldShape
import com.clearly.ui.components.SegmentedTabs
import com.clearly.ui.components.dueDateDigits
import com.clearly.ui.components.formFieldColors
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.parseDateInput
import java.time.LocalDate
import java.time.YearMonth

internal enum class Field(val title: String, val keyboard: KeyboardType) {
    LOAN_NAME("Nome do empréstimo", KeyboardType.Text),
    NAME("Nome", KeyboardType.Text),
    BANK("Banco", KeyboardType.Text),
    RECEIVED("Valor recebido", KeyboardType.Decimal),
    PAYMENT("Valor da parcela", KeyboardType.Decimal),
    TOTAL("Total de parcelas", KeyboardType.Number),
    PAID("Parcelas pagas", KeyboardType.Number),
    FIRST_DUE("Primeiro vencimento", KeyboardType.Number),
    LAST4("Quatro últimos dígitos", KeyboardType.Number),
    LIMIT("Limite total", KeyboardType.Decimal),
    CLOSING_DAY("Dia de fechamento", KeyboardType.Number),
    DUE_DAY("Dia de vencimento", KeyboardType.Number),
    FIRST_INVOICE("Primeira fatura", KeyboardType.Number),
    LAST_INVOICE("Última fatura", KeyboardType.Number),
    CATEGORY("Categoria", KeyboardType.Text), AMOUNT("Valor", KeyboardType.Decimal),
    DUE("Próximo vencimento", KeyboardType.Number),
}

private val CurrencyFields = setOf(Field.RECEIVED, Field.PAYMENT, Field.LIMIT, Field.AMOUNT)
private val DueDateFields = setOf(Field.DUE, Field.FIRST_DUE)

internal fun fields(type: SourceType) = when (type) {
    SourceType.LOAN -> formSections(type).flatMap { it.rows.flatten() }
    SourceType.CARD -> listOf(
        Field.NAME, Field.BANK, Field.LAST4, Field.LIMIT,
        Field.CLOSING_DAY, Field.DUE_DAY, Field.FIRST_INVOICE, Field.LAST_INVOICE,
    )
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
    today: LocalDate = LocalDate.now(),
) {
    var type by rememberSaveable { mutableStateOf(initialType) }
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (recurringToEdit == null) "Adicionar item" else "Editar recorrência",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            if (recurringToEdit == null) SegmentedTabs(type, { if (!saving) type = it })
            key(type, recurringToEdit?.id) {
                if (isCardManagementBlocked(type)) {
                    CardsUnavailableNotice()
                } else {
                    ItemForm(type, saving, error, onSave, recurringToEdit, lastPaidDueDate, bankSuggestions, today)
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
    today: LocalDate,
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
    var firstInvoiceAuto by rememberSaveable { mutableStateOf(type == SourceType.CARD) }
    val suggestedFirstDigits = if (type == SourceType.CARD) {
        parseInvoiceDay(values[Field.DUE_DAY.name].orEmpty())?.let { dueDay ->
            formatInvoiceMonthDigits(suggestedFirstInvoiceMonth(today, dueDay))
        }
    } else null
    val effectiveValues = if (type == SourceType.CARD && firstInvoiceAuto && suggestedFirstDigits != null) {
        HashMap(values).apply { put(Field.FIRST_INVOICE.name, suggestedFirstDigits) }
    } else values
    val form = validate(type, effectiveValues, frequency, amountMode, lastPaidDueDate, today)

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sideBySide = maxWidth >= 440.dp && LocalDensity.current.fontScale <= 1.3f
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            formSections(type).forEach { section ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    section.title?.let { title ->
                        Text(
                            title,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        section.rows.forEach { row ->
                            FieldRow(row, sideBySide) { field, fieldModifier ->
                                FormField(
                                    field = field,
                                    type = type,
                                    value = effectiveValues[field.name].orEmpty(),
                                    label = fieldLabel(field, type, amountMode),
                                    placeholder = if (type == SourceType.CARD && field == Field.NAME) {
                                        cardNamePlaceholder(
                                            values[Field.BANK.name].orEmpty(),
                                            values[Field.LAST4.name].orEmpty(),
                                        )
                                    } else null,
                                    message = if (submitted) form.errors[field] else null,
                                    help = if (field == Field.AMOUNT && amountMode == RecurringAmountMode.AUTOMATIC) {
                                        "Usa a média dos últimos 3 valores reais."
                                    } else null,
                                    enabled = !saving,
                                    amountMode = amountMode,
                                    onAmountModeChange = { amountMode = it },
                                    onValueChange = { input ->
                                        values = HashMap(values).apply { put(field.name, input) }
                                    },
                                    bankSuggestions = bankSuggestions,
                                    modifier = fieldModifier,
                                )
                            }
                        }
                    }
                }
            }
            if (type == SourceType.CARD) {
                form.cardInvoice?.let { invoice ->
                    CardInvoiceEditor(
                        closingDay = effectiveValues[Field.CLOSING_DAY.name].orEmpty(),
                        onClosingDayChange = { input ->
                            values = HashMap(values).apply { put(Field.CLOSING_DAY.name, input) }
                        },
                        dueDay = effectiveValues[Field.DUE_DAY.name].orEmpty(),
                        onDueDayChange = { input ->
                            values = HashMap(values).apply { put(Field.DUE_DAY.name, input) }
                        },
                        firstInvoice = effectiveValues[Field.FIRST_INVOICE.name].orEmpty(),
                        onFirstInvoiceChange = { input ->
                            firstInvoiceAuto = false
                            values = HashMap(values).apply { put(Field.FIRST_INVOICE.name, input) }
                        },
                        lastInvoice = effectiveValues[Field.LAST_INVOICE.name].orEmpty(),
                        onLastInvoiceChange = { input ->
                            values = HashMap(values).apply { put(Field.LAST_INVOICE.name, input) }
                        },
                        amountInputs = parseInvoiceAmountInputs(effectiveValues),
                        onAmountChange = { month, input ->
                            values = HashMap(values).apply { put(invoiceAmountKey(month), input) }
                        },
                        validation = invoice,
                        submitted = submitted,
                        enabled = !saving,
                    )
                }
            }
            if (type == SourceType.RECURRING) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Frequência",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Frequency.entries.forEach { option ->
                            FilterChip(frequency == option, { frequency = option },
                                label = { Text(option.label) }, enabled = !saving)
                        }
                    }
                }
            }
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            Button(
                onClick = {
                    submitted = true
                    form.source?.let(onSave)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !saving,
            ) {
                Text(when {
                    saving -> "Salvando…"
                    recurringToEdit != null -> "Salvar alterações"
                    else -> "Adicionar ${type.singular.lowercase()}"
                })
            }
        }
    }
}

private data class FormSection(val title: String?, val rows: List<List<Field>>)

private fun formSections(type: SourceType): List<FormSection> = when (type) {
    SourceType.LOAN -> listOf(
        FormSection("Identificação", listOf(listOf(Field.LOAN_NAME, Field.BANK))),
        FormSection("Valores", listOf(listOf(Field.RECEIVED, Field.PAYMENT))),
        FormSection("Parcelamento", listOf(listOf(Field.TOTAL, Field.PAID), listOf(Field.FIRST_DUE))),
    )
    SourceType.CARD -> listOf(
        FormSection("Identificação", listOf(listOf(Field.NAME, Field.BANK))),
        FormSection("Dados do cartão", listOf(listOf(Field.LAST4, Field.LIMIT))),
    )
    SourceType.RECURRING -> listOf(
        FormSection(null, listOf(Field.NAME, Field.CATEGORY, Field.AMOUNT, Field.DUE).map { listOf(it) }),
    )
}

@Composable
private fun FieldRow(
    fields: List<Field>,
    sideBySide: Boolean,
    content: @Composable (Field, Modifier) -> Unit,
) {
    if (sideBySide && fields.size > 1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            fields.forEach { field -> content(field, Modifier.weight(1f)) }
        }
    } else {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fields.forEach { field -> content(field, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun FormField(
    field: Field,
    type: SourceType,
    value: String,
    label: String,
    placeholder: String?,
    message: String?,
    help: String?,
    enabled: Boolean,
    amountMode: RecurringAmountMode,
    onAmountModeChange: (RecurringAmountMode) -> Unit,
    onValueChange: (String) -> Unit,
    bankSuggestions: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (field == Field.AMOUNT) {
            RecurringAmountChips(amountMode, enabled, onAmountModeChange)
        }
        if (field == Field.BANK) {
            BankInput(
                value = value,
                onValueChange = onValueChange,
                suggestions = bankSuggestions,
                enabled = enabled,
                error = message,
                modifier = Modifier.fillMaxWidth(),
                refined = true,
            )
        } else {
            val isDueDate = field in DueDateFields
            val fieldPlaceholder: String? = when {
                type == SourceType.CARD && field == Field.NAME -> placeholder
                isDueDate -> "dd/mm/aaaa"
                else -> null
            }
            val placeholderContent: (@Composable () -> Unit)? = fieldPlaceholder?.let { hint ->
                { Text(hint) }
            }
            val prefix: (@Composable () -> Unit)? = if (field in CurrencyFields) {
                { Text("R$") }
            } else null
            OutlinedTextField(
                value = if (isDueDate) dueDateDigits(value).take(DueDateDigitCount) else value,
                onValueChange = { input ->
                    val updated = if (isDueDate) dueDateDigits(input).takeIf { it.length <= DueDateDigitCount }
                    else input.take(80)
                    if (updated != null) onValueChange(updated)
                },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                placeholder = placeholderContent,
                prefix = prefix,
                isError = message != null,
                supportingText = (message ?: help)?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = field.keyboard),
                visualTransformation = if (isDueDate) DueDateMask else VisualTransformation.None,
                singleLine = true,
                shape = FormFieldShape,
                colors = formFieldColors(),
            )
        }
    }
}

@Composable
private fun RecurringAmountChips(
    amountMode: RecurringAmountMode,
    enabled: Boolean,
    onAmountModeChange: (RecurringAmountMode) -> Unit,
) {
    val variable = amountMode != RecurringAmountMode.FIXED
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!variable, { onAmountModeChange(RecurringAmountMode.FIXED) },
                { Text("Valor fixo") }, enabled = enabled)
            FilterChip(variable, { onAmountModeChange(RecurringAmountMode.AUTOMATIC) },
                { Text("Valor variável") }, enabled = enabled)
        }
        if (variable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    amountMode == RecurringAmountMode.AUTOMATIC,
                    { onAmountModeChange(RecurringAmountMode.AUTOMATIC) },
                    { Text("Automática") },
                    enabled = enabled,
                )
                FilterChip(
                    amountMode == RecurringAmountMode.MANUAL,
                    { onAmountModeChange(RecurringAmountMode.MANUAL) },
                    { Text("Manual") },
                    enabled = enabled,
                )
            }
        }
    }
}

private fun cardNamePlaceholder(bank: String, last4: String): String {
    val bankHint = normalizeBank(bank).ifEmpty { "Banco" }
    val last4Hint = last4.trim().takeIf { it.length == 4 } ?: "0012"
    return automaticCardName(bankHint, last4Hint)
}

internal fun fieldLabel(
    field: Field,
    type: SourceType,
    amountMode: RecurringAmountMode = RecurringAmountMode.FIXED,
): String = when {
    field == Field.NAME && type == SourceType.CARD -> "Nome (opcional)"
    field == Field.DUE && type == SourceType.CARD -> "Vencimento"
    field == Field.AMOUNT -> when (amountMode) {
        RecurringAmountMode.FIXED -> field.title
        RecurringAmountMode.AUTOMATIC -> "Estimativa inicial opcional"
        RecurringAmountMode.MANUAL -> "Estimativa manual"
    }
    else -> field.title
}

private data class ValidatedForm(
    val errors: Map<Field, String>,
    val source: FinancialSource?,
    val cardInvoice: InvoiceEditorValidation? = null,
)

internal data class LoanFormValidation(val errors: Map<Field, String>, val loan: Loan?)

internal data class CardFormValidation(
    val errors: Map<Field, String>,
    val card: CreditCard?,
    val invoice: InvoiceEditorValidation? = null,
)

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

internal fun validateCardForm(
    values: Map<String, String>,
    today: LocalDate = LocalDate.now(),
    paidMonths: Set<YearMonth> = emptySet(),
): CardFormValidation {
    val validator = FormValidator(values)
    val bank = validator.bank()
    val last4 = validator.text(Field.LAST4)
    if (!last4.matches(Regex("[0-9]{4}"))) validator.errors[Field.LAST4] = "Informe exatamente quatro dígitos."
    val providedName = validator.text(Field.NAME)
    val name = if (providedName.isEmpty()) {
        automaticCardName(bank, last4)
    } else {
        validateName(providedName)?.let { validator.errors[Field.NAME] = it }
        providedName
    }
    val limit = validator.cents(Field.LIMIT)
    val invoice = validateCardInvoiceEditor(
        closingDayInput = validator.text(Field.CLOSING_DAY),
        dueDayInput = validator.text(Field.DUE_DAY),
        firstInvoiceInput = validator.text(Field.FIRST_INVOICE),
        lastInvoiceInput = validator.text(Field.LAST_INVOICE),
        amountInputs = parseInvoiceAmountInputs(values),
        today = today,
        paidMonths = paidMonths,
    )
    val errors = linkedMapOf<Field, String>().apply {
        putAll(validator.errors)
        invoice.errors.forEach { (field, message) ->
            put(field, get(field)?.let { "$it $message" } ?: message)
        }
    }
    val closingDay = invoice.closingDay
    val dueDay = invoice.dueDay
    val firstMonth = invoice.firstMonth
    val card = if (
        errors.isEmpty() && invoice.isValid && closingDay != null && dueDay != null && firstMonth != null
    ) {
        CreditCard(
            name = name,
            bank = bank,
            network = "",
            last4 = last4,
            balance = 0L,
            limit = limit,
            minPayment = 0L,
            dueDate = firstMonth.onDay(dueDay),
            apr = 0.0,
            dueDay = dueDay,
        ).withInvoices(closingDay, dueDay, invoice.invoices)
    } else null
    return CardFormValidation(errors, card, invoice)
}

private fun validate(
    type: SourceType,
    values: Map<String, String>,
    frequency: Frequency,
    amountMode: RecurringAmountMode,
    lastPaidDueDate: LocalDate?,
    today: LocalDate,
): ValidatedForm = when (type) {
    SourceType.LOAN -> validateLoanForm(values).let { ValidatedForm(it.errors, it.loan) }
    SourceType.CARD -> validateCardForm(values, today).let { ValidatedForm(it.errors, it.card, it.invoice) }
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
