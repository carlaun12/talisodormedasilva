package com.clearly.ui.components

import com.clearly.domain.AmountStatus
import com.clearly.domain.Frequency
import com.clearly.domain.Payment
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.UpcomingPayment
import com.clearly.domain.estimateAmount
import com.clearly.domain.projectPayment
import java.text.Normalizer
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val RecurringHouseGroup = "Casa e serviços"
internal const val RecurringSubscriptionsGroup = "Assinaturas"
internal const val RecurringOtherGroup = "Outros"

private val recurringWhitespace = Regex("\\s+")
private val recurringWordSeparator = Regex("[^a-z0-9]+")

private val recurringCategoryAliases = mapOf(
    "casa e servicos" to RecurringHouseGroup,
    "casa e servico" to RecurringHouseGroup,
    "casa servicos" to RecurringHouseGroup,
    "casa & servicos" to RecurringHouseGroup,
    "casa" to RecurringHouseGroup,
    "moradia" to RecurringHouseGroup,
    "lar" to RecurringHouseGroup,
    "residencial" to RecurringHouseGroup,
    "servicos" to RecurringHouseGroup,
    "servico" to RecurringHouseGroup,
    "servicos da casa" to RecurringHouseGroup,
    "servicos residenciais" to RecurringHouseGroup,
    "contas de casa" to RecurringHouseGroup,
    "contas da casa" to RecurringHouseGroup,
    "contas" to RecurringHouseGroup,
    "assinaturas" to RecurringSubscriptionsGroup,
    "assinatura" to RecurringSubscriptionsGroup,
    "streaming" to RecurringSubscriptionsGroup,
    "servicos digitais" to RecurringSubscriptionsGroup,
    "apps" to RecurringSubscriptionsGroup,
)

private val genericCategoryKeys = setOf(
    "",
    "outros",
    "outro",
    "geral",
    "diversos",
    "sem categoria",
    "nao categorizado",
    "nao classificada",
    "nao classificado",
    "recorrentes",
    "recorrente",
    "despesas",
    "despesa",
    "servicos",
    "servico",
)

internal fun String.foldedForMatching(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)

private fun String.matchingTokens(): Set<String> =
    split(recurringWordSeparator).filterTo(LinkedHashSet()) { it.isNotBlank() }

private fun knownRecurringCategoryForName(name: String): String? {
    val folded = name.foldedForMatching()
    val tokens = folded.matchingTokens()
    return when {
        folded.contains("chatgpt") ||
            folded.contains("openai") ||
            folded.contains("gpt") ||
            "ia" in tokens ||
            folded.contains("inteligencia artificial") ||
            folded.contains("youtube") ||
            folded.contains("meli+") ||
            "meli" in tokens ||
            folded.contains("mercado livre") -> RecurringSubscriptionsGroup

        "internet" in tokens ||
            "wifi" in tokens ||
            folded.contains("wi-fi") ||
            folded.contains("banda larga") ||
            "agua" in tokens ||
            "chacara" in tokens -> RecurringHouseGroup

        else -> null
    }
}

internal fun recurringCategory(expense: RecurringExpense): String {
    val display = expense.category.trim().replace(recurringWhitespace, " ")
    val key = display.foldedForMatching()
    val alias = recurringCategoryAliases[key]
    val generic = key.isEmpty() || key in genericCategoryKeys
    // Categorias escolhidas explicitamente são preservadas; o nome só orienta categorias genéricas.
    if (generic) {
        return knownRecurringCategoryForName(expense.name) ?: alias ?: RecurringOtherGroup
    }
    return alias ?: display
}

internal data class RecurringProjection(
    val expense: RecurringExpense,
    val payment: UpcomingPayment,
) {
    val amount: Long get() = payment.amount
    val status: AmountStatus get() = payment.amountStatus
}

internal data class RecurringGroup(
    val title: String,
    val items: List<RecurringProjection>,
) {
    val subtotal: Long get() = items.sumOf(RecurringProjection::amount)
    val hasEstimated: Boolean get() = items.any { it.status == AmountStatus.ESTIMATED }
    val hasPending: Boolean get() = items.any { it.status == AmountStatus.PENDING }
}

internal data class RecurringOverview(
    val active: List<RecurringProjection>,
    val groups: List<RecurringGroup>,
    val total: Long,
    val activeCount: Int,
    val hasEstimated: Boolean,
    val hasPending: Boolean,
)

internal val recurringDueComparator: Comparator<RecurringExpense> =
    compareBy<RecurringExpense> { it.dueDate.dayOfMonth }
        .thenBy { it.dueDate }
        .thenBy { it.id }

internal fun recurringProjection(
    expense: RecurringExpense,
    payments: List<Payment>,
): RecurringProjection {
    val estimate = expense.estimateAmount(payments)
    return RecurringProjection(
        expense = expense,
        payment = expense.projectPayment(expense.dueDate, estimate),
    )
}

private fun recurringGroupRank(title: String): Int = when (title) {
    RecurringHouseGroup -> 0
    RecurringSubscriptionsGroup -> 1
    RecurringOtherGroup -> 3
    else -> 2
}

internal fun buildRecurringOverview(
    expenses: List<RecurringExpense>,
    payments: List<Payment>,
): RecurringOverview {
    val active = expenses.asSequence()
        .filter { it.active }
        .map { recurringProjection(it, payments) }
        .toList()
    val groups = active.groupBy { recurringCategory(it.expense) }
        .map { (title, items) ->
            RecurringGroup(
                title = title,
                items = items.sortedWith(
                    compareBy<RecurringProjection> { it.expense.dueDate.dayOfMonth }
                        .thenBy { it.expense.dueDate }
                        .thenBy { it.expense.id },
                ),
            )
        }
        .sortedWith(compareBy<RecurringGroup> { recurringGroupRank(it.title) })
    return RecurringOverview(
        active = active,
        groups = groups,
        total = active.sumOf(RecurringProjection::amount),
        activeCount = active.size,
        hasEstimated = active.any { it.status == AmountStatus.ESTIMATED },
        hasPending = active.any { it.status == AmountStatus.PENDING },
    )
}

internal fun pausedRecurringExpenses(expenses: List<RecurringExpense>): List<RecurringExpense> =
    expenses.filterNot { it.active }.sortedWith(recurringDueComparator)

internal enum class RecurringService {
    INTERNET,
    WATER,
    HOME,
    BOT,
    BAG,
    GYM,
    MUSIC,
    STREAMING,
    OTHER,
}

internal fun recurringService(expense: RecurringExpense): RecurringService {
    val text = "${expense.name} ${expense.category}".foldedForMatching()
    val tokens = text.matchingTokens()
    fun containsAny(vararg keywords: String) = keywords.any { text.contains(it) }
    return when {
        containsAny("chatgpt", "openai", "gpt", "inteligencia artificial") ||
            "ia" in tokens -> RecurringService.BOT

        containsAny("meli+", "mercado livre") ||
            "meli" in tokens -> RecurringService.BAG

        containsAny("sabesp", "saneamento") ||
            "agua" in tokens -> RecurringService.WATER

        containsAny("aluguel", "condominio", "iptu") ||
            "chacara" in tokens -> RecurringService.HOME

        containsAny("internet", "wifi", "wi-fi", "banda larga", "fibra") -> RecurringService.INTERNET

        containsAny("academia", "fitness", "gym", "pilates", "crossfit", "musculacao", "treino", "halter") ->
            RecurringService.GYM

        containsAny("musica", "music", "spotify", "deezer", "tidal", "soundcloud") -> RecurringService.MUSIC

        containsAny(
            "streaming",
            "netflix",
            "prime video",
            "disney",
            "hbo",
            "globoplay",
            "paramount",
            "crunchyroll",
            "youtube",
        ) -> RecurringService.STREAMING

        else -> RecurringService.OTHER
    }
}

private val recurringWeekdayFormatter = DateTimeFormatter.ofPattern("EEEE", BrazilianLocale)

internal fun recurringScheduleLabel(expense: RecurringExpense): String {
    val day = expense.dueDate.dayOfMonth
    return when (expense.frequency) {
        Frequency.MONTHLY -> "Dia $day"
        Frequency.WEEKLY -> {
            val weekday = expense.dueDate.format(recurringWeekdayFormatter)
                .replaceFirstChar { it.uppercaseChar() }
            "Semanal · $weekday"
        }
        Frequency.QUARTERLY -> "Trimestral · Dia $day"
        Frequency.YEARLY -> "Anual · Dia $day"
    }
}

internal fun recurringRowLegend(expense: RecurringExpense): String? {
    val frequencyLegend = recurringScheduleLabel(expense).takeIf { expense.frequency != Frequency.MONTHLY }
    val modeLegend = when (expense.amountMode) {
        RecurringAmountMode.FIXED -> null
        RecurringAmountMode.AUTOMATIC -> "Automático"
        RecurringAmountMode.MANUAL -> "Manual"
    }
    return listOfNotNull(frequencyLegend, modeLegend).joinToString(" · ").ifEmpty { null }
}

internal fun activeRecurringLabel(count: Int): String =
    if (count == 1) "1 despesa ativa" else "$count despesas ativas"
