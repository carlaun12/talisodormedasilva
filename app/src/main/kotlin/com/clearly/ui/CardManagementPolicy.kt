package com.clearly.ui

import com.clearly.domain.FinancialSource
import com.clearly.domain.SourceType

// Single switch for the temporary card management shutdown.
internal const val CARD_MANAGEMENT_ENABLED = false
internal const val CARDS_UNAVAILABLE_MESSAGE = "Cartões temporariamente indisponíveis"

internal fun isCardManagementBlocked(type: SourceType): Boolean =
    !CARD_MANAGEMENT_ENABLED && type == SourceType.CARD

internal fun isCardManagementBlocked(source: FinancialSource): Boolean =
    isCardManagementBlocked(source.key.type)
