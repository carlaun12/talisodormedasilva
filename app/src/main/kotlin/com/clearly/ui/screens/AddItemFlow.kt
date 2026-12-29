package com.clearly.ui.screens

import com.clearly.domain.SourceType

internal const val AddItemStepCount = 3
internal const val LastAddItemStep = AddItemStepCount - 1

internal fun fieldsForStep(type: SourceType, step: Int): List<Field> = when (type) {
    SourceType.LOAN -> when (step) {
        0 -> listOf(Field.LOAN_NAME, Field.BANK)
        1 -> listOf(Field.RECEIVED, Field.PAYMENT)
        2 -> listOf(Field.TOTAL, Field.PAID, Field.FIRST_DUE)
        else -> emptyList()
    }
    SourceType.CARD -> when (step) {
        0 -> listOf(Field.NAME, Field.BANK, Field.LAST4)
        1 -> listOf(Field.LIMIT, Field.CLOSING_DAY, Field.DUE_DAY)
        2 -> listOf(Field.FIRST_INVOICE, Field.LAST_INVOICE)
        else -> emptyList()
    }
    SourceType.RECURRING -> when (step) {
        0 -> listOf(Field.NAME, Field.CATEGORY)
        1 -> listOf(Field.AMOUNT)
        2 -> listOf(Field.DUE)
        else -> emptyList()
    }
}

internal fun errorsForStep(
    type: SourceType,
    step: Int,
    errors: Map<Field, String>,
): Map<Field, String> = fieldsForStep(type, step)
    .mapNotNull { field -> errors[field]?.let { field to it } }
    .toMap()

internal fun firstStepWithErrors(type: SourceType, errors: Map<Field, String>): Int? =
    (0 until AddItemStepCount).firstOrNull { step ->
        errorsForStep(type, step, errors).isNotEmpty()
    }

internal fun nextStep(step: Int): Int = (step + 1).coerceAtMost(LastAddItemStep)

internal fun previousStep(step: Int): Int = (step - 1).coerceAtLeast(0)

internal fun isLastStep(step: Int): Boolean = step == LastAddItemStep

internal fun canAdvanceStep(type: SourceType, step: Int, errors: Map<Field, String>): Boolean =
    !isLastStep(step) && errorsForStep(type, step, errors).isEmpty()

internal fun canSubmitStep(
    step: Int,
    errors: Map<Field, String>,
    invoiceValid: Boolean,
): Boolean = isLastStep(step) && errors.isEmpty() && invoiceValid

internal fun stepProgressLabel(step: Int): String {
    val safeStep = step.coerceIn(0, LastAddItemStep)
    return "Etapa ${safeStep + 1} de $AddItemStepCount"
}

internal fun stepQuestion(type: SourceType, step: Int): String {
    val safeStep = step.coerceIn(0, LastAddItemStep)
    return when (type) {
        SourceType.LOAN -> listOf(
            "Qual é o empréstimo?",
            "Quais são os valores?",
            "Como são as parcelas?",
        )[safeStep]
        SourceType.CARD -> listOf(
            "Qual é o cartão?",
            "Limite e datas do cartão",
            "Quais são as faturas?",
        )[safeStep]
        SourceType.RECURRING -> listOf(
            "Qual é a despesa?",
            "Qual é o valor?",
            "Quando e com que frequência?",
        )[safeStep]
    }
}

internal fun stepLegend(type: SourceType, step: Int, editing: Boolean = false): String {
    val safeStep = step.coerceIn(0, LastAddItemStep)
    return when (safeStep) {
        0 -> when (type) {
            SourceType.LOAN -> "A seguir: valores e parcelas"
            SourceType.CARD -> "A seguir: limite e vencimento"
            SourceType.RECURRING -> "A seguir: valor e modo"
        }
        1 -> when (type) {
            SourceType.LOAN -> "A seguir: parcelas e vencimento"
            SourceType.CARD -> "A seguir: período e faturas"
            SourceType.RECURRING -> "A seguir: data e frequência"
        }
        else -> {
            val action = if (editing) "salvar" else "adicionar"
            when (type) {
                SourceType.LOAN -> "Confira as parcelas antes de $action."
                SourceType.CARD -> "Confira o período e as faturas antes de $action."
                SourceType.RECURRING -> "Confira os dados antes de $action."
            }
        }
    }
}

internal fun finalActionLabel(type: SourceType, editing: Boolean): String = when {
    editing -> "Salvar alterações"
    type == SourceType.LOAN -> "Adicionar empréstimo"
    type == SourceType.CARD -> "Adicionar cartão"
    else -> "Adicionar despesa recorrente"
}
