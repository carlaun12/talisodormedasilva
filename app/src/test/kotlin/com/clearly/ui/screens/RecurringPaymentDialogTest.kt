package com.clearly.ui.screens

import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.PaymentMethod
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.ui.components.fullLabel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringPaymentDialogTest {
    private val today = LocalDate.of(2026, 12, 16)
    private val card = CreditCard(7, "Visa Sapphire", "Visa", "4820", 0, 100_000, 0, today.plusDays(10), 0.0)
    private val fixed = RecurringExpense(1, "Internet", "Serviços", 6_500, Frequency.MONTHLY,
        today.plusDays(3), true)

    private fun validate(
        expense: RecurringExpense = fixed,
        amount: String = "",
        date: String = today.fullLabel(),
        method: PaymentMethod? = PaymentMethod.PIX,
        cardId: Long? = null,
        cards: List<CreditCard> = listOf(card),
    ) = validateRecurringPayment(expense, amount, date, method, cardId, cards, today)

    @Test
    fun fixedAmountIsUsedAndInputIsIgnored() {
        val result = validate(amount = "inválido")
        assertTrue(result.isValid)
        assertEquals(6_500L, result.amount)
        assertEquals(today, result.date)
        assertEquals(PaymentMethod.PIX, result.method)
        assertNull(result.cardId)
    }

    @Test
    fun variableAmountIsEditableAndValidated() {
        val variable = fixed.copy(amountMode = RecurringAmountMode.AUTOMATIC)
        val valid = validate(expense = variable, amount = "123,45")
        assertTrue(valid.isValid)
        assertEquals(12_345L, valid.amount)
        val zero = validate(expense = variable, amount = "0")
        assertTrue(zero.isValid)
        assertEquals(0L, zero.amount)
        val missing = validate(expense = variable, amount = "")
        assertFalse(missing.isValid)
        assertEquals("Informe um valor igual ou maior que zero.", missing.errors[PaymentField.AMOUNT])
    }

    @Test
    fun paymentDateMustBeValidAndNotFuture() {
        assertEquals("Informe uma data válida, como 15/01/2027.",
            validate(date = "99999999").errors[PaymentField.DATE])
        assertEquals("A data do pagamento não pode ser futura.",
            validate(date = "17122026").errors[PaymentField.DATE])
        assertTrue(validate(date = "16122026").isValid)
        assertTrue(validate(date = "15122026").isValid)
    }

    @Test
    fun paymentMethodIsRequired() {
        val result = validate(method = null)
        assertFalse(result.isValid)
        assertNotNull(result.errors[PaymentField.METHOD])
    }

    @Test
    fun creditCardRequiresACardFromThePortfolio() {
        val missing = validate(method = PaymentMethod.CREDIT_CARD)
        assertFalse(missing.isValid)
        assertEquals("Escolha o cartão usado no pagamento.", missing.errors[PaymentField.CARD])

        val unknown = validate(method = PaymentMethod.CREDIT_CARD, cardId = 99)
        assertEquals("Escolha o cartão usado no pagamento.", unknown.errors[PaymentField.CARD])

        val empty = validate(method = PaymentMethod.CREDIT_CARD, cards = emptyList())
        assertEquals("Nenhum cartão cadastrado no portfólio.", empty.errors[PaymentField.CARD])

        val valid = validate(method = PaymentMethod.CREDIT_CARD, cardId = card.id)
        assertTrue(valid.isValid)
        assertEquals(card.id, valid.cardId)
    }

    @Test
    fun otherMethodsDoNotLinkACard() {
        val result = validate(method = PaymentMethod.BOLETO, cardId = card.id)
        assertTrue(result.isValid)
        assertNull(result.cardId)
    }
}
