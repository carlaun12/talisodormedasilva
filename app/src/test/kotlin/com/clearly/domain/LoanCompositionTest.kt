package com.clearly.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoanCompositionTest {
    private fun loan(
        principal: Long,
        payment: Long,
        totalInstallments: Int?,
        remaining: Long = 0,
    ) = Loan(
        id = 1,
        name = "Teste",
        type = "Parcelado",
        principal = principal,
        remaining = remaining,
        apr = 0.0,
        monthlyPayment = payment,
        dueDay = 10,
        termMonthsLeft = totalInstallments ?: 0,
        autopay = false,
        dueDate = LocalDate.of(2027, 1, 10),
        totalInstallments = totalInstallments,
    )

    @Test
    fun calculatesCompositionFromTheFullContractInCents() {
        val loan = loan(principal = 70_000, payment = 42_719, totalInstallments = 2, remaining = 42_719)

        val composition = loanTotalComposition(loan)!!

        assertEquals(70_000L, composition.received)
        assertEquals(15_438L, composition.charges)
        assertEquals(82, composition.receivedPercent)
        assertEquals(18, composition.chargesPercent)
    }

    @Test
    fun hidesCompositionWithoutReliablePlanData() {
        assertNull(loanTotalComposition(loan(100_000, 10_000, null)))
        assertNull(loanTotalComposition(loan(0, 10_000, 2)))
        assertNull(loanTotalComposition(loan(100_000, 0, 2)))
        assertNull(loanTotalComposition(loan(100_000, 10_000, 0)))
        assertNull(loanTotalComposition(loan(-100_000, 10_000, 2)))
        assertNull(loanTotalComposition(loan(200_000, 10_000, 2)))
    }

    @Test
    fun protectsOverflowAndKeepsZeroChargesValid() {
        assertNull(loanTotalComposition(loan(100_000, Long.MAX_VALUE, 2)))

        val noCharges = loanTotalComposition(loan(20_000, 10_000, 2))!!
        assertEquals(20_000L, noCharges.received)
        assertEquals(0L, noCharges.charges)
        assertEquals(100, noCharges.receivedPercent)
        assertEquals(0, noCharges.chargesPercent)
    }

    @Test
    fun usesTheWholeContractEvenAfterSomeInstallmentsArePaid() {
        val loan = installmentLoan(
            received = 70_000,
            payment = 42_719,
            total = 2,
            paid = 1,
            firstDueDate = LocalDate.of(2027, 1, 10),
        )

        val composition = loanTotalComposition(loan)!!

        assertEquals(70_000L, composition.received)
        assertEquals(15_438L, composition.charges)
        assertEquals(82, composition.receivedPercent)
        assertEquals(18, composition.chargesPercent)
    }
}
