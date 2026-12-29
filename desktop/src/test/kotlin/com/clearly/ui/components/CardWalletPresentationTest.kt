package com.clearly.ui.components

import com.clearly.domain.CreditCard
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardWalletPresentationTest {
    private fun card(
        id: Long,
        name: String = "Cartão $id",
        bank: String? = null,
        last4: String = "1234",
        balance: Long = 10_000,
        limit: Long = 100_000,
    ) = CreditCard(
        id = id,
        name = name,
        network = "Visa",
        last4 = last4,
        balance = balance,
        limit = limit,
        minPayment = 1_000,
        dueDate = LocalDate.of(2027, 6, 10),
        apr = 0.0,
        bank = bank,
    )

    @Test
    fun identifiesKnownBrandsByNameIgnoringCaseAccentsAndSpacing() {
        assertEquals(CardBrand.NUBANK, cardBrand("Nubank"))
        assertEquals(CardBrand.NUBANK, cardBrand("nu"))
        assertEquals(CardBrand.NUBANK, cardBrand("Nu Pagamentos"))
        assertEquals(CardBrand.MERCADO_PAGO, cardBrand("Mercado Pago"))
        assertEquals(CardBrand.MERCADO_PAGO, cardBrand("MercadoPago"))
        assertEquals(CardBrand.NEON, cardBrand("Neon"))
        assertEquals(CardBrand.NEON, cardBrand("Banco   Neon"))
        assertEquals(CardBrand.INTER, cardBrand("Inter"))
        assertEquals(CardBrand.INTER, cardBrand("Banco Inter"))
        assertEquals(CardBrand.ITAU, cardBrand("Itaú"))
        assertEquals(CardBrand.ITAU, cardBrand("Itau Unibanco"))
        assertEquals(CardBrand.BANCO_DO_BRASIL, cardBrand("Banco do Brasil"))
        assertEquals(CardBrand.BANCO_DO_BRASIL, cardBrand("BB"))
        assertEquals(CardBrand.SANTANDER, cardBrand("Santander"))
        assertEquals(CardBrand.C6, cardBrand("C6 Bank"))
        assertEquals(CardBrand.CAIXA, cardBrand("Caixa Econômica Federal"))
        assertEquals(CardBrand.BRADESCO, cardBrand("Bradesco"))
        assertEquals(CardBrand.OTHER, cardBrand("Banco Íris"))
        assertEquals(CardBrand.OTHER, cardBrand(null))
    }

    @Test
    fun fallbackPaletteIsDeterministicAndKnownBrandsKeepTheirOwnGradient() {
        val first = cardBrandPalette(CardBrand.OTHER, "Banco Desconhecido")
        val second = cardBrandPalette(CardBrand.OTHER, "  banco   desconhecido ")
        val another = cardBrandPalette(CardBrand.OTHER, "Cooperativa Horizonte")

        assertEquals(first, second)
        assertNotEquals(first.gradientStart, first.gradientEnd)
        assertNotEquals(first, another)

        val nubank = cardBrandPalette(CardBrand.NUBANK, "qualquer")
        val sameNubank = cardBrandPalette(CardBrand.NUBANK, "outro")
        assertEquals(nubank, sameNubank)
        assertNotEquals(nubank, first)
    }

    @Test
    fun preservesCustomCardNamesAndUsesBankForAutomaticNames() {
        val custom = card(id = 1, name = "Cartão de viagem", bank = "Nubank", last4 = "1234")
        val automatic = card(id = 2, name = "Itaú •••• 0012", bank = "Itaú", last4 = "0012")

        assertEquals("Cartão de viagem", cardFaceName(custom))
        assertEquals("Itaú", cardFaceName(automatic))
    }

    @Test
    fun resolvesSelectionByIdAcrossEditsReordersAndRemovals() {
        val first = card(1)
        val second = card(2)
        val third = card(3)

        assertEquals(1, selectedCardIndex(listOf(first, second, third), 2))
        assertEquals(1, selectedCardIndex(listOf(first, second.copy(name = "Editado"), third), 2))
        assertEquals(1, selectedCardIndex(listOf(third, second, first), 2))
        assertEquals(1, selectedCardIndex(listOf(first, third), 99, fallbackIndex = 50))
        assertEquals(0, selectedCardIndex(emptyList(), 2, fallbackIndex = 4))
    }

    @Test
    fun summarizesLimitAsExceededOrAvailableWithoutNegativeAmounts() {
        val available = cardLimitSummary(balance = 50_000, limit = 100_000)
        assertFalse(available.exceeded)
        assertEquals(0L, available.overLimit)
        assertEquals(50_000L, available.available)
        assertEquals("R$ 500,00 de R$ 1.000,00", cardLimitUsageText(available).replace('\u00A0', ' '))
        assertEquals("R$ 500,00 disponíveis", cardLimitStatusText(available).replace('\u00A0', ' '))

        val atLimit = cardLimitSummary(balance = 100_000, limit = 100_000)
        assertFalse(atLimit.exceeded)
        assertEquals(0L, atLimit.available)
        assertEquals("R$ 0,00 disponíveis", cardLimitStatusText(atLimit).replace('\u00A0', ' '))

        val exceeded = cardLimitSummary(balance = 120_000, limit = 100_000)
        assertTrue(exceeded.exceeded)
        assertEquals(20_000L, exceeded.overLimit)
        assertEquals(0L, exceeded.available)
        assertEquals("R$ 1.200,00 de R$ 1.000,00", cardLimitUsageText(exceeded).replace('\u00A0', ' '))
        assertEquals("R$ 200,00 acima do limite", cardLimitStatusText(exceeded).replace('\u00A0', ' '))
    }
}
