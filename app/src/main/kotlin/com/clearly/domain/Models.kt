package com.clearly.domain

import java.time.LocalDate
import java.time.YearMonth

enum class SourceType(val label: String, val singular: String) {
    LOAN("Empréstimos", "Empréstimo"), CARD("Cartões", "Cartão de crédito"), RECURRING("Recorrentes", "Despesa recorrente")
}

enum class Frequency(val label: String) {
    WEEKLY("Semanal"), MONTHLY("Mensal"), QUARTERLY("Trimestral"), YEARLY("Anual");

    fun next(date: LocalDate, anchorDay: Int): LocalDate = when (this) {
        WEEKLY -> date.plusWeeks(1)
        MONTHLY -> YearMonth.from(date).plusMonths(1).onDay(anchorDay)
        QUARTERLY -> YearMonth.from(date).plusMonths(3).onDay(anchorDay)
        YEARLY -> YearMonth.from(date).plusYears(1).onDay(anchorDay)
    }
}

fun YearMonth.onDay(day: Int): LocalDate = atDay(day.coerceIn(1, lengthOfMonth()))

data class SourceKey(val type: SourceType, val id: Long)

sealed interface FinancialSource {
    val id: Long
    val name: String
    val muted: Boolean
    val dueDate: LocalDate
    val amountDue: Long
    val key: SourceKey
}

const val MaxNameLength = 80
const val MaxBankLength = 80
private val repeatedWhitespace = Regex("\\s+")

fun normalizeBank(value: String): String = value.trim().replace(repeatedWhitespace, " ")

fun validateBank(value: String): String? {
    val normalized = normalizeBank(value)
    return when {
        normalized.isEmpty() -> "Campo obrigatório"
        normalized.length > MaxBankLength -> "Informe no máximo $MaxBankLength caracteres."
        else -> null
    }
}

fun validateName(value: String): String? {
    val trimmed = value.trim()
    return when {
        trimmed.isEmpty() -> "Campo obrigatório"
        trimmed.length > MaxNameLength -> "Informe no máximo $MaxNameLength caracteres."
        else -> null
    }
}

fun normalizedName(value: String): String = value.trim()

fun cardIdentifier(last4: String): String = "•••• $last4"

fun automaticCardName(bank: String, last4: String): String {
    val normalizedBank = normalizeBank(bank)
    return if (normalizedBank.isEmpty()) cardIdentifier(last4) else "$normalizedBank ${cardIdentifier(last4)}"
}

fun isAutomaticCardName(name: String, bank: String?, last4: String): Boolean {
    val normalizedBank = bank?.let(::normalizeBank).orEmpty()
    return normalizedBank.isNotEmpty() && name == automaticCardName(normalizedBank, last4)
}

private val legacyAutomaticLoanName =
    Regex("^(Parcelado de R\\$ [\\d.]+,\\d{2}) · 1º vencimento \\d{2}/\\d{2}/\\d{4}$")

// Monetary amounts are represented as integer Brazilian centavos. APR is an annual percentage.
data class Loan(
    override val id: Long = 0,
    override val name: String,
    val type: String,
    val principal: Long,
    val remaining: Long,
    val apr: Double,
    val monthlyPayment: Long,
    val dueDay: Int,
    val termMonthsLeft: Int,
    val autopay: Boolean,
    override val dueDate: LocalDate,
    override val muted: Boolean = false,
    val trackedSince: LocalDate? = null,
    val totalInstallments: Int? = null,
    val bank: String? = null,
) : FinancialSource {
    override val amountDue get() = minOf(monthlyPayment, remaining + monthlyInterest(remaining, apr))
    override val key get() = SourceKey(SourceType.LOAN, id)

    val paidInstallments: Int? get() = totalInstallments?.let { it - termMonthsLeft }
    val firstDueDate: LocalDate? get() = paidInstallments?.let { paid ->
        YearMonth.from(dueDate).minusMonths(paid.toLong()).onDay(dueDay)
    }
    val displayName: String
        get() = if ((paidInstallments ?: 0) > 1) {
            legacyAutomaticLoanName.matchEntire(name)?.groupValues?.get(1) ?: name
        } else name

    fun principalPaid(): Long = (amountDue - monthlyInterest(remaining, apr)).coerceIn(0, remaining)
}

data class CreditCard(
    override val id: Long = 0,
    override val name: String,
    val network: String,
    val last4: String,
    val balance: Long,
    val limit: Long,
    val minPayment: Long,
    override val dueDate: LocalDate,
    val apr: Double,
    val dueDay: Int = dueDate.dayOfMonth,
    override val muted: Boolean = false,
    val trackedSince: LocalDate? = null,
    val bank: String? = null,
    val closingDay: Int? = null,
    val invoices: List<CardInvoice> = emptyList(),
) : FinancialSource {
    override val amountDue get() = minOf(minPayment, balance)
    override val key get() = SourceKey(SourceType.CARD, id)

    fun hasAutomaticName(): Boolean = isAutomaticCardName(name, bank, last4)

    fun nameWithIdentifier(): String {
        val identifier = cardIdentifier(last4)
        return if (name.contains(identifier)) name else "$name $identifier"
    }
}

data class RecurringExpense(
    override val id: Long = 0,
    override val name: String,
    val category: String,
    val amount: Long,
    val frequency: Frequency,
    val nextDueDate: LocalDate,
    val active: Boolean,
    val anchorDay: Int = nextDueDate.dayOfMonth,
    override val muted: Boolean = false,
    val amountMode: RecurringAmountMode = RecurringAmountMode.FIXED,
    val confirmedAmount: Long? = null,
) : FinancialSource {
    override val dueDate get() = nextDueDate
    override val amountDue get() = if (active) {
        if (amountMode == RecurringAmountMode.FIXED) amount else confirmedAmount ?: 0L
    } else 0L
    override val key get() = SourceKey(SourceType.RECURRING, id)
}

enum class RecurringAmountMode { FIXED, AUTOMATIC, MANUAL }

val FinancialSource.canRecordPayment: Boolean
    get() = if (this is RecurringExpense && amountMode != RecurringAmountMode.FIXED) active else amountDue > 0

enum class PaymentMethod(val label: String, val requiresCard: Boolean = false) {
    PIX("Pix"),
    BOLETO("Boleto"),
    AUTO_DEBIT("Débito automático"),
    CREDIT_CARD("Cartão de crédito", requiresCard = true),
}

data class Payment(
    val id: Long = 0,
    val sourceType: SourceType,
    val sourceId: Long,
    val amount: Long,
    val date: LocalDate,
    val dueDate: LocalDate,
    val principalPaid: Long = 0,
    val method: PaymentMethod? = null,
    val cardId: Long? = null,
) {
    val key get() = SourceKey(sourceType, sourceId)
}

enum class LedgerKind(val label: String) {
    EXPENSE("Despesa"),
    INCOME("Receita"),
    TRANSFER("Transferência"),
}

enum class LedgerMethod(val label: String) {
    PIX("Pix"),
    CREDIT("Crédito"),
    DEBIT("Débito"),
    CASH("Dinheiro"),
    BOLETO("Boleto"),
    BANK_TRANSFER("Transferência bancária"),
}

data class LedgerAccount(
    val name: String,
    val openingBalance: Long = 0L,
)

data class LedgerEntry(
    val id: Long = 0,
    val description: String,
    val amount: Long,
    val date: LocalDate,
    val kind: LedgerKind,
    val category: String,
    val method: LedgerMethod,
    val cardId: Long? = null,
    val installments: Int = 1,
    val note: String = "",
    val account: String = "",
    val destination: String? = null,
    val settled: Boolean = true,
)

data class Portfolio(
    val loans: List<Loan> = emptyList(),
    val cards: List<CreditCard> = emptyList(),
    val recurring: List<RecurringExpense> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val entries: List<LedgerEntry> = emptyList(),
    val accounts: List<LedgerAccount> = emptyList(),
) {
    val sources: List<FinancialSource> get() = loans + cards + recurring
}

data class UpcomingPayment(
    val source: SourceKey,
    val name: String,
    val amount: Long,
    val date: LocalDate,
    val amountStatus: AmountStatus = AmountStatus.CONFIRMED,
)

enum class AmountStatus { CONFIRMED, ESTIMATED, PENDING }
