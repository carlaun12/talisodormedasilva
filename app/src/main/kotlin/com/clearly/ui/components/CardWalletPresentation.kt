package com.clearly.ui.components

import androidx.compose.ui.graphics.Color
import com.clearly.domain.CreditCard
import com.clearly.domain.normalizeBank

internal enum class CardBrand {
    NUBANK,
    MERCADO_PAGO,
    NEON,
    INTER,
    ITAU,
    BANCO_DO_BRASIL,
    SANTANDER,
    C6,
    CAIXA,
    BRADESCO,
    OTHER,
}

internal data class CardBrandPalette(
    val gradientStart: Color,
    val gradientEnd: Color,
    val content: Color,
    val accent: Color,
    val badgeBackground: Color,
    val badgeContent: Color,
)

private val fallbackCardPalettes = listOf(
    CardBrandPalette(
        gradientStart = Color(0xFF0E5A6B),
        gradientEnd = Color(0xFF083A46),
        content = Color.White,
        accent = Color(0xFF9BE8E1),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF0B4A57),
    ),
    CardBrandPalette(
        gradientStart = Color(0xFF4B3A8F),
        gradientEnd = Color(0xFF2B1F5C),
        content = Color.White,
        accent = Color(0xFFD3C8FF),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF3A2B75),
    ),
    CardBrandPalette(
        gradientStart = Color(0xFF7A3E12),
        gradientEnd = Color(0xFF4A2308),
        content = Color.White,
        accent = Color(0xFFFFD0A3),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF5A2C0C),
    ),
    CardBrandPalette(
        gradientStart = Color(0xFF1F4D3A),
        gradientEnd = Color(0xFF0F2E22),
        content = Color.White,
        accent = Color(0xFFA7E8C8),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF174232),
    ),
    CardBrandPalette(
        gradientStart = Color(0xFF5A214A),
        gradientEnd = Color(0xFF35102B),
        content = Color.White,
        accent = Color(0xFFF2B8DD),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF4A1A3D),
    ),
    CardBrandPalette(
        gradientStart = Color(0xFF26405C),
        gradientEnd = Color(0xFF122437),
        content = Color.White,
        accent = Color(0xFFA9CCF0),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF1E344C),
    ),
)

internal fun cardBrand(bank: String?): CardBrand {
    val folded = bank?.let(::normalizeBank)?.foldedForMatching().orEmpty()
    if (folded.isEmpty()) return CardBrand.OTHER
    val tokens = folded.split(Regex("\\s+")).filterTo(LinkedHashSet()) { it.isNotBlank() }
    return when {
        folded.contains("nubank") ||
            folded.contains("nu pagamentos") ||
            folded == "nu" ||
            folded.startsWith("nu ") ||
            "nu" in tokens -> CardBrand.NUBANK

        folded.contains("mercado pago") ||
            folded.contains("mercadopago") -> CardBrand.MERCADO_PAGO

        folded.contains("banco neon") ||
            folded == "neon" ||
            folded.startsWith("neon ") ||
            "neon" in tokens -> CardBrand.NEON

        folded.contains("banco inter") ||
            folded.contains("intermedium") ||
            folded == "inter" ||
            folded.startsWith("inter ") ||
            "inter" in tokens -> CardBrand.INTER

        folded.contains("itau") -> CardBrand.ITAU
        folded.contains("banco do brasil") || "bb" in tokens -> CardBrand.BANCO_DO_BRASIL
        folded.contains("santander") -> CardBrand.SANTANDER
        folded.contains("c6") -> CardBrand.C6
        folded.contains("caixa") || "cef" in tokens -> CardBrand.CAIXA
        folded.contains("bradesco") -> CardBrand.BRADESCO
        else -> CardBrand.OTHER
    }
}

internal fun cardBrandPalette(brand: CardBrand, fallbackKey: String): CardBrandPalette =
    knownCardBrandPalette(brand) ?: run {
        val normalizedKey = normalizeBank(fallbackKey).foldedForMatching().ifEmpty { "cartao" }
        val index = (stablePaletteHash(normalizedKey) and Int.MAX_VALUE) % fallbackCardPalettes.size
        fallbackCardPalettes[index]
    }

private fun knownCardBrandPalette(brand: CardBrand): CardBrandPalette? = when (brand) {
    CardBrand.NUBANK -> CardBrandPalette(
        gradientStart = Color(0xFF8A16D4),
        gradientEnd = Color(0xFF4A0A78),
        content = Color.White,
        accent = Color(0xFFE8C7FF),
        badgeBackground = Color(0xFF4B0A7A),
        badgeContent = Color.White,
    )
    CardBrand.MERCADO_PAGO -> CardBrandPalette(
        gradientStart = Color(0xFF0077B6),
        gradientEnd = Color(0xFF002B6B),
        content = Color.White,
        accent = Color(0xFF7FDBFF),
        badgeBackground = Color.White,
        badgeContent = Color(0xFF003B8E),
    )
    CardBrand.NEON -> CardBrandPalette(
        gradientStart = Color(0xFF2CE6D8),
        gradientEnd = Color(0xFF00AFA6),
        content = Color(0xFF052F2C),
        accent = Color(0xFF053B37),
        badgeBackground = Color(0xFF053B37),
        badgeContent = Color(0xFFA9FFF6),
    )
    CardBrand.INTER -> CardBrandPalette(
        gradientStart = Color(0xFFFF8A1A),
        gradientEnd = Color(0xFFE55A00),
        content = Color(0xFF231000),
        accent = Color(0xFF3A1A00),
        badgeBackground = Color(0xFF231000),
        badgeContent = Color(0xFFFF9B33),
    )
    CardBrand.ITAU -> CardBrandPalette(
        gradientStart = Color(0xFF0B2E6E),
        gradientEnd = Color(0xFFC04A0B),
        content = Color.White,
        accent = Color(0xFFF7A55A),
        badgeBackground = Color(0xFFF6F0E6),
        badgeContent = Color(0xFF0B2E6E),
    )
    CardBrand.BANCO_DO_BRASIL -> CardBrandPalette(
        gradientStart = Color(0xFF063B82),
        gradientEnd = Color(0xFF0A5BB0),
        content = Color.White,
        accent = Color(0xFFF6D000),
        badgeBackground = Color(0xFFF6D000),
        badgeContent = Color(0xFF063B82),
    )
    CardBrand.SANTANDER -> CardBrandPalette(
        gradientStart = Color(0xFFA60C17),
        gradientEnd = Color(0xFFD4111E),
        content = Color.White,
        accent = Color(0xFFFFB3B8),
        badgeBackground = Color.White,
        badgeContent = Color(0xFFB00C18),
    )
    CardBrand.C6 -> CardBrandPalette(
        gradientStart = Color(0xFF1B1B1E),
        gradientEnd = Color(0xFF3A3A40),
        content = Color.White,
        accent = Color(0xFFC8C8CF),
        badgeBackground = Color(0xFFE4E4E8),
        badgeContent = Color(0xFF1B1B1E),
    )
    CardBrand.CAIXA -> CardBrandPalette(
        gradientStart = Color(0xFF005CA9),
        gradientEnd = Color(0xFF00366D),
        content = Color.White,
        accent = Color(0xFF7FC4FF),
        badgeBackground = Color.White,
        badgeContent = Color(0xFF005CA9),
    )
    CardBrand.BRADESCO -> CardBrandPalette(
        gradientStart = Color(0xFF6B0F2A),
        gradientEnd = Color(0xFF8F1D3E),
        content = Color.White,
        accent = Color(0xFFF3A7B8),
        badgeBackground = Color.White,
        badgeContent = Color(0xFF7A1230),
    )
    CardBrand.OTHER -> null
}

private fun stablePaletteHash(value: String): Int {
    var hash = 0x811C9DC5.toInt()
    value.forEach { char ->
        hash = hash xor char.code
        hash *= 0x01000193
    }
    return hash
}

internal fun cardFaceName(card: CreditCard): String {
    val name = card.name.trim()
    if (!card.hasAutomaticName()) return name
    return card.bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() } ?: name
}

internal fun selectedCardIndex(
    cards: List<CreditCard>,
    selectedId: Long?,
    fallbackIndex: Int = 0,
): Int {
    if (cards.isEmpty()) return 0
    val byId = cards.indexOfFirst { it.id == selectedId }
    if (byId >= 0) return byId
    return fallbackIndex.coerceIn(0, cards.lastIndex)
}

internal const val CardCarouselCycleCount = 101
internal const val CardCarouselCenterCycle = CardCarouselCycleCount / 2
internal const val CardCarouselEdgeMarginCycles = 2

internal fun cardIndexAtPage(page: Int, cardCount: Int): Int {
    if (cardCount <= 0) return 0
    val remainder = page % cardCount
    return if (remainder < 0) remainder + cardCount else remainder
}

internal fun virtualPageForCardIndex(
    cardIndex: Int,
    cardCount: Int,
    cycle: Int = CardCarouselCenterCycle,
): Int {
    if (cardCount <= 0) return 0
    return cycle * cardCount + cardIndexAtPage(cardIndex, cardCount)
}

internal fun nearestVirtualPageToCard(
    currentPage: Int,
    targetCardIndex: Int,
    cardCount: Int,
): Int {
    if (cardCount <= 0) return currentPage
    val currentIndex = cardIndexAtPage(currentPage, cardCount)
    val targetIndex = cardIndexAtPage(targetCardIndex, cardCount)
    val forwardDistance = cardIndexAtPage(targetIndex - currentIndex, cardCount)
    val delta = if (forwardDistance <= cardCount / 2) {
        forwardDistance
    } else {
        forwardDistance - cardCount
    }
    return currentPage + delta
}

internal fun recenteredVirtualPage(
    page: Int,
    cardCount: Int,
    cycleCount: Int = CardCarouselCycleCount,
    edgeMarginCycles: Int = CardCarouselEdgeMarginCycles,
): Int? {
    if (cardCount <= 1 || cycleCount < 3 || edgeMarginCycles <= 0) return null
    if (edgeMarginCycles * 2 >= cycleCount) return null
    val cardIndex = cardIndexAtPage(page, cardCount)
    val cycle = (page - cardIndex) / cardCount
    if (cycle in edgeMarginCycles until cycleCount - edgeMarginCycles) return null
    val centeredPage = (cycleCount / 2) * cardCount + cardIndex
    return centeredPage.takeIf { it != page }
}

internal data class CardLimitSummary(
    val used: Long,
    val limit: Long,
    val exceeded: Boolean,
    val overLimit: Long,
    val available: Long,
)

internal fun cardLimitSummary(balance: Long, limit: Long): CardLimitSummary {
    val overLimit = (balance - limit).coerceAtLeast(0L)
    val available = (limit - balance).coerceAtLeast(0L)
    return CardLimitSummary(
        used = balance,
        limit = limit,
        exceeded = overLimit > 0L,
        overLimit = overLimit,
        available = available,
    )
}

internal fun cardLimitSummary(card: CreditCard): CardLimitSummary =
    cardLimitSummary(card.balance, card.limit)

internal fun cardLimitUsageText(summary: CardLimitSummary): String =
    "${money(summary.used).breakableCurrency()} de ${money(summary.limit).breakableCurrency()}"

internal fun cardLimitStatusText(summary: CardLimitSummary): String =
    if (summary.exceeded) {
        "${money(summary.overLimit).breakableCurrency()} acima do limite"
    } else {
        "${money(summary.available).breakableCurrency()} disponíveis"
    }
