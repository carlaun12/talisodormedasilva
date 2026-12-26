package com.clearly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.clearly.domain.FinancialSource
import com.clearly.domain.SourceType
import com.clearly.ui.PortfolioContent
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.components.FilterChips
import com.clearly.ui.components.TimelineItem
import com.clearly.ui.components.WeekStrip
import com.clearly.ui.components.shortLabel
import java.time.LocalDate

@Composable
fun TimelineScreen(data: PortfolioContent.Ready, onOpen: (FinancialSource) -> Unit, onPay: (FinancialSource) -> Unit) {
    var weekDay by rememberSaveable { mutableStateOf(data.today.toEpochDay()) }
    var chosenDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var lookup by rememberSaveable { mutableStateOf<SourceType?>(null) }
    val week = LocalDate.ofEpochDay(weekDay)
    val day = chosenDay?.let(LocalDate::ofEpochDay)
    val sources = data.portfolio.sources.associateBy { it.key }
    val payments = data.timeline.filter { item ->
        (lookup == null || item.source.type == lookup) && (day == null || item.date == day)
    }

    ScreenColumn {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton({ weekDay -= 7; chosenDay = weekDay }) { Text("Semana anterior") }
            TextButton({ weekDay += 7; chosenDay = weekDay }) { Text("Próxima semana") }
        }
        WeekStrip(week, day ?: data.today, { chosenDay = if (it == day) null else it.toEpochDay() })
        FilterChips(lookup, { lookup = it })
        if (day != null) TextButton({ chosenDay = null }) { Text("Mostrar todas as datas") }
        Text(day?.shortLabel() ?: "Próximos pagamentos", style = MaterialTheme.typography.titleLarge)
        if (payments.isEmpty()) {
            ContentMessage("Nenhum pagamento previsto", "Escolha outra data ou outro filtro para ver os próximos pagamentos.")
        } else {
            payments.groupBy { it.date }.forEach { (date, items) ->
                TimelineItem(date, items,
                    onOpen = { payment ->
                        sources[payment.source]?.takeUnless { isCardManagementBlocked(it) }?.let(onOpen)
                    },
                    onPay = { payment ->
                        sources[payment.source]?.takeUnless { isCardManagementBlocked(it) }?.let(onPay)
                    },
                    canOpen = { payment -> !isCardManagementBlocked(payment.source.type) },
                    canPay = { payment ->
                        !isCardManagementBlocked(payment.source.type) &&
                            sources[payment.source]?.dueDate == payment.date
                    },
                )
            }
        }
    }
}
