package com.clearly.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val BANCO_DO_BRASIL_SYMBOL_PATH =
    "M0 9 L13 0 L23 7 L18 10.5 L13 7 L5 12.5 Z M0 23 L27 4 L32 7.5 L5 26.5 Z " +
        "M0 15 L10 8 L15 11.5 L5 18.5 Z M32 23 L19 32 L9 25 L14 21.5 L19 25 L27 19.5 Z " +
        "M32 17 L22 24 L17 20.5 L27 13.5 Z M24 2 L27 0 L32 3.5 L29 5.5 Z " +
        "M0 28.5 L3 26.5 L8 30 L5 32 Z"

private const val MERCADO_PAGO_MARK_PATH =
    "M24 29 Q55 42 91 31 M197 29 C164 50 128 5 93 27 L72 47 Q76 62 95 51 " +
        "Q112 36 123 45 L172 82 Q181 97 165 96 L148 80 M165 96 Q167 109 154 106 " +
        "L136 90 M154 106 Q151 118 140 113 L127 101 M140 113 Q129 124 115 113 " +
        "M2 63 Q32 68 51 80 M171 80 Q193 68 222 64 " +
        "M51 80 Q59 70 68 80 Q78 74 84 85 Q96 81 99 96 Q113 92 115 105 " +
        "Q115 122 99 113 Q89 119 81 106 Q68 109 65 96 Q48 98 51 80 Z"

internal fun isRedesignedWalletBrand(brand: CardBrand): Boolean = when (brand) {
    CardBrand.MERCADO_PAGO,
    CardBrand.BANCO_DO_BRASIL,
    CardBrand.C6,
    CardBrand.INTER,
    CardBrand.ITAU,
    CardBrand.SANTANDER -> true

    else -> false
}

internal fun DrawScope.measureFittedSingleLine(
    textMeasurer: TextMeasurer,
    text: String,
    style: TextStyle,
    fontSizePx: Float,
    maxWidth: Float,
): TextLayoutResult {
    val constraintWidth = (maxWidth - 1f).toInt().coerceAtLeast(1)
    val naturalLayout = textMeasurer.measure(
        text = text,
        style = style.copy(fontSize = fontSizePx.toSp()),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
    val fittedSizePx = if (naturalLayout.size.width > constraintWidth) {
        fontSizePx * (constraintWidth.toFloat() / naturalLayout.size.width.toFloat())
    } else {
        fontSizePx
    }
    return textMeasurer.measure(
        text = text,
        style = style.copy(fontSize = fittedSizePx.toSp()),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        softWrap = false,
        constraints = Constraints(maxWidth = constraintWidth),
    )
}

internal fun DrawScope.drawWalletBrandFace(
    brand: CardBrand,
    network: String,
    textMeasurer: TextMeasurer,
) {
    when (brand) {
        CardBrand.MERCADO_PAGO -> drawMercadoPagoFace(network, textMeasurer)
        CardBrand.BANCO_DO_BRASIL -> drawBancoDoBrasilFace(network, textMeasurer)
        CardBrand.C6 -> drawC6Face(network, textMeasurer)
        CardBrand.INTER -> drawInterFace(network, textMeasurer)
        CardBrand.ITAU -> drawItauFace(network, textMeasurer)
        else -> Unit
    }
}

private enum class WalletNetworkKind {
    VISA,
    MASTERCARD,
    OTHER,
}

private fun walletNetworkKind(brand: CardBrand, network: String): WalletNetworkKind {
    val normalized = network.trim()
    if (normalized.isEmpty()) {
        return when (brand) {
            CardBrand.MERCADO_PAGO,
            CardBrand.BANCO_DO_BRASIL -> WalletNetworkKind.VISA

            CardBrand.C6,
            CardBrand.INTER,
            CardBrand.ITAU -> WalletNetworkKind.MASTERCARD

            else -> WalletNetworkKind.OTHER
        }
    }
    return when {
        normalized.contains("master", ignoreCase = true) -> WalletNetworkKind.MASTERCARD
        normalized.contains("visa", ignoreCase = true) -> WalletNetworkKind.VISA
        else -> WalletNetworkKind.OTHER
    }
}

private fun DrawScope.drawMercadoPagoFace(
    network: String,
    textMeasurer: TextMeasurer,
) {
    val width = size.width
    val height = size.height

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF17181B), Color(0xFF070809)),
            start = Offset.Zero,
            end = Offset(width, height),
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF777C82).copy(alpha = 0.62f),
                Color(0xFF3B3E43).copy(alpha = 0.26f),
                Color.Transparent,
            ),
            center = Offset(width * 0.12f, height * 0.45f),
            radius = width * 0.84f,
        ),
    )
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.07f),
                Color.Transparent,
            ),
            start = Offset(0f, height * 0.04f),
            end = Offset(width, height * 0.52f),
        ),
    )

    val ovalLeft = width * 0.28f
    val ovalTop = height * 0.115f
    val ovalWidth = width * 0.44f
    val ovalHeight = height * 0.47f

    drawOval(
        color = Color(0xFF3A3E43),
        topLeft = Offset(ovalLeft, ovalTop),
        size = Size(ovalWidth, ovalHeight),
        style = Stroke(width = width * 0.0045f),
    )
    drawMercadoPagoMark(
        left = ovalLeft,
        top = ovalTop,
        width = ovalWidth,
        height = ovalHeight,
    )

    val wordmarkStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        color = Color(0xFFCED2D7),
        fontWeight = FontWeight.Bold,
        lineHeight = (width * 0.074f).toSp(),
    )
    val left = width * 0.075f
    val wordmarkBottom = height * 0.92f
    val mercadoLayout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = "mercado",
        style = wordmarkStyle,
        fontSizePx = width * 0.074f,
        maxWidth = width * 0.52f,
    )
    val pagoLayout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = "pago",
        style = wordmarkStyle,
        fontSizePx = width * 0.074f,
        maxWidth = width * 0.52f,
    )
    val pagoTop = wordmarkBottom - pagoLayout.size.height
    val pagoBaseline = pagoTop + pagoLayout.getLineBaseline(0)
    val mercadoTop = pagoBaseline - width * 0.073f - mercadoLayout.getLineBaseline(0)
    drawText(textLayoutResult = mercadoLayout, topLeft = Offset(left, mercadoTop))
    drawText(textLayoutResult = pagoLayout, topLeft = Offset(left, pagoTop))

    val markRight = width * 0.925f
    val markBottom = height * 0.90f
    val markMaxWidth = width * 0.25f
    when (walletNetworkKind(CardBrand.MERCADO_PAGO, network)) {
        WalletNetworkKind.VISA -> drawVisaWordmark(
            textMeasurer = textMeasurer,
            color = Color(0xFFD2D6DB),
            right = markRight,
            bottom = markBottom,
            maxWidth = markMaxWidth,
            fontSizePx = width * 0.125f,
        )

        WalletNetworkKind.MASTERCARD -> {
            val markWidth = width * 0.20f
            drawMastercardMonochromeMark(
                left = markRight - markWidth,
                top = markBottom - markWidth * 0.68f,
                totalWidth = markWidth,
            )
        }

        WalletNetworkKind.OTHER -> drawOtherNetworkWordmark(
            textMeasurer = textMeasurer,
            text = network,
            color = Color(0xFFD2D6DB),
            right = markRight,
            bottom = markBottom,
            maxWidth = markMaxWidth,
            fontSizePx = width * 0.085f,
        )
    }
}

private fun DrawScope.drawMercadoPagoMark(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
) {
    val markPath = PathParser().parsePathString(MERCADO_PAGO_MARK_PATH).toPath()
    withTransform({
        translate(left = left, top = top)
        scale(
            scaleX = width / 224f,
            scaleY = height / 148f,
            pivot = Offset.Zero,
        )
    }) {
        drawPath(
            path = markPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF666C72), Color(0xFF090C10)),
                start = Offset.Zero,
                end = Offset(224f, 148f),
            ),
            style = Stroke(
                width = 5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private fun DrawScope.drawBancoDoBrasilFace(
    network: String,
    textMeasurer: TextMeasurer,
) {
    val width = size.width
    val height = size.height
    val background = Color(0xFFF8E600)
    val gold = Color(0xFFAE8A00)

    drawRect(background)

    val symbolLeft = width * 0.075f
    val symbolTop = height * 0.115f
    val symbolSize = width * 0.12f
    val symbolPath = PathParser().parsePathString(BANCO_DO_BRASIL_SYMBOL_PATH).toPath()
    withTransform({
        translate(left = symbolLeft, top = symbolTop)
        scale(
            scaleX = symbolSize / 32f,
            scaleY = symbolSize / 32f,
            pivot = Offset.Zero,
        )
    }) {
        drawPath(symbolPath, gold)
    }

    val ourocardLayout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = "ourocard",
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = gold,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.1).sp,
        ),
        fontSizePx = width * 0.054f,
        maxWidth = width * 0.32f,
    )
    drawText(
        textLayoutResult = ourocardLayout,
        topLeft = Offset(width * 0.925f - ourocardLayout.size.width, height * 0.11f),
    )

    val chevron = Path().apply {
        moveTo(0f, height * 0.70f)
        lineTo(width * 0.55f, height * 0.45f)
        lineTo(width, height * 0.64f)
    }
    drawPath(
        path = chevron,
        color = gold.copy(alpha = 0.90f),
        style = Stroke(
            width = width * 0.0055f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )

    val markRight = width * 0.925f
    val markBottom = height * 0.90f
    val markMaxWidth = width * 0.24f
    when (walletNetworkKind(CardBrand.BANCO_DO_BRASIL, network)) {
        WalletNetworkKind.VISA -> drawVisaWordmark(
            textMeasurer = textMeasurer,
            color = gold,
            right = markRight,
            bottom = markBottom,
            maxWidth = markMaxWidth,
            fontSizePx = width * 0.125f,
        )

        WalletNetworkKind.MASTERCARD -> {
            val markWidth = width * 0.20f
            drawMastercardMark(
                left = markRight - markWidth,
                top = markBottom - markWidth * 0.68f,
                totalWidth = markWidth,
            )
        }

        WalletNetworkKind.OTHER -> drawOtherNetworkWordmark(
            textMeasurer = textMeasurer,
            text = network,
            color = Color(0xFF3B3100),
            right = markRight,
            bottom = markBottom,
            maxWidth = markMaxWidth,
            fontSizePx = width * 0.085f,
        )
    }
}

private fun DrawScope.drawC6Face(
    network: String,
    textMeasurer: TextMeasurer,
) {
    val width = size.width
    val height = size.height

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF18191C), Color(0xFF0A0B0C)),
            start = Offset.Zero,
            end = Offset(width, height),
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF2C2E33).copy(alpha = 0.55f),
                Color.Transparent,
            ),
            center = Offset(width * 0.84f, height * 0.10f),
            radius = width * 0.78f,
        ),
    )

    val markLeft = width * 0.075f
    val markBottom = height * 0.91f
    when (walletNetworkKind(CardBrand.C6, network)) {
        WalletNetworkKind.MASTERCARD -> {
            val markWidth = width * 0.15f
            val markHeight = markWidth * 0.68f
            val labelLayout = measureFittedSingleLine(
                textMeasurer = textMeasurer,
                text = "mastercard",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    color = Color(0xFFE3E5E8),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                ),
                fontSizePx = width * 0.032f,
                maxWidth = width * 0.18f,
            )
            val labelTop = markBottom - labelLayout.size.height
            val markTop = labelTop - height * 0.012f - markHeight
            drawMastercardMonochromeMark(
                left = markLeft,
                top = markTop,
                totalWidth = markWidth,
            )
            drawText(
                textLayoutResult = labelLayout,
                topLeft = Offset(
                    markLeft + (markWidth - labelLayout.size.width) / 2f,
                    labelTop,
                ),
            )
        }

        WalletNetworkKind.VISA -> drawVisaWordmark(
            textMeasurer = textMeasurer,
            color = Color(0xFFF0F1F3),
            left = markLeft,
            bottom = markBottom,
            maxWidth = width * 0.22f,
            fontSizePx = width * 0.115f,
        )

        WalletNetworkKind.OTHER -> drawOtherNetworkWordmark(
            textMeasurer = textMeasurer,
            text = network,
            color = Color(0xFFE3E5E8),
            left = markLeft,
            bottom = markBottom,
            maxWidth = width * 0.24f,
            fontSizePx = width * 0.075f,
        )
    }

    val bankRight = width * 0.925f
    val bankBottom = height * 0.90f
    val c6SizePx = width * 0.066f
    val c6Layout = textMeasurer.measure(
        text = "C6",
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = c6SizePx.toSp(),
            letterSpacing = (-0.3).sp,
        ),
        maxLines = 1,
        softWrap = false,
    )
    val bankLayout = textMeasurer.measure(
        text = "BANK",
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = Color.White,
            fontWeight = FontWeight.Light,
            fontSize = c6SizePx.toSp(),
            letterSpacing = 0.2.sp,
        ),
        maxLines = 1,
        softWrap = false,
    )
    val totalWidth = c6Layout.size.width + bankLayout.size.width
    val bankLeft = bankRight - totalWidth
    val bankTop = bankBottom - maxOf(c6Layout.size.height, bankLayout.size.height)
    drawText(textLayoutResult = c6Layout, topLeft = Offset(bankLeft, bankTop))
    drawText(
        textLayoutResult = bankLayout,
        topLeft = Offset(bankLeft + c6Layout.size.width, bankTop),
    )
}

private fun DrawScope.drawInterFace(
    network: String,
    textMeasurer: TextMeasurer,
) {
    val width = size.width
    val height = size.height

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFF7C00), Color(0xFFFF5900)),
            start = Offset.Zero,
            end = Offset(width, height),
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFB760).copy(alpha = 0.78f),
                Color(0xFFFF7C00).copy(alpha = 0f),
            ),
            center = Offset(width * 0.16f, height * 0.10f),
            radius = width * 1.05f,
        ),
    )
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFD9AD).copy(alpha = 0.32f),
                Color.Transparent,
            ),
            center = Offset(width * 0.88f, height * 0.94f),
            radius = width * 0.62f,
        ),
    )

    val markRight = width * 0.925f
    val markTop = height * 0.10f
    val interLayout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = "Inter",
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.4).sp,
        ),
        fontSizePx = width * 0.090f,
        maxWidth = width * 0.38f,
    )
    val interLeft = markRight - interLayout.size.width
    val rayRadius = width * 0.052f
    val rayEnd = Offset(
        x = interLeft - width * 0.014f,
        y = markTop + interLayout.size.height * 0.82f,
    )
    val rayCount = 7
    repeat(rayCount) { index ->
        val angle = PI + (PI / 2.0) * (index.toDouble() / (rayCount - 1))
        drawLine(
            color = Color.White,
            start = Offset(
                x = rayEnd.x + cos(angle).toFloat() * rayRadius,
                y = rayEnd.y + sin(angle).toFloat() * rayRadius,
            ),
            end = rayEnd,
            strokeWidth = width * 0.005f,
            cap = StrokeCap.Round,
        )
    }
    drawText(
        textLayoutResult = interLayout,
        topLeft = Offset(interLeft, markTop),
    )

    val flagRight = width * 0.925f
    val flagBottom = height * 0.89f
    when (walletNetworkKind(CardBrand.INTER, network)) {
        WalletNetworkKind.MASTERCARD -> {
            val markWidth = width * 0.16f
            drawMastercardMark(
                left = flagRight - markWidth,
                top = flagBottom - markWidth * 0.68f,
                totalWidth = markWidth,
            )
        }

        WalletNetworkKind.VISA -> drawVisaWordmark(
            textMeasurer = textMeasurer,
            color = Color.White,
            right = flagRight,
            bottom = flagBottom,
            maxWidth = width * 0.22f,
            fontSizePx = width * 0.125f,
        )

        WalletNetworkKind.OTHER -> drawOtherNetworkWordmark(
            textMeasurer = textMeasurer,
            text = network,
            color = Color.White,
            right = flagRight,
            bottom = flagBottom,
            maxWidth = width * 0.24f,
            fontSizePx = width * 0.085f,
        )
    }
}

private fun DrawScope.drawItauFace(
    network: String,
    textMeasurer: TextMeasurer,
) {
    val width = size.width
    val height = size.height
    val background = Color(0xFFFF5700)

    drawRect(background)

    val flagLeft = width * 0.075f
    val flagTop = height * 0.10f
    val flagWidth = width * 0.15f
    val flagHeight = flagWidth * 0.68f
    val networkKind = walletNetworkKind(CardBrand.ITAU, network)
    when (networkKind) {
        WalletNetworkKind.MASTERCARD -> drawMastercardMark(
            left = flagLeft,
            top = flagTop,
            totalWidth = flagWidth,
        )

        WalletNetworkKind.VISA -> drawVisaWordmark(
            textMeasurer = textMeasurer,
            color = Color.White,
            left = flagLeft,
            bottom = flagTop + flagHeight,
            maxWidth = flagWidth,
            fontSizePx = width * 0.080f,
        )

        WalletNetworkKind.OTHER -> drawOtherNetworkWordmark(
            textMeasurer = textMeasurer,
            text = network,
            color = Color.White,
            left = flagLeft,
            bottom = flagTop + flagHeight,
            maxWidth = flagWidth,
            fontSizePx = width * 0.060f,
        )
    }

    val sealSide = height * 0.27f
    val sealLeft = (width - sealSide) / 2f
    val sealTop = height * 0.72f - sealSide / 2f
    drawRoundRect(
        color = Color(0xFF002677),
        topLeft = Offset(sealLeft, sealTop),
        size = Size(sealSide, sealSide),
        cornerRadius = CornerRadius(sealSide * 0.12f),
    )
    val itauLayout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = "itaú",
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = Color.White,
            fontWeight = FontWeight.Bold,
        ),
        fontSizePx = sealSide * 0.37f,
        maxWidth = sealSide * 0.82f,
    )
    drawText(
        textLayoutResult = itauLayout,
        topLeft = Offset(
            sealLeft + (sealSide - itauLayout.size.width) / 2f,
            sealTop + sealSide * 0.60f - itauLayout.size.height / 2f,
        ),
    )
}

internal fun DrawScope.drawVisaWordmark(
    textMeasurer: TextMeasurer,
    color: Color,
    bottom: Float,
    maxWidth: Float,
    fontSizePx: Float,
    right: Float? = null,
    left: Float? = null,
) {
    val layout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = "VISA",
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = color,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            letterSpacing = (-0.5).sp,
        ),
        fontSizePx = fontSizePx,
        maxWidth = maxWidth,
    )
    val x = if (right != null) right - layout.size.width else left ?: 0f
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(x, bottom - layout.size.height),
    )
}

internal fun DrawScope.drawOtherNetworkWordmark(
    textMeasurer: TextMeasurer,
    text: String,
    color: Color,
    bottom: Float,
    maxWidth: Float,
    fontSizePx: Float,
    right: Float? = null,
    left: Float? = null,
) {
    val layout = measureFittedSingleLine(
        textMeasurer = textMeasurer,
        text = text.trim(),
        style = TextStyle(
            fontFamily = FontFamily.SansSerif,
            color = color,
            fontWeight = FontWeight.ExtraBold,
        ),
        fontSizePx = fontSizePx,
        maxWidth = maxWidth,
    )
    val x = if (right != null) right - layout.size.width else left ?: 0f
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(x, bottom - layout.size.height),
    )
}

private fun DrawScope.drawMastercardMonochromeMark(
    left: Float,
    top: Float,
    totalWidth: Float,
    leftColor: Color = Color(0xFF9DA1A8),
    rightColor: Color = Color(0xFFF3F4F6),
    overlapColor: Color = Color(0xFFCBCFD4),
) {
    val radius = totalWidth * 0.34f
    val centerY = top + radius
    val leftCenter = Offset(left + radius, centerY)
    val rightCenter = Offset(left + totalWidth - radius, centerY)
    drawCircle(leftColor, radius = radius, center = leftCenter)
    drawCircle(rightColor, radius = radius, center = rightCenter)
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
        drawCircle(overlapColor, radius = radius, center = rightCenter)
    }
}
