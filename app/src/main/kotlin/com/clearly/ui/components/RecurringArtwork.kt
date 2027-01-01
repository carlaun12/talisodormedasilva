package com.clearly.ui.components

import androidx.compose.foundation.Canvas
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val RecMintLight = Color(0xFFD6FBEA)
private val RecMint = Color(0xFF8DE6C4)
private val RecMintMid = Color(0xFF65CBAA)
private val RecMintShadow = Color(0xFF378D72)
private val RecMintDeep = Color(0xFF1E5F4B)
private val RecCoral = Color(0xFFFF7A63)
private val RecCoralLight = Color(0xFFFFB5A6)
private val RecCoralShadow = Color(0xFFB94331)
private val RecYellow = Color(0xFFFFD45F)
private val RecYellowLight = Color(0xFFFFF1B8)
private val RecYellowShadow = Color(0xFFB98316)
private val RecLimeLight = Color(0xFFECFFB2)
private val RecLime = Color(0xFFD4FF68)
private val RecLimeMid = Color(0xFFB4E548)
private val RecLimeShadow = Color(0xFF7FAF26)
private val RecLimeDeep = Color(0xFF4F7815)
private val RecCream = Color(0xFFFFF0DA)

private enum class TicketIcon { PLAY, BAG, BOT }

@Composable
internal fun RecurringSummaryIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = "Ilustração de recibos, relógio e moedas" }) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF3DA37D).copy(alpha = 0.30f), Color.Transparent),
                center = Offset(width * 0.62f, height * 0.42f),
                radius = maxOf(width, height) * 0.54f,
            ),
            radius = maxOf(width, height) * 0.54f,
            center = Offset(width * 0.62f, height * 0.42f),
        )

        drawRecurringHills(width, height)

        // Recibos em cascata vertical, com símbolos de cada serviço.
        val ticketWidth = min(width * 0.40f, height * 0.50f)
        val ticketHeight = ticketWidth * 0.72f
        val cascadeX = width * 0.68f
        drawTicket(
            center = Offset(cascadeX - ticketWidth * 0.06f, height * 0.23f),
            width = ticketWidth,
            height = ticketHeight,
            angle = -10f,
            baseColor = RecCoral,
            lightColor = RecCoralLight,
            shadowColor = RecCoralShadow,
            icon = TicketIcon.PLAY,
        )
        drawTicket(
            center = Offset(cascadeX + ticketWidth * 0.12f, height * 0.44f),
            width = ticketWidth,
            height = ticketHeight,
            angle = 7f,
            baseColor = RecYellow,
            lightColor = RecYellowLight,
            shadowColor = RecYellowShadow,
            icon = TicketIcon.BAG,
        )
        drawTicket(
            center = Offset(cascadeX - ticketWidth * 0.02f, height * 0.65f),
            width = ticketWidth,
            height = ticketHeight,
            angle = -4f,
            baseColor = RecMint,
            lightColor = RecMintLight,
            shadowColor = RecMintShadow,
            icon = TicketIcon.BOT,
        )

        // Relógio maior, à frente da cascata.
        drawMintClock(
            center = Offset(width * 0.36f, height * 0.44f),
            radius = min(width * 0.25f, height * 0.30f),
        )

        // Moedas na base.
        val coinWidth = min(ticketWidth * 0.48f, width * 0.19f)
        drawRecurringCoinStack(
            centerX = width * 0.80f,
            bottomY = height * 0.95f,
            coinWidth = coinWidth,
            coinHeight = coinWidth * 0.38f,
            coinThickness = coinWidth * 0.09f,
            count = 3,
        )
        drawRecurringCoin(
            center = Offset(width * 0.19f, height * 0.83f),
            radius = coinWidth * 0.34f,
        )
        drawSparkle(
            center = Offset(width * 0.16f, height * 0.18f),
            radius = width * 0.032f,
            color = RecCream.copy(alpha = 0.88f),
        )
        drawSparkle(
            center = Offset(width * 0.52f, height * 0.10f),
            radius = width * 0.022f,
            color = RecMintLight.copy(alpha = 0.82f),
        )
        drawCircle(
            color = RecCream.copy(alpha = 0.52f),
            radius = width * 0.008f,
            center = Offset(width * 0.90f, height * 0.16f),
        )
    }
}

private fun DrawScope.drawRecurringHills(width: Float, height: Float) {
    val backHill = Path().apply {
        moveTo(0f, height)
        cubicTo(
            width * 0.16f, height * 0.68f,
            width * 0.34f, height * 0.66f,
            width * 0.52f, height * 0.78f,
        )
        cubicTo(
            width * 0.68f, height * 0.88f,
            width * 0.84f, height * 0.68f,
            width, height * 0.74f,
        )
        cubicTo(
            width * 0.95f, height * 0.84f,
            width * 0.97f, height * 0.93f,
            width, height,
        )
        close()
    }
    drawPath(
        path = backHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF256D52), Color(0xFF123E2F)),
            startY = height * 0.64f,
            endY = height,
        ),
    )
    val frontHill = Path().apply {
        moveTo(0f, height)
        cubicTo(
            width * 0.18f, height * 0.86f,
            width * 0.32f, height * 0.82f,
            width * 0.50f, height * 0.90f,
        )
        cubicTo(
            width * 0.68f, height * 0.96f,
            width * 0.82f, height * 0.88f,
            width, height * 0.94f,
        )
        cubicTo(
            width * 0.96f, height * 0.96f,
            width * 0.98f, height * 0.98f,
            width, height,
        )
        close()
    }
    drawPath(frontHill, Color(0xFF0B2E22).copy(alpha = 0.58f))
}

private fun DrawScope.drawMintClock(center: Offset, radius: Float) {
    if (radius <= 0f) return
    drawCircle(
        color = Color(0xFF08241B).copy(alpha = 0.32f),
        radius = radius,
        center = Offset(center.x + radius * 0.08f, center.y + radius * 0.12f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(RecMintLight, RecMint, RecMintMid),
            center = Offset(center.x - radius * 0.35f, center.y - radius * 0.38f),
            radius = radius * 1.5f,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = RecMintShadow.copy(alpha = 0.92f),
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.13f),
    )
    drawCircle(
        color = RecCream.copy(alpha = 0.72f),
        radius = radius * 0.74f,
        center = center,
        style = Stroke(width = radius * 0.055f),
    )
    for (index in 0 until 12) {
        val angle = Math.toRadians(index * 30.0)
        val outer = radius * 0.66f
        val inner = if (index % 3 == 0) radius * 0.48f else radius * 0.56f
        drawLine(
            color = RecMintDeep.copy(alpha = if (index % 3 == 0) 0.85f else 0.48f),
            start = Offset(
                center.x + (cos(angle) * inner).toFloat(),
                center.y + (sin(angle) * inner).toFloat(),
            ),
            end = Offset(
                center.x + (cos(angle) * outer).toFloat(),
                center.y + (sin(angle) * outer).toFloat(),
            ),
            strokeWidth = (radius * if (index % 3 == 0) 0.085f else 0.05f).coerceAtLeast(1f),
            cap = StrokeCap.Round,
        )
    }
    val hourAngle = Math.toRadians(-55.0)
    drawLine(
        color = RecMintDeep,
        start = center,
        end = Offset(
            center.x + (cos(hourAngle) * radius * 0.38f).toFloat(),
            center.y + (sin(hourAngle) * radius * 0.38f).toFloat(),
        ),
        strokeWidth = (radius * 0.11f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
    )
    val minuteAngle = Math.toRadians(65.0)
    drawLine(
        color = RecMintDeep,
        start = center,
        end = Offset(
            center.x + (cos(minuteAngle) * radius * 0.52f).toFloat(),
            center.y + (sin(minuteAngle) * radius * 0.52f).toFloat(),
        ),
        strokeWidth = (radius * 0.085f).coerceAtLeast(1f),
        cap = StrokeCap.Round,
    )
    drawCircle(color = RecMintDeep, radius = radius * 0.10f, center = center)
    drawCircle(color = RecMintLight, radius = radius * 0.045f, center = center)
}

private fun DrawScope.drawTicket(
    center: Offset,
    width: Float,
    height: Float,
    angle: Float,
    baseColor: Color,
    lightColor: Color,
    shadowColor: Color,
    icon: TicketIcon,
) {
    rotate(degrees = angle, pivot = center) {
        val left = center.x - width / 2f
        val top = center.y - height / 2f
        val corner = CornerRadius(width * 0.17f)
        drawRoundRect(
            color = Color(0xFF08241B).copy(alpha = 0.24f),
            topLeft = Offset(left + width * 0.05f, top + height * 0.12f),
            size = Size(width, height),
            cornerRadius = corner,
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(lightColor, baseColor),
                startY = top,
                endY = top + height,
            ),
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = shadowColor.copy(alpha = 0.68f),
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = corner,
            style = Stroke(width = (width * 0.035f).coerceAtLeast(1f)),
        )
        // Picote do ticket, à esquerda do ícone.
        val perforationX = left + width * 0.22f
        val notchRadius = width * 0.055f
        drawCircle(color = Color(0xFF12382A).copy(alpha = 0.55f), radius = notchRadius, center = Offset(perforationX, top))
        drawCircle(color = Color(0xFF12382A).copy(alpha = 0.55f), radius = notchRadius, center = Offset(perforationX, top + height))
        drawLine(
            color = shadowColor.copy(alpha = 0.42f),
            start = Offset(perforationX, top + height * 0.14f),
            end = Offset(perforationX, top + height * 0.86f),
            strokeWidth = (width * 0.022f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round,
        )
        val iconCenter = Offset(center.x + width * 0.10f, center.y)
        val iconSize = min(width, height) * 0.46f
        drawTicketIcon(icon, iconCenter, iconSize, shadowColor)
    }
}

private fun DrawScope.drawTicketIcon(icon: TicketIcon, center: Offset, iconSize: Float, ink: Color) {
    when (icon) {
        TicketIcon.PLAY -> {
            val path = Path().apply {
                moveTo(center.x - iconSize * 0.26f, center.y - iconSize * 0.34f)
                lineTo(center.x + iconSize * 0.34f, center.y)
                lineTo(center.x - iconSize * 0.26f, center.y + iconSize * 0.34f)
                close()
            }
            drawPath(path, color = RecCream)
        }
        TicketIcon.BAG -> {
            val bodyWidth = iconSize * 0.70f
            val bodyHeight = iconSize * 0.56f
            val bodyLeft = center.x - bodyWidth / 2f
            val bodyTop = center.y - bodyHeight * 0.22f
            drawArc(
                color = ink,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(center.x - bodyWidth * 0.28f, center.y - iconSize * 0.46f),
                size = Size(bodyWidth * 0.56f, bodyWidth * 0.62f),
                style = Stroke(width = (iconSize * 0.11f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(bodyLeft, bodyTop),
                size = Size(bodyWidth, bodyHeight),
                cornerRadius = CornerRadius(iconSize * 0.12f),
            )
            drawCircle(color = RecYellowLight, radius = iconSize * 0.055f, center = Offset(center.x, center.y + iconSize * 0.03f))
        }
        TicketIcon.BOT -> {
            val headWidth = iconSize * 0.78f
            val headHeight = iconSize * 0.58f
            val left = center.x - headWidth / 2f
            val top = center.y - headHeight * 0.34f
            drawLine(
                color = RecMintDeep,
                start = Offset(center.x, top),
                end = Offset(center.x, top - iconSize * 0.18f),
                strokeWidth = (iconSize * 0.075f).coerceAtLeast(1f),
                cap = StrokeCap.Round,
            )
            drawCircle(color = RecMintDeep, radius = iconSize * 0.075f, center = Offset(center.x, top - iconSize * 0.20f))
            drawRoundRect(
                color = RecMintDeep,
                topLeft = Offset(left, top),
                size = Size(headWidth, headHeight),
                cornerRadius = CornerRadius(iconSize * 0.18f),
            )
            val eyeY = top + headHeight * 0.40f
            drawCircle(color = RecMintLight, radius = iconSize * 0.075f, center = Offset(left + headWidth * 0.30f, eyeY))
            drawCircle(color = RecMintLight, radius = iconSize * 0.075f, center = Offset(left + headWidth * 0.70f, eyeY))
            drawLine(
                color = RecMintLight.copy(alpha = 0.82f),
                start = Offset(left + headWidth * 0.34f, top + headHeight * 0.70f),
                end = Offset(left + headWidth * 0.66f, top + headHeight * 0.70f),
                strokeWidth = (iconSize * 0.065f).coerceAtLeast(1f),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawRecurringCoinStack(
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
            color = RecLimeDeep.copy(alpha = 0.85f),
            topLeft = Offset(left, top + coinThickness),
            size = Size(coinWidth, coinHeight),
        )
        drawOval(
            color = RecLimeShadow,
            topLeft = Offset(left, top + coinThickness * 0.48f),
            size = Size(coinWidth, coinHeight),
        )
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(RecLimeLight, RecLime, RecLimeMid),
                startY = top,
                endY = top + coinHeight,
            ),
            topLeft = Offset(left, top),
            size = Size(coinWidth, coinHeight),
        )
        drawOval(
            color = RecLimeShadow.copy(alpha = 0.9f),
            topLeft = Offset(left, top),
            size = Size(coinWidth, coinHeight),
            style = Stroke(width = (coinWidth * 0.032f).coerceAtLeast(1f)),
        )
        drawOval(
            color = RecLimeLight.copy(alpha = 0.8f),
            topLeft = Offset(left + coinWidth * 0.16f, top + coinHeight * 0.16f),
            size = Size(coinWidth * 0.68f, coinHeight * 0.42f),
            style = Stroke(width = (coinWidth * 0.022f).coerceAtLeast(0.8f)),
        )
    }
}

private fun DrawScope.drawRecurringCoin(center: Offset, radius: Float) {
    if (radius <= 0f) return
    drawCircle(
        color = RecLimeDeep.copy(alpha = 0.85f),
        radius = radius,
        center = Offset(center.x - radius * 0.10f, center.y + radius * 0.08f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(RecLimeLight, RecLime, RecLimeMid),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.30f),
            radius = radius * 1.5f,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = RecLimeShadow.copy(alpha = 0.95f),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.10f).coerceAtLeast(1f)),
    )
    drawCircle(
        color = RecLimeLight.copy(alpha = 0.72f),
        radius = radius * 0.70f,
        center = center,
        style = Stroke(width = (radius * 0.055f).coerceAtLeast(0.8f)),
    )
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    if (radius <= 0f) return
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
