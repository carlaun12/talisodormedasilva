package com.clearly.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.CreditCard
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.MaxNameLength
import com.clearly.domain.cardIdentifier
import com.clearly.domain.invoiceMonth
import com.clearly.domain.normalizeBank
import com.clearly.domain.onDay
import com.clearly.domain.validateName
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.DueDateDigitCount
import com.clearly.ui.components.DueDateMask
import com.clearly.ui.components.FormFieldShape
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.dueDateDigits
import com.clearly.ui.components.formFieldColors
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.parseDateInput
import com.clearly.ui.components.pistachePalette
import java.time.LocalDate

internal val LedgerSuggestedCategories = listOf(
    "Alimentação",
    "Moradia",
    "Transporte",
    "Saúde",
    "Educação",
    "Lazer",
    "Compras",
    "Assinaturas",
    "Salário",
    "Outros",
)

private const val MaxLedgerCategoryLength = 60
private const val MaxLedgerNoteLength = 300
private const val MaxLedgerInstallments = 120
private val LedgerPinnedFooterMinHeight = 520.dp

internal enum class LedgerEntryField {
    DESCRIPTION,
    AMOUNT,
    DATE,
    CATEGORY,
    METHOD,
    CARD,
    INSTALLMENTS,
    ACCOUNT,
    DESTINATION,
    NOTE,
}

internal data class LedgerCreditPreview(
    val firstDueDate: LocalDate,
    val lastDueDate: LocalDate,
    val installments: Int,
    val regularAmount: Long,
    val lastAmount: Long,
)

internal data class LedgerEntryValidation(
    val amount: Long? = null,
    val date: LocalDate? = null,
    val card: CreditCard? = null,
    val installments: Int? = null,
    val preview: LedgerCreditPreview? = null,
    val errors: Map<LedgerEntryField, String> = emptyMap(),
    val entry: LedgerEntry? = null,
) {
    val isValid: Boolean get() = errors.isEmpty() && entry != null
}

private fun CreditCard.hasUsableClosing(): Boolean =
    closingDay?.let { it in 1..31 } == true && dueDay in 1..31

private fun formatLedgerAmount(cents: Long): String =
    money(cents).replace('\u00A0', ' ').replace('\u202F', ' ')
        .removePrefix("R$").trim()

private fun ledgerCardLabel(card: CreditCard): String {
    val bank = card.bank?.let(::normalizeBank).orEmpty()
    val identifier = cardIdentifier(card.last4)
    val identity = if (bank.isNotEmpty()) "$bank $identifier" else card.nameWithIdentifier()
    return "$identity · fecha dia ${card.closingDay}"
}

private fun ledgerDateLabel(input: String): String =
    parseDateInput(input)?.fullLabel() ?: input.ifBlank { "dd/mm/aaaa" }

internal fun validateLedgerEntry(
    original: LedgerEntry?,
    descriptionInput: String,
    amountInput: String,
    dateInput: String,
    kind: LedgerKind,
    categoryInput: String,
    method: LedgerMethod?,
    cardId: Long?,
    installmentsInput: String,
    noteInput: String,
    cards: List<CreditCard>,
    accountInput: String = original?.account.orEmpty(),
    destinationInput: String? = original?.destination,
    settledInput: Boolean? = null,
    accounts: List<LedgerAccount> = emptyList(),
    requireAccount: Boolean = accounts.isNotEmpty(),
): LedgerEntryValidation {
    val errors = linkedMapOf<LedgerEntryField, String>()
    val description = descriptionInput.trim()
    validateName(description)?.let { errors[LedgerEntryField.DESCRIPTION] = it }

    val amount = parseBrlCents(amountInput)?.takeIf { it > 0 }
    if (amount == null) {
        errors[LedgerEntryField.AMOUNT] =
            "Informe um valor positivo com até duas casas decimais."
    }

    val date = parseDateInput(dateInput)
    if (date == null) {
        errors[LedgerEntryField.DATE] = "Informe uma data válida, como 15/01/2027."
    }

    val isTransfer = kind == LedgerKind.TRANSFER
    val category = if (isTransfer) "Transferência" else categoryInput.trim()
    if (!isTransfer) {
        when {
            category.isEmpty() -> errors[LedgerEntryField.CATEGORY] = "Escolha ou informe uma categoria."
            category.length > MaxLedgerCategoryLength ->
                errors[LedgerEntryField.CATEGORY] =
                    "Informe no máximo $MaxLedgerCategoryLength caracteres."
        }
    }

    val account = accountInput.trim()
    val accountNames = accounts.map { it.name }.toSet()
    if (requireAccount && account.isEmpty()) {
        errors[LedgerEntryField.ACCOUNT] = "Escolha a conta."
    } else if (accountNames.isNotEmpty() && account.isNotEmpty() && account !in accountNames) {
        errors[LedgerEntryField.ACCOUNT] = "Escolha uma conta cadastrada."
    }

    val destination = destinationInput?.trim().orEmpty()
    if (isTransfer && (requireAccount || account.isNotEmpty() || destination.isNotEmpty())) {
        when {
            destination.isEmpty() -> {
                errors[LedgerEntryField.DESTINATION] = "Escolha a conta de destino."
            }
            account.isNotEmpty() && destination.equals(account, ignoreCase = true) -> {
                errors[LedgerEntryField.DESTINATION] =
                    "A conta de destino deve ser diferente da conta de origem."
            }
            accountNames.isNotEmpty() && destination !in accountNames -> {
                errors[LedgerEntryField.DESTINATION] = "Escolha uma conta cadastrada."
            }
        }
    }

    val effectiveMethod = if (isTransfer) LedgerMethod.BANK_TRANSFER else method
    if (effectiveMethod == null) {
        errors[LedgerEntryField.METHOD] = "Escolha a forma de pagamento."
    }

    val creditSelected = effectiveMethod == LedgerMethod.CREDIT
    val creditOnExpense = creditSelected && kind == LedgerKind.EXPENSE
    if (creditSelected && kind != LedgerKind.EXPENSE) {
        errors[LedgerEntryField.METHOD] = "Crédito disponível apenas para despesas."
    }

    var selectedCard: CreditCard? = null
    var installments: Int? = null
    if (creditOnExpense) {
        val card = cards.find { it.id == cardId }
        if (cardId == null) {
            errors[LedgerEntryField.CARD] = if (cards.none { it.hasUsableClosing() }) {
                "Nenhum cartão com fechamento cadastrado."
            } else {
                "Escolha o cartão da compra."
            }
        } else if (card == null) {
            errors[LedgerEntryField.CARD] = "Escolha um cartão cadastrado."
        } else if (!card.hasUsableClosing()) {
            errors[LedgerEntryField.CARD] =
                "O cartão selecionado não tem um dia de fechamento válido."
        } else {
            selectedCard = card
        }

        val parsedInstallments = installmentsInput.trim().toIntOrNull()
        when {
            parsedInstallments == null -> {
                errors[LedgerEntryField.INSTALLMENTS] = if (installmentsInput.isBlank()) {
                    "Campo obrigatório"
                } else {
                    "Informe um número de parcelas entre 1 e $MaxLedgerInstallments."
                }
            }
            parsedInstallments !in 1..MaxLedgerInstallments -> {
                errors[LedgerEntryField.INSTALLMENTS] =
                    "Informe um número de parcelas entre 1 e $MaxLedgerInstallments."
            }
            amount != null && parsedInstallments > amount -> {
                errors[LedgerEntryField.INSTALLMENTS] =
                    "Cada parcela deve ter pelo menos R\$ 0,01. Informe no máximo $amount parcelas."
            }
            else -> installments = parsedInstallments
        }
    }

    val previewCard = selectedCard
    val preview = if (creditOnExpense && previewCard != null && date != null && amount != null && installments != null) {
        val closingDay = previewCard.closingDay
        if (closingDay != null && closingDay in 1..31 && previewCard.dueDay in 1..31) {
            val count = installments
            val firstMonth = invoiceMonth(date, closingDay, previewCard.dueDay)
            val regularAmount = amount / count
            LedgerCreditPreview(
                firstDueDate = firstMonth.onDay(previewCard.dueDay),
                lastDueDate = firstMonth.plusMonths((count - 1).toLong()).onDay(previewCard.dueDay),
                installments = count,
                regularAmount = regularAmount,
                lastAmount = amount - regularAmount * (count - 1),
            )
        } else null
    } else null

    val resolvedSettled = if (effectiveMethod == LedgerMethod.CREDIT) {
        true
    } else {
        settledInput ?: original?.settled ?: true
    }

    val entry = if (errors.isEmpty() && amount != null && date != null && effectiveMethod != null) {
        if (effectiveMethod == LedgerMethod.CREDIT && selectedCard == null) {
            null
        } else {
            LedgerEntry(
                id = original?.id ?: 0L,
                description = description,
                amount = amount,
                date = date,
                kind = kind,
                category = category,
                method = effectiveMethod,
                cardId = if (effectiveMethod == LedgerMethod.CREDIT) selectedCard?.id else null,
                installments = if (effectiveMethod == LedgerMethod.CREDIT) installments ?: 1 else 1,
                note = noteInput.trim(),
                account = account,
                destination = if (isTransfer) destination else null,
                settled = resolvedSettled,
            )
        }
    } else null

    return LedgerEntryValidation(
        amount = amount,
        date = date,
        card = selectedCard,
        installments = installments,
        preview = preview,
        errors = errors,
        entry = entry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerEntryDialog(
    original: LedgerEntry?,
    cards: List<CreditCard>,
    today: LocalDate,
    saving: Boolean,
    onSave: (LedgerEntry) -> Unit,
    onDismiss: () -> Unit,
    error: String? = null,
    accounts: List<LedgerAccount> = emptyList(),
    selectedAccount: String? = null,
) {
    val palette = pistachePalette()
    val formKey = original?.let { "ledger-entry-${it.id}" } ?: "new-ledger-entry"
    val initialCategory = original?.category.orEmpty()
    val initialCustomCategory =
        initialCategory.isNotBlank() && initialCategory !in LedgerSuggestedCategories
    val initialAccount = original?.account?.takeIf { it.isNotBlank() }
        ?: selectedAccount?.takeIf { it.isNotBlank() }
        ?: accounts.firstOrNull()?.name.orEmpty()

    var description by rememberSaveable(formKey) {
        mutableStateOf(original?.description.orEmpty())
    }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(original?.amount?.let(::formatLedgerAmount).orEmpty())
    }
    var dateInput by rememberSaveable(formKey) {
        mutableStateOf(original?.date?.fullLabel() ?: today.fullLabel())
    }
    var kind by rememberSaveable(formKey) {
        mutableStateOf(original?.kind ?: LedgerKind.EXPENSE)
    }
    var selectedCategory by rememberSaveable(formKey) {
        mutableStateOf(
            if (initialCategory.isNotBlank() && !initialCustomCategory) initialCategory else null,
        )
    }
    var customCategory by rememberSaveable(formKey) {
        mutableStateOf(initialCustomCategory)
    }
    var customCategoryInput by rememberSaveable(formKey) {
        mutableStateOf(if (initialCustomCategory) initialCategory else "")
    }
    var method by rememberSaveable(formKey) {
        mutableStateOf(original?.method)
    }
    var cardId by rememberSaveable(formKey) {
        mutableStateOf(original?.cardId)
    }
    var installmentsInput by rememberSaveable(formKey) {
        mutableStateOf((original?.installments ?: 1).toString())
    }
    var note by rememberSaveable(formKey) {
        mutableStateOf(original?.note.orEmpty())
    }
    var account by rememberSaveable(formKey) {
        mutableStateOf(initialAccount)
    }
    var destination by rememberSaveable(formKey) {
        mutableStateOf(original?.destination.orEmpty())
    }
    var settled by rememberSaveable(formKey) {
        mutableStateOf(original?.settled ?: true)
    }
    var expandedField by rememberSaveable(formKey) {
        mutableStateOf<LedgerEntryField?>(null)
    }
    var submitted by rememberSaveable(formKey) {
        mutableStateOf(false)
    }

    val categoryInput = if (customCategory) customCategoryInput else selectedCategory.orEmpty()
    val creditOnExpense = method == LedgerMethod.CREDIT && kind == LedgerKind.EXPENSE
    val effectiveSettled = if (creditOnExpense) true else settled
    val validation = validateLedgerEntry(
        original = original,
        descriptionInput = description,
        amountInput = amountInput,
        dateInput = dateInput,
        kind = kind,
        categoryInput = categoryInput,
        method = method,
        cardId = cardId,
        installmentsInput = installmentsInput,
        noteInput = note,
        cards = cards,
        accountInput = account,
        destinationInput = destination,
        settledInput = effectiveSettled,
        accounts = accounts,
        requireAccount = true,
    )
    val eligibleCards = cards.filter { it.hasUsableClosing() }
    val fieldError: (LedgerEntryField) -> String? = { field ->
        validation.errors[field]?.takeIf { submitted }
    }
    val title = if (original == null) "Nova transação" else "Editar transação"
    val primaryLabel = when {
        saving -> "Salvando…"
        kind == LedgerKind.EXPENSE -> "Salvar despesa"
        kind == LedgerKind.INCOME -> "Salvar receita"
        else -> "Salvar transferência"
    }
    val settleLabel = when (kind) {
        LedgerKind.EXPENSE -> "Pago"
        LedgerKind.INCOME -> "Recebido"
        LedgerKind.TRANSFER -> "Concluída"
    }
    val accountLabel = if (kind == LedgerKind.TRANSFER) "Conta de origem" else "Conta"
    val categorySummary = when {
        customCategory -> customCategoryInput.ifBlank { "Escolher" }
        else -> selectedCategory ?: "Escolher"
    }
    val cardSummary = eligibleCards.find { it.id == cardId }?.let(::ledgerCardLabel) ?: "Escolher"
    val installmentSummary = installmentsInput.ifBlank { "1" } + "x"
    val toggleExpanded: (LedgerEntryField) -> Unit = { field ->
        if (!saving) {
            expandedField = if (expandedField == field) null else field
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = palette.surface,
        contentColor = palette.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        val sheetScrollState = rememberScrollState()
        BoxWithConstraints(Modifier.fillMaxWidth().imePadding()) {
            // Em telas baixas ou com teclado aberto, o formulário inteiro rola
            // com o cabeçalho para manter campos e ações alcançáveis.
            val compactLayout = maxHeight < LedgerPinnedFooterMinHeight
            Column(
                Modifier.fillMaxWidth()
                    .then(if (compactLayout) Modifier.verticalScroll(sheetScrollState) else Modifier)
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LedgerSheetHeader(
                    title = title,
                    enabled = !saving,
                    onClose = onDismiss,
                )
                LedgerKindSegmentedTabs(
                    selected = kind,
                    enabled = !saving,
                    onSelect = { option ->
                        kind = option
                        expandedField = null
                    },
                )
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .then(
                            if (compactLayout) Modifier
                            else Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LedgerAmountField(
                        value = amountInput,
                        onValueChange = { amountInput = it.take(80) },
                        enabled = !saving,
                        error = fieldError(LedgerEntryField.AMOUNT),
                    )
                    FormTextField(
                        value = description,
                        onValueChange = { description = it.take(MaxNameLength) },
                        enabled = !saving,
                        label = "Descrição",
                        placeholder = "Ex.: Supermercado",
                        error = fieldError(LedgerEntryField.DESCRIPTION),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )

                    if (kind == LedgerKind.TRANSFER) {
                        Text(
                            "Transferências não alteram receitas nem despesas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceVariant,
                        )
                    }

                    if (kind != LedgerKind.TRANSFER) {
                        LedgerCompactRow(
                            icon = ClearlyIcon.HAND_COIN,
                            label = "Categoria",
                            value = categorySummary,
                            containerColor = palette.pastelPeach,
                            tint = palette.onPastelPeach,
                            enabled = !saving,
                            onClick = { toggleExpanded(LedgerEntryField.CATEGORY) },
                        )
                        if (expandedField == LedgerEntryField.CATEGORY) {
                            LedgerCategoryEditor(
                                selectedCategory = selectedCategory,
                                customCategory = customCategory,
                                customCategoryInput = customCategoryInput,
                                enabled = !saving,
                                error = fieldError(LedgerEntryField.CATEGORY),
                                onSelectCategory = { suggestion ->
                                    customCategory = false
                                    selectedCategory = suggestion
                                },
                                onSelectCustom = {
                                    customCategory = true
                                    selectedCategory = null
                                },
                                onCustomChange = {
                                    customCategoryInput = it.take(MaxLedgerCategoryLength)
                                },
                            )
                        } else {
                            LedgerRowError(fieldError(LedgerEntryField.CATEGORY))
                        }
                    }

                    LedgerCompactRow(
                        icon = ClearlyIcon.ACCOUNT_BALANCE,
                        label = accountLabel,
                        value = account.ifBlank { "Escolher" },
                        containerColor = palette.pastelMint,
                        tint = palette.onPastelMint,
                        enabled = !saving,
                        onClick = { toggleExpanded(LedgerEntryField.ACCOUNT) },
                    )
                    if (expandedField == LedgerEntryField.ACCOUNT) {
                        LedgerAccountEditor(
                            label = accountLabel,
                            value = account,
                            accounts = accounts,
                            enabled = !saving,
                            error = fieldError(LedgerEntryField.ACCOUNT),
                            onValueChange = { next ->
                                account = next
                                if (kind == LedgerKind.TRANSFER &&
                                    destination.equals(next, ignoreCase = true)
                                ) {
                                    destination = ""
                                }
                            },
                        )
                    } else {
                        LedgerRowError(fieldError(LedgerEntryField.ACCOUNT))
                    }

                    if (kind == LedgerKind.TRANSFER) {
                        LedgerCompactRow(
                            icon = ClearlyIcon.ACCOUNT_BALANCE,
                            label = "Conta de destino",
                            value = destination.ifBlank { "Escolher" },
                            containerColor = palette.pastelLavender,
                            tint = palette.onPastelLavender,
                            enabled = !saving,
                            onClick = { toggleExpanded(LedgerEntryField.DESTINATION) },
                        )
                        if (expandedField == LedgerEntryField.DESTINATION) {
                            LedgerAccountEditor(
                                label = "Conta de destino",
                                value = destination,
                                accounts = accounts,
                                disabledNames = setOf(account),
                                enabled = !saving,
                                error = fieldError(LedgerEntryField.DESTINATION),
                                onValueChange = { destination = it },
                            )
                        } else {
                            LedgerRowError(fieldError(LedgerEntryField.DESTINATION))
                        }
                    }

                    if (kind != LedgerKind.TRANSFER) {
                        LedgerCompactRow(
                            icon = ClearlyIcon.WALLET,
                            label = "Pagamento",
                            value = method?.label ?: "Escolher",
                            containerColor = palette.pastelLavender,
                            tint = palette.onPastelLavender,
                            enabled = !saving,
                            onClick = { toggleExpanded(LedgerEntryField.METHOD) },
                        )
                        if (expandedField == LedgerEntryField.METHOD) {
                            LedgerMethodEditor(
                                kind = kind,
                                method = method,
                                cards = cards,
                                eligibleCards = eligibleCards,
                                enabled = !saving,
                                error = fieldError(LedgerEntryField.METHOD),
                                onSelectMethod = { option ->
                                    method = option
                                    if (option != LedgerMethod.CREDIT) {
                                        cardId = null
                                        installmentsInput = "1"
                                    }
                                },
                            )
                        } else {
                            LedgerRowError(fieldError(LedgerEntryField.METHOD))
                        }
                    }

                    if (creditOnExpense) {
                        LedgerCompactRow(
                            icon = ClearlyIcon.CREDIT_CARD,
                            label = "Cartão",
                            value = cardSummary,
                            containerColor = palette.pastelMint,
                            tint = palette.onPastelMint,
                            enabled = !saving,
                            onClick = { toggleExpanded(LedgerEntryField.CARD) },
                        )
                        if (expandedField == LedgerEntryField.CARD) {
                            LedgerCardEditor(
                                eligibleCards = eligibleCards,
                                cardId = cardId,
                                enabled = !saving,
                                error = fieldError(LedgerEntryField.CARD),
                                onSelectCard = { cardId = it },
                            )
                        } else {
                            LedgerRowError(fieldError(LedgerEntryField.CARD))
                        }

                        LedgerCompactRow(
                            icon = ClearlyIcon.CALENDAR_MONTH,
                            label = "Parcelas",
                            value = installmentSummary,
                            containerColor = palette.pastelPeach,
                            tint = palette.onPastelPeach,
                            enabled = !saving,
                            onClick = { toggleExpanded(LedgerEntryField.INSTALLMENTS) },
                        )
                        if (expandedField == LedgerEntryField.INSTALLMENTS) {
                            FormTextField(
                                value = installmentsInput,
                                onValueChange = { input ->
                                    installmentsInput = input.filter { it in '0'..'9' }.take(4)
                                },
                                enabled = !saving,
                                label = "Parcelas",
                                placeholder = "1",
                                error = fieldError(LedgerEntryField.INSTALLMENTS),
                                help = "De 1 a $MaxLedgerInstallments. Cada parcela deve ter ao menos R\$ 0,01.",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        } else {
                            LedgerRowError(fieldError(LedgerEntryField.INSTALLMENTS))
                        }
                        validation.preview?.let { preview ->
                            LedgerInvoicePreview(preview)
                        }
                    }

                    LedgerCompactRow(
                        icon = ClearlyIcon.CALENDAR_MONTH,
                        label = "Data",
                        value = ledgerDateLabel(dateInput),
                        containerColor = palette.pastelPeach,
                        tint = palette.onPastelPeach,
                        enabled = !saving,
                        onClick = { toggleExpanded(LedgerEntryField.DATE) },
                    )
                    if (expandedField == LedgerEntryField.DATE) {
                        FormTextField(
                            value = dueDateDigits(dateInput).take(DueDateDigitCount),
                            onValueChange = { input ->
                                dueDateDigits(input)
                                    .takeIf { it.length <= DueDateDigitCount }
                                    ?.let { dateInput = it }
                            },
                            enabled = !saving,
                            label = "Data",
                            placeholder = "dd/mm/aaaa",
                            error = fieldError(LedgerEntryField.DATE),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            visualTransformation = DueDateMask,
                        )
                    } else {
                        LedgerRowError(fieldError(LedgerEntryField.DATE))
                    }

                    LedgerCompactRow(
                        icon = ClearlyIcon.NOTIFICATIONS,
                        label = "Observação",
                        value = note.ifBlank { "Adicionar" },
                        containerColor = palette.pastelMint,
                        tint = palette.onPastelMint,
                        enabled = !saving,
                        onClick = { toggleExpanded(LedgerEntryField.NOTE) },
                    )
                    if (expandedField == LedgerEntryField.NOTE) {
                        LedgerNoteField(
                            value = note,
                            onValueChange = { note = it.take(MaxLedgerNoteLength) },
                            enabled = !saving,
                        )
                    }

                    error?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.danger,
                        )
                    }
                }

                if (!creditOnExpense) {
                    LedgerSettledSwitch(
                        label = settleLabel,
                        checked = effectiveSettled,
                        enabled = !saving,
                        onChange = { settled = it },
                    )
                }

                PistachePrimaryButton(
                    text = primaryLabel,
                    onClick = {
                        submitted = true
                        if (validation.isValid) {
                            validation.entry?.let(onSave)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                )
            }
        }
    }
}

@Composable
private fun LedgerSheetHeader(
    title: String,
    enabled: Boolean,
    onClose: () -> Unit,
) {
    val palette = pistachePalette()
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = palette.onSurface,
        )
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClose)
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
}

@Composable
private fun LedgerKindSegmentedTabs(
    selected: LedgerKind,
    enabled: Boolean,
    onSelect: (LedgerKind) -> Unit,
) {
    val palette = pistachePalette()
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(CircleShape).background(palette.surfaceVariant).padding(4.dp),
    ) {
        val tabWidth = maxWidth / LedgerKind.entries.size
        val offset by animateDpAsState(
            targetValue = tabWidth * selected.ordinal,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "Ledger kind tab",
        )
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset { IntOffset(offset.roundToPx(), 0) }.width(tabWidth).fillMaxHeight()
                    .shadow(1.dp, CircleShape)
                    .background(palette.primary, CircleShape),
            )
        }
        Row(Modifier.selectableGroup()) {
            LedgerKind.entries.forEach { option ->
                val active = option == selected
                val foreground = if (active) palette.onPrimary else palette.onSurfaceVariant
                Box(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                        .selectable(
                            selected = active,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelect(option) },
                        )
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        color = foreground,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    error: String?,
) {
    val palette = pistachePalette()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "Valor",
            style = MaterialTheme.typography.labelMedium,
            color = palette.onSurfaceVariant,
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "R\$",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = "Valor em reais"
                },
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.onSurface,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                cursorBrush = SolidColor(palette.primary),
                decorationBox = { innerTextField ->
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                "0,00",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 34.sp,
                                    lineHeight = 40.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = palette.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
        if (error != null) {
            Text(
                error,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.danger,
            )
        }
    }
}

@Composable
private fun LedgerCompactRow(
    icon: ClearlyIcon,
    label: String,
    value: String,
    containerColor: Color,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Row(
        modifier.fillMaxWidth().clip(FormFieldShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PistacheIconCircle(
            icon = icon,
            size = 40.dp,
            containerColor = containerColor,
            tint = tint,
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Canvas(Modifier.size(18.dp)) {
            val stroke = 2.dp.toPx()
            val tintColor = palette.onSurfaceVariant
            drawLine(
                tintColor,
                Offset(size.width * 0.34f, size.height * 0.24f),
                Offset(size.width * 0.66f, size.height * 0.5f),
                stroke,
                StrokeCap.Round,
            )
            drawLine(
                tintColor,
                Offset(size.width * 0.66f, size.height * 0.5f),
                Offset(size.width * 0.34f, size.height * 0.76f),
                stroke,
                StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun LedgerRowError(error: String?) {
    if (error != null) {
        val palette = pistachePalette()
        Text(
            error,
            style = MaterialTheme.typography.bodySmall,
            color = palette.danger,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerCategoryEditor(
    selectedCategory: String?,
    customCategory: Boolean,
    customCategoryInput: String,
    enabled: Boolean,
    error: String?,
    onSelectCategory: (String) -> Unit,
    onSelectCustom: () -> Unit,
    onCustomChange: (String) -> Unit,
) {
    val palette = pistachePalette()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LedgerSuggestedCategories.forEach { suggestion ->
                FilterChip(
                    selected = !customCategory && selectedCategory == suggestion,
                    onClick = { if (enabled) onSelectCategory(suggestion) },
                    label = { Text(suggestion) },
                    enabled = enabled,
                )
            }
            FilterChip(
                selected = customCategory,
                onClick = { if (enabled) onSelectCustom() },
                label = { Text("Personalizada") },
                enabled = enabled,
            )
        }
        if (customCategory) {
            FormTextField(
                value = customCategoryInput,
                onValueChange = onCustomChange,
                enabled = enabled,
                label = "Categoria personalizada",
                placeholder = "Ex.: Pets",
                error = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
        } else {
            LedgerRowError(error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerAccountEditor(
    label: String,
    value: String,
    accounts: List<LedgerAccount>,
    enabled: Boolean,
    error: String?,
    onValueChange: (String) -> Unit,
    disabledNames: Set<String> = emptySet(),
) {
    val palette = pistachePalette()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (accounts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                accounts.forEach { account ->
                    val allowed = enabled && account.name !in disabledNames
                    FilterChip(
                        selected = value == account.name,
                        onClick = { if (allowed) onValueChange(account.name) },
                        label = { Text(account.name) },
                        enabled = allowed,
                    )
                }
            }
            LedgerRowError(error)
        } else {
            FormTextField(
                value = value,
                onValueChange = { onValueChange(it.take(MaxNameLength)) },
                enabled = enabled,
                label = label,
                placeholder = "Ex.: Conta principal",
                error = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
            Text(
                "Contas são identificadas pelo nome.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerMethodEditor(
    kind: LedgerKind,
    method: LedgerMethod?,
    cards: List<CreditCard>,
    eligibleCards: List<CreditCard>,
    enabled: Boolean,
    error: String?,
    onSelectMethod: (LedgerMethod) -> Unit,
) {
    val palette = pistachePalette()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LedgerMethod.entries.forEach { option ->
                val allowed = option != LedgerMethod.CREDIT ||
                    (kind == LedgerKind.EXPENSE && eligibleCards.isNotEmpty())
                FilterChip(
                    selected = method == option,
                    onClick = { if (enabled) onSelectMethod(option) },
                    label = { Text(option.label) },
                    enabled = enabled && allowed,
                )
            }
        }
        if (kind != LedgerKind.EXPENSE) {
            Text(
                "Cartão de crédito está disponível apenas para despesas.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceVariant,
            )
        }
        if (eligibleCards.isEmpty()) {
            Text(
                if (cards.isEmpty()) {
                    "Nenhum cartão cadastrado. Cadastre um cartão com dia de fechamento para usar o crédito."
                } else {
                    "Nenhum cartão tem dia de fechamento configurado. Ajuste o cartão para usar o crédito."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceVariant,
            )
        }
        LedgerRowError(error)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerCardEditor(
    eligibleCards: List<CreditCard>,
    cardId: Long?,
    enabled: Boolean,
    error: String?,
    onSelectCard: (Long) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (eligibleCards.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                eligibleCards.forEach { card ->
                    FilterChip(
                        selected = cardId == card.id,
                        onClick = { if (enabled) onSelectCard(card.id) },
                        label = { Text(ledgerCardLabel(card)) },
                        enabled = enabled,
                    )
                }
            }
        }
        LedgerRowError(error)
    }
}

@Composable
private fun LedgerInvoicePreview(preview: LedgerCreditPreview) {
    val palette = pistachePalette()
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
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "Prévia da fatura",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.onSurface,
                )
                Text(
                    "1ª parcela vence em ${preview.firstDueDate.fullLabel()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurface,
                )
                val amountLabel = if (preview.installments == 1) {
                    money(preview.lastAmount)
                } else {
                    "${preview.installments} x de ${money(preview.regularAmount)}" +
                        if (preview.lastAmount != preview.regularAmount) {
                            " · última de ${money(preview.lastAmount)}"
                        } else ""
                }
                Text(
                    amountLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.onSurface,
                )
                if (preview.installments > 1) {
                    Text(
                        "Última parcela vence em ${preview.lastDueDate.fullLabel()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerSettledSwitch(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val palette = pistachePalette()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PistacheIconCircle(
            icon = ClearlyIcon.HAND_COIN,
            size = 40.dp,
            containerColor = palette.pastelMint,
            tint = palette.onPastelMint,
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = label },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = palette.primary,
                checkedBorderColor = palette.primary,
                uncheckedThumbColor = palette.outline,
                uncheckedTrackColor = palette.outlineVariant,
                uncheckedBorderColor = palette.outline,
            ),
        )
    }
}

@Composable
private fun LedgerNoteField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        label = {
            Text(
                "Observação (opcional)",
                style = MaterialTheme.typography.labelMedium,
            )
        },
        placeholder = { Text("Alguma anotação sobre a transação") },
        shape = FormFieldShape,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        colors = formFieldColors(),
        minLines = 2,
        maxLines = 4,
    )
}
