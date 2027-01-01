package com.clearly.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer

private val ArtMintLight = Color(0xFFD6FBEA)
private val ArtMint = Color(0xFF8DE6C4)
private val ArtMintMid = Color(0xFF65CBAA)
private val ArtMintShadow = Color(0xFF378D72)
private val ArtMintDeep = Color(0xFF1E5F4B)
private val ArtLimeLight = Color(0xFFECFFB2)
private val ArtLime = Color(0xFFD4FF68)
private val ArtLimeMid = Color(0xFFB4E548)
private val ArtLimeShadow = Color(0xFF7FAF26)
private val ArtLimeDeep = Color(0xFF4F7815)
private val ArtSparkle = Color(0xFFFFF0DA)

@Composable
internal fun LoanBankIllustration(modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val coinTextStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold)
    Canvas(modifier.semantics { contentDescription = "Ilustração de banco com moedas" }) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF3DA37D).copy(alpha = 0.34f), Color.Transparent),
                center = Offset(width * 0.52f, height * 0.42f),
                radius = maxOf(width, height) * 0.48f,
            ),
            radius = maxOf(width, height) * 0.48f,
            center = Offset(width * 0.52f, height * 0.42f),
        )

        drawHill(width, height)

        val bankWidth = minOf(width * 0.90f, height * 1.00f)
        val bankHeight = bankWidth * 0.76f
        val bankLeft = (width - bankWidth) / 2f
        val bankBaseY = height * 0.78f
        val bankTop = bankBaseY - bankHeight

        drawOval(
            color = Color(0xFF08241B).copy(alpha = 0.38f),
            topLeft = Offset(bankLeft + bankWidth * 0.01f, bankBaseY - bankHeight * 0.02f),
            size = Size(bankWidth * 0.98f, bankHeight * 0.16f),
        )
        drawClassicBank(bankLeft, bankTop, bankWidth, bankHeight)

        val coinWidth = bankWidth * 0.36f
        val stackCenterX = (bankLeft + bankWidth * 0.14f)
            .coerceIn(coinWidth * 0.55f, width - coinWidth * 0.55f)
        drawCoinStack(
            centerX = stackCenterX,
            bottomY = height * 0.94f,
            coinWidth = coinWidth,
            coinHeight = coinWidth * 0.38f,
            coinThickness = coinWidth * 0.075f,
            count = 4,
        )

        val standingRadius = bankWidth * 0.16f
        val standingCenterX = (bankLeft + bankWidth * 0.86f)
            .coerceAtMost(width - standingRadius - width * 0.03f)
        drawStandingCoin(
            center = Offset(standingCenterX, height * 0.83f),
            radius = standingRadius,
            textMeasurer = textMeasurer,
            textStyle = coinTextStyle,
        )

        drawSparkle(
            center = Offset(width * 0.14f, height * 0.22f),
            radius = width * 0.045f,
            color = ArtSparkle.copy(alpha = 0.88f),
        )
        drawSparkle(
            center = Offset(width * 0.84f, height * 0.18f),
            radius = width * 0.034f,
            color = ArtMintLight.copy(alpha = 0.80f),
        )
        drawSparkle(
            center = Offset(width * 0.78f, height * 0.52f),
            radius = width * 0.022f,
            color = ArtSparkle.copy(alpha = 0.65f),
        )
        drawCircle(ArtSparkle.copy(alpha = 0.55f), radius = width * 0.009f, center = Offset(width * 0.24f, height * 0.14f))
        drawCircle(ArtMint.copy(alpha = 0.6f), radius = width * 0.008f, center = Offset(width * 0.70f, height * 0.10f))
    }
}

private fun DrawScope.drawHill(width: Float, height: Float) {
    val hill = Path().apply {
        moveTo(0f, height * 0.80f)
        cubicTo(width * 0.18f, height * 0.68f, width * 0.38f, height * 0.72f, width * 0.56f, height * 0.78f)
        cubicTo(width * 0.72f, height * 0.84f, width * 0.88f, height * 0.70f, width, height * 0.65f)
        lineTo(width, height)
        lineTo(0f, height)
        close()
    }
    drawPath(
        path = hill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF256D52), Color(0xFF123E2F)),
            startY = height * 0.64f,
            endY = height,
        ),
    )
    val frontHill = Path().apply {
        moveTo(0f, height * 0.92f)
        quadraticTo(width * 0.30f, height * 0.84f, width * 0.62f, height * 0.92f)
        quadraticTo(width * 0.82f, height * 0.97f, width, height * 0.88f)
        lineTo(width, height)
        lineTo(0f, height)
        close()
    }
    drawPath(frontHill, Color(0xFF0B2E22).copy(alpha = 0.55f))
}

private fun DrawScope.drawClassicBank(left: Float, top: Float, width: Float, height: Float) {
    fun x(fraction: Float): Float = left + width * fraction
    fun y(fraction: Float): Float = top + height * fraction

    // Frontão triangular com brilho e sombra interna.
    val pediment = Path().apply {
        moveTo(x(0.50f), y(0.00f))
        lineTo(x(0.97f), y(0.29f))
        lineTo(x(0.03f), y(0.29f))
        close()
    }
    drawPath(
        path = pediment,
        brush = Brush.verticalGradient(
            colors = listOf(ArtMintLight, ArtMint, ArtMintMid),
            startY = y(0f),
            endY = y(0.30f),
        ),
    )
    val innerPediment = Path().apply {
        moveTo(x(0.50f), y(0.075f))
        lineTo(x(0.83f), y(0.265f))
        lineTo(x(0.17f), y(0.265f))
        close()
    }
    drawPath(innerPediment, color = ArtMintMid.copy(alpha = 0.42f))
    drawPath(innerPediment, color = ArtMintShadow.copy(alpha = 0.34f), style = Stroke(width * 0.008f))
    drawPath(pediment, color = ArtMintShadow.copy(alpha = 0.55f), style = Stroke(width * 0.011f))
    drawCircle(
        color = ArtMintLight,
        radius = width * 0.048f,
        center = Offset(x(0.50f), y(0.185f)),
    )
    drawCircle(
        color = ArtMintShadow.copy(alpha = 0.72f),
        radius = width * 0.048f,
        center = Offset(x(0.50f), y(0.185f)),
        style = Stroke(width * 0.010f),
    )

    // Entablamento.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(ArtMintLight, ArtMintMid),
            startY = y(0.29f),
            endY = y(0.37f),
        ),
        topLeft = Offset(x(0.055f), y(0.29f)),
        size = Size(width * 0.89f, height * 0.08f),
    )
    drawRect(
        color = ArtMintShadow.copy(alpha = 0.7f),
        topLeft = Offset(x(0.055f), y(0.365f)),
        size = Size(width * 0.89f, height * 0.012f),
    )

    // Parede interna escura para dar profundidade às colunas.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF2C745C), Color(0xFF1C5442)),
            startY = y(0.37f),
            endY = y(0.81f),
        ),
        topLeft = Offset(x(0.10f), y(0.37f)),
        size = Size(width * 0.80f, height * 0.44f),
    )

    // Porta central.
    val door = Path().apply {
        moveTo(x(0.425f), y(0.79f))
        lineTo(x(0.425f), y(0.60f))
        quadraticTo(x(0.50f), y(0.50f), x(0.575f), y(0.60f))
        lineTo(x(0.575f), y(0.79f))
        close()
    }
    drawPath(door, color = Color(0xFF123D30))
    drawPath(door, color = ArtMintDeep.copy(alpha = 0.55f), style = Stroke(width * 0.007f))

    // Colunas clássicas com realces, sombras e frisos.
    val columnCenters = listOf(0.20f, 0.40f, 0.60f, 0.80f)
    val shaftHalfWidth = 0.052f
    columnCenters.forEach { center ->
        val shaftLeft = x(center - shaftHalfWidth)
        val shaftRight = x(center + shaftHalfWidth)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(ArtMintLight, ArtMint, ArtMintShadow),
                startX = shaftLeft,
                endX = shaftRight,
            ),
            topLeft = Offset(shaftLeft, y(0.41f)),
            size = Size(shaftRight - shaftLeft, height * 0.34f),
        )
        drawLine(
            color = Color.White.copy(alpha = 0.38f),
            start = Offset(shaftLeft + width * 0.012f, y(0.42f)),
            end = Offset(shaftLeft + width * 0.012f, y(0.74f)),
            strokeWidth = width * 0.006f,
        )
        drawLine(
            color = ArtMintDeep.copy(alpha = 0.35f),
            start = Offset(x(center - 0.014f), y(0.42f)),
            end = Offset(x(center - 0.014f), y(0.74f)),
            strokeWidth = width * 0.005f,
        )
        drawLine(
            color = ArtMintDeep.copy(alpha = 0.28f),
            start = Offset(x(center + 0.014f), y(0.42f)),
            end = Offset(x(center + 0.014f), y(0.74f)),
            strokeWidth = width * 0.005f,
        )
        // Capitel.
        drawRoundRect(
            color = ArtMintLight,
            topLeft = Offset(x(center - 0.070f), y(0.37f)),
            size = Size(width * 0.14f, height * 0.048f),
            cornerRadius = CornerRadius(width * 0.007f),
        )
        drawRect(
            color = ArtMintShadow.copy(alpha = 0.72f),
            topLeft = Offset(x(center - 0.070f), y(0.412f)),
            size = Size(width * 0.14f, height * 0.010f),
        )
        // Base da coluna.
        drawRoundRect(
            color = ArtMintMid,
            topLeft = Offset(x(center - 0.072f), y(0.745f)),
            size = Size(width * 0.144f, height * 0.055f),
            cornerRadius = CornerRadius(width * 0.007f),
        )
        drawRect(
            color = ArtMintLight.copy(alpha = 0.76f),
            topLeft = Offset(x(center - 0.072f), y(0.745f)),
            size = Size(width * 0.144f, height * 0.014f),
        )
        drawRect(
            color = ArtMintShadow.copy(alpha = 0.62f),
            topLeft = Offset(x(center - 0.072f), y(0.792f)),
            size = Size(width * 0.144f, height * 0.010f),
        )
    }

    // Plataforma e degraus.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(ArtMintLight, ArtMintMid),
            startY = y(0.80f),
            endY = y(0.86f),
        ),
        topLeft = Offset(x(0.035f), y(0.80f)),
        size = Size(width * 0.93f, height * 0.06f),
    )
    drawRect(
        color = ArtMintShadow.copy(alpha = 0.65f),
        topLeft = Offset(x(0.035f), y(0.855f)),
        size = Size(width * 0.93f, height * 0.012f),
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(ArtMintMid, ArtMintLight, ArtMintMid),
            startX = x(0.00f),
            endX = x(1.00f),
        ),
        topLeft = Offset(x(0.00f), y(0.86f)),
        size = Size(width * 1.00f, height * 0.065f),
    )
    drawRect(
        color = ArtMintShadow.copy(alpha = 0.7f),
        topLeft = Offset(x(0.00f), y(0.918f)),
        size = Size(width * 1.00f, height * 0.014f),
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(ArtMintShadow, ArtMintMid, ArtMintShadow),
            startX = x(-0.02f),
            endX = x(1.02f),
        ),
        topLeft = Offset(x(-0.02f), y(0.92f)),
        size = Size(width * 1.04f, height * 0.08f),
        alpha = 0.95f,
    )
    drawRect(
        color = ArtMintLight.copy(alpha = 0.45f),
        topLeft = Offset(x(-0.02f), y(0.92f)),
        size = Size(width * 1.04f, height * 0.012f),
    )
}

private fun DrawScope.drawCoinStack(
    centerX: Float,
    bottomY: Float,
    coinWidth: Float,
    coinHeight: Float,
    coinThickness: Float,
    count: Int,
) {
    val step = coinThickness * 0.94f
    for (index in 0 until count) {
        val top = bottomY - coinHeight - index * step
        val left = centerX - coinWidth / 2f
        drawOval(
            color = ArtLimeDeep.copy(alpha = 0.85f),
            topLeft = Offset(left, top + coinThickness),
            size = Size(coinWidth, coinHeight),
        )
        drawOval(
            color = ArtLimeShadow,
            topLeft = Offset(left, top + coinThickness * 0.48f),
            size = Size(coinWidth, coinHeight),
        )
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(ArtLimeLight, ArtLime, ArtLimeMid),
                startY = top,
                endY = top + coinHeight,
            ),
            topLeft = Offset(left, top),
            size = Size(coinWidth, coinHeight),
        )
        drawOval(
            color = ArtLimeShadow.copy(alpha = 0.9f),
            topLeft = Offset(left, top),
            size = Size(coinWidth, coinHeight),
            style = Stroke(width = (coinWidth * 0.032f).coerceAtLeast(1f)),
        )
        drawOval(
            color = ArtLimeLight.copy(alpha = 0.8f),
            topLeft = Offset(left + coinWidth * 0.16f, top + coinHeight * 0.16f),
            size = Size(coinWidth * 0.68f, coinHeight * 0.42f),
            style = Stroke(width = (coinWidth * 0.022f).coerceAtLeast(0.8f)),
        )
    }
}

private fun DrawScope.drawStandingCoin(
    center: Offset,
    radius: Float,
    textMeasurer: TextMeasurer,
    textStyle: TextStyle,
) {
    rotate(degrees = -8f, pivot = center) {
        drawCircle(
            color = ArtLimeDeep.copy(alpha = 0.9f),
            radius = radius,
            center = Offset(center.x - radius * 0.11f, center.y + radius * 0.075f),
        )
        drawCircle(
            color = ArtLimeShadow,
            radius = radius,
            center = Offset(center.x - radius * 0.055f, center.y + radius * 0.035f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ArtLimeLight, ArtLime, ArtLimeMid),
                center = Offset(center.x - radius * 0.25f, center.y - radius * 0.28f),
                radius = radius * 1.45f,
            ),
            radius = radius,
            center = center,
        )
        drawCircle(
            color = ArtLimeShadow.copy(alpha = 0.95f),
            radius = radius,
            center = center,
            style = Stroke(width = radius * 0.085f),
        )
        drawCircle(
            color = ArtLimeLight.copy(alpha = 0.72f),
            radius = radius * 0.77f,
            center = center,
            style = Stroke(width = radius * 0.045f),
        )
        drawArc(
            color = Color.White.copy(alpha = 0.52f),
            startAngle = -155f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.78f, center.y - radius * 0.78f),
            size = Size(radius * 1.56f, radius * 1.56f),
            style = Stroke(width = radius * 0.075f, cap = StrokeCap.Round),
        )
        val symbolStyle = textStyle.copy(
            color = ArtLimeDeep,
            fontSize = (radius * 1.24f).toSp(),
            lineHeight = (radius * 1.3f).toSp(),
        )
        val layout = textMeasurer.measure(
            text = "\$",
            style = symbolStyle,
            maxLines = 1,
            softWrap = false,
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                center.x - layout.size.width / 2f,
                center.y - layout.size.height / 2f,
            ),
        )
    }
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}
