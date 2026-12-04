package com.clearly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.clearly.R
import com.clearly.domain.SourceType

@DrawableRes
fun sourceIcon(type: SourceType): Int = when (type) {
    SourceType.LOAN -> R.drawable.symbol_account_balance
    SourceType.CARD -> R.drawable.symbol_credit_card
    SourceType.RECURRING -> R.drawable.symbol_autorenew
}

@Composable
fun Symbol(@DrawableRes id: Int, description: String? = null, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Icon(painterResource(id), description, Modifier.size(24.dp), tint)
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
