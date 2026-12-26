package com.clearly.ui.screens

import androidx.compose.ui.text.AnnotatedString
import com.clearly.domain.CardInvoice
import com.clearly.domain.CreditCard
import com.clearly.domain.SourceType
import com.clearly.domain.validateBank
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddItemSheetTest {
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

    private val january = YearMonth.of(2027, 1)
    private val february = YearMonth.of(2027, 2)
    private val march = YearMonth.of(2027, 3)

    private val validCard = mapOf(
        Field.NAME.name to "Cartão principal",
        Field.BANK.name to "Itaú",
        Field.LAST4.name to "1234",
        Field.LIMIT.name to "1.000,00",
        Field.CLOSING_DAY.name to "20",
        Field.DUE_DAY.name to "10",
        Field.FIRST_INVOICE.name to "012027",
        Field.LAST_INVOICE.name to "032027",
        invoiceAmountKey(january) to "100,00",
        invoiceAmountKey(february) to "",
        invoiceAmountKey(march) to "250,50",
    )

    private fun validate(vararg overrides: Pair<Field, String>) = validateLoanForm(
        validLoan + overrides.associate { it.first.name to it.second },
    )

    private fun validateCard(vararg overrides: Pair<Field, String>) =
        validateCardForm(validCard + overrides.associate { it.first.name to it.second }, testToday)

    private fun validateCardValues(
        values: Map<String, String>,
        today: LocalDate = testToday,
        paidMonths: Set<YearMonth> = emptySet(),
    ) = validateCardForm(values, today, paidMonths)

    @Test
    fun loanFormHasExactlyTheSevenInstallmentFieldsInOrder() {
        assertEquals(
            listOf(
                "Nome do empréstimo",
                "Banco",
                "Valor recebido",
                "Valor da parcela",
                "Total de parcelas",
                "Parcelas pagas",
                "Primeiro vencimento",
            ),
            fields(SourceType.LOAN).map { fieldLabel(it, SourceType.LOAN) },
        )
    }

    @Test
    fun loanBankIsRequiredSecondFieldUpTo80CharactersAndTrimmed() {
        assertEquals(Field.BANK, fields(SourceType.LOAN)[1])
        assertEquals(validateBank(""), validate(Field.BANK to "").errors[Field.BANK])
        assertEquals(validateBank("   "), validate(Field.BANK to "   ").errors[Field.BANK])
        assertNull(validate(Field.BANK to "   ").loan)

        val tooLong = validate(Field.BANK to "a".repeat(81))
        assertEquals(validateBank("a".repeat(81)), tooLong.errors[Field.BANK])
        assertNull(tooLong.loan)

        val maximum = validate(Field.BANK to "a".repeat(80))
        assertTrue(maximum.errors.isEmpty())
        assertEquals("a".repeat(80), maximum.loan?.bank)

        val trimmed = validate(Field.BANK to "  Nubank  ")
        assertTrue(trimmed.errors.isEmpty())
        assertEquals("Nubank", trimmed.loan?.bank)
        assertEquals("Empréstimo pessoal", trimmed.loan?.name)
    }

    @Test
    fun loanNameIsRequiredUpTo80CharactersAndTrimmed() {
        assertEquals("Campo obrigatório", validate(Field.LOAN_NAME to "").errors[Field.LOAN_NAME])
        assertEquals("Campo obrigatório", validate(Field.LOAN_NAME to "   ").errors[Field.LOAN_NAME])
        assertNull(validate(Field.LOAN_NAME to "   ").loan)

        val tooLong = validate(Field.LOAN_NAME to "a".repeat(81))
        assertEquals("Informe no máximo 80 caracteres.", tooLong.errors[Field.LOAN_NAME])
        assertNull(tooLong.loan)

        val maximum = validate(Field.LOAN_NAME to "a".repeat(80))
        assertTrue(maximum.errors.isEmpty())
        assertEquals("a".repeat(80), maximum.loan?.name)

        val trimmed = validate(Field.LOAN_NAME to "  Meu carro  ")
        assertTrue(trimmed.errors.isEmpty())
        assertEquals("Meu carro", trimmed.loan?.name)
    }

    @Test
    fun cardFormHasTheNewFieldsWithBankSecond() {
        assertEquals(Field.BANK, fields(SourceType.CARD)[1])
        assertEquals(
            listOf(
                "Nome (opcional)",
                "Banco",
                "Quatro últimos dígitos",
                "Limite total",
                "Dia de fechamento",
                "Dia de vencimento",
                "Primeira fatura",
                "Última fatura",
            ),
            fields(SourceType.CARD).map { fieldLabel(it, SourceType.CARD) },
        )
        assertEquals("Nome", fieldLabel(Field.NAME, SourceType.RECURRING))
        assertEquals("Próximo vencimento", fieldLabel(Field.DUE, SourceType.RECURRING))
    }

    @Test
    fun cardNameIsOptionalAndGeneratedFromNormalizedBankAndLast4() {
        val blank = validateCard(Field.NAME to "")
        assertTrue(blank.errors.isEmpty())
        assertEquals("Itaú •••• 1234", blank.card?.name)

        val spaces = validateCard(
            Field.NAME to "   ",
            Field.BANK to "  Banco   Azul  ",
            Field.LAST4 to "0012",
        )
        assertTrue(spaces.errors.isEmpty())
        assertEquals("Banco Azul •••• 0012", spaces.card?.name)
        assertEquals("0012", spaces.card?.last4)

        val zeros = validateCard(Field.NAME to "", Field.LAST4 to "0000")
        assertTrue(zeros.errors.isEmpty())
        assertEquals("0000", zeros.card?.last4)
        assertEquals("Itaú •••• 0000", zeros.card?.name)
    }

    @Test
    fun customCardNameIsTrimmedAndPreserved() {
        val trimmed = validateCard(Field.NAME to "  Meu cartão  ")
        assertTrue(trimmed.errors.isEmpty())
        assertEquals("Meu cartão", trimmed.card?.name)

        val tooLong = validateCard(Field.NAME to "a".repeat(81))
        assertEquals("Informe no máximo 80 caracteres.", tooLong.errors[Field.NAME])
        assertNull(tooLong.card)
    }

    @Test
    fun cardIdentifierDoesNotDuplicateAutomaticNameOrIdentifier() {
        val generated = validateCard(Field.NAME to "", Field.BANK to "Itaú", Field.LAST4 to "0012").card
        assertNotNull(generated)
        assertEquals("Itaú •••• 0012", generated?.name)
        assertEquals("Itaú •••• 0012", generated?.nameWithIdentifier())

        val custom = validateCard(Field.NAME to "Cartão principal").card
        assertNotNull(custom)
        assertEquals("Cartão principal •••• 1234", custom?.nameWithIdentifier())

        val customWithIdentifier = custom?.copy(name = "Meu cartão •••• 1234")
        assertEquals("Meu cartão •••• 1234", customWithIdentifier?.nameWithIdentifier())
    }

    @Test
    fun cardLimitMustBePositiveAndInvoiceAmountsAcceptZeroOrBlank() {
        val zeroLimit = validateCard(Field.LIMIT to "0")
        assertEquals("Informe um valor positivo com até duas casas decimais.", zeroLimit.errors[Field.LIMIT])
        assertNull(zeroLimit.card)

        val valid = validateCard()
        assertTrue(valid.errors.isEmpty())
        assertEquals(100_000L, valid.card?.limit)

        val zeroed = validateCardValues(
            validCard + mapOf(
                invoiceAmountKey(january) to "",
                invoiceAmountKey(february) to "0",
                invoiceAmountKey(march) to "0,00",
            ),
        )
        assertTrue(zeroed.errors.isEmpty())
        assertNotNull(zeroed.card)
        assertEquals(0L, zeroed.card?.balance)
        assertTrue(zeroed.card?.invoices?.isEmpty() == true)

        val negative = validateCardValues(validCard + (invoiceAmountKey(march) to "-0,01"))
        assertNull(negative.card)
        assertEquals(
            "Informe um valor igual ou maior que zero, com até duas casas decimais.",
            negative.invoice?.monthErrors?.get(march),
        )

        val invalidCents = validateCardValues(validCard + (invoiceAmountKey(january) to "10,001"))
        assertNull(invalidCents.card)
        assertEquals(
            "Informe um valor igual ou maior que zero, com até duas casas decimais.",
            invalidCents.invoice?.monthErrors?.get(january),
        )
    }

    @Test
    fun cardLast4DaysAndInvoiceMonthsAreValidated() {
        val expectedLast4 = "Informe exatamente quatro dígitos."
        assertEquals(expectedLast4, validateCard(Field.LAST4 to "123").errors[Field.LAST4])
        assertEquals(expectedLast4, validateCard(Field.LAST4 to "12a4").errors[Field.LAST4])
        assertEquals(expectedLast4, validateCard(Field.LAST4 to "12345").errors[Field.LAST4])

        assertEquals("Campo obrigatório", validateCard(Field.CLOSING_DAY to "").errors[Field.CLOSING_DAY])
        assertEquals(
            "Informe um dia entre 1 e 31.",
            validateCard(Field.CLOSING_DAY to "0").errors[Field.CLOSING_DAY],
        )
        assertEquals(
            "Informe um dia entre 1 e 31.",
            validateCard(Field.CLOSING_DAY to "32").errors[Field.CLOSING_DAY],
        )
        assertEquals(
            "Informe um dia entre 1 e 31.",
            validateCard(Field.DUE_DAY to "32").errors[Field.DUE_DAY],
        )
        assertTrue(validateCard(Field.CLOSING_DAY to "1", Field.DUE_DAY to "31").errors.isEmpty())

        assertEquals("Campo obrigatório", validateCard(Field.FIRST_INVOICE to "").errors[Field.FIRST_INVOICE])
        assertEquals(
            "Informe um mês válido no formato MM/AAAA.",
            validateCard(Field.FIRST_INVOICE to "13/2027").errors[Field.FIRST_INVOICE],
        )
        assertEquals(
            "Informe um mês válido no formato MM/AAAA.",
            validateCard(Field.LAST_INVOICE to "00/2027").errors[Field.LAST_INVOICE],
        )
    }

    @Test
    fun optionalCardNameStillRejectsInvalidBank() {
        val blankBank = validateCard(Field.NAME to "", Field.BANK to "")
        assertEquals(validateBank(""), blankBank.errors[Field.BANK])
        assertNull(blankBank.errors[Field.NAME])
        assertNull(blankBank.card)
    }

    @Test
    fun cardBankIsRequiredUpTo80CharactersAndTrimmed() {
        assertEquals(validateBank(""), validateCard(Field.BANK to "").errors[Field.BANK])
        assertEquals(validateBank("   "), validateCard(Field.BANK to "   ").errors[Field.BANK])
        assertNull(validateCard(Field.BANK to "").card)

        val tooLong = validateCard(Field.BANK to "a".repeat(81))
        assertEquals(validateBank("a".repeat(81)), tooLong.errors[Field.BANK])
        assertNull(tooLong.card)

        val maximum = validateCard(Field.BANK to "a".repeat(80))
        assertTrue(maximum.errors.isEmpty())
        assertEquals("a".repeat(80), maximum.card?.bank)

        val trimmed = validateCard(Field.BANK to "  Itaú  ")
        assertTrue(trimmed.errors.isEmpty())
        assertEquals("Itaú", trimmed.card?.bank)
        assertEquals("Cartão principal", trimmed.card?.name)
    }

    @Test
    fun newCardUsesInvoicesToDeriveBalanceMinimumDueDateAndAmountDue() {
        val card = validateCard().card
        assertNotNull(card)
        assertEquals(35_050L, card?.balance)
        assertEquals(10_000L, card?.minPayment)
        assertEquals(10_000L, card?.amountDue)
        assertEquals(20, card?.closingDay)
        assertEquals(10, card?.dueDay)
        assertEquals(LocalDate.of(2027, 1, 10), card?.dueDate)
        assertEquals(
            listOf(
                CardInvoice(january, 10_000L),
                CardInvoice(march, 25_050L),
            ),
            card?.invoices,
        )
        assertEquals("", card?.network)
        assertEquals(0.0, card?.apr ?: 1.0, 0.0)
    }

    @Test
    fun invoiceMonthParserAndMaskHandleMaskedAndNumericInputs() {
        assertEquals(january, parseInvoiceMonth("01/2027"))
        assertEquals(YearMonth.of(2027, 12), parseInvoiceMonth("122027"))
        assertNull(parseInvoiceMonth("13/2027"))
        assertNull(parseInvoiceMonth("00/2027"))
        assertNull(parseInvoiceMonth("1/2027"))
        assertNull(parseInvoiceMonth("01/1899"))
        assertNull(parseInvoiceMonth("01/20270"))

        val transformed = InvoiceMonthMask.filter(AnnotatedString("012027"))
        assertEquals("01/2027", transformed.text.text)
        for (offset in 0..6) {
            assertEquals(
                offset,
                transformed.offsetMapping.transformedToOriginal(
                    transformed.offsetMapping.originalToTransformed(offset),
                ),
            )
        }
        assertEquals("01", InvoiceMonthMask.filter(AnnotatedString("01")).text.text)
    }

    @Test
    fun invoiceRangeIncludesEndpointsAndRejectsInvertedOrExcessiveLength() {
        assertEquals(
            listOf(january, february, march),
            invoiceMonthsInRange(january, march),
        )
        val maximum = invoiceMonthsInRange(january, YearMonth.of(2036, 12))
        assertEquals(120, maximum?.size)
        assertNull(invoiceMonthsInRange(january, YearMonth.of(2037, 1)))
        assertNull(invoiceMonthsInRange(march, january))

        assertEquals(
            "A última fatura não pode ser anterior à primeira.",
            validateCard(Field.LAST_INVOICE to "122026").errors[Field.LAST_INVOICE],
        )
        assertEquals(
            "O intervalo de faturas deve ter no máximo 120 meses.",
            validateCard(Field.LAST_INVOICE to "012037").errors[Field.LAST_INVOICE],
        )
        assertTrue(validateCard(Field.LAST_INVOICE to "122036").errors.isEmpty())
    }

    @Test
    fun invoiceTotalTreatsBlankAsZeroAndAvoidsOverflow() {
        val validation = validateCard()
        assertEquals(35_050L, validation.invoice?.total)
        assertEquals(35_050L, validation.card?.balance)
        assertEquals(0L, safeInvoiceTotal(emptyList()))
        assertEquals(35_050L, safeInvoiceTotal(listOf(10_000L, 0L, 25_050L)))
        assertNull(safeInvoiceTotal(listOf(Long.MAX_VALUE, 1L)))
        assertNull(safeInvoiceTotal(listOf(Long.MAX_VALUE, Long.MAX_VALUE)))

        val blank = validateCardValues(
            validCard + mapOf(
                invoiceAmountKey(january) to "",
                invoiceAmountKey(february) to "",
                invoiceAmountKey(march) to "   ",
            ),
        )
        assertEquals(0L, blank.invoice?.total)
        assertTrue(blank.errors.isEmpty())
        assertNotNull(blank.card)
        assertEquals(0L, blank.card?.balance)
    }

    @Test
    fun firstSuggestionUsesNextDueDateInclusiveTodayAndAllowsEarlierUnpaid() {
        assertEquals(january, suggestedFirstInvoiceMonth(LocalDate.of(2027, 1, 10), 10))
        assertEquals(february, suggestedFirstInvoiceMonth(LocalDate.of(2027, 1, 11), 10))
        assertEquals(
            march,
            suggestedFirstInvoiceMonth(
                LocalDate.of(2027, 1, 10),
                10,
                setOf(january, february),
            ),
        )

        val earlier = validateCardValues(validCard + (Field.FIRST_INVOICE.name to "112026"))
        assertTrue(earlier.errors.isEmpty())
        assertNotNull(earlier.card)
        assertEquals(YearMonth.of(2026, 11), earlier.invoice?.months?.first())
        assertEquals(YearMonth.of(2027, 3), earlier.invoice?.months?.last())
    }

    @Test
    fun emptyLastInvoiceIncludesTodaysPurchaseMonthWhenLaterThanFirst() {
        val today = LocalDate.of(2027, 1, 25)
        val withoutLast = validCard.filterKeys { it != Field.LAST_INVOICE.name }
        val result = validateCardForm(withoutLast, today)
        assertTrue(result.errors.isEmpty())
        assertEquals(march, result.invoice?.purchaseMonth)
        assertEquals(march, result.invoice?.lastMonth)
        assertEquals(listOf(january, february, march), result.invoice?.months)
        assertEquals(march, result.invoice?.months?.last())

        val laterFirst = validCard
            .filterKeys {
                it != Field.LAST_INVOICE.name &&
                    it != invoiceAmountKey(january) &&
                    it != invoiceAmountKey(march)
            }
            .plus(Field.FIRST_INVOICE.name to "042027")
            .plus(invoiceAmountKey(YearMonth.of(2027, 4)) to "50,00")
        val later = validateCardForm(laterFirst, today)
        assertTrue(later.errors.isEmpty())
        assertEquals(YearMonth.of(2027, 4), later.invoice?.lastMonth)
        assertEquals(listOf(YearMonth.of(2027, 4)), later.invoice?.months)
    }

    @Test
    fun reducingPeriodRequiresZeroingPositiveInvoicesFirst() {
        val reduced = validateCard(Field.LAST_INVOICE to "022027")
        assertNull(reduced.card)
        assertEquals(
            "Zere a fatura de 03/2027 antes de reduzir o período.",
            reduced.errors[Field.LAST_INVOICE],
        )
        assertTrue(reduced.invoice?.outsidePositiveMonths?.contains(march) == true)

        val zeroed = validateCardValues(
            validCard +
                (Field.LAST_INVOICE.name to "022027") +
                (invoiceAmountKey(march) to "0"),
        )
        assertTrue(zeroed.errors.isEmpty())
        assertNotNull(zeroed.card)
        assertEquals(listOf(january), zeroed.card?.invoices?.map { it.month })
    }

    @Test
    fun paidInvoiceMonthsCannotBeReopened() {
        val paid = setOf(january)
        val reopened = validateCardForm(validCard, testToday, paid)
        assertNull(reopened.card)
        assertEquals(
            "Esta fatura já foi paga e não pode ser reaberta.",
            reopened.invoice?.monthErrors?.get(january),
        )

        val zeroed = validateCardForm(
            validCard + (invoiceAmountKey(january) to ""),
            testToday,
            paid,
        )
        assertTrue(zeroed.errors.isEmpty())
        assertEquals(emptyMap<YearMonth, String>(), zeroed.invoice?.monthErrors)
        assertNotNull(zeroed.card)
        assertEquals(listOf(march), zeroed.card?.invoices?.map { it.month })
    }

    @Test
    fun legacyCardEditorPrefillsBalanceAtOriginalDueMonth() {
        val legacy = CreditCard(
            id = 1,
            name = "Cartão legado",
            network = "",
            last4 = "1234",
            balance = 20_000,
            limit = 100_000,
            minPayment = 2_000,
            dueDate = LocalDate.of(2027, 8, 10),
            apr = 0.0,
            dueDay = 10,
            bank = "Itaú",
        )
        val initial = initialCardInvoiceForm(legacy)
        assertEquals("", initial.closingDay)
        assertEquals("10", initial.dueDay)
        assertEquals("082027", initial.firstInvoice)
        assertEquals("082027", initial.lastInvoice)
        assertEquals("200,00", initial.amountValues[invoiceAmountKey(YearMonth.of(2027, 8))])
        assertFalse(initial.firstAuto)
    }

    @Test
    fun zeroedCardEditorKeepsConfiguredDaysWithEmptyValuesAndAutoFirst() {
        val zeroed = CreditCard(
            id = 2,
            name = "Cartão zerado",
            network = "",
            last4 = "4321",
            balance = 0,
            limit = 100_000,
            minPayment = 0,
            dueDate = LocalDate.of(2027, 3, 10),
            apr = 0.0,
            dueDay = 10,
            closingDay = 20,
            bank = "Itaú",
        )
        val initial = initialCardInvoiceForm(zeroed)
        assertEquals("20", initial.closingDay)
        assertEquals("10", initial.dueDay)
        assertEquals("", initial.firstInvoice)
        assertEquals("", initial.lastInvoice)
        assertTrue(initial.amountValues.isEmpty())
        assertTrue(initial.firstAuto)
    }

    @Test
    fun existingCardEditorPrefillsPendingInvoicesAndDays() {
        val card = CreditCard(
            id = 3,
            name = "Cartão principal",
            network = "",
            last4 = "1234",
            balance = 35_050,
            limit = 100_000,
            minPayment = 10_000,
            dueDate = LocalDate.of(2027, 1, 10),
            apr = 0.0,
            dueDay = 10,
            closingDay = 20,
            bank = "Itaú",
            invoices = listOf(
                CardInvoice(january, 10_000),
                CardInvoice(march, 25_050),
            ),
        )
        val initial = initialCardInvoiceForm(card)
        assertEquals("20", initial.closingDay)
        assertEquals("10", initial.dueDay)
        assertEquals("012027", initial.firstInvoice)
        assertEquals("032027", initial.lastInvoice)
        assertEquals("100,00", initial.amountValues[invoiceAmountKey(january)])
        assertEquals("250,50", initial.amountValues[invoiceAmountKey(march)])
        assertFalse(initial.firstAuto)
    }

    @Test
    fun recurringFormKeepsItsFieldsWithoutBank() {
        assertEquals(
            listOf("Nome", "Categoria", "Valor", "Próximo vencimento"),
            fields(SourceType.RECURRING).map { fieldLabel(it, SourceType.RECURRING) },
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
        assertEquals(
            "Informe a quantidade de parcelas pagas (de 0 a 12).",
            validate(Field.PAID to "-1").errors[Field.PAID],
        )
        assertEquals(
            "Informe a quantidade de parcelas pagas (de 0 a 12).",
            validate(Field.PAID to "13").errors[Field.PAID],
        )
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
