package com.clearly.domain

import java.time.LocalDate
import java.time.YearMonth

data class CardInvoice(val month: YearMonth, val amount: Long)

/**
 * Returns the invoice month for a new purchase. A purchase made on the closing day
 * (inclusive) already belongs to the next cycle. The due month follows the closing
 * month, moving to the next month when the due day is on or before the closing day.
 */
fun invoiceMonth(date: LocalDate, closingDay: Int, dueDay: Int): YearMonth {
    require(closingDay in 1..31) { "O dia de fechamento deve estar entre 1 e 31." }
    require(dueDay in 1..31) { "O dia de vencimento deve estar entre 1 e 31." }
    val purchaseMonth = YearMonth.from(date)
    val closingDate = purchaseMonth.onDay(closingDay)
    val closingMonth = if (date >= closingDate) purchaseMonth.plusMonths(1) else purchaseMonth
    return if (dueDay <= closingDay) closingMonth.plusMonths(1) else closingMonth
}

fun CreditCard.withInvoices(
    closingDay: Int,
    dueDay: Int,
    invoices: List<CardInvoice>,
): CreditCard {
    require(closingDay in 1..31) { "O dia de fechamento deve estar entre 1 e 31." }
    require(dueDay in 1..31) { "O dia de vencimento deve estar entre 1 e 31." }
    require(invoices.all { it.amount >= 0 }) { "Os valores das faturas não podem ser negativos." }
    require(invoices.distinctBy { it.month }.size == invoices.size) { "As faturas devem ter meses únicos." }
    val openInvoices = invoices.sortedBy { it.month }.filter { it.amount > 0 }
    val total = openInvoices.fold(0L) { sum, invoice -> Math.addExact(sum, invoice.amount) }
    val first = openInvoices.firstOrNull()
    return copy(
        closingDay = closingDay,
        dueDay = dueDay,
        invoices = openInvoices,
        balance = total,
        dueDate = first?.let { it.month.onDay(dueDay) } ?: dueDate,
        minPayment = first?.amount ?: 0L,
    )
}
