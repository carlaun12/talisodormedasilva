package com.clearly.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.SegmentedTabs
import com.clearly.ui.components.dueDateDigits
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.parseDateInput
import com.clearly.ui.components.pistachePalette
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
private val PinnedFooterMinHeight = 520.dp
private val InlineActionsMinWidth = 320.dp

internal fun fields(type: SourceType): List<Field> =
    (0 until AddItemStepCount).flatMap { step -> fieldsForStep(type, step) }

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
    val palette = pistachePalette()
    var type by rememberSaveable { mutableStateOf(initialType) }
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = palette.surface,
        contentColor = palette.onSurface,
    ) {
        val sheetScrollState = rememberScrollState()
        val formScrollState = rememberScrollState()
        BoxWithConstraints(Modifier.fillMaxWidth().imePadding()) {
            // Em pouca altura (teclado aberto ou tela curta) o formulário inteiro rola
            // junto com o cabeçalho para manter campos e ações alcançáveis.
            val compactLayout = maxHeight < PinnedFooterMinHeight
            Column(
                Modifier.fillMaxWidth()
                    .then(if (compactLayout) Modifier.verticalScroll(sheetScrollState) else Modifier)
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (recurringToEdit == null) "Adicionar item" else "Editar recorrência",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 28.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = palette.onSurface,
                    )
                    CloseSheetButton(enabled = !saving, onClick = onDismiss)
                }
                if (recurringToEdit == null) SegmentedTabs(type, { if (!saving) type = it })
                key(type, recurringToEdit?.id) {
                    if (isCardManagementBlocked(type)) {
                        CardsUnavailableNotice()
                    } else {
                        ItemForm(
                            type = type,
                            saving = saving,
                            error = error,
                            onSave = onSave,
                            recurringToEdit = recurringToEdit,
                            lastPaidDueDate = lastPaidDueDate,
                            bankSuggestions = bankSuggestions,
                            today = today,
                            scrollState = if (compactLayout) sheetScrollState else formScrollState,
                            pinFooter = !compactLayout,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloseSheetButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Box(
        modifier.size(48.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Fechar" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(palette.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(16.dp)) {
                val stroke = 2.2.dp.toPx()
                val tint = palette.onSurfaceVariant
                drawLine(
                    tint,
                    Offset(size.width * 0.18f, size.height * 0.18f),
                    Offset(size.width * 0.82f, size.height * 0.82f),
                    stroke,
                    StrokeCap.Round,
                )
                drawLine(
                    tint,
                    Offset(size.width * 0.82f, size.height * 0.18f),
                    Offset(size.width * 0.18f, size.height * 0.82f),
                    stroke,
                    StrokeCap.Round,
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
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
    scrollState: ScrollState,
    pinFooter: Boolean,
) {
    val palette = pistachePalette()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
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
    var step by rememberSaveable { mutableStateOf(0) }
    var stepSubmitted by rememberSaveable { mutableStateOf(false) }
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
    val stepFields = fieldsForStep(type, step)
    val stepErrors = errorsForStep(type, step, form.errors)
    val invoiceValid = form.cardInvoice?.isValid ?: true
    val advance = {
        stepSubmitted = true
        if (canAdvanceStep(type, step, form.errors)) {
            step = nextStep(step)
            stepSubmitted = false
        }
    }
    val submit = {
        stepSubmitted = true
        if (canSubmitStep(step, form.errors, invoiceValid)) {
            form.source?.let(onSave)
        } else {
            firstStepWithErrors(type, form.errors)?.let { errorStep ->
                if (errorStep != step) step = errorStep
            }
        }
    }
    LaunchedEffect(step) {
        scrollState.scrollTo(0)
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    val primaryText = when {
        saving -> "Salvando…"
        isLastStep(step) -> finalActionLabel(type, recurringToEdit != null)
        else -> "Continuar →"
    }
    val onPrimary: () -> Unit = { if (isLastStep(step)) submit() else advance() }
    val onBack: (() -> Unit)? = if (step > 0) {
        {
            step = previousStep(step)
            stepSubmitted = false
        }
    } else null

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier
                .then(if (pinFooter) Modifier.weight(1f, fill = false) else Modifier)
                .fillMaxWidth()
                .then(if (pinFooter) Modifier.verticalScroll(scrollState) else Modifier),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AddItemStepProgress(step)
            AddItemStepIllustration(
                type = type,
                step = step,
                modifier = Modifier.fillMaxWidth().height(112.dp),
            )
            Text(
                text = stepQuestion(type, step),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 23.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = palette.onSurface,
                textAlign = TextAlign.Center,
            )
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (type == SourceType.CARD && step == LastAddItemStep) {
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
                            submitted = stepSubmitted,
                            enabled = !saving,
                            showDayFields = false,
                        )
                    }
                } else {
                    stepFields.forEach { field ->
                        FormField(
                            field = field,
                            type = type,
                            value = effectiveValues[field.name].orEmpty(),
                            label = visualFieldLabel(field, type, amountMode),
                            placeholder = if (type == SourceType.CARD && field == Field.NAME) {
                                cardNamePlaceholder(
                                    values[Field.BANK.name].orEmpty(),
                                    values[Field.LAST4.name].orEmpty(),
                                )
                            } else null,
                            message = stepErrors[field]?.takeIf { stepSubmitted },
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (type == SourceType.RECURRING && step == LastAddItemStep && field == Field.DUE) {
                            FrequencyPicker(frequency, !saving) { frequency = it }
                        }
                    }
                }
            }
            Text(
                text = stepLegend(type, step, editing = recurringToEdit != null),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!pinFooter) {
                FormFooter(error, primaryText, onPrimary, onBack, enabled = !saving)
            }
        }
        if (pinFooter) {
            FormFooter(error, primaryText, onPrimary, onBack, enabled = !saving)
        }
    }
}

@Composable
private fun FormFooter(
    error: String?,
    primaryText: String,
    onPrimary: () -> Unit,
    onBack: (() -> Unit)?,
    enabled: Boolean,
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (error != null) {
            Text(
                text = error,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.error,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (onBack != null && maxWidth >= InlineActionsMinWidth) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PistacheTextButton(
                        text = "← Voltar",
                        onClick = onBack,
                        enabled = enabled,
                    )
                    PistachePrimaryButton(
                        text = primaryText,
                        onClick = onPrimary,
                        modifier = Modifier.weight(1f),
                        enabled = enabled,
                    )
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PistachePrimaryButton(
                        text = primaryText,
                        onClick = onPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = enabled,
                    )
                    if (onBack != null) {
                        PistacheTextButton(
                            text = "← Voltar",
                            onClick = onBack,
                            enabled = enabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrequencyPicker(
    frequency: Frequency,
    enabled: Boolean,
    onFrequencyChange: (Frequency) -> Unit,
) {
    val palette = pistachePalette()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Frequência",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = palette.onSurfaceVariant,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Frequency.entries.forEach { option ->
                FilterChip(
                    frequency == option,
                    { onFrequencyChange(option) },
                    label = { Text(option.label) },
                    enabled = enabled,
                )
            }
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
            val isDay = field == Field.CLOSING_DAY || field == Field.DUE_DAY
            val isInvoiceMonth = field == Field.FIRST_INVOICE || field == Field.LAST_INVOICE
            val isLast4 = field == Field.LAST4
            val fieldPlaceholder: String? = when {
                type == SourceType.CARD && field == Field.NAME -> placeholder
                isDueDate -> "dd/mm/aaaa"
                isDay -> "dd"
                isInvoiceMonth -> "MM/AAAA"
                else -> null
            }
            val displayValue = when {
                isDueDate -> dueDateDigits(value).take(DueDateDigitCount)
                isDay -> invoiceDayDigits(value)
                isInvoiceMonth -> invoiceMonthDigits(value)
                else -> value
            }
            FormTextField(
                value = displayValue,
                onValueChange = { input ->
                    when {
                        isDueDate -> dueDateDigits(input)
                            .takeIf { it.length <= DueDateDigitCount }
                            ?.let(onValueChange)
                        isDay -> onValueChange(invoiceDayDigits(input))
                        isInvoiceMonth -> onValueChange(invoiceMonthDigits(input))
                        isLast4 -> onValueChange(input.filter { it in '0'..'9' }.take(4))
                        else -> onValueChange(input.take(80))
                    }
                },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = label,
                placeholder = fieldPlaceholder,
                error = message,
                help = help,
                prefix = if (field in CurrencyFields) "R$" else null,
                keyboardOptions = KeyboardOptions(keyboardType = field.keyboard),
                visualTransformation = when {
                    isDueDate -> DueDateMask
                    isInvoiceMonth -> InvoiceMonthMask
                    else -> VisualTransformation.None
                },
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

internal fun visualFieldLabel(
    field: Field,
    type: SourceType,
    amountMode: RecurringAmountMode = RecurringAmountMode.FIXED,
): String = when {
    type == SourceType.LOAN && field == Field.LOAN_NAME -> "Nome do empréstimo"
    type == SourceType.LOAN && field == Field.FIRST_DUE -> "Primeiro vencimento"
    type == SourceType.CARD && field == Field.NAME -> "Nome (opcional)"
    type == SourceType.CARD && field == Field.LAST4 -> "Últimos 4 dígitos"
    type == SourceType.CARD && field == Field.LIMIT -> "Limite total"
    type == SourceType.CARD && field == Field.CLOSING_DAY -> "Fechamento"
    type == SourceType.CARD && field == Field.DUE_DAY -> "Vencimento"
    type == SourceType.CARD && field == Field.FIRST_INVOICE -> "1ª fatura"
    type == SourceType.CARD && field == Field.LAST_INVOICE -> "Última fatura"
    else -> fieldLabel(field, type, amountMode)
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
