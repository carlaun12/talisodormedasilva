package com.talisodormedasilva.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talisodormedasilva.R
import com.talisodormedasilva.domain.FinancialDirection
import kotlinx.coroutines.flow.collect
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val CalendarLocale: Locale = Locale.forLanguageTag("pt-BR")
private fun String.capitalized() = replaceFirstChar { it.titlecase(CalendarLocale) }

@Composable
fun CalendarScreen(
    state: CalendarState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    onCloseDayItems: () -> Unit = {},
    onOpenAddItem: () -> Unit = {},
    onCloseAddItem: () -> Unit = {},
    onSaveItem: (String, FinancialDirection, Long, LocalDate) -> Unit = { _, _, _, _ -> },
    onOpenUpcomingDate: (LocalDate) -> Unit = onSelectDate,
    onOpenSettings: () -> Unit = {},
) {
    val today = LocalDate.now()
    val compact = LocalConfiguration.current.screenHeightDp < 840
    val weekCardHeight = if (compact) 80.dp else 96.dp
    val listState = rememberLazyListState()
    var hasScrolled by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { isScrolling ->
            if (!isScrolling) {
                hasScrolled = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
            }
        }
    }
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("calendar"),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 72.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            item {
                AnimatedContent(
                    targetState = state.month,
                    modifier = Modifier.fillMaxWidth(),
                    transitionSpec = {
                        val direction = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(
                            animationSpec = tween(240),
                            initialOffsetX = { width -> width * direction / 4 },
                        ) + fadeIn(animationSpec = tween(180))) togetherWith
                            (slideOutHorizontally(
                                animationSpec = tween(240),
                                targetOffsetX = { width -> -width * direction / 4 },
                            ) + fadeOut(animationSpec = tween(160)))
                    },
                    label = "calendar-month-transition",
                ) {
                    val displayedState = state.copy(month = it)
                    val monthTitle = it.format(DateTimeFormatter.ofPattern("MMMM", CalendarLocale)).capitalized()
                    val weeks = monthSlots(it).chunked(7)
                    val reserveFullCalendarViewport = weeks.size >= 6 && !hasScrolled
                    Column(
                        if (reserveFullCalendarViewport) Modifier.fillParentMaxHeight() else Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    monthTitle,
                                    modifier = Modifier.testTag("month-heading"),
                                    fontSize = 34.sp, lineHeight = 37.sp, letterSpacing = (-1.2).sp,
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    stringResource(R.string.month_subtitle, it.year),
                                    modifier = Modifier.testTag("month-subtitle"),
                                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("open-settings"),
                            ) {
                                Icon(
                                    imageVector = ImageVector.vectorResource(R.drawable.ic_settings),
                                    contentDescription = stringResource(R.string.settings_title),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .pointerInput(it, onPreviousMonth, onNextMonth) {
                                    val threshold = 64.dp.toPx()
                                    var totalDrag = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { totalDrag = 0f },
                                        onDragEnd = {
                                            when {
                                                totalDrag < -threshold -> onNextMonth()
                                                totalDrag > threshold -> onPreviousMonth()
                                            }
                                        },
                                        onDragCancel = { totalDrag = 0f },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            totalDrag += dragAmount
                                        },
                                    )
                                }
                                .testTag("month-grid")
                                .semantics {
                                    contentDescription = it.format(
                                        DateTimeFormatter.ofPattern("MMMM uuuu", CalendarLocale),
                                    )
                                },
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            weeks.forEachIndexed { index, week ->
                                WeekCard(
                                    weekNumber = index + 1,
                                    dates = week,
                                    state = displayedState,
                                    today = today,
                                    onSelectDate = onSelectDate,
                                    compact = compact,
                                    modifier = Modifier.fillMaxWidth().height(weekCardHeight),
                                )
                            }
                        }
                        if (displayedState.hasLoadError) {
                            Spacer(Modifier.height(8.dp))
                            MessageCard(stringResource(R.string.load_error))
                        }
                    }
                }
            }
            item {
                UpcomingItemsSection(
                    items = state.upcomingItems,
                    isLoading = state.isUpcomingLoading,
                    hasError = state.upcomingLoadError != null,
                    onOpenDate = onOpenUpcomingDate,
                )
            }
        }
    }
    if (state.isDayItemsOpen) {
        DayItemsSheet(
            state.selectedDate,
            state.selectedItems,
            state.isLoading,
            state.hasLoadError,
            onDismiss = onCloseDayItems,
            onAddItem = onOpenAddItem,
        )
    }
    if (state.isAdding) {
        AddItemSheet(state.selectedDate, state.isSaving, state.saveError, onCloseAddItem, onSaveItem)
    }
}


@Composable
private fun WeekCard(
    weekNumber: Int,
    dates: List<LocalDate?>,
    state: CalendarState,
    today: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag("week-$weekNumber"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(23.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(
                    text = "Semana $weekNumber",
                    modifier = Modifier.testTag("week-label-$weekNumber")
                        .padding(horizontal = 11.dp, vertical = if (compact) 2.dp else 4.dp),
                    fontSize = if (compact) 12.sp else 13.sp,
                    lineHeight = if (compact) 14.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Row(Modifier.fillMaxWidth().height(if (compact) 15.dp else 18.dp)) {
                listOf("S", "T", "Q", "Q", "S", "S", "D").forEach { label ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f)) {
                dates.forEach { date ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            val entries = state.itemsByDate[date].orEmpty()
                            val inflows = entries.count { it.direction == FinancialDirection.INFLOW }
                            val description = stringResource(
                                R.string.date_summary,
                                date.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu", CalendarLocale)),
                                inflows,
                                entries.size - inflows,
                            )
                            val chosen = date == state.selectedDate
                            val isToday = date == today
                            val dayDescription = if (isToday) {
                                "$description ${stringResource(R.string.today)}"
                            } else {
                                description
                            }
                            Surface(
                                onClick = { onSelectDate(date) },
                                modifier = Modifier.fillMaxSize().testTag("day-$date").semantics {
                                    contentDescription = dayDescription
                                    selected = chosen
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Transparent,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    val tileShape = RoundedCornerShape(12.dp)
                                    Box(
                                        modifier = Modifier
                                            .size(if (compact) 30.dp else 36.dp)
                                            .background(
                                                if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                tileShape,
                                            )
                                            .then(
                                                if (isToday) Modifier.border(
                                                    width = 1.5.dp,
                                                    color = if (chosen) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.primary,
                                                    shape = tileShape,
                                                ) else Modifier,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                fontSize = 14.sp,
                                                fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (chosen) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (entries.isNotEmpty()) {
                                                Row(verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    entries.take(3).forEach { item ->
                                                        Box(Modifier.size(4.dp).background(financialItemColor(item), CircleShape))
                                                    }
                                                    if (entries.size > 3) {
                                                        Text(
                                                            "+${entries.size - 3}",
                                                            color = if (chosen) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontSize = 7.sp, lineHeight = 7.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageCard(title: String) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

