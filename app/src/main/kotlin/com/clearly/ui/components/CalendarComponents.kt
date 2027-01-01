package com.clearly.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.ui.CalendarWeekdayInitials
import com.clearly.ui.MonthlyProgress
import com.clearly.ui.dateDescription
import com.clearly.ui.monthCalendarWeeks
import com.clearly.ui.monthYearLabel
import com.clearly.ui.weekAround
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun MonthCalendarCard(
    month: YearMonth,
    selectedDate: LocalDate,
    markedDates: Set<LocalDate>,
    progress: MonthlyProgress,
    onMonthChange: (YearMonth) -> Unit,
    onDateSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onMonthTitleClick: (() -> Unit)? = null,
) {
    val palette = pistachePalette()
    val monthName = monthDisplayName(month)
    Surface(
        modifier,
        shape = RoundedCornerShape(20.dp),
        color = palette.mintPanel,
        contentColor = palette.onBand,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CalendarArrowButton(
                    pointsLeft = true,
                    description = "Mês anterior",
                    onClick = { onMonthChange(month.minusMonths(1)) },
                )
                val titleModifier = Modifier.weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (onMonthTitleClick != null) {
                            Modifier.clickable(role = Role.Button, onClick = onMonthTitleClick)
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 6.dp)
                Text(
                    monthYearLabel(month),
                    modifier = titleModifier,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = palette.onBand,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CalendarArrowButton(
                    pointsLeft = false,
                    description = "Próximo mês",
                    onClick = { onMonthChange(month.plusMonths(1)) },
                )
            }
            Row(Modifier.fillMaxWidth()) {
                CalendarWeekdayInitials.forEach { initial ->
                    Text(
                        initial,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.onBand.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    monthCalendarWeeks(month).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                CalendarDayCell(
                                    date = date,
                                    inMonth = YearMonth.from(date) == month,
                                    selected = date == selectedDate,
                                    marked = date in markedDates,
                                    onSelect = onDateSelect,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth()) {
                    weekAround(selectedDate).forEach { date ->
                        CalendarDayCell(
                            date = date,
                            inMonth = YearMonth.from(date) == month,
                            selected = date == selectedDate,
                            marked = date in markedDates,
                            onSelect = onDateSelect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.onBand.copy(alpha = 0.14f))
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MonthMetric(
                    label = "A pagar em $monthName",
                    value = money(progress.remaining).breakableCurrency(),
                    calendar = true,
                    modifier = Modifier.weight(1.15f),
                )
                Box(
                    Modifier.width(1.dp).height(42.dp)
                        .background(palette.onBand.copy(alpha = 0.14f)),
                )
                MonthMetric(
                    label = "Pago no mês",
                    value = money(progress.paid).breakableCurrency(),
                    calendar = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CalendarArrowButton(
    pointsLeft: Boolean,
    description: String,
    onClick: () -> Unit,
) {
    val palette = pistachePalette()
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(palette.mintDeep)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 2.2.dp.toPx()
            val nearX = if (pointsLeft) size.width * 0.62f else size.width * 0.38f
            val tipX = if (pointsLeft) size.width * 0.34f else size.width * 0.66f
            val centerY = size.height / 2f
            val wingY = size.height * 0.25f
            drawLine(palette.accent, Offset(nearX, wingY), Offset(tipX, centerY), stroke, StrokeCap.Round)
            drawLine(palette.accent, Offset(tipX, centerY), Offset(nearX, size.height - wingY), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    inMonth: Boolean,
    selected: Boolean,
    marked: Boolean,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val description = dateDescription(date) + if (marked) ", vencimento" else ""
    Column(
        modifier.height(46.dp).clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { onSelect(date) }
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .background(if (selected) palette.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = if (selected || inMonth) FontWeight.Bold else FontWeight.Medium,
                ),
                color = when {
                    selected -> palette.onPrimary
                    inMonth -> palette.onBand
                    else -> palette.onBand.copy(alpha = 0.38f)
                },
            )
        }
        Box(
            Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape)
                .background(if (marked) palette.coral else Color.Transparent),
        )
    }
}

@Composable
private fun MonthMetric(
    label: String,
    value: String,
    calendar: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (calendar) {
            Symbol(ClearlyIcon.CALENDAR_MONTH, null, tint = palette.bandAccent)
        } else {
            Box(
                Modifier.size(20.dp).border(1.5.dp, palette.bandAccent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CheckGlyph(tint = palette.bandAccent, modifier = Modifier.size(12.dp))
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val fontScale = LocalDensity.current.fontScale
            val valueFontSize = (maxWidth.value / (6.9f * fontScale))
                .coerceAtMost(16f)
                .coerceAtLeast(10f)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.onBand.copy(alpha = 0.86f),
                )
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = valueFontSize.sp,
                        lineHeight = (valueFontSize * 1.2f).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.onBand,
                )
            }
        }
    }
}
