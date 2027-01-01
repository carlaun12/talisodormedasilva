package com.clearly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentMethodTest {
    @Test
    fun labelsAreBrazilianAndOnlyCreditCardRequiresACardLink() {
        assertEquals(listOf("Pix", "Boleto", "Débito automático", "Cartão de crédito"),
            PaymentMethod.entries.map { it.label })
        assertEquals(listOf(PaymentMethod.CREDIT_CARD), PaymentMethod.entries.filter { it.requiresCard })
        assertTrue(PaymentMethod.CREDIT_CARD.requiresCard)
        assertFalse(PaymentMethod.PIX.requiresCard)
    }
}
