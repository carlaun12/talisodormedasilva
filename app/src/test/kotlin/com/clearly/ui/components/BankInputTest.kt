package com.clearly.ui.components

import com.clearly.domain.CreditCard
import com.clearly.domain.Loan
import com.clearly.domain.Portfolio
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BankInputTest {
    private val today = LocalDate.of(2027, 1, 10)
    private val loan = Loan(1, "Empréstimo", "Parcelado", 100_000, 80_000, 0.0, 10_000, 10, 8, false, today)
    private val card = CreditCard(1, "Cartão", "Visa", "1234", 10_000, 50_000, 1_000, today, 0.0)

    @Test
    fun suggestsUniqueTrimmedBanksFromLoansAndCardsWithoutNetwork() {
        val portfolio = Portfolio(
            loans = listOf(
                loan.copy(bank = "  Nubank  "),
                loan.copy(id = 2, bank = "nubank"),
            ),
            cards = listOf(
                card.copy(bank = "Itaú"),
                card.copy(id = 2, bank = " ITAÚ "),
                card.copy(id = 3, bank = null),
            ),
        )

        assertEquals(listOf("Nubank", "Itaú"), bankSuggestions(portfolio))
        assertFalse(bankSuggestions(portfolio).contains("Visa"))
        assertEquals(emptyList<String>(), bankSuggestions(null))
    }

    @Test
    fun labelsBankOrNotInformedFallback() {
        assertEquals("Nubank", bankLabel("  Nubank  "))
        assertEquals("Banco não informado", bankLabel(null))
        assertEquals("Banco não informado", bankLabel("   "))
    }

    @Test
    fun choosesLinkOrChangeActionFromCurrentBank() {
        assertEquals("Vincular banco", bankActionLabel(null))
        assertEquals("Vincular banco", bankActionLabel("   "))
        assertEquals("Alterar banco", bankActionLabel("Itaú"))
    }
}
