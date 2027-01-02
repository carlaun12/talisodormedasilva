package com.clearly.data

import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import java.time.YearMonth

internal const val MaxLedgerCategoryLength = 60
internal const val MaxLedgerNoteLength = 300
internal const val MaxLedgerInstallments = 120

internal data class LedgerCreditInstallment(val month: YearMonth, val amount: Long)

internal fun LedgerEntry.isCreditExpense(): Boolean =
    kind == LedgerKind.EXPENSE && method == LedgerMethod.CREDIT

/**
 * Splits the purchase amount into cent-exact installments. The regular amount is floor-divided,
 * and the final installment absorbs the remaining cents, matching the entry dialog preview.
 */
internal fun creditInstallments(entry: LedgerEntry, firstInvoiceMonth: YearMonth): List<LedgerCreditInstallment> {
    require(entry.isCreditExpense()) { "Crédito disponível apenas para despesas." }
    require(entry.installments in 1..MaxLedgerInstallments) {
        "Informe um número de parcelas entre 1 e $MaxLedgerInstallments."
    }
    require(entry.amount > 0) { "Informe um valor positivo." }
    val regularAmount = entry.amount / entry.installments
    require(regularAmount > 0) { "Cada parcela deve ter pelo menos R\$ 0,01." }
    return List(entry.installments) { index ->
        val amount = if (index == entry.installments - 1) {
            entry.amount - regularAmount * (entry.installments - 1)
        } else {
            regularAmount
        }
        LedgerCreditInstallment(firstInvoiceMonth.plusMonths(index.toLong()), amount)
    }
}
