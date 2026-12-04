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
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.ui.components.SegmentedTabs
import com.clearly.ui.theme.ClearlySpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

private enum class Field(val title: String, val keyboard: KeyboardType) {
    NAME("Name", KeyboardType.Text), TYPE("Loan type", KeyboardType.Text),
    PRINCIPAL("Original principal ($)", KeyboardType.Decimal), REMAINING("Remaining ($)", KeyboardType.Decimal),
    APR("APR (%)", KeyboardType.Decimal), MONTHLY("Monthly payment ($)", KeyboardType.Decimal),
    TERM("Months left", KeyboardType.Number), NETWORK("Card network", KeyboardType.Text),
    LAST4("Last four digits", KeyboardType.Number), BALANCE("Balance ($)", KeyboardType.Decimal),
    LIMIT("Credit limit ($)", KeyboardType.Decimal), MINIMUM("Minimum payment ($)", KeyboardType.Decimal),
    CATEGORY("Category", KeyboardType.Text), AMOUNT("Amount ($)", KeyboardType.Decimal),
    DUE("Next due date (YYYY-MM-DD)", KeyboardType.Text),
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
) {
    var type by rememberSaveable { mutableStateOf(initialType) }
    ModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = ClearlySpacing.screen, end = ClearlySpacing.screen, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add an item", style = MaterialTheme.typography.titleLarge)
            SegmentedTabs(type, { if (!saving) type = it })
            key(type) { ItemForm(type, saving, error, onSave) }
        }
    }
}

@Composable
private fun ItemForm(type: SourceType, saving: Boolean, error: String?, onSave: (FinancialSource) -> Unit) {
    var values by rememberSaveable { mutableStateOf(hashMapOf<String, String>()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var autopay by rememberSaveable { mutableStateOf(false) }
    var frequency by rememberSaveable { mutableStateOf(Frequency.MONTHLY) }
    val haptics = LocalHapticFeedback.current
    val form = validate(type, values, autopay, frequency)

    fields(type).forEach { field ->
        val message = if (submitted) form.errors[field] else null
        OutlinedTextField(
            value = values[field.name].orEmpty(),
            onValueChange = { value -> values = HashMap(values).apply { put(field.name, value.take(80)) } },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(field.title) },
            isError = message != null,
            supportingText = message?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = field.keyboard),
            singleLine = true,
        )
    }
    when (type) {
        SourceType.LOAN -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Autopay is set up", Modifier.weight(1f))
            Switch(autopay, {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                autopay = it
            }, enabled = !saving, modifier = Modifier.semantics { contentDescription = "Autopay is set up" })
        }
        SourceType.RECURRING -> {
            Text("Frequency", style = MaterialTheme.typography.labelLarge)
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
    ) { Text(if (saving) "Saving…" else "Add ${type.singular.lowercase()}") }
}

private data class ValidatedForm(val errors: Map<Field, String>, val source: FinancialSource?)

private fun validate(
    type: SourceType,
    values: Map<String, String>,
    autopay: Boolean,
    frequency: Frequency,
): ValidatedForm {
    val errors = mutableMapOf<Field, String>()
    fun text(field: Field): String = values[field.name].orEmpty().trim()
    fun required(field: Field): String = text(field).also {
        if (it.isBlank()) errors[field] = "Required"
    }
    fun cents(field: Field, allowZero: Boolean = false): Long {
        val raw = text(field)
        val value = if (raw.matches(Regex("[0-9]{1,9}(\\.[0-9]{1,2})?"))) {
            raw.toBigDecimal().movePointRight(2).longValueExact()
        } else null
        if (value == null || (!allowZero && value == 0L)) {
            errors[field] = if (allowZero) "Enter a nonnegative amount with up to two decimals."
                else "Enter a positive amount with up to two decimals."
        }
        return value ?: 0
    }
    fun apr(): Double = text(Field.APR).toDoubleOrNull()?.takeIf { it in 0.0..100.0 } ?: run {
        errors[Field.APR] = "Enter an APR between 0 and 100."
        0.0
    }

    val name = required(Field.NAME)
    val date = try {
        LocalDate.parse(text(Field.DUE), DateTimeFormatter.ISO_LOCAL_DATE.withResolverStyle(ResolverStyle.STRICT))
            .takeIf { it.year in 1900..2200 }
    } catch (_: DateTimeParseException) { null }
    if (date == null) errors[Field.DUE] = "Enter a valid date such as 2027-01-15."
    val due = date ?: LocalDate.of(2000, 1, 1)
    val source = when (type) {
        SourceType.LOAN -> {
            val loanType = required(Field.TYPE)
            val principal = cents(Field.PRINCIPAL)
            val remaining = cents(Field.REMAINING, allowZero = true)
            if (remaining > principal && Field.PRINCIPAL !in errors) errors[Field.REMAINING] = "Cannot exceed principal."
            val payment = cents(Field.MONTHLY)
            val term = text(Field.TERM).toIntOrNull()?.takeIf { it in 0..1200 }
            if (term == null || (term == 0 && remaining > 0)) errors[Field.TERM] = "Enter the remaining months (1–1200)."
            Loan(name = name, type = loanType, principal = principal, remaining = remaining, apr = apr(),
                monthlyPayment = payment, dueDay = due.dayOfMonth, termMonthsLeft = term ?: 0,
                autopay = autopay, dueDate = due)
        }
        SourceType.CARD -> {
            val network = required(Field.NETWORK)
            val last4 = text(Field.LAST4)
            if (!last4.matches(Regex("[0-9]{4}"))) errors[Field.LAST4] = "Enter exactly four digits."
            CreditCard(name = name, network = network, last4 = last4, balance = cents(Field.BALANCE, allowZero = true),
                limit = cents(Field.LIMIT), minPayment = cents(Field.MINIMUM), dueDate = due, apr = apr())
        }
        SourceType.RECURRING -> RecurringExpense(name = name, category = required(Field.CATEGORY),
            amount = cents(Field.AMOUNT), frequency = frequency, nextDueDate = due, active = true)
    }
    return ValidatedForm(errors, source.takeIf { errors.isEmpty() })
}
