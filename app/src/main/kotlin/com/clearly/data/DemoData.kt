package com.clearly.data

import com.clearly.domain.CreditCard
import com.clearly.domain.Frequency
import com.clearly.domain.Loan
import com.clearly.domain.Payment
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.domain.onDay
import java.time.LocalDate
import java.time.YearMonth

internal fun demoPortfolio(today: LocalDate): Portfolio {
    val month = YearMonth.from(today)
    fun due(day: Int) = month.onDay(day).let { if (it < today) month.plusMonths(1).onDay(day) else it }

    return Portfolio(
        loans = listOf(
            Loan(1, "Financiamento imobiliário", "Imobiliário", 6_257_576, 4_130_000, 3.8, 142_000, 1, 31, true,
                month.plusMonths(1).atDay(1), bank = "Banco Lírio"),
            Loan(2, "Financiamento de veículo", "Veículo", 1_460_000, 510_000, 5.2, 38_600, 10, 14, false,
                due(10), bank = "Cooperativa Horizonte"),
            Loan(3, "Financiamento estudantil", "Educação", 1_640_000, 1_125_000, 4.8, 21_200, 23, 60, false,
                due(23), bank = "Banco Aurora"),
        ),
        cards = listOf(
            CreditCard(1, "Visa Sapphire", "Visa", "4820", 182_000, 650_000, 4_500, due(12), 20.0,
                bank = "Banco Íris"),
            CreditCard(2, "Mastercard Cash", "Mastercard", "9034", 394_000, 500_000, 9_800, due(18), 24.0,
                bank = "Banco Solaris"),
        ),
        recurring = listOf(
            RecurringExpense(1, "Streaming", "Entretenimento", 2_499, Frequency.MONTHLY, today.plusDays(3), true),
            RecurringExpense(2, "Internet", "Serviços", 6_500, Frequency.MONTHLY, today.plusDays(4), true),
            RecurringExpense(3, "Academia", "Bem-estar", 3_900, Frequency.MONTHLY, today.plusDays(6), true),
        ),
        payments = listOf(Payment(
            id = 1, sourceType = SourceType.LOAN, sourceId = 1, amount = 142_000,
            date = month.atDay(1), dueDate = month.atDay(1), principalPaid = 124_000,
        )),
    )
}
