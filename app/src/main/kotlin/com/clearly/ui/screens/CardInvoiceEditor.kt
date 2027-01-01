package com.clearly.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.SourceType
import com.clearly.domain.invoiceMonth
import com.clearly.domain.onDay
import com.clearly.ui.components.BrazilianLocale
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.FittedAmountText
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.pistachePalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.format.TextStyle

internal const val MaxInvoicePeriodMonths = 120
internal const val InvoiceMonthDigitCount = 6
private const val InvoiceAmountKeyPrefix = "invoice:"

internal fun invoiceAmountKey(month: YearMonth): String = "$InvoiceAmountKeyPrefix$month"

internal fun parseInvoiceAmountInputs(values: Map<String, String>): Map<YearMonth, String> {
    val result = linkedMapOf<YearMonth, String>()
    values.forEach { (key, value) ->
        if (key.startsWith(InvoiceAmountKeyPrefix)) {
            val month = runCatching {
                YearMonth.parse(key.removePrefix(InvoiceAmountKeyPrefix))
            }.getOrNull()
            if (month != null) result[month] = value
        }
    }
    return result
}

internal fun invoiceMonthDigits(input: String): String =
    input.filter { it in '0'..'9' }.take(InvoiceMonthDigitCount)

internal fun invoiceDayDigits(input: String): String =
    input.filter { it in '0'..'9' }.take(2)

internal fun parseInvoiceMonth(input: String): YearMonth? {
    val digits = input.filter { it in '0'..'9' }
    if (digits.length != InvoiceMonthDigitCount) return null
    val month = digits.substring(0, 2).toIntOrNull() ?: return null
    val year = digits.substring(2).toIntOrNull() ?: return null
    if (month !in 1..12 || year !in 1900..2200) return null
    return YearMonth.of(year, month)
}

internal fun parseInvoiceDay(input: String): Int? {
    val raw = input.trim()
    if (raw.isEmpty() || raw.any { it !in '0'..'9' }) return null
    return raw.toIntOrNull()?.takeIf { it in 1..31 }
}

internal fun formatInvoiceMonthDigits(month: YearMonth): String =
    month.monthValue.toString().padStart(2, '0') + month.year.toString().padStart(4, '0')

internal fun formatInvoiceMonth(month: YearMonth): String =
    "${month.monthValue.toString().padStart(2, '0')}/${month.year}"

internal fun invoiceMonthLongLabel(month: YearMonth): String {
    val name = month.month.getDisplayName(TextStyle.FULL, BrazilianLocale)
        .replaceFirstChar { it.uppercaseChar() }
    return "$name de ${month.year}"
}

internal fun formatCentsForInvoiceInput(cents: Long): String =
    money(cents).replace('\u00A0', ' ').replace('\u202F', ' ')
        .removePrefix("R$").trim()

internal fun suggestedFirstInvoiceMonth(
    today: LocalDate,
    dueDay: Int,
    paidMonths: Set<YearMonth> = emptySet(),
): YearMonth {
    require(dueDay in 1..31) { "O dia de vencimento deve estar entre 1 e 31." }
    val current = YearMonth.from(today)
    var suggestion = if (current.onDay(dueDay) < today) current.plusMonths(1) else current
    var advance = 0
    while (suggestion in paidMonths && advance < MaxInvoicePeriodMonths) {
        suggestion = suggestion.plusMonths(1)
        advance += 1
    }
    return suggestion
}

internal fun suggestedLastInvoiceMonth(
    first: YearMonth,
    today: LocalDate,
    closingDay: Int,
    dueDay: Int,
): YearMonth = maxOf(first, invoiceMonth(today, closingDay, dueDay))

internal fun invoiceMonthsInRange(
    first: YearMonth,
    last: YearMonth,
    maxMonths: Int = MaxInvoicePeriodMonths,
): List<YearMonth>? {
    if (last < first) return null
    val months = ArrayList<YearMonth>()
    var current = first
    while (current <= last) {
        if (months.size >= maxMonths) return null
        months += current
        current = current.plusMonths(1)
    }
    return months
}

internal fun invoiceRangeError(first: YearMonth, last: YearMonth): String? = when {
    last < first -> "A última fatura não pode ser anterior à primeira."
    ChronoUnit.MONTHS.between(first, last) >= MaxInvoicePeriodMonths ->
        "O intervalo de faturas deve ter no máximo $MaxInvoicePeriodMonths meses."
    else -> null
}

internal fun parseInvoiceAmount(input: String): Long? =
    if (input.isBlank()) 0L else parseBrlCents(input)?.takeIf { it >= 0 }

internal fun safeInvoiceTotal(amounts: Iterable<Long>): Long? = try {
    amounts.fold(0L) { total, amount -> Math.addExact(total, amount) }
} catch (_: ArithmeticException) {
    null
}

internal fun outsideInvoicesMessage(months: List<YearMonth>): String {
    val list = months.sorted().joinToString(", ") { formatInvoiceMonth(it) }
    val noun = if (months.size == 1) "a fatura de $list" else "as faturas de $list"
    return "Zere $noun antes de reduzir o período."
}

internal data class InvoiceEditorValidation(
    val closingDay: Int? = null,
    val dueDay: Int? = null,
    val firstMonth: YearMonth? = null,
    val lastMonth: YearMonth? = null,
    val purchaseMonth: YearMonth? = null,
    val suggestedLastMonth: YearMonth? = null,
    val months: List<YearMonth> = emptyList(),
    val invoices: List<CardInvoice> = emptyList(),
    val amounts: Map<YearMonth, Long> = emptyMap(),
    val total: Long = 0L,
    val errors: Map<Field, String> = emptyMap(),
    val monthErrors: Map<YearMonth, String> = emptyMap(),
    val outsidePositiveMonths: List<YearMonth> = emptyList(),
    val totalError: String? = null,
) {
    val isValid: Boolean
        get() = errors.isEmpty() && monthErrors.isEmpty() && totalError == null
}

internal fun validateCardInvoiceEditor(
    closingDayInput: String,
    dueDayInput: String,
    firstInvoiceInput: String,
    lastInvoiceInput: String,
    amountInputs: Map<YearMonth, String>,
    today: LocalDate,
    paidMonths: Set<YearMonth> = emptySet(),
): InvoiceEditorValidation {
    val errors = linkedMapOf<Field, String>()
    val monthErrors = linkedMapOf<YearMonth, String>()

    fun addError(field: Field, message: String) {
        errors[field] = errors[field]?.let { "$it $message" } ?: message
    }

    val closingDay = parseInvoiceDay(closingDayInput).also {
        if (it == null) {
            addError(
                Field.CLOSING_DAY,
                if (closingDayInput.isBlank()) "Campo obrigatório" else "Informe um dia entre 1 e 31.",
            )
        }
    }
    val dueDay = parseInvoiceDay(dueDayInput).also {
        if (it == null) {
            addError(
                Field.DUE_DAY,
                if (dueDayInput.isBlank()) "Campo obrigatório" else "Informe um dia entre 1 e 31.",
            )
        }
    }

    val parsedFirst = parseInvoiceMonth(firstInvoiceInput)
    val firstMonth = when {
        firstInvoiceInput.isBlank() -> {
            addError(Field.FIRST_INVOICE, "Campo obrigatório")
            null
        }
        parsedFirst == null -> {
            addError(Field.FIRST_INVOICE, "Informe um mês válido no formato MM/AAAA.")
            null
        }
        else -> parsedFirst
    }

    val purchaseMonth = if (closingDay != null && dueDay != null) {
        invoiceMonth(today, closingDay, dueDay)
    } else null

    val suggestedLast = if (firstMonth != null && closingDay != null && dueDay != null) {
        suggestedLastInvoiceMonth(firstMonth, today, closingDay, dueDay)
    } else firstMonth

    val lastMonth = if (lastInvoiceInput.isBlank()) {
        suggestedLast
    } else {
        parseInvoiceMonth(lastInvoiceInput).also {
            if (it == null) addError(Field.LAST_INVOICE, "Informe um mês válido no formato MM/AAAA.")
        }
    }

    val rangeError = if (firstMonth != null && lastMonth != null) {
        invoiceRangeError(firstMonth, lastMonth)
    } else null
    if (rangeError != null) addError(Field.LAST_INVOICE, rangeError)

    val months = if (rangeError == null && firstMonth != null && lastMonth != null) {
        invoiceMonthsInRange(firstMonth, lastMonth).orEmpty()
    } else emptyList()

    val parsedAmounts = linkedMapOf<YearMonth, Long>()
    val invoices = mutableListOf<CardInvoice>()
    months.forEach { month ->
        val raw = amountInputs[month].orEmpty()
        if (month in paidMonths) {
            val paidAmount = parseInvoiceAmount(raw)
            if (paidAmount == null || paidAmount > 0) {
                monthErrors[month] = "Esta fatura já foi paga e não pode ser reaberta."
            }
            parsedAmounts[month] = 0L
            return@forEach
        }
        val amount = parseInvoiceAmount(raw)
        if (amount == null) {
            monthErrors[month] = "Informe um valor igual ou maior que zero, com até duas casas decimais."
        } else {
            parsedAmounts[month] = amount
            if (amount > 0) invoices += CardInvoice(month, amount)
        }
    }

    val outsidePositiveMonths = if (rangeError == null && months.isNotEmpty()) {
        amountInputs.entries
            .filter { (month, _) -> month !in months && month !in paidMonths }
            .filter { (_, raw) -> (parseInvoiceAmount(raw) ?: 0L) > 0 }
            .map { it.key }
            .sorted()
    } else emptyList()

    if (outsidePositiveMonths.isNotEmpty()) {
        val message = outsideInvoicesMessage(outsidePositiveMonths)
        val firstOutsideBeforeRange = firstMonth != null && outsidePositiveMonths.any { it < firstMonth }
        val preferred = if (firstOutsideBeforeRange) Field.FIRST_INVOICE else Field.LAST_INVOICE
        val target = when {
            errors[preferred] == null -> preferred
            errors[Field.LAST_INVOICE] == null -> Field.LAST_INVOICE
            else -> Field.FIRST_INVOICE
        }
        addError(target, message)
    }

    val total = safeInvoiceTotal(parsedAmounts.values)
    val totalError = if (total == null) "O total das faturas ultrapassa o limite suportado." else null

    return InvoiceEditorValidation(
        closingDay = closingDay,
        dueDay = dueDay,
        firstMonth = firstMonth,
        lastMonth = lastMonth,
        purchaseMonth = purchaseMonth,
        suggestedLastMonth = suggestedLast,
        months = months,
        invoices = invoices,
        amounts = parsedAmounts,
        total = total ?: 0L,
        errors = errors,
        monthErrors = monthErrors,
        outsidePositiveMonths = outsidePositiveMonths,
        totalError = totalError,
    )
}

internal val InvoiceMonthMask = VisualTransformation { text ->
    val digits = text.text.filter { it in '0'..'9' }
    val hasSlash = digits.length > 2
    val masked = if (hasSlash) {
        digits.substring(0, 2) + "/" + digits.substring(2)
    } else digits
    val offsets = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int =
            if (hasSlash && offset >= 2) offset + 1 else offset

        override fun transformedToOriginal(offset: Int): Int =
            if (hasSlash && offset > 2) offset - 1 else offset
    }
    TransformedText(AnnotatedString(masked), offsets)
}

internal data class CardInvoiceFormInitial(
    val closingDay: String,
    val dueDay: String,
    val firstInvoice: String,
    val lastInvoice: String,
    val amountValues: HashMap<String, String>,
    val firstAuto: Boolean,
)

internal fun initialCardInvoiceForm(card: CreditCard): CardInvoiceFormInitial {
    if (card.invoices.isNotEmpty()) {
        val sorted = card.invoices.sortedBy { it.month }
        val amounts = HashMap<String, String>()
        sorted.forEach { invoice ->
            amounts[invoiceAmountKey(invoice.month)] = formatCentsForInvoiceInput(invoice.amount)
        }
        return CardInvoiceFormInitial(
            closingDay = card.closingDay?.toString().orEmpty(),
            dueDay = card.dueDay.toString(),
            firstInvoice = formatInvoiceMonthDigits(sorted.first().month),
            lastInvoice = formatInvoiceMonthDigits(sorted.last().month),
            amountValues = amounts,
            firstAuto = false,
        )
    }
    if (card.closingDay == null) {
        val month = YearMonth.from(card.dueDate)
        val amounts = HashMap<String, String>().apply {
            put(invoiceAmountKey(month), formatCentsForInvoiceInput(card.balance))
        }
        return CardInvoiceFormInitial(
            closingDay = "",
            dueDay = card.dueDay.toString(),
            firstInvoice = formatInvoiceMonthDigits(month),
            lastInvoice = formatInvoiceMonthDigits(month),
            amountValues = amounts,
            firstAuto = false,
        )
    }
    return CardInvoiceFormInitial(
        closingDay = card.closingDay.toString(),
        dueDay = card.dueDay.toString(),
        firstInvoice = "",
        lastInvoice = "",
        amountValues = HashMap(),
        firstAuto = true,
    )
}

@Composable
internal fun CardInvoiceEditor(
    closingDay: String,
    onClosingDayChange: (String) -> Unit,
    dueDay: String,
    onDueDayChange: (String) -> Unit,
    firstInvoice: String,
    onFirstInvoiceChange: (String) -> Unit,
    lastInvoice: String,
    onLastInvoiceChange: (String) -> Unit,
    amountInputs: Map<YearMonth, String>,
    onAmountChange: (YearMonth, String) -> Unit,
    validation: InvoiceEditorValidation,
    submitted: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    paidMonths: Set<YearMonth> = emptySet(),
    showDayFields: Boolean = true,
) {
    val palette = pistachePalette()
    val closingError = validation.errors[Field.CLOSING_DAY]?.takeIf { submitted }
    val dueError = validation.errors[Field.DUE_DAY]?.takeIf { submitted }
    val firstError = validation.errors[Field.FIRST_INVOICE]?.takeIf { submitted }
    val lastError = validation.errors[Field.LAST_INVOICE]?.takeIf { submitted }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val sideBySide = maxWidth >= 300.dp && LocalDensity.current.fontScale <= 1.3f
            val closingField: @Composable (Modifier) -> Unit = { fieldModifier ->
                InvoiceTextField(
                    value = closingDay,
                    onValueChange = { onClosingDayChange(invoiceDayDigits(it)) },
                    label = visualFieldLabel(Field.CLOSING_DAY, SourceType.CARD),
                    placeholder = "dd",
                    error = closingError,
                    enabled = enabled,
                    keyboardType = KeyboardType.Number,
                    modifier = fieldModifier,
                )
            }
            val dueField: @Composable (Modifier) -> Unit = { fieldModifier ->
                InvoiceTextField(
                    value = dueDay,
                    onValueChange = { onDueDayChange(invoiceDayDigits(it)) },
                    label = visualFieldLabel(Field.DUE_DAY, SourceType.CARD),
                    placeholder = "dd",
                    error = dueError,
                    enabled = enabled,
                    keyboardType = KeyboardType.Number,
                    modifier = fieldModifier,
                )
            }
            val firstField: @Composable (Modifier) -> Unit = { fieldModifier ->
                InvoiceTextField(
                    value = firstInvoice,
                    onValueChange = { onFirstInvoiceChange(invoiceMonthDigits(it)) },
                    label = visualFieldLabel(Field.FIRST_INVOICE, SourceType.CARD),
                    placeholder = "MM/AAAA",
                    error = firstError,
                    help = "Formato MM/AAAA. Pode ser uma fatura anterior ainda não paga.",
                    enabled = enabled,
                    keyboardType = KeyboardType.Number,
                    visualTransformation = InvoiceMonthMask,
                    modifier = fieldModifier,
                )
            }
            val lastField: @Composable (Modifier) -> Unit = { fieldModifier ->
                val suggested = validation.effectiveLastSuggestion()
                InvoiceTextField(
                    value = lastInvoice,
                    onValueChange = { onLastInvoiceChange(invoiceMonthDigits(it)) },
                    label = visualFieldLabel(Field.LAST_INVOICE, SourceType.CARD),
                    placeholder = "MM/AAAA",
                    error = lastError,
                    help = if (lastInvoice.isBlank() && suggested != null) {
                        "Formato MM/AAAA. Vazia: ${formatInvoiceMonth(suggested)} (inclui compras de hoje)."
                    } else {
                        "Formato MM/AAAA."
                    },
                    enabled = enabled,
                    keyboardType = KeyboardType.Number,
                    visualTransformation = InvoiceMonthMask,
                    modifier = fieldModifier,
                )
            }
            if (sideBySide) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showDayFields) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            closingField(Modifier.weight(1f))
                            dueField(Modifier.weight(1f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        firstField(Modifier.weight(1f))
                        lastField(Modifier.weight(1f))
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showDayFields) {
                        closingField(Modifier.fillMaxWidth())
                        dueField(Modifier.fillMaxWidth())
                    }
                    firstField(Modifier.fillMaxWidth())
                    lastField(Modifier.fillMaxWidth())
                }
            }
        }

        validation.purchaseMonth?.let { purchaseMonth ->
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    PistacheIconCircle(
                        icon = ClearlyIcon.CALENDAR_MONTH,
                        size = 36.dp,
                        containerColor = palette.mintPanel,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Compras de hoje entram na fatura de ${invoiceMonthLongLabel(purchaseMonth)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurface,
                        )
                        val note = when {
                            validation.firstMonth == null -> null
                            purchaseMonth < validation.firstMonth ->
                                "Ela é anterior à primeira fatura selecionada. Ajuste a primeira fatura para incluí-la."
                            validation.lastMonth != null && purchaseMonth > validation.lastMonth ->
                                "Ela é posterior à última fatura selecionada."
                            else -> null
                        }
                        if (note != null) {
                            Text(
                                note,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (validation.outsidePositiveMonths.isNotEmpty()) {
            Text(
                outsideInvoicesMessage(validation.outsidePositiveMonths),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.danger,
            )
        }

        val payableMonths = validation.months.takeIf { validation.dueDay != null }.orEmpty()
        if (payableMonths.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Valores por mês",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                )
                Text(
                    "Deixe o valor em branco para contar como R$ 0,00.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSurfaceVariant,
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stackAmountRow = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.15f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    payableMonths.forEach { month ->
                        InvoiceAmountInput(
                            month = month,
                            value = amountInputs[month].orEmpty(),
                            onValueChange = { onAmountChange(month, it) },
                            error = validation.monthErrors[month]?.takeIf { submitted },
                            highlighted = month == validation.purchaseMonth,
                            paid = month in paidMonths,
                            enabled = enabled,
                            stacked = stackAmountRow,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Surface(
                shape = PistachePanelShape,
                color = palette.mintPanel,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Total comprometido",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurface.copy(alpha = 0.78f),
                    )
                    FittedAmountText(
                        amount = validation.total,
                        color = palette.onSurface,
                        maxFontSizeSp = 26f,
                    )
                }
            }
            validation.totalError?.takeIf { submitted }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.danger)
            }
        }
    }
}

private fun InvoiceEditorValidation.effectiveLastSuggestion(): YearMonth? =
    suggestedLastMonth ?: firstMonth

@Composable
private fun InvoiceTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    enabled: Boolean,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    help: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    FormTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        enabled = enabled,
        error = error,
        help = help,
        placeholder = placeholder,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
    )
}

@Composable
private fun InvoiceAmountInput(
    month: YearMonth,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    highlighted: Boolean,
    paid: Boolean,
    enabled: Boolean,
    stacked: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val background = if (highlighted) palette.mintSoft else Color.Transparent
    val container = modifier
        .clip(MaterialTheme.shapes.medium)
        .background(background)
        .padding(horizontal = 8.dp, vertical = 4.dp)

    if (stacked) {
        Column(container, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InvoiceMonthDetails(month, highlighted)
            InvoiceAmountField(
                value = value,
                onValueChange = onValueChange,
                error = error,
                paid = paid,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Row(
            container,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InvoiceMonthDetails(month, highlighted, Modifier.weight(1f))
            InvoiceAmountField(
                value = value,
                onValueChange = onValueChange,
                error = error,
                paid = paid,
                enabled = enabled,
                modifier = Modifier.width(140.dp),
            )
        }
    }
}

@Composable
private fun InvoiceMonthDetails(month: YearMonth, highlighted: Boolean, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    val monthName = month.month.getDisplayName(TextStyle.FULL, BrazilianLocale)
        .replaceFirstChar { it.uppercaseChar() }
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PistacheIconCircle(
            icon = ClearlyIcon.CALENDAR_MONTH,
            size = 34.dp,
            containerColor = palette.mintPanel,
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = monthName,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = month.year.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onSurfaceVariant,
                )
            }
            if (highlighted) {
                Text(
                    text = "Compras de hoje",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun InvoiceAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    paid: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    FormTextField(
        value = if (paid) "" else value,
        onValueChange = { if (!paid) onValueChange(it.take(80)) },
        enabled = enabled && !paid,
        modifier = modifier,
        label = if (paid) "Fatura paga" else "Valor",
        placeholder = if (paid) null else "0,00",
        prefix = if (paid) null else "R$",
        error = error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CardInvoiceDialog(
    card: CreditCard,
    today: LocalDate,
    paidMonths: Set<YearMonth>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (closingDay: Int, dueDay: Int, invoices: List<CardInvoice>) -> Unit,
) {
    val initial = remember(card.id) { initialCardInvoiceForm(card) }
    var closingDay by rememberSaveable(card.id) { mutableStateOf(initial.closingDay) }
    var dueDay by rememberSaveable(card.id) { mutableStateOf(initial.dueDay) }
    var firstInvoice by rememberSaveable(card.id) { mutableStateOf(initial.firstInvoice) }
    var lastInvoice by rememberSaveable(card.id) { mutableStateOf(initial.lastInvoice) }
    var amountValues by rememberSaveable(card.id) { mutableStateOf(initial.amountValues) }
    var firstAuto by rememberSaveable(card.id) { mutableStateOf(initial.firstAuto) }
    var submitted by rememberSaveable(card.id) { mutableStateOf(false) }

    val suggestedFirstDigits = parseInvoiceDay(dueDay)?.let { due ->
        formatInvoiceMonthDigits(suggestedFirstInvoiceMonth(today, due, paidMonths))
    }
    val effectiveFirst = if (firstAuto && suggestedFirstDigits != null) suggestedFirstDigits else firstInvoice
    val amountInputs = parseInvoiceAmountInputs(amountValues)
    val validation = validateCardInvoiceEditor(
        closingDayInput = closingDay,
        dueDayInput = dueDay,
        firstInvoiceInput = effectiveFirst,
        lastInvoiceInput = lastInvoice,
        amountInputs = amountInputs,
        today = today,
        paidMonths = paidMonths,
    )

    val palette = pistachePalette()
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = palette.surface,
        contentColor = palette.onSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PistacheIconCircle(
                    icon = ClearlyIcon.CREDIT_CARD,
                    size = 44.dp,
                    containerColor = palette.mintSoft,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Editar faturas",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = palette.onSurface,
                    )
                    Text(
                        card.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
            CardInvoiceEditor(
                closingDay = closingDay,
                onClosingDayChange = { closingDay = it },
                dueDay = dueDay,
                onDueDayChange = { dueDay = it },
                firstInvoice = effectiveFirst,
                onFirstInvoiceChange = {
                    firstAuto = false
                    firstInvoice = it
                },
                lastInvoice = lastInvoice,
                onLastInvoiceChange = { lastInvoice = it },
                amountInputs = amountInputs,
                onAmountChange = { month, input ->
                    amountValues = HashMap(amountValues).apply {
                        put(invoiceAmountKey(month), input)
                    }
                },
                validation = validation,
                submitted = submitted,
                enabled = !saving,
                paidMonths = paidMonths,
            )
            if (error != null) {
                Text(error, color = palette.danger)
            }
            PistachePrimaryButton(
                text = if (saving) "Salvando…" else "Salvar",
                onClick = {
                    submitted = true
                    if (validation.isValid) {
                        val closing = validation.closingDay
                        val due = validation.dueDay
                        if (closing != null && due != null) {
                            onSave(closing, due, validation.invoices)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            PistacheTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                enabled = !saving,
            )
        }
    }
}
