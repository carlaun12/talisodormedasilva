package com.clearly.ui.components

import com.clearly.domain.CreditCard
import com.clearly.domain.Payment
import com.clearly.domain.PaymentMethod
import com.clearly.domain.SourceType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrazilianFormatsTest {
    @Test
    fun displaysReaisWithBrazilianSeparators() {
        assertEquals("R\$ 1.234,56", money(123_456).replace('\u00a0', ' '))
        assertEquals("R\$ 1.234", compactMoney(123_400).replace('\u00a0', ' '))
        assertEquals("3,8%", aprLabel(3.8))
    }

    @Test
    fun parsesReaisWithoutLosingCentavos() {
        assertEquals(123_456L, parseBrlCents("R\$ 1.234,56"))
        assertEquals(123_456L, parseBrlCents("1234,56"))
        assertEquals(123_400L, parseBrlCents("1.234"))
        assertEquals(1_250L, parseBrlCents("12.50"))
        assertNull(parseBrlCents("1,234"))
        assertNull(parseBrlCents("1,234.56"))
        assertNull(parseBrlCents("-0,01"))
    }

    @Test
    fun usesDayMonthYearAndRejectsInvalidDates() {
        val leapDay = LocalDate.of(2028, 2, 29)
        assertEquals("29/02/2028", leapDay.fullLabel())
        assertEquals(leapDay, parseDateInput("29/02/2028"))
        assertEquals(leapDay, parseDateInput("29022028"))
        assertEquals(leapDay, parseDateInput("2028-02-29"))
        assertNull(parseDateInput("29/02/2027"))
        assertNull(parseDateInput("01/13/2028"))
        assertNull(parseDateInput("27381928"))
        assertNull(parseDateInput("2703"))
    }

    @Test
    fun describesPaymentMethodAndLinkedCardForHistory() {
        val date = LocalDate.of(2027, 1, 10)
        val card = CreditCard(7, "Visa Sapphire", "Visa", "4820", 0, 100_000, 0, date, 0.0)
        fun payment(method: PaymentMethod?, cardId: Long? = null) = Payment(
            sourceType = SourceType.RECURRING, sourceId = 1, amount = 2_500,
            date = date, dueDate = date, method = method, cardId = cardId,
        )

        assertEquals("Pix", payment(PaymentMethod.PIX).methodLabel(listOf(card)))
        assertEquals("Boleto", payment(PaymentMethod.BOLETO).methodLabel(emptyList()))
        assertEquals("Débito automático", payment(PaymentMethod.AUTO_DEBIT).methodLabel(emptyList()))
        assertEquals("Cartão de crédito · Visa Sapphire •••• 4820",
            payment(PaymentMethod.CREDIT_CARD, card.id).methodLabel(listOf(card)))
        val automaticCard = card.copy(id = 8, name = "Itaú •••• 0012", last4 = "0012", bank = "Itaú")
        assertEquals("Cartão de crédito · Itaú •••• 0012",
            payment(PaymentMethod.CREDIT_CARD, automaticCard.id).methodLabel(listOf(automaticCard)))
        assertEquals("Cartão de crédito", payment(PaymentMethod.CREDIT_CARD, card.id).methodLabel(emptyList()))
        assertEquals("Cartão de crédito", payment(PaymentMethod.CREDIT_CARD, 99).methodLabel(listOf(card)))
        assertNull(payment(null).methodLabel(listOf(card)))
    }
}
