package com.clearly.ui.screens

import com.clearly.domain.SourceType
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddItemFlowTest {
    private val testToday = LocalDate.of(2027, 1, 15)

    private val validLoan = mapOf(
        Field.LOAN_NAME.name to "Empréstimo pessoal",
        Field.BANK.name to "Nubank",
        Field.RECEIVED.name to "1.234,56",
        Field.PAYMENT.name to "123,45",
        Field.TOTAL.name to "12",
        Field.PAID.name to "3",
        Field.FIRST_DUE.name to "15/01/2020",
    )

    private val validCard = mapOf(
        Field.NAME.name to "Cartão principal",
        Field.BANK.name to "Itaú",
        Field.LAST4.name to "1234",
        Field.LIMIT.name to "1.000,00",
        Field.CLOSING_DAY.name to "20",
        Field.DUE_DAY.name to "10",
        Field.FIRST_INVOICE.name to "012027",
        Field.LAST_INVOICE.name to "032027",
        invoiceAmountKey(YearMonth.of(2027, 1)) to "100,00",
        invoiceAmountKey(YearMonth.of(2027, 3)) to "250,50",
    )

    @Test
    fun eachTypeHasThreeOrderedStepsMatchingOriginalFields() {
        assertEquals(listOf(0, 1, 2), (0 until AddItemStepCount).toList())
        assertEquals(
            listOf(
                listOf(Field.LOAN_NAME, Field.BANK),
                listOf(Field.RECEIVED, Field.PAYMENT),
                listOf(Field.TOTAL, Field.PAID, Field.FIRST_DUE),
            ),
            (0 until AddItemStepCount).map { fieldsForStep(SourceType.LOAN, it) },
        )
        assertEquals(
            listOf(
                listOf(Field.NAME, Field.BANK, Field.LAST4),
                listOf(Field.LIMIT, Field.CLOSING_DAY, Field.DUE_DAY),
                listOf(Field.FIRST_INVOICE, Field.LAST_INVOICE),
            ),
            (0 until AddItemStepCount).map { fieldsForStep(SourceType.CARD, it) },
        )
        assertEquals(
            listOf(
                listOf(Field.NAME, Field.CATEGORY),
                listOf(Field.AMOUNT),
                listOf(Field.DUE),
            ),
            (0 until AddItemStepCount).map { fieldsForStep(SourceType.RECURRING, it) },
        )
        SourceType.entries.forEach { type ->
            assertEquals(
                fields(type),
                (0 until AddItemStepCount).flatMap { fieldsForStep(type, it) },
            )
        }
    }

    @Test
    fun validationErrorsAreFilteredToTheCurrentStep() {
        val loanErrors = validateLoanForm(emptyMap()).errors
        assertEquals(
            setOf(Field.LOAN_NAME, Field.BANK),
            errorsForStep(SourceType.LOAN, 0, loanErrors).keys,
        )
        assertEquals(
            setOf(Field.RECEIVED, Field.PAYMENT),
            errorsForStep(SourceType.LOAN, 1, loanErrors).keys,
        )
        assertEquals(
            setOf(Field.TOTAL, Field.PAID, Field.FIRST_DUE),
            errorsForStep(SourceType.LOAN, 2, loanErrors).keys,
        )

        val cardErrors = validateCardForm(emptyMap(), testToday).errors
        assertEquals(
            setOf(Field.BANK, Field.LAST4),
            errorsForStep(SourceType.CARD, 0, cardErrors).keys,
        )
        assertEquals(
            setOf(Field.LIMIT, Field.CLOSING_DAY, Field.DUE_DAY),
            errorsForStep(SourceType.CARD, 1, cardErrors).keys,
        )
        assertEquals(
            setOf(Field.FIRST_INVOICE),
            errorsForStep(SourceType.CARD, 2, cardErrors).keys,
        )
        assertTrue(errorsForStep(SourceType.LOAN, 0, emptyMap()).isEmpty())
    }

    @Test
    fun laterStepsDoNotBlockAdvancingFromTheCurrentStep() {
        val loanStepOne = validLoan - setOf(
            Field.RECEIVED.name,
            Field.PAYMENT.name,
            Field.TOTAL.name,
            Field.PAID.name,
            Field.FIRST_DUE.name,
        )
        val loanErrors = validateLoanForm(loanStepOne).errors
        assertTrue(loanErrors.containsKey(Field.RECEIVED))
        assertTrue(canAdvanceStep(SourceType.LOAN, 0, loanErrors))
        assertFalse(canAdvanceStep(SourceType.LOAN, 1, loanErrors))

        val invalidBank = validateLoanForm(loanStepOne + (Field.BANK.name to "")).errors
        assertFalse(canAdvanceStep(SourceType.LOAN, 0, invalidBank))

        val cardStepOne = mapOf(
            Field.BANK.name to "Itaú",
            Field.LAST4.name to "1234",
        )
        val cardErrors = validateCardForm(cardStepOne, testToday).errors
        assertTrue(cardErrors.containsKey(Field.LIMIT))
        assertTrue(cardErrors.containsKey(Field.FIRST_INVOICE))
        assertTrue(canAdvanceStep(SourceType.CARD, 0, cardErrors))
        assertFalse(canAdvanceStep(SourceType.CARD, 1, cardErrors))

        val cardStepTwo = cardStepOne + mapOf(
            Field.LIMIT.name to "1.000,00",
            Field.CLOSING_DAY.name to "20",
            Field.DUE_DAY.name to "10",
        )
        val cardStepTwoErrors = validateCardForm(cardStepTwo, testToday).errors
        assertTrue(canAdvanceStep(SourceType.CARD, 0, cardStepTwoErrors))
        assertTrue(canAdvanceStep(SourceType.CARD, 1, cardStepTwoErrors))
    }

    @Test
    fun neverSubmitsBeforeTheLastStepAndChecksCrossFieldErrorsAtTheEnd() {
        val validLoanErrors = validateLoanForm(validLoan).errors
        assertTrue(validLoanErrors.isEmpty())
        assertFalse(canSubmitStep(0, validLoanErrors, true))
        assertFalse(canSubmitStep(1, validLoanErrors, true))
        assertTrue(canSubmitStep(2, validLoanErrors, true))

        val crossLoan = validateLoanForm(validLoan + (Field.PAID.name to "13"))
        assertEquals(
            "Informe a quantidade de parcelas pagas (de 0 a 12).",
            crossLoan.errors[Field.PAID],
        )
        assertFalse(canSubmitStep(2, crossLoan.errors, true))
        assertEquals(2, firstStepWithErrors(SourceType.LOAN, crossLoan.errors))

        val validCardResult = validateCardForm(validCard, testToday)
        assertTrue(validCardResult.errors.isEmpty())
        assertTrue(validCardResult.invoice?.isValid == true)
        assertTrue(canSubmitStep(2, validCardResult.errors, true))

        val crossCard = validateCardForm(
            validCard + (Field.LAST_INVOICE.name to "122026"),
            testToday,
        )
        assertNotNull(crossCard.errors[Field.LAST_INVOICE])
        assertFalse(canSubmitStep(2, crossCard.errors, true))
        assertEquals(2, firstStepWithErrors(SourceType.CARD, crossCard.errors))

        val badInvoice = validateCardForm(
            validCard + (invoiceAmountKey(YearMonth.of(2027, 1)) to "-0,01"),
            testToday,
        )
        assertTrue(badInvoice.errors.isEmpty())
        assertTrue(badInvoice.invoice?.isValid == false)
        assertFalse(canSubmitStep(2, badInvoice.errors, false))
    }

    @Test
    fun navigationClampsAndProgressTracksThreeSteps() {
        assertEquals(1, nextStep(0))
        assertEquals(2, nextStep(1))
        assertEquals(2, nextStep(2))
        assertEquals(0, previousStep(0))
        assertEquals(0, previousStep(1))
        assertEquals(1, previousStep(2))
        assertFalse(isLastStep(0))
        assertFalse(isLastStep(1))
        assertTrue(isLastStep(2))
        assertEquals("Etapa 1 de 3", stepProgressLabel(0))
        assertEquals("Etapa 2 de 3", stepProgressLabel(1))
        assertEquals("Etapa 3 de 3", stepProgressLabel(2))
        assertNull(firstStepWithErrors(SourceType.LOAN, emptyMap()))
        val errors = mapOf(
            Field.FIRST_DUE to "data inválida",
            Field.BANK to "Campo obrigatório",
        )
        assertEquals(0, firstStepWithErrors(SourceType.LOAN, errors))
    }

    @Test
    fun questionsLegendsAndActionsAdaptToTypeStepAndEditing() {
        assertEquals("Qual é o empréstimo?", stepQuestion(SourceType.LOAN, 0))
        assertEquals("Como são as parcelas?", stepQuestion(SourceType.LOAN, 2))
        assertEquals("Qual é o cartão?", stepQuestion(SourceType.CARD, 0))
        assertEquals("Limite e datas do cartão", stepQuestion(SourceType.CARD, 1))
        assertEquals("Qual é a despesa?", stepQuestion(SourceType.RECURRING, 0))
        assertEquals("A seguir: valores e parcelas", stepLegend(SourceType.LOAN, 0))
        assertEquals("A seguir: limite e vencimento", stepLegend(SourceType.CARD, 0))
        assertEquals("A seguir: valor e modo", stepLegend(SourceType.RECURRING, 0))
        assertEquals("A seguir: período e faturas", stepLegend(SourceType.CARD, 1))
        assertEquals(
            "Confira as parcelas antes de adicionar.",
            stepLegend(SourceType.LOAN, 2),
        )
        assertEquals(
            "Confira as parcelas antes de salvar.",
            stepLegend(SourceType.LOAN, 2, editing = true),
        )
        assertEquals("Adicionar empréstimo", finalActionLabel(SourceType.LOAN, false))
        assertEquals("Adicionar cartão", finalActionLabel(SourceType.CARD, false))
        assertEquals(
            "Adicionar despesa recorrente",
            finalActionLabel(SourceType.RECURRING, false),
        )
        SourceType.entries.forEach { type ->
            assertEquals("Salvar alterações", finalActionLabel(type, true))
        }
    }
}
