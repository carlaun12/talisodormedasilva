package com.talisodormedasilva.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.talisodormedasilva.R
import com.talisodormedasilva.domain.FinancialDirection
import com.talisodormedasilva.domain.FinancialItem
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun UpcomingItemsSection(
    items: List<FinancialItem>,
    isLoading: Boolean,
    hasError: Boolean,
    onOpenDate: (LocalDate) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("upcoming-items"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.upcoming_items_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        when {
            isLoading -> Text(stringResource(R.string.loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            hasError -> Text(stringResource(R.string.upcoming_items_error), color = MaterialTheme.colorScheme.onSurfaceVariant)
            items.isEmpty() -> Text(stringResource(R.string.upcoming_items_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> items.groupBy { it.date }.forEach { (date, dayItems) ->
                UpcomingDateCard(date, dayItems, onOpenDate)
            }
        }
    }
}

@Composable
private fun UpcomingDateCard(
    date: LocalDate,
    items: List<FinancialItem>,
    onClick: (LocalDate) -> Unit,
) {
    val dateLabel = date.format(
        DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' uuuu", CalendarLocale),
    ).replaceFirstChar { it.titlecase(CalendarLocale) }

    Surface(
        onClick = { onClick(date) },
        modifier = Modifier.fillMaxWidth().testTag("upcoming-date-$date"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                dateLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("upcoming-date-label-$date"),
            )
            items.forEach { item ->
                UpcomingItemRow(item)
            }
        }
    }
}

@Composable
private fun UpcomingItemRow(item: FinancialItem) {
    val direction = stringResource(
        if (item.direction == FinancialDirection.INFLOW) R.string.expected_inflow else R.string.expected_outflow,
    )
    val amount = item.amountCents?.let { cents ->
        NumberFormat.getCurrencyInstance(CalendarLocale).format(BigDecimal.valueOf(cents, 2))
    } ?: stringResource(R.string.amount_unavailable)

    Row(
        modifier = Modifier.fillMaxWidth().testTag("upcoming-item-${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.width(4.dp).height(34.dp).background(financialItemColor(item), RoundedCornerShape(4.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                item.label,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(direction, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Text(amount, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
