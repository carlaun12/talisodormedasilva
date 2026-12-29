package com.clearly.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearly.domain.SourceType
import com.clearly.ui.components.PistachePalette
import com.clearly.ui.components.pistachePalette
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun AddItemStepProgress(step: Int, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    val safeStep = step.coerceIn(0, LastAddItemStep)
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(AddItemStepCount) { index ->
                Box(
                    Modifier.weight(1f).height(5.dp).clip(CircleShape).background(
                        if (index <= safeStep) palette.primary else palette.outlineVariant.copy(alpha = 0.55f),
                    ),
                )
            }
        }
        Text(
            text = stepProgressLabel(safeStep),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun AddItemStepIllustration(
    type: SourceType,
    step: Int,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Canvas(modifier) {
        val scale = minOf(size.width / 240f, size.height / 124f)
        val pen = ArtPen(
            scope = this,
            originX = (size.width - 240f * scale) / 2f,
            originY = (size.height - 124f * scale) / 2f,
            scale = scale,
        )
        val safeStep = step.coerceIn(0, LastAddItemStep)
        when (type) {
            SourceType.LOAN -> when (safeStep) {
                0 -> drawLoanBank(pen, palette)
                1 -> drawLoanValues(pen, palette)
                else -> drawLoanInstallments(pen, palette)
            }
            SourceType.CARD -> when (safeStep) {
                0 -> drawCardIdentity(pen, palette)
                1 -> drawCardLimit(pen, palette)
                else -> drawCardInvoices(pen, palette)
            }
            SourceType.RECURRING -> when (safeStep) {
                0 -> drawRecurringIdentity(pen, palette)
                1 -> drawRecurringValue(pen, palette)
                else -> drawRecurringSchedule(pen, palette)
            }
        }
    }
}

private class ArtPen(
    private val scope: DrawScope,
    private val originX: Float,
    private val originY: Float,
    private val scale: Float,
) {
    private fun x(value: Float) = originX + value * scale
    private fun y(value: Float) = originY + value * scale

    fun roundRect(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        radius: Float,
        color: Color,
        alpha: Float = 1f,
        strokeWidth: Float? = null,
    ) {
        val topLeft = Offset(x(left), y(top))
        val size = Size(width * scale, height * scale)
        val corner = CornerRadius(radius * scale, radius * scale)
        if (strokeWidth == null) {
            scope.drawRoundRect(color.copy(alpha = alpha), topLeft, size, corner)
        } else {
            scope.drawRoundRect(
                color = color.copy(alpha = alpha),
                topLeft = topLeft,
                size = size,
                cornerRadius = corner,
                style = Stroke(width = strokeWidth * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    fun oval(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        color: Color,
        alpha: Float = 1f,
        strokeWidth: Float? = null,
    ) {
        val topLeft = Offset(x(left), y(top))
        val size = Size(width * scale, height * scale)
        if (strokeWidth == null) {
            scope.drawOval(color.copy(alpha = alpha), topLeft, size)
        } else {
            scope.drawOval(
                color = color.copy(alpha = alpha),
                topLeft = topLeft,
                size = size,
                style = Stroke(width = strokeWidth * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    fun circle(
        centerX: Float,
        centerY: Float,
        radius: Float,
        color: Color,
        alpha: Float = 1f,
        strokeWidth: Float? = null,
    ) {
        val center = Offset(x(centerX), y(centerY))
        val radiusPx = radius * scale
        if (strokeWidth == null) {
            scope.drawCircle(color.copy(alpha = alpha), radiusPx, center)
        } else {
            scope.drawCircle(
                color = color.copy(alpha = alpha),
                radius = radiusPx,
                center = center,
                style = Stroke(width = strokeWidth * scale),
            )
        }
    }

    fun line(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        color: Color,
        width: Float,
        alpha: Float = 1f,
    ) {
        scope.drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(x(x1), y(y1)),
            end = Offset(x(x2), y(y2)),
            strokeWidth = width * scale,
            cap = StrokeCap.Round,
        )
    }

    fun polygon(
        color: Color,
        points: List<Pair<Float, Float>>,
        alpha: Float = 1f,
        strokeWidth: Float? = null,
    ) {
        val path = Path()
        points.forEachIndexed { index, (pointX, pointY) ->
            if (index == 0) path.moveTo(x(pointX), y(pointY)) else path.lineTo(x(pointX), y(pointY))
        }
        path.close()
        if (strokeWidth == null) {
            scope.drawPath(path, color.copy(alpha = alpha), style = Fill)
        } else {
            scope.drawPath(
                path = path,
                color = color.copy(alpha = alpha),
                style = Stroke(width = strokeWidth * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    fun arc(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        startAngle: Float,
        sweepAngle: Float,
        color: Color,
        strokeWidth: Float,
        alpha: Float = 1f,
    ) {
        scope.drawArc(
            color = color.copy(alpha = alpha),
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = Offset(x(left), y(top)),
            size = Size(width * scale, height * scale),
            style = Stroke(width = strokeWidth * scale, cap = StrokeCap.Round),
        )
    }

    fun sparkle(centerX: Float, centerY: Float, radius: Float, color: Color, alpha: Float = 1f) {
        val centerXpx = x(centerX)
        val centerYpx = y(centerY)
        val tip = radius * scale
        val inner = radius * 0.28f * scale
        val path = Path().apply {
            moveTo(centerXpx, centerYpx - tip)
            lineTo(centerXpx + inner, centerYpx - inner)
            lineTo(centerXpx + tip, centerYpx)
            lineTo(centerXpx + inner, centerYpx + inner)
            lineTo(centerXpx, centerYpx + tip)
            lineTo(centerXpx - inner, centerYpx + inner)
            lineTo(centerXpx - tip, centerYpx)
            lineTo(centerXpx - inner, centerYpx - inner)
            close()
        }
        scope.drawPath(path, color.copy(alpha = alpha))
    }

    fun check(
        centerX: Float,
        centerY: Float,
        size: Float,
        color: Color,
        strokeWidth: Float,
        alpha: Float = 1f,
    ) {
        line(
            centerX - size * 0.38f, centerY, centerX - size * 0.1f, centerY + size * 0.3f,
            color, strokeWidth, alpha,
        )
        line(
            centerX - size * 0.1f, centerY + size * 0.3f, centerX + size * 0.4f, centerY - size * 0.3f,
            color, strokeWidth, alpha,
        )
    }

    fun pointAt(centerX: Float, centerY: Float, radius: Float, angleDegrees: Float): Pair<Float, Float> {
        val radians = Math.toRadians(angleDegrees.toDouble())
        return (centerX + radius * cos(radians).toFloat()) to
            (centerY + radius * sin(radians).toFloat())
    }
}

private fun drawBackdrop(pen: ArtPen, palette: PistachePalette) {
    pen.circle(44f, 36f, 31f, palette.pastelLavender, alpha = 0.42f)
    pen.circle(202f, 82f, 24f, palette.pastelPeach, alpha = 0.36f)
    pen.circle(204f, 28f, 13f, palette.pastelMint, alpha = 0.5f)
    pen.roundRect(52f, 18f, 136f, 86f, 43f, palette.mintSoft, alpha = 0.58f)
    pen.sparkle(32f, 78f, 5f, palette.warning, alpha = 0.75f)
    pen.sparkle(210f, 45f, 4f, palette.accent, alpha = 0.65f)
    pen.circle(28f, 57f, 1.8f, palette.accent, alpha = 0.5f)
    pen.circle(214f, 101f, 1.5f, palette.warning, alpha = 0.6f)
}

private fun drawCoin(
    pen: ArtPen,
    palette: PistachePalette,
    centerX: Float,
    centerY: Float,
    radiusX: Float,
    radiusY: Float,
) {
    pen.oval(
        centerX - radiusX, centerY - radiusY + 3f, radiusX * 2f, radiusY * 2f,
        palette.primary, alpha = 0.62f,
    )
    pen.roundRect(
        centerX - radiusX, centerY - radiusY + 1.5f, radiusX * 2f, radiusY + 1.5f,
        radiusY, palette.primary, alpha = 0.74f,
    )
    pen.oval(
        centerX - radiusX, centerY - radiusY, radiusX * 2f, radiusY * 2f,
        palette.primary,
    )
    pen.oval(
        centerX - radiusX + 2.5f, centerY - radiusY + 1.5f, radiusX * 2f - 5f, radiusY * 2f - 3f,
        palette.onPrimary, alpha = 0.34f, strokeWidth = 1.1f,
    )
    pen.line(centerX, centerY - radiusY * 0.4f, centerX, centerY + radiusY * 0.4f, palette.onPrimary, 1.6f, 0.78f)
    pen.line(
        centerX - 2.6f, centerY - radiusY * 0.2f, centerX + 2.6f, centerY - radiusY * 0.2f,
        palette.onPrimary, 1.3f, 0.78f,
    )
    pen.line(
        centerX - 2.6f, centerY + radiusY * 0.2f, centerX + 2.6f, centerY + radiusY * 0.2f,
        palette.onPrimary, 1.3f, 0.78f,
    )
}

private fun drawLoanBank(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(58f, 100f, 124f, 12f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(56f, 94f, 128f, 9f, 4.5f, palette.mintDeep)
    pen.roundRect(68f, 87f, 104f, 8f, 4f, palette.mintDeep)

    pen.roundRect(72f, 47f, 94f, 42f, 6f, palette.pastelMint)
    pen.polygon(
        palette.onPastelMint,
        points = listOf(62f to 49f, 119f to 25f, 176f to 49f),
    )
    pen.polygon(
        palette.pastelMint,
        points = listOf(80f to 46f, 119f to 31f, 158f to 46f),
        alpha = 0.55f,
    )
    pen.line(79f, 47f, 159f, 47f, palette.pastelMint, 2f, 0.8f)
    pen.circle(119f, 23f, 3.5f, palette.primary)

    listOf(79f, 95f, 144f, 160f).forEach { columnX ->
        pen.roundRect(columnX, 54f, 8f, 29f, 2.5f, palette.onPastelMint, alpha = 0.88f)
        pen.roundRect(columnX - 2f, 52f, 12f, 3.5f, 1.5f, palette.onPastelMint)
        pen.roundRect(columnX - 2f, 82f, 12f, 3.5f, 1.5f, palette.onPastelMint)
        pen.line(columnX + 4f, 56f, columnX + 4f, 82f, palette.pastelMint, 1.2f, 0.4f)
    }
    pen.roundRect(111f, 62f, 16f, 25f, 5f, palette.onPastelMint, alpha = 0.9f)
    pen.roundRect(114f, 65f, 10f, 22f, 3.5f, palette.pastelMint, alpha = 0.35f)
    pen.roundRect(70f, 84f, 98f, 4f, 2f, palette.onPastelMint, alpha = 0.8f)

    drawCoin(pen, palette, 178f, 92f, 15f, 7f)
    drawCoin(pen, palette, 181f, 81f, 13f, 6f)
    pen.sparkle(197f, 68f, 5.5f, palette.primary, alpha = 0.9f)
}

private fun drawLoanValues(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(58f, 96f, 136f, 13f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(64f, 42f, 102f, 56f, 10f, palette.pastelLavender, alpha = 0.9f)
    pen.roundRect(76f, 34f, 102f, 56f, 10f, palette.pastelMint)
    pen.roundRect(76f, 34f, 102f, 56f, 10f, palette.onPastelMint, strokeWidth = 2f)
    pen.roundRect(88f, 44f, 78f, 9f, 4.5f, palette.onPastelMint, alpha = 0.18f)
    pen.circle(127f, 62f, 14f, palette.primary, alpha = 0.92f)
    pen.circle(127f, 62f, 8.5f, palette.onPrimary, alpha = 0.36f, strokeWidth = 1.5f)
    pen.line(127f, 55f, 127f, 69f, palette.onPrimary, 2f, 0.9f)
    pen.line(122f, 58f, 132f, 58f, palette.onPrimary, 1.8f, 0.9f)
    pen.line(122f, 66f, 132f, 66f, palette.onPrimary, 1.8f, 0.9f)
    pen.circle(90f, 78f, 2.5f, palette.onPastelMint, alpha = 0.55f)
    pen.circle(162f, 78f, 2.5f, palette.onPastelMint, alpha = 0.55f)
    drawCoin(pen, palette, 195f, 84f, 17f, 8f)
    pen.sparkle(207f, 63f, 5.5f, palette.primary, alpha = 0.85f)
}

private fun drawLoanInstallments(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(64f, 98f, 112f, 12f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(72f, 28f, 96f, 76f, 12f, palette.pastelMint)
    pen.roundRect(72f, 28f, 96f, 22f, 12f, palette.onPastelMint)
    pen.roundRect(72f, 40f, 96f, 10f, 0f, palette.onPastelMint)
    pen.roundRect(90f, 22f, 5f, 14f, 2.5f, palette.primary)
    pen.roundRect(145f, 22f, 5f, 14f, 2.5f, palette.primary)

    val cells = listOf(
        Triple(84f, 57f, true),
        Triple(111f, 57f, false),
        Triple(138f, 57f, false),
        Triple(84f, 80f, false),
        Triple(111f, 80f, true),
        Triple(138f, 80f, false),
    )
    cells.forEach { (left, top, done) ->
        pen.roundRect(
            left, top, 20f, 15f, 4f,
            if (done) palette.primary else palette.mintSoft,
            alpha = if (done) 0.9f else 0.75f,
        )
        if (done) {
            pen.check(left + 10f, top + 7.5f, 7f, palette.onPrimary, 1.8f)
        } else {
            pen.circle(left + 10f, top + 7.5f, 2f, palette.onPastelMint, alpha = 0.55f)
        }
    }
    pen.sparkle(185f, 42f, 6f, palette.primary, alpha = 0.9f)
    pen.sparkle(59f, 82f, 4.5f, palette.warning, alpha = 0.8f)
}

private fun drawCardIdentity(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(54f, 92f, 140f, 12f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(54f, 34f, 132f, 64f, 12f, palette.pastelMint)
    pen.roundRect(54f, 34f, 132f, 64f, 12f, palette.onPastelMint, strokeWidth = 2f)
    pen.roundRect(54f, 48f, 132f, 11f, 1f, palette.onPastelMint, alpha = 0.2f)
    pen.roundRect(70f, 66f, 22f, 16f, 4f, palette.primary)
    pen.line(81f, 66f, 81f, 82f, palette.onPrimary, 1.2f, 0.55f)
    pen.line(70f, 74f, 92f, 74f, palette.onPrimary, 1.2f, 0.55f)
    pen.arc(140f, 44f, 22f, 22f, -45f, 90f, palette.onPastelMint, 2f, 0.75f)
    pen.arc(144f, 48f, 14f, 14f, -45f, 90f, palette.onPastelMint, 2f, 0.75f)
    pen.circle(158f, 82f, 9f, palette.coral, alpha = 0.86f)
    pen.circle(170f, 82f, 9f, palette.warning, alpha = 0.76f)
    pen.sparkle(205f, 38f, 7f, palette.primary, alpha = 0.9f)
    pen.sparkle(40f, 84f, 4.5f, palette.warning, alpha = 0.8f)
}

private fun drawCardLimit(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(42f, 92f, 112f, 12f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(42f, 34f, 108f, 62f, 12f, palette.pastelMint)
    pen.roundRect(42f, 34f, 108f, 62f, 12f, palette.onPastelMint, strokeWidth = 2f)
    pen.roundRect(42f, 47f, 108f, 10f, 1f, palette.onPastelMint, alpha = 0.2f)
    pen.roundRect(56f, 64f, 20f, 15f, 4f, palette.primary)
    pen.line(66f, 64f, 66f, 79f, palette.onPrimary, 1.2f, 0.55f)
    pen.line(56f, 71.5f, 76f, 71.5f, palette.onPrimary, 1.2f, 0.55f)
    pen.circle(118f, 76f, 7f, palette.coral, alpha = 0.85f)
    pen.circle(129f, 76f, 7f, palette.warning, alpha = 0.76f)

    pen.circle(190f, 64f, 20f, palette.onPastelMint, alpha = 0.18f, strokeWidth = 7f)
    pen.arc(164f, 38f, 52f, 52f, -90f, 235f, palette.primary, 7f)
    pen.sparkle(213f, 38f, 6f, palette.primary, alpha = 0.85f)
}

private fun drawCardInvoices(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(64f, 102f, 124f, 12f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(86f, 20f, 94f, 76f, 11f, palette.pastelLavender, alpha = 0.92f)
    pen.roundRect(77f, 27f, 94f, 76f, 11f, palette.pastelPeach, alpha = 0.96f)
    pen.roundRect(68f, 34f, 96f, 74f, 11f, palette.pastelMint)
    pen.roundRect(68f, 34f, 96f, 74f, 11f, palette.onPastelMint, strokeWidth = 2f)
    pen.roundRect(68f, 34f, 96f, 17f, 9f, palette.onPastelMint, alpha = 0.2f)
    listOf(58f, 70f, 82f).forEachIndexed { index, lineY ->
        val endX = if (index == 2) 132f else 146f
        pen.line(84f, lineY, endX, lineY, palette.onPastelMint, 2.6f, 0.45f)
    }
    pen.circle(145f, 58f, 9.5f, palette.primary, alpha = 0.92f)
    pen.check(145f, 58f, 8f, palette.onPrimary, 2f)
    drawCoin(pen, palette, 192f, 88f, 15f, 7f)
    pen.sparkle(203f, 56f, 5.5f, palette.primary, alpha = 0.85f)
}

private fun drawRecurringIdentity(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(60f, 98f, 128f, 12f, palette.onSurface, alpha = 0.1f)
    val tag = listOf(
        64f to 42f, 116f to 24f, 176f to 58f, 156f to 97f, 98f to 102f, 58f to 72f,
    )
    pen.polygon(palette.pastelMint, tag)
    pen.polygon(palette.onPastelMint, tag, strokeWidth = 2f)
    pen.circle(82f, 53f, 6f, palette.surface, alpha = 0.95f)
    pen.circle(82f, 53f, 6f, palette.onPastelMint, strokeWidth = 1.6f)
    pen.line(112f, 58f, 148f, 70f, palette.onPastelMint, 2.8f, 0.48f)
    pen.line(103f, 73f, 137f, 85f, palette.onPastelMint, 2.8f, 0.48f)
    pen.circle(126f, 90f, 5f, palette.primary)
    pen.sparkle(202f, 42f, 6.5f, palette.primary, alpha = 0.9f)
    pen.sparkle(42f, 88f, 4.5f, palette.warning, alpha = 0.8f)
}

private fun drawRecurringValue(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(56f, 96f, 128f, 13f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(76f, 28f, 54f, 21f, 10.5f, palette.onPastelMint, alpha = 0.28f)
    pen.circle(112f, 38.5f, 7.5f, palette.primary)
    pen.roundRect(60f, 48f, 106f, 48f, 12f, palette.pastelMint)
    pen.roundRect(60f, 48f, 106f, 48f, 12f, palette.onPastelMint, strokeWidth = 2f)
    pen.roundRect(138f, 61f, 30f, 21f, 8f, palette.primary)
    pen.circle(151f, 71.5f, 3.5f, palette.onPrimary, alpha = 0.85f)
    pen.line(76f, 62f, 116f, 62f, palette.onPastelMint, 2.8f, 0.45f)
    pen.line(76f, 72f, 102f, 72f, palette.onPastelMint, 2.4f, 0.35f)
    drawCoin(pen, palette, 183f, 83f, 17f, 8f)
    pen.sparkle(206f, 48f, 6f, palette.primary, alpha = 0.9f)
}

private fun drawRecurringSchedule(pen: ArtPen, palette: PistachePalette) {
    drawBackdrop(pen, palette)
    pen.oval(54f, 98f, 128f, 12f, palette.onSurface, alpha = 0.1f)
    pen.roundRect(58f, 32f, 82f, 68f, 11f, palette.pastelMint)
    pen.roundRect(58f, 32f, 82f, 20f, 11f, palette.onPastelMint)
    pen.roundRect(58f, 42f, 82f, 10f, 0f, palette.onPastelMint)
    pen.roundRect(74f, 26f, 5f, 13f, 2.5f, palette.primary)
    pen.roundRect(120f, 26f, 5f, 13f, 2.5f, palette.primary)
    listOf(72f to 62f, 98f to 62f, 72f to 82f, 98f to 82f).forEach { (left, top) ->
        pen.roundRect(left, top, 15f, 12f, 3.5f, palette.mintSoft, alpha = 0.8f)
    }
    pen.check(105.5f, 68f, 6.5f, palette.primary, 1.8f)
    pen.check(79.5f, 88f, 6.5f, palette.primary, 1.8f)

    pen.arc(156f, 40f, 42f, 42f, -70f, 250f, palette.primary, 5f)
    val (endX, endY) = pen.pointAt(177f, 61f, 21f, -70f)
    pen.line(endX, endY, endX - 8f, endY - 1f, palette.primary, 4f)
    pen.line(endX, endY, endX + 1f, endY + 8f, palette.primary, 4f)
    pen.arc(166f, 50f, 22f, 22f, 110f, 250f, palette.accent, 3f, 0.8f)
    val (innerX, innerY) = pen.pointAt(177f, 61f, 11f, 110f)
    pen.line(innerX, innerY, innerX + 5f, innerY - 1f, palette.accent, 2.6f, 0.8f)
    pen.line(innerX, innerY, innerX - 1f, innerY - 5f, palette.accent, 2.6f, 0.8f)
    pen.sparkle(204f, 88f, 5.5f, palette.warning, alpha = 0.8f)
}
