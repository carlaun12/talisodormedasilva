package com.clearly.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.CreditCard
import com.clearly.domain.normalizeBank
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode

internal val WalletCardMaxWidth = 340.dp
internal const val WalletCardAspectRatio = 1.586f

@Composable
internal fun WalletCardFace(
    card: CreditCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cornerPercent = 0.04f
    val bankLabel = remember(card.bank, card.name) { cardBankName(card) }
    val cardDescription = remember(bankLabel, card.last4) {
        if (bankLabel == "Cartão") "Cartão final ${card.last4}" else "Cartão $bankLabel final ${card.last4}"
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val cardWidth = minOf(maxWidth, WalletCardMaxWidth)
        val shape = RoundedCornerShape(cardWidth * cornerPercent)
        Box(
            Modifier
                .width(cardWidth)
                .height(cardWidth / WalletCardAspectRatio)
                .pressable(onClick),
        ) {
            WalletCardCanvas(
                card = card,
                cardDescription = cardDescription,
                shape = shape,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun WalletCardCanvas(
    card: CreditCard,
    cardDescription: String,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
) {
    val brand = remember(card.bank) { cardBrand(card.bank) }
    val network = remember(card.network) { card.network.trim() }
    val textMeasurer = rememberTextMeasurer()
    if (brand == CardBrand.SANTANDER) {
        val painter = rememberSantanderPainter()
        Box(modifier.clip(shape).semantics { contentDescription = cardDescription }) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            Canvas(Modifier.fillMaxSize()) {
                drawSantanderNetworkMark(network = network, textMeasurer = textMeasurer)
            }
        }
        return
    }
    val palette = remember(brand, card.bank, card.name) {
        cardBrandPalette(brand, card.bank ?: card.name)
    }
    val fallbackBank = remember(card.bank, card.name) { cardBankName(card) }

    Canvas(
        modifier.clip(shape).semantics { contentDescription = cardDescription },
    ) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        if (isRedesignedWalletBrand(brand)) {
            drawWalletBrandFace(
                brand = brand,
                network = network,
                textMeasurer = textMeasurer,
            )
            return@Canvas
        }

        val contentColor = palette.content
        when (brand) {
            CardBrand.NUBANK -> drawNubankBackground(width = width, height = height)
            else -> drawCardBackground(width = width, height = height, palette = palette)
        }

        val markLeft = width * 0.07f
        val markBottom = height * 0.93f
        val brandMarkRight = width * 0.95f
        val brandMarkBottom = height * 0.95f
        val brandMarkWidth = width * 0.24f
        val markGap = width * 0.04f
        val markMaxWidth = (brandMarkRight - brandMarkWidth - markGap - markLeft)
            .coerceAtLeast(width * 0.25f)

        when (brand) {
            CardBrand.NUBANK -> {
                val logoWidth = width * 0.21f
                val logoHeight = width * 0.11f
                drawNuLogo(
                    left = markLeft,
                    top = markBottom - logoHeight,
                    logoWidth = logoWidth,
                    logoHeight = logoHeight,
                    color = contentColor,
                )
            }

            else -> {
                val wordmark = brandWordmark(brand, fallbackBank)
                val wordmarkLayout = measureFittedSingleLine(
                    textMeasurer = textMeasurer,
                    text = wordmark.text,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        color = contentColor,
                        fontWeight = wordmark.weight,
                        letterSpacing = wordmark.letterSpacingSp.sp,
                    ),
                    fontSizePx = width * wordmark.sizeFactor,
                    maxWidth = markMaxWidth,
                )
                drawText(
                    textLayoutResult = wordmarkLayout,
                    topLeft = Offset(markLeft, markBottom - wordmarkLayout.size.height),
                )
            }
        }

        when {
            isMastercardNetwork(network, brand) -> {
                val markWidth = brandMarkWidth
                val markHeight = markWidth * 0.68f
                drawMastercardMark(
                    left = brandMarkRight - markWidth,
                    top = brandMarkBottom - markHeight,
                    totalWidth = markWidth,
                )
            }

            isVisaNetwork(network) -> {
                val visaLayout = measureFittedSingleLine(
                    textMeasurer = textMeasurer,
                    text = "VISA",
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        color = contentColor,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = (-0.5).sp,
                    ),
                    fontSizePx = width * 0.115f,
                    maxWidth = brandMarkWidth,
                )
                drawText(
                    textLayoutResult = visaLayout,
                    topLeft = Offset(
                        brandMarkRight - visaLayout.size.width,
                        brandMarkBottom - visaLayout.size.height,
                    ),
                )
            }

            network.isNotEmpty() -> {
                val networkLayout = measureFittedSingleLine(
                    textMeasurer = textMeasurer,
                    text = network,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        color = contentColor,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    fontSizePx = width * 0.085f,
                    maxWidth = brandMarkWidth,
                )
                drawText(
                    textLayoutResult = networkLayout,
                    topLeft = Offset(
                        brandMarkRight - networkLayout.size.width,
                        brandMarkBottom - networkLayout.size.height,
                    ),
                )
            }
        }
    }
}

internal fun cardBankName(card: CreditCard): String =
    card.bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() }
        ?: card.name.trim().ifBlank { "Cartão" }

private fun DrawScope.drawSantanderNetworkMark(
    network: String,
    textMeasurer: TextMeasurer,
) {
    val width = size.width
    val height = size.height
    val right = width * 0.95f
    val bottom = height * 0.95f
    val markWidth = width * 0.21f
    when {
        network.isBlank() || network.contains("visa", ignoreCase = true) -> drawVisaWordmark(
            textMeasurer = textMeasurer,
            color = Color.White,
            right = right,
            bottom = bottom,
            maxWidth = markWidth,
            fontSizePx = width * 0.125f,
        )

        network.contains("master", ignoreCase = true) -> drawMastercardMark(
            left = right - markWidth,
            top = bottom - markWidth * 0.68f,
            totalWidth = markWidth,
        )

        else -> drawOtherNetworkWordmark(
            textMeasurer = textMeasurer,
            text = network,
            color = Color.White,
            right = right,
            bottom = bottom,
            maxWidth = markWidth,
            fontSizePx = width * 0.085f,
        )
    }
}

private data class BrandWordmark(
    val text: String,
    val weight: FontWeight,
    val sizeFactor: Float,
    val letterSpacingSp: Float = 0f,
)

private fun brandWordmark(brand: CardBrand, fallback: String): BrandWordmark = when (brand) {
    CardBrand.NUBANK -> BrandWordmark("nu", FontWeight.Black, 0.14f, -0.5f)
    CardBrand.MERCADO_PAGO -> BrandWordmark("mercado pago", FontWeight.Black, 0.105f, -0.6f)
    CardBrand.NEON -> BrandWordmark("neon", FontWeight.Black, 0.145f, -0.8f)
    CardBrand.INTER -> BrandWordmark("inter", FontWeight.Black, 0.15f, -0.7f)
    CardBrand.ITAU -> BrandWordmark("Itaú", FontWeight.ExtraBold, 0.135f, -0.4f)
    CardBrand.BANCO_DO_BRASIL -> BrandWordmark("BB", FontWeight.Black, 0.16f, -1.0f)
    CardBrand.SANTANDER -> BrandWordmark("Santander", FontWeight.ExtraBold, 0.112f, -0.5f)
    CardBrand.C6 -> BrandWordmark("C6 BANK", FontWeight.Black, 0.105f, -0.2f)
    CardBrand.CAIXA -> BrandWordmark("CAIXA", FontWeight.Black, 0.12f, 0.2f)
    CardBrand.BRADESCO -> BrandWordmark("Bradesco", FontWeight.ExtraBold, 0.112f, -0.4f)
    CardBrand.OTHER -> BrandWordmark(fallback, FontWeight.Bold, 0.105f, -0.2f)
}

private fun DrawScope.drawCardBackground(
    width: Float,
    height: Float,
    palette: CardBrandPalette,
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(palette.gradientStart, palette.gradientEnd),
            start = Offset.Zero,
            end = Offset(width, height),
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.accent.copy(alpha = 0.30f),
                palette.accent.copy(alpha = 0f),
            ),
            center = Offset(width * 0.86f, height * 0.78f),
            radius = width * 1.18f,
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                palette.content.copy(alpha = 0.10f),
                palette.content.copy(alpha = 0f),
            ),
            center = Offset(width * 0.10f, height * 0.05f),
            radius = width * 0.95f,
        ),
    )
}

private fun DrawScope.drawNubankBackground(
    width: Float,
    height: Float,
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF542076), Color(0xFF9042D5)),
            start = Offset.Zero,
            end = Offset(width, height),
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFB051FF).copy(alpha = 0.92f),
                Color(0xFFB051FF).copy(alpha = 0f),
            ),
            center = Offset(width * 0.85f, height * 0.78f),
            radius = width * 1.15f,
        ),
    )
}

private fun isMastercardNetwork(network: String, brand: CardBrand): Boolean =
    if (network.isEmpty()) {
        brand == CardBrand.NUBANK
    } else {
        network.contains("mastercard", ignoreCase = true) ||
            network.contains("master", ignoreCase = true)
    }

private fun isVisaNetwork(network: String): Boolean =
    network.contains("visa", ignoreCase = true)

internal fun DrawScope.drawMastercardMark(
    left: Float,
    top: Float,
    totalWidth: Float,
) {
    val radius = totalWidth * 0.34f
    val centerY = top + radius
    val leftCenter = Offset(left + radius, centerY)
    val rightCenter = Offset(left + totalWidth - radius, centerY)
    drawCircle(Color(0xFFEB001B), radius = radius, center = leftCenter)
    drawCircle(Color(0xFFF79E1B), radius = radius, center = rightCenter)
    val leftCircle = Path().apply {
        addOval(
            Rect(
                left = leftCenter.x - radius,
                top = leftCenter.y - radius,
                right = leftCenter.x + radius,
                bottom = leftCenter.y + radius,
            ),
        )
    }
    clipPath(leftCircle) {
        drawCircle(Color(0xFFFF5F00), radius = radius, center = rightCenter)
    }
}

private fun DrawScope.drawNuLogo(
    left: Float,
    top: Float,
    logoWidth: Float,
    logoHeight: Float,
    color: Color,
) {
    val unitX = logoWidth / 74f
    val unitY = logoHeight / 40f
    // Two 37-unit glyphs share a 74-unit box; scaling horizontally by 36/37 opens a 2-unit gap.
    val glyphWidth = 36f / 37f

    fun glyphPath(x: (Float) -> Float, y: (Float) -> Float) = Path().apply {
        moveTo(x(0f), y(40f))
        lineTo(x(0f), y(15f))
        cubicTo(x(0f), y(7f), x(7f), y(3f), x(14f), y(3f))
        cubicTo(x(18f), y(0f), x(22f), y(0f), x(25f), y(0f))
        cubicTo(x(33f), y(0f), x(37f), y(5f), x(37f), y(13f))
        lineTo(x(37f), y(40f))
        lineTo(x(25f), y(40f))
        lineTo(x(25f), y(14f))
        cubicTo(x(25f), y(7f), x(21f), y(4f), x(15f), y(4f))
        cubicTo(x(13f), y(6f), x(12f), y(10f), x(12f), y(15f))
        lineTo(x(12f), y(40f))
        close()
    }

    val nPath = glyphPath(
        x = { left + it * glyphWidth * unitX },
        y = { top + it * unitY },
    )
    val uPath = glyphPath(
        x = { left + (74f - it * glyphWidth) * unitX },
        y = { top + (40f - it) * unitY },
    )

    drawPath(nPath, color)
    drawPath(uPath, color)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WalletCardDetails(
    card: CreditCard,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    val labelColor = if (dark) Color(0xFFCDC5BB) else palette.onSurfaceVariant
    val valueColor = if (dark) Color(0xFFFFF7EA) else palette.onSurface
    val bankLabel = remember(card.bank, card.name) { cardBankName(card) }
    val identification = remember(bankLabel, card.last4) {
        "Cartão $bankLabel **** ${card.last4}"
    }
    val invoice = pendingInvoices(card).firstOrNull()
    val amount = invoice?.amount?.takeIf { it > 0L }
    val invoiceText = amount?.let { "Fatura atual · ${money(it).breakableCurrency()}" } ?: "Sem fatura atual"

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            identification,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = labelColor,
        )
        Text(
            invoiceText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (amount != null) 12.sp else 11.sp,
                fontWeight = if (amount != null) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (amount != null) valueColor else labelColor,
        )
    }
}
