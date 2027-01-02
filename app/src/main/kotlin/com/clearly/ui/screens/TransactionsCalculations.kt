package com.clearly.ui.screens

import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import com.clearly.domain.MaxNameLength
import com.clearly.domain.Portfolio
import com.clearly.domain.SourceType
import com.clearly.ui.components.BrazilianLocale
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.shortMonthLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal enum class TransactionsFilter(val label: String) {
    ALL("Tudo"),
    INCOMES("Entradas"),
    EXPENSES("Saídas"),
}

internal enum class TransactionFlow {
    INCOME,
    EXPENSE,
    TRANSFER,
}

internal data class TransactionItem(
    val key: String,
    val date: LocalDate,
    val description: String,
    val subtitle: String,
    val amount: Long,
    val flow: TransactionFlow,
    val category: String,
    val accountLabel: String,
    val hasAccount: Boolean,
    val readOnly: Boolean,
    val pending: Boolean,
    val creditOnly: Boolean = false,
    val entry: LedgerEntry? = null,
)

internal data class TransactionsDay(
    val date: LocalDate,
    val title: String,
    val chipLabel: String,
    val items: List<TransactionItem>,
)

internal fun accountBalance(account: LedgerAccount, entries: List<LedgerEntry>): Long =
    entries.asSequence()
        .filter(::appliesToAccountBalance)
        .fold(account.openingBalance) { balance, entry ->
            balance + accountDelta(entry, account.name)
        }

internal fun accountBalances(portfolio: Portfolio): Map<String, Long> {
    val deltas = HashMap<String, Long>()
    portfolio.entries.asSequence()
        .filter(::appliesToAccountBalance)
        .forEach { entry ->
            val account = entry.account.trim()
            deltas[account] = (deltas[account] ?: 0L) + entrySourceDelta(entry)
            if (entry.kind == LedgerKind.TRANSFER) {
                val destination = entry.destination?.trim()
                if (!destination.isNullOrEmpty()) {
                    deltas[destination] = (deltas[destination] ?: 0L) + entry.amount
                }
            }
        }
    val balances = LinkedHashMap<String, Long>()
    portfolio.accounts.forEach { account ->
        balances[account.name] = account.openingBalance + (deltas[account.name.trim()] ?: 0L)
    }
    return balances
}

internal fun consolidatedBalance(portfolio: Portfolio): Long =
    accountBalances(portfolio).values.sum()

internal fun appliesToAccountBalance(entry: LedgerEntry): Boolean =
    entry.settled && entry.method != LedgerMethod.CREDIT

private fun entrySourceDelta(entry: LedgerEntry): Long = when (entry.kind) {
    LedgerKind.EXPENSE -> -entry.amount
    LedgerKind.INCOME -> entry.amount
    LedgerKind.TRANSFER -> -entry.amount
}

internal fun accountDelta(entry: LedgerEntry, accountName: String): Long {
    val account = entry.account.trim()
    val destination = entry.destination?.trim()
    val target = accountName.trim()
    var delta = 0L
    if (account == target) {
        delta += entrySourceDelta(entry)
    }
    if (entry.kind == LedgerKind.TRANSFER && destination == target) {
        delta += entry.amount
    }
    return delta
}

private fun entryBelongsToAccount(entry: LedgerEntry, accountName: String): Boolean {
    val target = accountName.trim()
    return entry.account.trim() == target ||
        (entry.kind == LedgerKind.TRANSFER && entry.destination?.trim() == target)
}

internal fun transactionRows(
    portfolio: Portfolio,
    selectedAccount: String?,
    filter: TransactionsFilter,
): List<TransactionItem> {
    val accountName = selectedAccount?.trim()?.takeIf { it.isNotEmpty() }
    val ledgerRows = portfolio.entries
        .filter { accountName == null || entryBelongsToAccount(it, accountName) }
        .map { entry ->
            TransactionItem(
                key = "entry-${entry.id}",
                date = entry.date,
                description = entry.description,
                subtitle = entrySubtitle(entry),
                amount = entry.amount,
                flow = entryFlow(entry, accountName),
                category = entry.category,
                accountLabel = entryAccountLabel(entry),
                hasAccount = true,
                readOnly = false,
                pending = !entry.settled,
                creditOnly = entry.method == LedgerMethod.CREDIT,
                entry = entry,
            )
        }
    val legacyRows = if (accountName == null) legacyTransactionItems(portfolio) else emptyList()
    return (ledgerRows + legacyRows)
        .filter { matchesFilter(it, filter) }
        .sortedWith(compareByDescending<TransactionItem> { it.date }.thenBy { it.key })
}

private fun entryFlow(entry: LedgerEntry, selectedAccount: String?): TransactionFlow =
    when (entry.kind) {
        LedgerKind.EXPENSE -> TransactionFlow.EXPENSE
        LedgerKind.INCOME -> TransactionFlow.INCOME
        LedgerKind.TRANSFER -> when {
            selectedAccount == null -> TransactionFlow.TRANSFER
            entry.account.trim() == selectedAccount -> TransactionFlow.EXPENSE
            entry.destination?.trim() == selectedAccount -> TransactionFlow.INCOME
            else -> TransactionFlow.TRANSFER
        }
    }

private fun entrySubtitle(entry: LedgerEntry): String =
    if (entry.kind == LedgerKind.TRANSFER) {
        entryAccountLabel(entry)
    } else {
        "${entry.method.label} • ${entry.category}"
    }

private fun entryAccountLabel(entry: LedgerEntry): String {
    if (entry.kind != LedgerKind.TRANSFER) return entry.account
    val origin = entry.account.trim()
    val destination = entry.destination?.trim().orEmpty()
    return when {
        destination.isEmpty() -> origin
        origin.isEmpty() -> destination
        else -> "$origin → $destination"
    }
}

internal fun legacyTransactionItems(portfolio: Portfolio): List<TransactionItem> {
    val loansById = portfolio.loans.associateBy { it.id }
    val cardsById = portfolio.cards.associateBy { it.id }
    val recurringById = portfolio.recurring.associateBy { it.id }
    return portfolio.payments.map { payment ->
        val category: String
        val description: String
        when (payment.sourceType) {
            SourceType.LOAN -> {
                category = "Empréstimo"
                description = loansById[payment.sourceId]?.displayName ?: category
            }
            SourceType.CARD -> {
                category = "Fatura"
                description = cardsById[payment.sourceId]?.name?.let { "Fatura $it" } ?: category
            }
            SourceType.RECURRING -> {
                category = "Recorrência"
                description = recurringById[payment.sourceId]?.name ?: category
            }
        }
        val method = payment.method?.label ?: "Pagamento"
        TransactionItem(
            key = "payment-${payment.id}",
            date = payment.date,
            description = description,
            subtitle = "$method • $category",
            amount = payment.amount,
            flow = TransactionFlow.EXPENSE,
            category = category,
            accountLabel = "Sem conta",
            hasAccount = false,
            readOnly = true,
            pending = false,
        )
    }
}

private fun matchesFilter(item: TransactionItem, filter: TransactionsFilter): Boolean =
    when (filter) {
        TransactionsFilter.ALL -> true
        TransactionsFilter.INCOMES -> item.flow == TransactionFlow.INCOME
        TransactionsFilter.EXPENSES -> item.flow == TransactionFlow.EXPENSE
    }

internal fun groupTransactionsByDay(items: List<TransactionItem>, today: LocalDate): List<TransactionsDay> =
    items.groupBy { it.date }
        .entries
        .sortedByDescending { it.key }
        .map { (date, dayItems) ->
            TransactionsDay(
                date = date,
                title = transactionDayTitle(date, today),
                chipLabel = transactionDayChipLabel(date),
                items = dayItems,
            )
        }

private val weekdayFormatter = DateTimeFormatter.ofPattern("EEEE", BrazilianLocale)

internal fun transactionDayTitle(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Hoje"
    today.minusDays(1) -> "Ontem"
    else -> date.format(weekdayFormatter).replaceFirstChar { it.uppercaseChar() }
}

internal fun transactionDayChipLabel(date: LocalDate): String =
    "${date.dayOfMonth} ${shortMonthLabel(date)}"

internal enum class AccountField {
    NAME,
    OPENING_BALANCE,
}

internal data class AccountDraftValidation(
    val errors: Map<AccountField, String> = emptyMap(),
    val account: LedgerAccount? = null,
) {
    val isValid: Boolean get() = errors.isEmpty() && account != null
}

internal fun validateAccountDraft(
    nameInput: String,
    openingBalanceInput: String,
    accounts: List<LedgerAccount>,
): AccountDraftValidation {
    val errors = linkedMapOf<AccountField, String>()
    val name = nameInput.trim()
    when {
        name.isEmpty() -> errors[AccountField.NAME] = "Campo obrigatório"
        name.length > MaxNameLength ->
            errors[AccountField.NAME] = "Informe no máximo $MaxNameLength caracteres."
        accounts.any { it.name.trim().equals(name, ignoreCase = true) } ->
            errors[AccountField.NAME] = "Já existe uma conta com esse nome."
    }
    val openingBalance = if (openingBalanceInput.isBlank()) {
        0L
    } else {
        parseBrlCents(openingBalanceInput).also {
            if (it == null) {
                errors[AccountField.OPENING_BALANCE] =
                    "Informe um valor válido, como 1.000,00."
            }
        }
    }
    val account = if (errors.isEmpty() && openingBalance != null) {
        LedgerAccount(name = name, openingBalance = openingBalance)
    } else {
        null
    }
    return AccountDraftValidation(errors = errors, account = account)
}
