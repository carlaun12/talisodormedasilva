package com.clearly.ui.components

import com.clearly.domain.AmountStatus
import com.clearly.domain.Frequency
import com.clearly.domain.Payment
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringPresentationTest {
    private fun expense(
        id: Long,
        name: String,
        category: String,
        amount: Long,
        dueDate: LocalDate,
        active: Boolean = true,
        amountMode: RecurringAmountMode = RecurringAmountMode.FIXED,
        confirmedAmount: Long? = null,
        frequency: Frequency = Frequency.MONTHLY,
    ) = RecurringExpense(
        id = id,
        name = name,
        category = category,
        amount = amount,
        frequency = frequency,
        nextDueDate = dueDate,
        active = active,
        amountMode = amountMode,
        confirmedAmount = confirmedAmount,
    )

    @Test
    fun groupsByRealCategoryNormalizingEquivalentGenericAndPreviewNames() {
        val expenses = listOf(
            expense(1, "Internet", "Casa", 10_000, LocalDate.of(2027, 1, 10)),
            expense(2, "Água", "Outros", 8_000, LocalDate.of(2027, 1, 11)),
            expense(3, "Chácara", "", 5_000, LocalDate.of(2027, 1, 12)),
            expense(4, "ChatGPT OpenAI", "Outros", 2_000, LocalDate.of(2027, 1, 13)),
            expense(5, "YouTube Premium", "Assinaturas", 3_000, LocalDate.of(2027, 1, 14)),
            expense(6, "Meli+", "Geral", 4_000, LocalDate.of(2027, 1, 15)),
            expense(7, "Psicólogo", "Saúde", 30_000, LocalDate.of(2027, 1, 16)),
            expense(8, "Curso", "Minha   Categoria", 12_000, LocalDate.of(2027, 1, 17)),
            expense(9, "Luz", "Casa e Serviços", 6_000, LocalDate.of(2027, 1, 18)),
        )

        val overview = buildRecurringOverview(expenses, emptyList())

        assertEquals(
            listOf(RecurringHouseGroup, RecurringSubscriptionsGroup, "Saúde", "Minha Categoria"),
            overview.groups.map { it.title },
        )
        assertEquals(
            listOf("Internet", "Água", "Chácara", "Luz"),
            overview.groups.first().items.map { it.expense.name },
        )
        assertEquals(
            listOf("ChatGPT OpenAI", "YouTube Premium", "Meli+"),
            overview.groups[1].items.map { it.expense.name },
        )
        assertEquals("Saúde", overview.groups[2].items.single().expense.category)
        assertEquals("Minha   Categoria", overview.groups[3].items.single().expense.category)
    }

    @Test
    fun recognizesKnownNamesEvenWhenCategoryIsGenericServices() {
        val expenses = listOf(
            expense(1, "YouTube Premium", "Serviços", 2_690, LocalDate.of(2027, 1, 10)),
            expense(2, "Meli+", "Serviços", 990, LocalDate.of(2027, 1, 11)),
            expense(3, "Internet", "Serviços", 11_000, LocalDate.of(2027, 1, 12)),
            expense(
                id = 4,
                name = "Água",
                category = "Serviços",
                amount = 10_000,
                dueDate = LocalDate.of(2027, 1, 13),
                amountMode = RecurringAmountMode.AUTOMATIC,
            ),
            expense(5, "Chácara", "Serviços", 25_000, LocalDate.of(2027, 1, 14)),
            expense(6, "ChatGPT OpenAI", "Serviços", 10_340, LocalDate.of(2027, 1, 15)),
        )

        val overview = buildRecurringOverview(expenses, emptyList())

        assertEquals(
            listOf(RecurringHouseGroup, RecurringSubscriptionsGroup),
            overview.groups.map { it.title },
        )
        assertEquals(46_000L, overview.groups[0].subtotal)
        assertEquals(14_020L, overview.groups[1].subtotal)
        assertEquals(60_020L, overview.total)
        assertTrue(overview.hasEstimated)
        assertTrue(overview.groups[0].hasEstimated)
        assertFalse(overview.groups[1].hasEstimated)
    }

    @Test
    fun sumsEveryActiveOnceIncludingThePreviewExample() {
        val expenses = listOf(
            expense(1, "Internet", "Casa", 46_000, LocalDate.of(2027, 1, 10)),
            expense(2, "Água", "Outros", 14_020, LocalDate.of(2027, 1, 15)),
            expense(3, "Pausada", "Casa", 20_000, LocalDate.of(2027, 1, 20), active = false),
        )

        val overview = buildRecurringOverview(expenses, emptyList())

        assertEquals(60_020L, overview.total)
        assertEquals(60_020L, overview.groups.single().subtotal)
        assertEquals(2, overview.activeCount)
        assertEquals("R$ 600,20", money(overview.total).breakableCurrency())
        assertFalse(overview.hasEstimated)
        assertFalse(overview.hasPending)
    }

    @Test
    fun ordersItemsInsideEachGroupByDueDay() {
        val expenses = listOf(
            expense(1, "Dia 20", "Saúde", 1_000, LocalDate.of(2027, 1, 20)),
            expense(2, "Dia 5", "Saúde", 2_000, LocalDate.of(2027, 1, 5)),
            expense(3, "Dia 12", "Saúde", 3_000, LocalDate.of(2027, 1, 12)),
            expense(4, "Dia 5 depois", "Saúde", 4_000, LocalDate.of(2027, 2, 5)),
        )

        val items = buildRecurringOverview(expenses, emptyList()).groups.single().items

        assertEquals(listOf(5, 5, 12, 20), items.map { it.expense.dueDate.dayOfMonth })
        assertEquals(listOf(2L, 4L, 3L, 1L), items.map { it.expense.id })
    }

    @Test
    fun excludesPausedExpensesFromActiveGroupsAndKeepsPausedListOrdered() {
        val active = expense(1, "Internet", "Casa", 10_000, LocalDate.of(2027, 1, 10))
        val pausedLater = expense(3, "Pausada 20", "Casa", 20_000, LocalDate.of(2027, 1, 20), active = false)
        val pausedEarlier = expense(2, "Pausada 5", "Casa", 5_000, LocalDate.of(2027, 1, 5), active = false)

        val overview = buildRecurringOverview(listOf(active, pausedLater, pausedEarlier), emptyList())

        assertEquals(1, overview.activeCount)
        assertEquals(10_000L, overview.total)
        assertEquals(listOf(active.id), overview.groups.flatMap { group -> group.items.map { it.expense.id } })
        assertEquals(
            listOf(pausedEarlier.id, pausedLater.id),
            pausedRecurringExpenses(listOf(active, pausedLater, pausedEarlier)).map { it.id },
        )
    }

    @Test
    fun includesEstimatedAmountsAndSignalsPendingWithoutInventingValues() {
        val automatic = expense(
            id = 2,
            name = "Internet automática",
            category = "Casa",
            amount = 10_000,
            dueDate = LocalDate.of(2027, 3, 11),
            amountMode = RecurringAmountMode.AUTOMATIC,
        )
        val confirmed = expense(
            id = 4,
            name = "Conta confirmada",
            category = "Casa",
            amount = 9_000,
            dueDate = LocalDate.of(2027, 3, 13),
            amountMode = RecurringAmountMode.MANUAL,
            confirmedAmount = 9_500,
        )
        val pending = expense(
            id = 3,
            name = "Conta manual sem valor",
            category = "Casa",
            amount = 0,
            dueDate = LocalDate.of(2027, 3, 12),
            amountMode = RecurringAmountMode.MANUAL,
        )
        val fixed = expense(1, "Água", "Casa", 46_000, LocalDate.of(2027, 3, 10))
        val payments = listOf(
            Payment(
                id = 1,
                sourceType = SourceType.RECURRING,
                sourceId = automatic.id,
                amount = 12_000,
                date = LocalDate.of(2027, 1, 11),
                dueDate = LocalDate.of(2027, 1, 11),
            ),
            Payment(
                id = 2,
                sourceType = SourceType.RECURRING,
                sourceId = automatic.id,
                amount = 14_000,
                date = LocalDate.of(2027, 2, 11),
                dueDate = LocalDate.of(2027, 2, 11),
            ),
        )

        val overview = buildRecurringOverview(listOf(fixed, automatic, pending, confirmed), payments)
        val byId = overview.active.associateBy { it.expense.id }

        assertEquals(AmountStatus.CONFIRMED, byId.getValue(1).status)
        assertEquals(AmountStatus.ESTIMATED, byId.getValue(2).status)
        assertEquals(13_000L, byId.getValue(2).amount)
        assertEquals(AmountStatus.PENDING, byId.getValue(3).status)
        assertEquals(0L, byId.getValue(3).amount)
        assertEquals(AmountStatus.CONFIRMED, byId.getValue(4).status)
        assertEquals(9_500L, byId.getValue(4).amount)
        assertEquals(68_500L, overview.total)
        assertEquals(68_500L, overview.groups.single().subtotal)
        assertTrue(overview.hasEstimated)
        assertTrue(overview.hasPending)
        assertTrue(overview.groups.single().hasEstimated)
        assertTrue(overview.groups.single().hasPending)
    }
}
