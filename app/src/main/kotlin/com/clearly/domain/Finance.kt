package com.clearly.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

internal fun monthlyInterest(cents: Long, apr: Double): Long = BigDecimal.valueOf(cents)
    .multiply(BigDecimal.valueOf(apr))
    .divide(BigDecimal.valueOf(1200), 0, RoundingMode.HALF_UP)
    .longValueExact()

fun RecurringExpense.estimateAmount(payments: List<Payment>): Long? {
    val initialEstimate = amount.takeIf { it > 0 }
    if (amountMode != RecurringAmountMode.AUTOMATIC) return initialEstimate
    val recentAmounts = payments.asSequence()
        .filter { it.key == key && it.dueDate < dueDate }
        .sortedWith(compareByDescending<Payment> { it.dueDate }.thenByDescending { it.id })
        .map { it.amount }
        .take(if (confirmedAmount == null) 3 else 2)
        .toList()
    val amounts = listOfNotNull(confirmedAmount) + recentAmounts
    if (amounts.isEmpty()) return initialEstimate
    return amounts.fold(BigDecimal.ZERO) { sum, cents -> sum.add(BigDecimal.valueOf(cents)) }
        .divide(BigDecimal.valueOf(amounts.size.toLong()), 0, RoundingMode.HALF_UP)
        .longValueExact()
}

fun RecurringExpense.projectPayment(date: LocalDate, estimate: Long?): UpcomingPayment {
    val actual = if (amountMode == RecurringAmountMode.FIXED) amount
        else confirmedAmount.takeIf { date == dueDate }
    val status = when {
        actual != null -> AmountStatus.CONFIRMED
        estimate != null -> AmountStatus.ESTIMATED
        else -> AmountStatus.PENDING
    }
    return UpcomingPayment(key, name, actual ?: estimate ?: 0L, date, status)
}

fun RecurringExpense.canReopenAfterRemoving(payment: Payment, lastPaidDueDate: LocalDate?): Boolean =
    payment.key == key && payment.dueDate == lastPaidDueDate && confirmedAmount == null &&
        frequency.next(payment.dueDate, anchorDay) == dueDate

private val CreditCard.debtBalance: Long
    get() = if (closingDay != null || invoices.isNotEmpty()) invoices.sumOf(CardInvoice::amount) else balance

class GetTotalOwed @Inject constructor() {
    operator fun invoke(portfolio: Portfolio): Long =
        portfolio.loans.sumOf(Loan::remaining) + portfolio.cards.sumOf(CreditCard::debtBalance)

    fun changeSince(portfolio: Portfolio, since: LocalDate): Long {
        val newLoans = portfolio.loans.filter { it.trackedSince != null && it.trackedSince >= since }
        val newCards = portfolio.cards.filter { it.trackedSince != null && it.trackedSince >= since }
        val newKeys = (newLoans.map(Loan::key) + newCards.map(CreditCard::key)).toSet()
        val newDebt = newLoans.sumOf(Loan::remaining) + newCards.sumOf(CreditCard::debtBalance)
        val principalPaid = portfolio.payments.filter { it.date >= since && it.key !in newKeys }
            .sumOf(Payment::principalPaid)
        return newDebt - principalPaid
    }
}

class GetUpcomingPayments @Inject constructor() {
    operator fun invoke(
        portfolio: Portfolio,
        from: LocalDate,
        through: LocalDate,
        includeOverdue: Boolean = false,
    ): List<UpcomingPayment> {
        if (through < from) return emptyList()
        return portfolio.sources.asSequence()
            .filter { it.canRecordPayment }
            .flatMap { source ->
                schedule(source, portfolio.payments).takeWhile { it.date <= through }.filter {
                    it.date >= from || (includeOverdue && it.date == source.dueDate)
                }
            }
            .sortedWith(compareBy(UpcomingPayment::date, { it.source.type }, { it.source.id }))
            .toList()
    }

    private fun schedule(source: FinancialSource, payments: List<Payment>): Sequence<UpcomingPayment> = when (source) {
        is Loan -> generateSequence(source) { loan ->
            val remaining = loan.remaining - loan.principalPaid()
            loan.copy(remaining = remaining, dueDate = YearMonth.from(loan.dueDate).plusMonths(1).onDay(loan.dueDay))
                .takeIf { remaining > 0 }
        }.map { UpcomingPayment(it.key, it.displayName, it.amountDue, it.dueDate) }
        is CreditCard -> {
            val usesInvoices = source.closingDay != null || source.invoices.isNotEmpty()
            if (!usesInvoices) {
                sequenceOf(UpcomingPayment(source.key, source.name, source.amountDue, source.dueDate))
            } else {
                source.invoices.sortedBy { it.month }.asSequence().map { invoice ->
                    UpcomingPayment(source.key, source.name, invoice.amount, invoice.month.onDay(source.dueDay))
                }
            }
        }
        is RecurringExpense -> {
            val estimate = source.estimateAmount(payments)
            generateSequence(source.dueDate) { source.frequency.next(it, source.anchorDay) }
                .map { source.projectPayment(it, estimate) }
        }
    }
}

class GetDueThisMonth @Inject constructor(private val upcoming: GetUpcomingPayments) {
    operator fun invoke(portfolio: Portfolio, month: YearMonth): Long =
        upcoming(portfolio, month.atDay(1), month.atEndOfMonth()).sumOf(UpcomingPayment::amount) +
            portfolio.payments.filter { YearMonth.from(it.dueDate) == month }.sumOf(Payment::amount)
}

class ComputeUtilization @Inject constructor() {
    operator fun invoke(balance: Long, limit: Long): Double =
        if (limit > 0) balance.coerceAtLeast(0).toDouble() / limit else 0.0
}

data class PayoffEstimate(val date: LocalDate, val months: Int)

class ComputePayoffDate @Inject constructor() {
    operator fun invoke(
        balance: Long,
        apr: Double,
        monthlyPayment: Long,
        extraMonthly: Long,
        firstPayment: LocalDate,
    ): PayoffEstimate? {
        require(balance >= 0 && apr.isFinite() && apr >= 0 && monthlyPayment >= 0 && extraMonthly >= 0)
        if (balance == 0L) return PayoffEstimate(firstPayment, 0)
        val payment = Math.addExact(monthlyPayment, extraMonthly)
        var remaining = balance
        for (months in 1..1200) {
            val principalPaid = payment - monthlyInterest(remaining, apr)
            if (principalPaid <= 0) return null
            if (principalPaid >= remaining) {
                return PayoffEstimate(firstPayment.plusMonths((months - 1).toLong()), months)
            }
            remaining -= principalPaid
        }
        return null
    }

    fun portfolio(portfolio: Portfolio, today: LocalDate): PayoffEstimate? {
        val debts = portfolio.loans.filter { it.remaining > 0 } + portfolio.cards.filter { it.debtBalance > 0 }
        val estimates = debts.map { debt ->
            val first = maxOf(today, debt.dueDate)
            when (debt) {
                is Loan -> if (debt.totalInstallments != null) {
                    installmentEstimate(debt, today)
                } else {
                    invoke(debt.remaining, debt.apr, debt.monthlyPayment, 0, first)
                }
                is CreditCard -> {
                    val openInvoices = debt.invoices.filter { it.amount > 0 }
                    if (openInvoices.isNotEmpty()) {
                        val lastDue = openInvoices.maxOf { it.month }.onDay(debt.dueDay)
                        PayoffEstimate(maxOf(today, lastDue), openInvoices.size)
                    } else {
                        invoke(debt.balance, debt.apr, debt.minPayment, 0, first)
                    }
                }
                is RecurringExpense -> error("Recurring expenses are excluded from debt")
            } ?: return null
        }
        val last = estimates.maxOfOrNull(PayoffEstimate::date) ?: today
        val months = ChronoUnit.MONTHS.between(today, last).toInt()
        return PayoffEstimate(last, if (estimates.isEmpty()) 0 else months + 1)
    }

    private fun installmentEstimate(loan: Loan, today: LocalDate): PayoffEstimate {
        val months = loan.termMonthsLeft.coerceAtLeast(0)
        val lastDue = YearMonth.from(loan.dueDate)
            .plusMonths((months - 1).toLong())
            .onDay(loan.dueDay)
        return PayoffEstimate(maxOf(today, lastDue), months)
    }
}
