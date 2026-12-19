package com.clearly.ui.screens

import com.clearly.domain.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddItemSheetTest {
    private val validLoan = mapOf(
        Field.RECEIVED.name to "1.234,56",
        Field.PAYMENT.name to "123,45",
        Field.TOTAL.name to "12",
        Field.PAID.name to "3",
        Field.FIRST_DUE.name to "15/01/2020",
    )

    private fun validate(vararg overrides: Pair<Field, String>) = validateLoanForm(
        validLoan + overrides.associate { it.first.name to it.second },
    )

    @Test
    fun loanFormHasExactlyTheFiveInstallmentFieldsInOrder() {
        assertEquals(
            listOf(
                "Valor recebido (R$)",
                "Valor da parcela (R$)",
                "Quantidade total de parcelas",
                "Quantidade de parcelas pagas",
                "Data do primeiro vencimento",
            ),
            fields(SourceType.LOAN).map { it.title },
        )
    }

    @Test
    fun cardAndRecurringFormsKeepTheirFields() {
        assertEquals(
            listOf("Nome", "Bandeira do cartão", "Quatro últimos dígitos", "Saldo (R$)", "Limite (R$)",
                "Pagamento mínimo (R$)", "Juros anuais (%)", "Próximo vencimento (dd/mm/aaaa)"),
            fields(SourceType.CARD).map { it.title },
        )
        assertEquals(
            listOf("Nome", "Categoria", "Valor (R$)", "Próximo vencimento (dd/mm/aaaa)"),
            fields(SourceType.RECURRING).map { it.title },
        )
    }

    @Test
    fun validLoanAcceptsCentavosAndPastFirstDueDate() {
        val result = validate()
        assertTrue(result.errors.isEmpty())
        assertNotNull(result.loan)

        val minimums = validate(Field.TOTAL to "1", Field.PAID to "0")
        assertTrue(minimums.errors.isEmpty())
        assertNotNull(minimums.loan)

        val paidAll = validate(Field.TOTAL to "1200", Field.PAID to "1200")
        assertTrue(paidAll.errors.isEmpty())
        assertNotNull(paidAll.loan)
    }

    @Test
    fun receivedAndPaymentMustBePositiveWithUpToTwoDecimals() {
        val expected = "Informe um valor positivo com até duas casas decimais."
        val zeroReceived = validate(Field.RECEIVED to "0")
        assertEquals(expected, zeroReceived.errors[Field.RECEIVED])
        assertNull(zeroReceived.loan)

        val negativePayment = validate(Field.PAYMENT to "-0,01")
        assertEquals(expected, negativePayment.errors[Field.PAYMENT])
        assertNull(negativePayment.loan)

        val invalidCents = validate(Field.PAYMENT to "10,001")
        assertEquals(expected, invalidCents.errors[Field.PAYMENT])
        assertNull(invalidCents.loan)

        val blankReceived = validate(Field.RECEIVED to "")
        assertEquals(expected, blankReceived.errors[Field.RECEIVED])
    }

    @Test
    fun totalInstallmentsMustBeRequiredBetweenOneAnd1200() {
        val expected = "Informe a quantidade total de parcelas (de 1 a 1.200)."
        assertEquals("Campo obrigatório", validate(Field.TOTAL to "").errors[Field.TOTAL])
        assertEquals(expected, validate(Field.TOTAL to "0").errors[Field.TOTAL])
        assertEquals(expected, validate(Field.TOTAL to "1201").errors[Field.TOTAL])
        assertEquals(expected, validate(Field.TOTAL to "12,5").errors[Field.TOTAL])
        assertNull(validate(Field.TOTAL to "0", Field.PAID to "0").loan)
    }

    @Test
    fun paidInstallmentsIsRequiredFromZeroToTotal() {
        assertEquals("Campo obrigatório", validate(Field.PAID to "").errors[Field.PAID])
        assertEquals("Informe a quantidade de parcelas pagas (de 0 a 12).",
            validate(Field.PAID to "-1").errors[Field.PAID])
        assertEquals("Informe a quantidade de parcelas pagas (de 0 a 12).",
            validate(Field.PAID to "13").errors[Field.PAID])
        assertNull(validate(Field.PAID to "13").loan)
        assertTrue(validate(Field.PAID to "0").errors.isEmpty())
        assertTrue(validate(Field.PAID to "12").errors.isEmpty())
    }

    @Test
    fun firstDueDateMustBeValidAndMayBeInThePast() {
        val expected = "Informe uma data válida, como 15/01/2027."
        assertEquals(expected, validate(Field.FIRST_DUE to "31/02/2027").errors[Field.FIRST_DUE])
        assertEquals(expected, validate(Field.FIRST_DUE to "").errors[Field.FIRST_DUE])
        assertNull(validate(Field.FIRST_DUE to "31/02/2027").loan)
        assertTrue(validate(Field.FIRST_DUE to "29022020").errors.isEmpty())
    }
}
