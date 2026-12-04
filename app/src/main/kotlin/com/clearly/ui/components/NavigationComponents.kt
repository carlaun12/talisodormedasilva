package com.clearly.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearly.R
import com.clearly.domain.SourceType
import com.clearly.ui.theme.ClearlyColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SegmentedTabs(selected: SourceType, onSelect: (SourceType) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(CircleShape).background(colors.surfaceVariant).padding(4.dp),
    ) {
        val tabWidth = maxWidth / SourceType.entries.size
        val offset by animateDpAsState(tabWidth * selected.ordinal, label = "Selected tab")
        Box(Modifier.matchParentSize()) {
            Box(Modifier.width(tabWidth).fillMaxHeight().layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.placeRelative(offset.roundToPx(), 0) }
            }.shadow(1.dp, CircleShape).background(colors.surface, CircleShape))
        }
        Row(Modifier.selectableGroup()) {
            SourceType.entries.forEach { type ->
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                        .selectable(type == selected, role = Role.Tab, onClick = { onSelect(type) }).padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(type.label, color = colors.onSurface,
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun FilterChips(selected: SourceType?, onSelect: (SourceType?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(null) + SourceType.entries).forEach { category ->
            FilterChip(selected == category, onClick = { onSelect(category) },
                label = { Text(category?.label ?: "Tudo") }, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

@Composable
fun WeekStrip(start: LocalDate, selected: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp)) {
            val chipWidth = ((maxWidth - 4.dp * 6) / 7).coerceAtLeast(48.dp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0L..6L).forEach { offset ->
                    val date = start.plusDays(offset)
                    val active = date == selected
                    val longDate = date.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BrazilianLocale))
                    Column(
                        Modifier.width(chipWidth).heightIn(min = 56.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (active) ClearlyColors.Lime else MaterialTheme.colorScheme.surface)
                            .selectable(active, role = Role.Tab, onClick = { onSelect(date) })
                            .semantics { contentDescription = longDate }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val foreground = if (active) ClearlyColors.Text else MaterialTheme.colorScheme.onSurface
                        Text(date.format(DateTimeFormatter.ofPattern("EEE", BrazilianLocale)),
                            color = foreground, style = MaterialTheme.typography.labelSmall)
                        Text(date.dayOfMonth.toString(), color = foreground, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

enum class Destination(val route: String, val label: String, val icon: Int, val category: SourceType? = null) {
    HOME("home", "Início", R.drawable.symbol_home),
    LOANS("loans", "Empréstimos", R.drawable.symbol_account_balance, SourceType.LOAN),
    CARDS("cards", "Cartões", R.drawable.symbol_credit_card, SourceType.CARD),
    RECURRING("recurring", "Recorrentes", R.drawable.symbol_autorenew, SourceType.RECURRING),
}

@Composable
fun BottomNavBar(selected: Destination, onSelect: (Destination) -> Unit, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surface, tonalElevation = 0.dp) {
        Destination.entries.forEach { destination ->
            if (destination == Destination.CARDS) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    FloatingActionButton(onAdd, modifier = Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) { placeable.placeRelative(0, -6.dp.roundToPx()) }
                    }, shape = CircleShape, containerColor = colors.primary, contentColor = colors.onPrimary) {
                        Symbol(R.drawable.symbol_add, "Adicionar", colors.onPrimary)
                    }
                }
            }
            NavigationBarItem(
                selected == destination,
                onClick = { onSelect(destination) },
                icon = { Symbol(destination.icon, if (selected == destination) null else destination.label,
                    if (selected == destination) colors.primary else colors.onSurfaceVariant) },
                label = { Text(destination.label, textAlign = TextAlign.Center) },
                alwaysShowLabel = false,
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = colors.primaryContainer, selectedTextColor = colors.primary,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
    }
}
