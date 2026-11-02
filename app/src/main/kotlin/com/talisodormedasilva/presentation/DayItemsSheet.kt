package com.talisodormedasilva.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayItemsSheet(
    date: LocalDate,
    financialItems: List<FinancialItem>,
    isLoading: Boolean,
    hasLoadError: Boolean,
    onDismiss: () -> Unit,
    onAddItem: () -> Unit,
) {
    val dateLabel = date.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu", CalendarLocale))
        .replaceFirstChar { it.titlecase(CalendarLocale) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp)
                .testTag("day-items-sheet"),
        ) {
            Text(stringResource(R.string.day_items_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                dateLabel,
                modifier = Modifier.testTag("day-items-date"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.item_color_legend),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))

            when {
                isLoading -> Text(stringResource(R.string.loading), modifier = Modifier.testTag("day-items-loading"))
                hasLoadError -> Text(stringResource(R.string.load_error), modifier = Modifier.testTag("day-items-error"))
                financialItems.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(stringResource(R.string.empty_day), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.empty_day_description),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).testTag("day-items-list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(financialItems, key = { it.id }) { item -> DayItemRow(item) }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onAddItem,
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("add-item-from-day"),
            ) {
                Text(stringResource(R.string.add_item))
            }
        }
    }
}

@Composable
private fun DayItemRow(item: FinancialItem) {
    val directionLabel = stringResource(
        if (item.direction == FinancialDirection.INFLOW) R.string.expected_inflow else R.string.expected_outflow,
    )
    val amountLabel = item.amountCents?.let { cents ->
        NumberFormat.getCurrencyInstance(CalendarLocale).format(BigDecimal.valueOf(cents, 2))
    } ?: stringResource(R.string.amount_unavailable)

    Surface(
        modifier = Modifier.fillMaxWidth().testTag("day-item-${item.id}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.width(4.dp).height(40.dp).background(financialItemColor(item), RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.label,
                    modifier = Modifier.testTag("day-item-label-${item.id}"),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    directionLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                amountLabel,
                modifier = Modifier.testTag("day-item-amount-${item.id}"),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
