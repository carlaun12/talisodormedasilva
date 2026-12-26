package com.clearly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.clearly.domain.CreditCard
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.theme.categoryColor
import java.time.LocalDate

@Composable
fun TimelineItem(
    date: LocalDate,
    payments: List<UpcomingPayment>,
    onOpen: (UpcomingPayment) -> Unit,
    onPay: (UpcomingPayment) -> Unit,
    canPay: (UpcomingPayment) -> Boolean,
    modifier: Modifier = Modifier,
    canOpen: (UpcomingPayment) -> Boolean = { true },
) {
    val haptics = LocalHapticFeedback.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            date.shortLabel().uppercase(BrazilianLocale),
            Modifier.widthIn(min = 48.dp, max = 72.dp).padding(top = 11.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            payments.forEach { payment ->
                val accent = categoryColor(payment.source.type)
                Box(Modifier.clip(MaterialTheme.shapes.medium).background(accent)) {
                    Surface(Modifier.padding(start = 4.dp), color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(8.dp)) {
                            val openModifier = if (canOpen(payment)) {
                                Modifier.pressable { onOpen(payment) }
                            } else {
                                Modifier
                            }
                            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).then(openModifier)
                                .padding(8.dp)) {
                                Text(payment.name, style = MaterialTheme.typography.titleMedium)
                                Text("${payment.source.type.singular} · ${payment.amountLabel()}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (canPay(payment)) {
                                Button(onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPay(payment)
                                }, modifier = Modifier.align(Alignment.End)) { Text("Pagar") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StackedCardsWallet(
    cards: List<CreditCard>,
    utilization: (CreditCard) -> Double,
    onOpen: (CreditCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (cards.isEmpty()) return
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val cardIndex = selected.mod(cards.size)
    val next by rememberUpdatedState<(Int) -> Unit> { direction ->
        selected = (cardIndex + direction).mod(cards.size)
    }
    val card = cards[cardIndex]
    Column(modifier.widthIn(max = 420.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().pointerInput(cards.size) {
            var drag = 0f
            detectHorizontalDragGestures(
                onDragStart = { drag = 0f },
                onDragEnd = {
                    if (drag > 40.dp.toPx()) next(-1)
                    if (drag < -40.dp.toPx()) next(1)
                },
            ) { change, amount -> change.consume(); drag += amount }
        }) {
            if (cards.size > 2) {
                Box(Modifier.matchParentSize().padding(horizontal = 24.dp)
                    .clip(MaterialTheme.shapes.large).background(categoryColor(card.key.type).copy(alpha = .25f)))
            }
            if (cards.size > 1) {
                Box(Modifier.matchParentSize().padding(top = 10.dp, start = 12.dp, end = 12.dp)
                    .clip(MaterialTheme.shapes.large).background(categoryColor(card.key.type).copy(alpha = .55f)))
            }
            CreditCardTile(card, utilization(card), { onOpen(card) },
                Modifier.fillMaxWidth().padding(top = when {
                    cards.size > 2 -> 20.dp
                    cards.size > 1 -> 10.dp
                    else -> 0.dp
                }), warm = cardIndex % 2 == 1)
        }
        if (cards.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ next(-1) }) { Text("Anterior") }
                Text("${cardIndex + 1} de ${cards.size}", style = MaterialTheme.typography.labelMedium)
                TextButton({ next(1) }) { Text("Próximo") }
            }
        }
    }
}
