package com.clearly.domain

import java.math.BigInteger

data class LoanTotalComposition(
    val received: Long,
    val charges: Long,
    val receivedPercent: Int,
    val chargesPercent: Int,
)

/**
 * Splits the full installment contract into the amount received and the charges.
 * Returns null when the loan has no reliable installment plan for the calculation.
 */
fun loanTotalComposition(loan: Loan): LoanTotalComposition? {
    val totalInstallments = loan.totalInstallments ?: return null
    if (totalInstallments <= 0 || loan.principal <= 0 || loan.monthlyPayment <= 0) return null

    val total = BigInteger.valueOf(loan.monthlyPayment)
        .multiply(BigInteger.valueOf(totalInstallments.toLong()))
    if (total > BigInteger.valueOf(Long.MAX_VALUE)) return null

    val received = BigInteger.valueOf(loan.principal)
    if (total < received) return null

    val receivedPercent = received.multiply(BigInteger.valueOf(100))
        .add(total.shiftRight(1))
        .divide(total)
        .toInt()
        .coerceIn(0, 100)
    return LoanTotalComposition(
        received = loan.principal,
        charges = total.subtract(received).toLong(),
        receivedPercent = receivedPercent,
        chargesPercent = 100 - receivedPercent,
    )
}
