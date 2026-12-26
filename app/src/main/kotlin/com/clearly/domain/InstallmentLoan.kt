package com.clearly.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val firstDueDateFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")

fun installmentLoan(
    name: String,
    received: Long,
    payment: Long,
    total: Int,
    paid: Int,
    firstDueDate: LocalDate,
): Loan {
    val normalizedName = normalizedName(name)
    val nameError = validateName(normalizedName)
    require(nameError == null) { nameError.orEmpty() }
    require(received > 0) { "O valor recebido deve ser positivo." }
    require(payment > 0) { "O valor da parcela deve ser positivo." }
    require(total in 1..1200) { "O total de parcelas deve estar entre 1 e 1.200." }
    require(paid in 0..total) { "As parcelas pagas devem estar entre 0 e o total de parcelas." }
    val remaining = Math.multiplyExact(payment, (total - paid).toLong())
    val dueDay = firstDueDate.dayOfMonth
    val dueDate = YearMonth.from(firstDueDate).plusMonths(paid.toLong()).onDay(dueDay)
    return Loan(
        name = normalizedName,
        type = "Parcelado",
        principal = received,
        remaining = remaining,
        apr = 0.0,
        monthlyPayment = payment,
        dueDay = dueDay,
        termMonthsLeft = total - paid,
        autopay = false,
        dueDate = dueDate,
        totalInstallments = total,
    )
}

// Keeps old automatic names readable when loading installment loans created before custom names.
fun installmentLoan(
    received: Long,
    payment: Long,
    total: Int,
    paid: Int,
    firstDueDate: LocalDate,
): Loan = installmentLoan(
    name = "Parcelado de ${formatBrl(received)} · 1º vencimento ${firstDueDate.format(firstDueDateFormatter)}",
    received = received,
    payment = payment,
    total = total,
    paid = paid,
    firstDueDate = firstDueDate,
)

private fun formatBrl(cents: Long): String {
    val reais = (cents / 100).toString().reversed().chunked(3).joinToString(".").reversed()
    val centavos = (cents % 100).toString().padStart(2, '0')
    return "R$ $reais,$centavos"
}
