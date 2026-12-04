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
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

fun money(cents: Long): String =
    NumberFormat.getCurrencyInstance(Locale.US).format(BigDecimal.valueOf(cents, 2))

fun compactMoney(cents: Long): String = money(cents).removeSuffix(".00")

fun percent(ratio: Double): String = NumberFormat.getPercentInstance(Locale.US).format(ratio)

fun aprLabel(apr: Double): String = NumberFormat.getPercentInstance(Locale.US).apply {
    maximumFractionDigits = 2
}.format(apr / 100)

fun LocalDate.shortLabel(): String = format(DateTimeFormatter.ofPattern("MMM d", Locale.US))

fun LocalDate.relativeTo(today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(today, this)) {
    0L -> "Today"
    1L -> "Tomorrow"
    -1L -> "1 day overdue"
    in Long.MIN_VALUE..-2L -> "${-days} days overdue"
    else -> "in $days days"
}

fun durationLabel(months: Int): String {
    val years = months / 12
    val remainder = months % 12
    return listOfNotNull(
        if (years > 0) "$years ${if (years == 1) "yr" else "yrs"}" else null,
        if (remainder > 0 || years == 0) "$remainder mo" else null,
    ).joinToString(" ")
}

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
