package com.talisodormedasilva.presentation

import androidx.compose.ui.graphics.Color
import com.talisodormedasilva.domain.FinancialDirection
import com.talisodormedasilva.domain.FinancialItem

/** Uses hue for direction and stronger shades for larger amounts. Amounts are in cents. */
internal fun financialItemColor(item: FinancialItem): Color {
    val amountTier = when {
        item.amountCents == null || item.amountCents < 10_000L -> 0 // Under R$ 100
        item.amountCents < 100_000L -> 1 // R$ 100 to under R$ 1,000
        else -> 2 // R$ 1,000 or more
    }

    return when (item.direction) {
        FinancialDirection.INFLOW -> listOf(
            Color(0xFFA5D6A7),
            Color(0xFF43A047),
            Color(0xFF1B5E20),
        )[amountTier]
        FinancialDirection.OUTFLOW -> listOf(
            Color(0xFFEF9A9A),
            Color(0xFFE53935),
            Color(0xFFB71C1C),
        )[amountTier]
    }
}
