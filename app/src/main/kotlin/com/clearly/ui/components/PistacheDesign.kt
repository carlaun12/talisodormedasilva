package com.clearly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import java.time.YearMonth
import java.time.format.TextStyle

internal val PistacheCardShape = RoundedCornerShape(26.dp)
internal val PistachePanelShape = RoundedCornerShape(20.dp)
internal val PistacheSealShape = RoundedCornerShape(
    topStart = 30.dp,
    topEnd = 14.dp,
    bottomEnd = 30.dp,
    bottomStart = 14.dp,
)

@Immutable
internal data class PistachePalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val outline: Color,
    val outlineVariant: Color,
    val band: Color,
    val onBand: Color,
    val bandAccent: Color,
    val forest: Color,
    val onForest: Color,
    val forestMuted: Color,
    val graphite: Color,
    val onGraphite: Color,
    val onGraphiteMuted: Color,
    val track: Color,
    val warning: Color,
    val danger: Color,
    val waveMint: Color,
    val wavePistache: Color,
    val mintPanel: Color,
    val mintSoft: Color,
    val mintNav: Color,
    val mintDeep: Color,
    val accent: Color,
    val coral: Color,
    val onCoral: Color,
    val pastelMint: Color,
    val onPastelMint: Color,
    val pastelPeach: Color,
    val onPastelPeach: Color,
    val pastelLavender: Color,
    val onPastelLavender: Color,
)

@Composable
internal fun pistachePalette(): PistachePalette {
    val mode = LocalClearlyMode.current
    val scheme = MaterialTheme.colorScheme
    return if (mode == ClearlyThemeMode.DARK) {
        val onDark = scheme.onSurface
        PistachePalette(
            background = scheme.background,
            surface = scheme.surface,
            surfaceVariant = scheme.surfaceVariant,
            onSurface = scheme.onSurface,
            onSurfaceVariant = scheme.onSurfaceVariant,
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
            primaryContainer = scheme.primaryContainer,
            onPrimaryContainer = scheme.onPrimaryContainer,
            secondary = scheme.secondary,
            onSecondary = scheme.onSecondary,
            outline = scheme.outline,
            outlineVariant = scheme.outlineVariant,
            band = scheme.primaryContainer,
            onBand = scheme.onPrimaryContainer,
            bandAccent = scheme.primary,
            forest = ClearlyColors.Forest,
            onForest = onDark,
            forestMuted = onDark.copy(alpha = 0.72f),
            graphite = ClearlyColors.Graphite,
            onGraphite = onDark,
            onGraphiteMuted = scheme.onSurfaceVariant,
            track = scheme.primaryContainer,
            warning = scheme.tertiary,
            danger = scheme.error,
            waveMint = scheme.secondary,
            wavePistache = scheme.primary,
            mintPanel = scheme.secondaryContainer,
            mintSoft = scheme.surfaceVariant,
            mintNav = scheme.surfaceContainerLow,
            mintDeep = Color(0xFF163A2E),
            accent = scheme.secondary,
            coral = Color(0xFFFF8C78),
            onCoral = Color(0xFF3B0A04),
            pastelMint = Color(0xFF1E4A3B),
            onPastelMint = Color(0xFF8DE6C4),
            pastelPeach = Color(0xFF4A2C27),
            onPastelPeach = Color(0xFFFFB4A3),
            pastelLavender = Color(0xFF302C4A),
            onPastelLavender = Color(0xFFC9C3FF),
        )
    } else {
        val editorial = mode == ClearlyThemeMode.EDITORIAL
        val onDark = if (editorial) ClearlyColors.Cream else Color.White
        val forest = if (editorial) scheme.primary else ClearlyColors.ClearlyInk
        val graphite = if (editorial) Color(0xFF23332B) else ClearlyColors.ClearlyInk
        PistachePalette(
            background = scheme.background,
            surface = scheme.surface,
            surfaceVariant = scheme.surfaceVariant,
            onSurface = scheme.onSurface,
            onSurfaceVariant = scheme.onSurfaceVariant,
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
            primaryContainer = scheme.primaryContainer,
            onPrimaryContainer = scheme.onPrimaryContainer,
            secondary = scheme.secondary,
            onSecondary = scheme.onSecondary,
            outline = scheme.outline,
            outlineVariant = scheme.outlineVariant,
            band = if (editorial) forest else ClearlyColors.ClearlyMintPanel,
            onBand = if (editorial) onDark else ClearlyColors.ClearlyInk,
            bandAccent = if (editorial) ClearlyColors.Mustard else ClearlyColors.ClearlyTeal,
            forest = forest,
            onForest = onDark,
            forestMuted = onDark.copy(alpha = 0.74f),
            graphite = graphite,
            onGraphite = onDark,
            onGraphiteMuted = onDark.copy(alpha = 0.68f),
            track = if (editorial) scheme.primaryContainer else ClearlyColors.ClearlyMintSoft,
            warning = if (editorial) Color(0xFF7A4500) else scheme.tertiary,
            danger = scheme.error,
            waveMint = if (editorial) ClearlyColors.Mint else Color(0xFF6FD3C3),
            wavePistache = if (editorial) ClearlyColors.Pistachio else Color(0xFFA8E8DE),
            mintPanel = if (editorial) scheme.primaryContainer else ClearlyColors.ClearlyMintPanel,
            mintSoft = if (editorial) scheme.surfaceVariant else ClearlyColors.ClearlyMintSoft,
            mintNav = if (editorial) scheme.background else ClearlyColors.ClearlyMintNav,
            mintDeep = if (editorial) Color(0xFFC6D9BF) else ClearlyColors.ClearlyMintDeep,
            accent = if (editorial) scheme.primary else ClearlyColors.ClearlyTeal,
            coral = if (editorial) ClearlyColors.Terracotta else ClearlyColors.ClearlyCoral,
            onCoral = Color.White,
            pastelMint = if (editorial) ClearlyColors.Sage else ClearlyColors.ClearlyPastelMint,
            onPastelMint = if (editorial) ClearlyColors.Forest else ClearlyColors.ClearlyTeal,
            pastelPeach = if (editorial) ClearlyColors.Blush else ClearlyColors.ClearlyPastelPeach,
            onPastelPeach = if (editorial) ClearlyColors.Terracotta else Color(0xFFC24E3A),
            pastelLavender = if (editorial) Color(0xFFE8E0F0) else ClearlyColors.ClearlyPastelLavender,
            onPastelLavender = if (editorial) Color(0xFF5A3E7A) else Color(0xFF5A50B5),
        )
    }
}

@Composable
internal fun PistacheHost(content: @Composable () -> Unit) {
    val palette = pistachePalette()
    Box(Modifier.fillMaxSize().background(palette.background)) {
        content()
    }
}

internal fun String.breakableCurrency(): String =
    replace('\u00A0', ' ').replace('\u202F', ' ')

internal fun monthDisplayName(month: YearMonth): String =
    month.month.getDisplayName(TextStyle.FULL, BrazilianLocale)

@Composable
internal fun PistacheSectionTitle(text: String, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleLarge.copy(
            fontSize = 21.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.ExtraBold,
        ),
        color = palette.onSurface,
    )
}

@Composable
internal fun ChevronRight(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val stroke = 2.dp.toPx()
        val nearX = size.width * 0.34f
        val farX = size.width * 0.66f
        val topY = size.height * 0.24f
        val middleY = size.height * 0.5f
        val bottomY = size.height * 0.76f
        drawLine(tint, Offset(nearX, topY), Offset(farX, middleY), stroke, StrokeCap.Round)
        drawLine(tint, Offset(farX, middleY), Offset(nearX, bottomY), stroke, StrokeCap.Round)
    }
}

@Composable
internal fun CheckGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val stroke = 2.4.dp.toPx()
        drawLine(
            color = tint,
            start = Offset(size.width * 0.14f, size.height * 0.52f),
            end = Offset(size.width * 0.40f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(size.width * 0.40f, size.height * 0.78f),
            end = Offset(size.width * 0.86f, size.height * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun PistacheIconCircle(
    icon: ClearlyIcon,
    modifier: Modifier = Modifier,
    description: String? = null,
    size: Dp = 44.dp,
    containerColor: Color? = null,
    tint: Color? = null,
) {
    val palette = pistachePalette()
    Box(
        modifier.size(size).clip(CircleShape).background(containerColor ?: palette.mintSoft),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(
            icon = icon,
            description = description,
            tint = tint ?: palette.accent,
            size = size * 0.54f,
        )
    }
}

@Composable
internal fun PistacheDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    icon: ClearlyIcon? = null,
    subtitle: String? = null,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    val palette = pistachePalette()
    Dialog(
        onDismissRequest = { if (dismissEnabled) onDismissRequest() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier.widthIn(max = 480.dp).fillMaxWidth(),
                shape = PistacheCardShape,
                color = palette.surface,
                contentColor = palette.onSurface,
                border = BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.55f)),
                shadowElevation = 10.dp,
                tonalElevation = 0.dp,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (icon != null) PistacheIconCircle(icon)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = palette.onSurface,
                            )
                            if (subtitle != null) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Column(
                        Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content,
                    )
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = actions,
                    )
                }
            }
        }
    }
}

@Composable
internal fun PistachePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = pistachePalette()
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primary,
            contentColor = palette.onPrimary,
            disabledContainerColor = palette.outlineVariant,
            disabledContentColor = palette.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PistacheSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = pistachePalette()
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(1.dp, if (enabled) palette.accent else palette.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = palette.accent,
            disabledContentColor = palette.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PistacheTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = pistachePalette()
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(
            contentColor = palette.accent,
            disabledContentColor = palette.onSurfaceVariant,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun PistacheDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
) {
    val palette = pistachePalette()
    val padding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    val label: @Composable () -> Unit = {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
    if (filled) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 52.dp),
            enabled = enabled,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.danger,
                contentColor = MaterialTheme.colorScheme.onError,
                disabledContainerColor = palette.outlineVariant,
                disabledContentColor = palette.onSurfaceVariant,
            ),
            contentPadding = padding,
            content = { label() },
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 52.dp),
            enabled = enabled,
            shape = CircleShape,
            border = BorderStroke(1.dp, palette.danger.copy(alpha = if (enabled) 0.55f else 0.25f)),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = palette.danger,
                disabledContentColor = palette.onSurfaceVariant,
            ),
            contentPadding = padding,
            content = { label() },
        )
    }
}

@Composable
internal fun PistacheOptionRow(
    icon: ClearlyIcon,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
) {
    val palette = pistachePalette()
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PistacheIconCircle(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.onSurface,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceVariant,
                )
            }
        }
        ChevronRight(tint = palette.onSurfaceVariant)
    }
}
