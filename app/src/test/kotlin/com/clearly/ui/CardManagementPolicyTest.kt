package com.clearly.ui

import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CardManagementPolicyTest {
    private val today = LocalDate.of(2026, 1, 1)

    @Test
    fun blocksOnlyCards() {
        assertEquals(!CARD_MANAGEMENT_ENABLED, isCardManagementBlocked(SourceType.CARD))
        assertFalse(isCardManagementBlocked(SourceType.LOAN))
        assertFalse(isCardManagementBlocked(SourceType.RECURRING))
    }

    @Test
    fun blocksCardSourcesButNotLoansOrRecurring() {
        val card = CreditCard(
            id = 1, name = "Cartão", network = "", last4 = "1234", balance = 100, limit = 1_000,
            minPayment = 100, dueDate = today, apr = 0.0,
        )
        val loan = Loan(
            id = 1, name = "Empréstimo", type = "Pessoal", principal = 100, remaining = 100, apr = 0.0,
            monthlyPayment = 10, dueDay = 1, termMonthsLeft = 10, autopay = false, dueDate = today,
        )
        val recurring = RecurringExpense(
            id = 1, name = "Conta", category = "Casa", amount = 100, frequency = Frequency.MONTHLY,
            nextDueDate = today, active = true,
        )

        assertEquals(!CARD_MANAGEMENT_ENABLED, isCardManagementBlocked(card))
        assertFalse(isCardManagementBlocked(loan))
        assertFalse(isCardManagementBlocked(recurring))
    }
}
