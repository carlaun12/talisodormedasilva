package com.clearly.ui.screens

import com.clearly.domain.CreditCard
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.LedgerKind
import com.clearly.domain.LedgerMethod
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerEntryDialogValidationTest {
    private val accounts = listOf(
        LedgerAccount("Conta corrente"),
        LedgerAccount("Carteira"),
    )

    private val card = CreditCard(
        id = 7,
        name = "Cartão teste",
        network = "Visa",
        last4 = "1234",
        balance = 0,
        limit = 100_000,
        minPayment = 0,
        dueDate = LocalDate.of(2027, 1, 10),
        apr = 0.0,
        bank = "Banco Teste",
        closingDay = 5,
    )

    @Test
    fun transferUsesAutomaticCategoryAndMethodWithoutRequiringManualFields() {
        val validation = validateLedgerEntry(
            original = null,
            descriptionInput = "  Reserva  ",
            amountInput = "1.000,00",
            dateInput = "15/01/2027",
            kind = LedgerKind.TRANSFER,
            categoryInput = "",
            method = null,
            cardId = card.id,
            installmentsInput = "3",
            noteInput = "  mensal  ",
            cards = listOf(card),
            accountInput = "Conta corrente",
            destinationInput = "Carteira",
            settledInput = false,
            accounts = accounts,
            requireAccount = true,
        )

        assertTrue(validation.isValid)
        assertTrue(validation.errors.isEmpty())
        val entry = validation.entry!!
        assertEquals("Transferência", entry.category)
        assertEquals(LedgerMethod.BANK_TRANSFER, entry.method)
        assertEquals("Reserva", entry.description)
        assertEquals(100_000L, entry.amount)
        assertEquals(LocalDate.of(2027, 1, 15), entry.date)
        assertEquals("Conta corrente", entry.account)
        assertEquals("Carteira", entry.destination)
        assertEquals("mensal", entry.note)
        assertNull(entry.cardId)
        assertEquals(1, entry.installments)
        assertFalse(entry.settled)

        val staleFormState = validateLedgerEntry(
            original = null,
            descriptionInput = "Reserva",
            amountInput = "500,00",
            dateInput = "15/01/2027",
            kind = LedgerKind.TRANSFER,
            categoryInput = "Lazer",
            method = LedgerMethod.CREDIT,
            cardId = card.id,
            installmentsInput = "2",
            noteInput = "",
            cards = listOf(card),
            accountInput = "Conta corrente",
            destinationInput = "Carteira",
            accounts = accounts,
            requireAccount = true,
        )

        assertTrue(staleFormState.isValid)
        assertEquals("Transferência", staleFormState.entry!!.category)
        assertEquals(LedgerMethod.BANK_TRANSFER, staleFormState.entry!!.method)
        assertNull(staleFormState.entry!!.cardId)
        assertEquals(1, staleFormState.entry!!.installments)
    }

    @Test
    fun transferErrorsStayOnSourceAndDestination() {
        val validation = validateLedgerEntry(
            original = null,
            descriptionInput = "Reserva",
            amountInput = "1.000,00",
            dateInput = "15/01/2027",
            kind = LedgerKind.TRANSFER,
            categoryInput = "",
            method = null,
            cardId = null,
            installmentsInput = "1",
            noteInput = "",
            cards = emptyList(),
            accountInput = "Conta corrente",
            destinationInput = "",
            accounts = accounts,
            requireAccount = true,
        )

        assertFalse(validation.isValid)
        assertNull(validation.entry)
        assertEquals(setOf(LedgerEntryField.DESTINATION), validation.errors.keys)
    }

    @Test
    fun creditExpenseBuildsInstallmentsAndPreview() {
        val validation = validateLedgerEntry(
            original = null,
            descriptionInput = "Compra parcelada",
            amountInput = "100,00",
            dateInput = "05/01/2027",
            kind = LedgerKind.EXPENSE,
            categoryInput = "Compras",
            method = LedgerMethod.CREDIT,
            cardId = card.id,
            installmentsInput = "3",
            noteInput = "",
            cards = listOf(card),
            accountInput = "Conta corrente",
            settledInput = false,
            accounts = accounts,
            requireAccount = true,
        )

        assertTrue(validation.isValid)
        val entry = validation.entry!!
        assertEquals(LedgerKind.EXPENSE, entry.kind)
        assertEquals(LedgerMethod.CREDIT, entry.method)
        assertEquals(card.id, entry.cardId)
        assertEquals(3, entry.installments)
        assertEquals(10_000L, entry.amount)
        assertTrue(entry.settled)
        val preview = validation.preview!!
        assertEquals(LocalDate.of(2027, 2, 10), preview.firstDueDate)
        assertEquals(LocalDate.of(2027, 4, 10), preview.lastDueDate)
        assertEquals(3, preview.installments)
        assertEquals(3_333L, preview.regularAmount)
        assertEquals(3_334L, preview.lastAmount)

        val creditOnIncome = validateLedgerEntry(
            original = null,
            descriptionInput = "Receita indevida",
            amountInput = "100,00",
            dateInput = "05/01/2027",
            kind = LedgerKind.INCOME,
            categoryInput = "Salário",
            method = LedgerMethod.CREDIT,
            cardId = card.id,
            installmentsInput = "1",
            noteInput = "",
            cards = listOf(card),
            accountInput = "Conta corrente",
            accounts = accounts,
            requireAccount = true,
        )

        assertFalse(creditOnIncome.isValid)
        assertTrue(LedgerEntryField.METHOD in creditOnIncome.errors)
    }

    @Test
    fun pendingEntryKeepsSettledFalse() {
        val validation = validateLedgerEntry(
            original = null,
            descriptionInput = "Mercado",
            amountInput = "120,50",
            dateInput = "10/01/2027",
            kind = LedgerKind.EXPENSE,
            categoryInput = "Alimentação",
            method = LedgerMethod.PIX,
            cardId = null,
            installmentsInput = "1",
            noteInput = "",
            cards = emptyList(),
            accountInput = "Conta corrente",
            settledInput = false,
            accounts = accounts,
            requireAccount = true,
        )

        assertTrue(validation.isValid)
        val entry = validation.entry!!
        assertEquals(12_050L, entry.amount)
        assertFalse(entry.settled)
    }

    @Test
    fun editingPreservesIdAndPendingState() {
        val original = LedgerEntry(
            id = 42,
            description = "Salário antigo",
            amount = 500_000,
            date = LocalDate.of(2027, 1, 5),
            kind = LedgerKind.INCOME,
            category = "Salário",
            method = LedgerMethod.PIX,
            account = "Conta corrente",
            settled = false,
            note = "antigo",
        )

        val validation = validateLedgerEntry(
            original = original,
            descriptionInput = "  Salário novo  ",
            amountInput = "250,50",
            dateInput = "20/02/2027",
            kind = LedgerKind.INCOME,
            categoryInput = "Salário",
            method = LedgerMethod.PIX,
            cardId = null,
            installmentsInput = "1",
            noteInput = "  revisado  ",
            cards = emptyList(),
            accountInput = "Conta corrente",
            accounts = accounts,
            requireAccount = true,
        )

        assertTrue(validation.isValid)
        val entry = validation.entry!!
        assertEquals(42L, entry.id)
        assertEquals("Salário novo", entry.description)
        assertEquals(25_050L, entry.amount)
        assertEquals(LocalDate.of(2027, 2, 20), entry.date)
        assertEquals(LedgerKind.INCOME, entry.kind)
        assertEquals("Salário", entry.category)
        assertEquals(LedgerMethod.PIX, entry.method)
        assertNull(entry.destination)
        assertEquals("revisado", entry.note)
        assertFalse(entry.settled)
    }
}
