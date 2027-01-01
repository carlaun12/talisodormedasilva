package com.clearly.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clearly.domain.SourceType

fun sourceIcon(type: SourceType, name: String? = null): ClearlyIcon = when (type) {
    SourceType.LOAN -> ClearlyIcon.ACCOUNT_BALANCE
    SourceType.CARD -> ClearlyIcon.CREDIT_CARD
    SourceType.RECURRING -> if (name?.contains("internet", ignoreCase = true) == true) {
        ClearlyIcon.WIFI
    } else {
        ClearlyIcon.AUTORENEW
    }
}

@Composable
fun Symbol(
    icon: ClearlyIcon,
    description: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 24.dp,
) {
    Icon(rememberIconPainter(icon), description, modifier.size(size), tint)
}

@Composable
internal fun HorizontalEllipsisGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val radius = 1.7.dp.toPx()
        val centerY = size.height / 2f
        listOf(0.22f, 0.5f, 0.78f).forEach { fraction ->
            drawCircle(
                color = tint,
                radius = radius,
                center = Offset(size.width * fraction, centerY),
            )
        }
    }
}

@Composable
internal fun Modifier.pressable(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, tween(120), label = "Press scale")
    return scale(scale).clickable(interactionSource = interaction, role = Role.Button, onClick = onClick)
}

@Composable
internal fun AnimatedProgress(progress: Double, color: Color, modifier: Modifier = Modifier) {
    val isPreview = LocalInspectionMode.current
    var started by remember { mutableStateOf(isPreview) }
    LaunchedEffect(Unit) { started = true }
    val fraction by animateFloatAsState(
        if (started) progress.toFloat().coerceIn(0f, 1f) else 0f,
        tween(600, easing = FastOutSlowInEasing), label = "Financial progress",
    )
    LinearProgressIndicator(progress = { fraction }, modifier = modifier,
        color = color, trackColor = MaterialTheme.colorScheme.surfaceVariant)
}
