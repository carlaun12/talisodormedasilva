package com.clearly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BankTest {
    @Test
    fun normalizesBankTrimmingAndCollapsingSpacesWhilePreservingAccents() {
        assertEquals("Banco Ágil", normalizeBank("  Banco\t Ágil  \n"))
        assertEquals("Cooperativa São João", normalizeBank("Cooperativa   São   João"))
        assertEquals("", normalizeBank("   "))
    }

    @Test
    fun validatesRequiredBankAndMaximumLengthAfterNormalization() {
        assertEquals("Campo obrigatório", validateBank(""))
        assertEquals("Campo obrigatório", validateBank(" \t\n "))
        assertNull(validateBank("Banco Ágil"))

        val maximum = "a".repeat(80)
        assertNull(validateBank("  $maximum  "))
        assertEquals("Informe no máximo 80 caracteres.", validateBank("a".repeat(81)))
        assertEquals("Informe no máximo 80 caracteres.",
            validateBank("a".repeat(40) + "    " + "b".repeat(40)))
    }
}
