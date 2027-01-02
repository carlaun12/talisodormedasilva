package com.clearly.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.SourceType
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val TabLabelWidthEm = 6.7f

@Composable
private fun TabLabel(
    label: String,
    maxWidth: Dp,
    color: Color,
    style: TextStyle,
) {
    val fontScale = LocalDensity.current.fontScale
    val availableWidth = (maxWidth - 8.dp).coerceAtLeast(0.dp).value
    val fittedFontSize = (availableWidth / (TabLabelWidthEm * fontScale))
        .coerceAtMost(style.fontSize.value)
        .coerceAtLeast(8f)
    Text(
        text = label,
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
        color = color,
        textAlign = TextAlign.Center,
        style = style.copy(
            fontSize = fittedFontSize.sp,
            lineHeight = (fittedFontSize * 1.25f).sp,
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}

@Composable
fun SegmentedTabs(selected: SourceType, onSelect: (SourceType) -> Unit, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(CircleShape).background(palette.surfaceVariant).padding(4.dp),
    ) {
        val tabWidth = maxWidth / SourceType.entries.size
        val offset by animateDpAsState(
            targetValue = tabWidth * selected.ordinal,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "Selected tab",
        )
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset(x = offset).width(tabWidth).fillMaxHeight()
                    .shadow(1.dp, CircleShape)
                    .background(palette.mintPanel, CircleShape),
            )
        }
        Row(Modifier.selectableGroup()) {
            SourceType.entries.forEach { type ->
                val active = type == selected
                val foreground = if (active) palette.accent else palette.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 56.dp).clip(CircleShape)
                        .selectable(active, role = Role.Tab, onClick = { onSelect(type) })
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Symbol(tabIcon(type), null, tint = foreground)
                    TabLabel(
                        label = type.label,
                        maxWidth = tabWidth,
                        color = foreground,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                }
            }
        }
    }
}

private fun tabIcon(type: SourceType): ClearlyIcon = when (type) {
    SourceType.LOAN -> ClearlyIcon.HAND_COIN
    SourceType.CARD -> ClearlyIcon.CREDIT_CARD
    SourceType.RECURRING -> ClearlyIcon.AUTORENEW
}

@Composable
private fun FilterCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    val palette = pistachePalette()
    Surface(
        modifier = modifier.heightIn(min = 48.dp).clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = CircleShape,
        color = if (selected) palette.primary else Color.Transparent,
        contentColor = if (selected) palette.onPrimary else palette.onSurface,
        border = if (selected) null else BorderStroke(1.dp, palette.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun FilterChips(selected: SourceType?, onSelect: (SourceType?) -> Unit, modifier: Modifier = Modifier) {
    val categories = listOf(null) + SourceType.entries
    val spacing = 8.dp
    val horizontalPadding = 12.dp
    val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val requiredSingleRowWidth = categories.fold(0.dp) { total, category ->
        val textWidth = with(density) {
            textMeasurer.measure(
                text = category?.label ?: "Tudo",
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width.toDp()
        }
        total + textWidth + horizontalPadding * 2
    } + spacing * (categories.size - 1)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= requiredSingleRowWidth) {
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                categories.forEach { category ->
                    FilterCategoryChip(
                        label = category?.label ?: "Tudo",
                        selected = selected == category,
                        onClick = { onSelect(category) },
                    )
                }
            }
        } else {
            Column(
                Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                categories.chunked(2).forEach { rowCategories ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        rowCategories.forEach { category ->
                            FilterCategoryChip(
                                label = category?.label ?: "Tudo",
                                selected = selected == category,
                                onClick = { onSelect(category) },
                                modifier = Modifier.weight(1f),
                                fillWidth = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeekStrip(start: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    Surface(modifier, color = palette.mintPanel, shape = RoundedCornerShape(20.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(8.dp)) {
            val chipWidth = ((maxWidth - 4.dp * 6) / 7).coerceAtLeast(40.dp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0L..6L).forEach { offset ->
                    val date = start.plusDays(offset)
                    val active = date == selected
                    val longDate = date.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BrazilianLocale))
                    Column(
                        Modifier.width(chipWidth).heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) palette.primary else palette.mintPanel)
                            .selectable(active, role = Role.Tab, onClick = { onSelect(date) })
                            .semantics { contentDescription = longDate }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val foreground = if (active) palette.onPrimary else palette.onBand
                        Text(date.format(DateTimeFormatter.ofPattern("EEE", BrazilianLocale)),
                            color = foreground, style = MaterialTheme.typography.labelSmall)
                        Text(date.dayOfMonth.toString(), color = foreground, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

enum class Destination(val route: String, val label: String, val icon: ClearlyIcon, val category: SourceType? = null) {
    HOME("home", "Início", ClearlyIcon.HOME),
    LOANS("loans", "Empréstimos", ClearlyIcon.HAND_COIN, SourceType.LOAN),
    CARDS("cards", "Cartões", ClearlyIcon.CREDIT_CARD, SourceType.CARD),
    RECURRING("recurring", "Recorrentes", ClearlyIcon.AUTORENEW, SourceType.RECURRING),
}

internal const val TRANSACTIONS_ROUTE = "transactions"

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ClearlyIcon,
)

private val mainNavItems = listOf(
    BottomNavItem(Destination.HOME.route, Destination.HOME.label, Destination.HOME.icon),
    BottomNavItem(TRANSACTIONS_ROUTE, "Transações", ClearlyIcon.WALLET),
    BottomNavItem(Destination.CARDS.route, Destination.CARDS.label, Destination.CARDS.icon),
    BottomNavItem(Destination.LOANS.route, Destination.LOANS.label, Destination.LOANS.icon),
    BottomNavItem(Destination.RECURRING.route, Destination.RECURRING.label, Destination.RECURRING.icon),
)

@Composable
private fun BottomNavTab(
    label: String,
    active: Boolean,
    maxWidth: Dp,
    foreground: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    val palette = pistachePalette()
    Column(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp))
            .selectable(active, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            Modifier.width(54.dp).height(32.dp).clip(CircleShape)
                .background(if (active) palette.mintDeep else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        TabLabel(
            label = label,
            maxWidth = maxWidth,
            color = foreground,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            ),
        )
    }
}

@Composable
fun BottomNavBar(selectedRoute: String, onSelect: (String) -> Unit) {
    val palette = pistachePalette()
    val barShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Box(
        Modifier.fillMaxWidth().clip(barShape).background(palette.mintNav)
            .navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tabWidth = maxWidth / mainNavItems.size
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                mainNavItems.forEach { item ->
                    val active = selectedRoute == item.route
                    val foreground = if (active) palette.accent else palette.onSurfaceVariant
                    BottomNavTab(
                        label = item.label,
                        active = active,
                        maxWidth = tabWidth,
                        foreground = foreground,
                        onClick = { onSelect(item.route) },
                        modifier = Modifier.weight(1f),
                        icon = {
                            val icon = if (active && item.icon == ClearlyIcon.HOME) {
                                ClearlyIcon.HOME_FILLED
                            } else {
                                item.icon
                            }
                            Symbol(icon, null, tint = foreground)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun BottomNavBar(selected: Destination, onSelect: (Destination) -> Unit) {
    BottomNavBar(
        selectedRoute = selected.route,
        onSelect = { route ->
            Destination.entries.find { it.route == route }?.let(onSelect)
        },
    )
}
