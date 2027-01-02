package com.clearly.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.AmountStatus
import com.clearly.domain.FinancialSource
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.Portfolio
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.CardBrand
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.breakableCurrency
import com.clearly.ui.components.cardBrand
import com.clearly.ui.components.money
import com.clearly.ui.components.monthDisplayName
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.components.shortLabel
import com.clearly.ui.monthYearLabel
import com.clearly.ui.weekAround
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun HomeScreen(
    data: PortfolioContent.Ready,
    onOpenSource: (FinancialSource) -> Unit,
    onEditEntry: (LedgerEntry) -> Unit,
    onTimeline: () -> Unit,
    onAddTransaction: () -> Unit,
    onAddAccount: () -> Unit,
    onOpenAccount: (LedgerAccount) -> Unit,
    onSeeAllTransactions: () -> Unit,
    upcomingBetween: (Portfolio, LocalDate, LocalDate, Boolean) -> List<UpcomingPayment>,
) {
    val portfolio = data.portfolio
    val accounts = portfolio.accounts
    val balances = remember(portfolio) { accountBalances(portfolio) }
    val consolidated = remember(balances) { balances.values.sum() }
    val monthCommitments = remember(portfolio, data.today) {
        homeMonthCommitments(portfolio, data.today, upcomingBetween)
    }
    val snapshot = remember(consolidated, monthCommitments.total) {
        homeBalanceSnapshot(consolidated, monthCommitments.total)
    }
    var valuesVisible by rememberSaveable { mutableStateOf(true) }
    var selectedEpoch by rememberSaveable { mutableLongStateOf(data.today.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpoch)
    val weekItems = remember(portfolio, selectedEpoch) {
        homeWeekAgenda(portfolio, selectedDate, upcomingBetween)
    }
    val markedDates = remember(weekItems) { homeAgendaMarkedDates(weekItems) }
    val agendaItems = remember(weekItems, selectedDate) {
        homeAgendaFromSelected(weekItems, selectedDate)
    }

    PistacheHost {
        ScreenColumn(bottomPadding = 24.dp) {
            if (accounts.isEmpty()) {
                HomeEmptyAccountsCard(onAddAccount = onAddAccount)
            } else {
                HomeConsolidatedBalance(
                    balance = consolidated,
                    valuesVisible = valuesVisible,
                    onToggleVisibility = { valuesVisible = !valuesVisible },
                )
                HomeCommitmentCard(
                    commitments = monthCommitments,
                    snapshot = snapshot,
                    valuesVisible = valuesVisible,
                )
            }
            HomeWeekAgenda(
                selectedDate = selectedDate,
                markedDates = markedDates,
                items = agendaItems,
                valuesVisible = valuesVisible,
                onSelectDate = { date -> selectedEpoch = date.toEpochDay() },
                onPreviousWeek = {
                    selectedEpoch = homeWeekSelection(selectedDate, data.today, -1).toEpochDay()
                },
                onNextWeek = {
                    selectedEpoch = homeWeekSelection(selectedDate, data.today, 1).toEpochDay()
                },
                onTimeline = onTimeline,
                onOpenItem = { item ->
                    when (val target = item.target) {
                        is HomeAgendaTarget.Source -> {
                            portfolio.sources.find { it.key == target.key }?.let(onOpenSource)
                        }
                        is HomeAgendaTarget.Entry -> onEditEntry(target.entry)
                    }
                },
            )
            if (accounts.isNotEmpty()) {
                HomeAccountsSection(
                    accounts = accounts,
                    balances = balances,
                    valuesVisible = valuesVisible,
                    onOpenAccount = onOpenAccount,
                    onSeeAll = onSeeAllTransactions,
                )
            }
            HomeNewTransactionButton(onClick = onAddTransaction)
        }
    }
}

private fun homeMoneyText(cents: Long, visible: Boolean): String =
    if (visible) money(cents).breakableCurrency() else "R$ ••••••"

@Composable
private fun HomeConsolidatedBalance(
    balance: Long,
    valuesVisible: Boolean,
    onToggleVisibility: () -> Unit,
) {
    val palette = pistachePalette()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Saldo disponível consolidado",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            HomeEyeButton(
                visible = valuesVisible,
                onClick = onToggleVisibility,
                tint = palette.onSurface,
            )
        }
        val amount = homeMoneyText(balance, valuesVisible)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val fontSize = (maxWidth.value / ((amount.length.coerceAtLeast(1) * 0.58f) * fontScale))
                .coerceIn(22f, 36f)
            Text(
                amount,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.08f).sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = palette.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HomeEyeButton(
    visible: Boolean,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val description = if (visible) "Ocultar valores" else "Mostrar valores"
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.10f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val width = size.width
            val height = size.height
            val strokeWidth = 1.8.dp.toPx()
            val eye = Path().apply {
                moveTo(width * 0.06f, height * 0.5f)
                quadraticBezierTo(width * 0.5f, height * 0.08f, width * 0.94f, height * 0.5f)
                quadraticBezierTo(width * 0.5f, height * 0.92f, width * 0.06f, height * 0.5f)
                close()
            }
            drawPath(
                path = eye,
                color = tint,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            if (visible) {
                drawCircle(tint, radius = height * 0.13f, center = Offset(width * 0.5f, height * 0.5f))
            } else {
                drawLine(
                    color = tint,
                    start = Offset(width * 0.16f, height * 0.82f),
                    end = Offset(width * 0.84f, height * 0.18f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun HomeCommitmentCard(
    commitments: HomeMonthCommitments,
    snapshot: HomeBalanceSnapshot,
    valuesVisible: Boolean,
) {
    val ink = ClearlyColors.PistachioInk
    val forest = ClearlyColors.Forest
    val coral = ClearlyColors.ClearlyCoral
    val monthName = monthDisplayName(commitments.month)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = ClearlyColors.Pistachio,
        contentColor = ink,
    ) {
        Box(Modifier.fillMaxWidth()) {
            HomeCommitmentWaves(
                color = ink,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Livre após as contas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = ink,
                )
                val freeText = homeMoneyText(snapshot.free, valuesVisible)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val fontScale = LocalDensity.current.fontScale
                    val fontSize = (maxWidth.value / ((freeText.length.coerceAtLeast(1) * 0.58f) * fontScale))
                        .coerceIn(20f, 32f)
                    Text(
                        freeText,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.08f).sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (valuesVisible) {
                    HomeSplitBar(
                        snapshot = snapshot,
                        freeColor = forest,
                        committedColor = coral,
                        trackColor = ink,
                    )
                }
                if (snapshot.committedPercent == null || snapshot.freePercent == null) {
                    Text(
                        homeBalanceStatusMessage(snapshot.status),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = ink.copy(alpha = 0.80f),
                    )
                } else if (valuesVisible) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HomeSplitMetric(
                            label = "Livre ${snapshot.freePercent}%",
                            dotColor = forest,
                            modifier = Modifier.weight(1f),
                        )
                        HomeSplitMetric(
                            label = "Comprometido ${snapshot.committedPercent}%",
                            dotColor = coral,
                            modifier = Modifier.weight(1f),
                            alignEnd = true,
                        )
                    }
                }
                Text(
                    "${homeMoneyText(commitments.total, valuesVisible)} a pagar em $monthName",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ink.copy(alpha = 0.88f),
                )
                if (commitments.hasPendingAmount) {
                    Text(
                        "Há valores pendentes sem valor definido.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ink.copy(alpha = 0.78f),
                    )
                }
                if (commitments.hasEstimatedAmount) {
                    Text(
                        "Inclui valores estimados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ink.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

private fun homeBalanceStatusMessage(status: HomeBalanceStatus): String = when (status) {
    HomeBalanceStatus.OVERCOMMITTED -> "Compromissos superam o saldo disponível."
    HomeBalanceStatus.ZERO_BALANCE -> "Sem saldo consolidado disponível."
    HomeBalanceStatus.NEGATIVE_BALANCE -> "Saldo consolidado negativo."
    HomeBalanceStatus.ZERO_FREE -> "Sem valor livre neste mês."
    HomeBalanceStatus.AVAILABLE -> ""
}

@Composable
private fun HomeCommitmentWaves(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val strokeWidth = 1.dp.toPx()
        val lineCount = 5
        val startX = size.width * 0.58f
        for (index in 0 until lineCount) {
            val spread = index / (lineCount - 1f)
            val baseY = size.height * (0.15f + spread * 0.72f)
            val path = Path().apply {
                moveTo(startX, baseY)
                cubicTo(
                    size.width * 0.72f, baseY - size.height * 0.16f,
                    size.width * 0.85f, baseY + size.height * 0.18f,
                    size.width * 1.02f, baseY - size.height * 0.03f,
                )
            }
            drawPath(
                path = path,
                color = color.copy(alpha = 0.20f),
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun HomeSplitBar(
    snapshot: HomeBalanceSnapshot,
    freeColor: Color,
    committedColor: Color,
    trackColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(trackColor.copy(alpha = 0.12f)),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val freeFraction = snapshot.freeFraction.coerceIn(0f, 1f)
            val committedFraction = snapshot.committedFraction.coerceIn(0f, 1f - freeFraction)
            val freeWidth = size.width * freeFraction
            val committedWidth = size.width * committedFraction
            if (freeWidth > 0f) {
                drawRect(freeColor, size = Size(freeWidth, size.height))
            }
            if (committedWidth > 0f) {
                drawRect(
                    color = committedColor,
                    topLeft = Offset(freeWidth, 0f),
                    size = Size(committedWidth, size.height),
                )
            }
        }
    }
}

@Composable
private fun HomeSplitMetric(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = ClearlyColors.PistachioInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeWeekAgenda(
    selectedDate: LocalDate,
    markedDates: Set<LocalDate>,
    items: List<HomeAgendaItem>,
    valuesVisible: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onTimeline: () -> Unit,
    onOpenItem: (HomeAgendaItem) -> Unit,
) {
    val palette = pistachePalette()
    val days = remember(selectedDate) { weekAround(selectedDate) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Agenda da semana",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = palette.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HomeWeekArrow(
                pointsLeft = true,
                description = "Semana anterior",
                onClick = onPreviousWeek,
                tint = palette.onSurface,
            )
            Text(
                monthYearLabel(YearMonth.from(selectedDate)),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onTimeline)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            HomeWeekArrow(
                pointsLeft = false,
                description = "Próxima semana",
                onClick = onNextWeek,
                tint = palette.onSurface,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            days.forEach { date ->
                HomeDayCapsule(
                    date = date,
                    selected = date == selectedDate,
                    marked = date in markedDates,
                    onClick = { onSelectDate(date) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (items.isEmpty()) {
            Text(
                "Nenhum compromisso a partir de ${selectedDate.shortLabel()}.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { item ->
                    key(item.key) {
                        HomeAgendaRow(
                            item = item,
                            valuesVisible = valuesVisible,
                            onClick = { onOpenItem(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeWeekArrow(
    pointsLeft: Boolean,
    description: String,
    onClick: () -> Unit,
    tint: Color,
) {
    val palette = pistachePalette()
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(palette.mintSoft)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val stroke = 2.dp.toPx()
            val nearX = if (pointsLeft) size.width * 0.66f else size.width * 0.34f
            val farX = if (pointsLeft) size.width * 0.34f else size.width * 0.66f
            val centerY = size.height * 0.5f
            val wingY = size.height * 0.24f
            drawLine(tint, Offset(nearX, wingY), Offset(farX, centerY), stroke, StrokeCap.Round)
            drawLine(tint, Offset(farX, centerY), Offset(nearX, size.height - wingY), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun HomeDayCapsule(
    date: LocalDate,
    selected: Boolean,
    marked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val background = if (selected) ClearlyColors.Pistachio else palette.mintSoft
    val content = if (selected) ClearlyColors.PistachioInk else palette.onSurface
    val muted = if (selected) content.copy(alpha = 0.68f) else palette.onSurfaceVariant
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = "${homeWeekdayLabel(date)}, ${date.dayOfMonth}" }
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(
            homeWeekdayLabel(date),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = muted,
            maxLines = 1,
        )
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = content,
            maxLines = 1,
        )
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (marked) palette.coral else Color.Transparent),
        )
    }
}

@Composable
private fun HomeAgendaRow(
    item: HomeAgendaItem,
    valuesVisible: Boolean,
    onClick: () -> Unit,
) {
    val palette = pistachePalette()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    "${item.date.shortLabel()} · ${homeWeekdayLabel(item.date)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                homeAgendaStatusLabel(item)?.let { status ->
                    Text(
                        status,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Box(Modifier.widthIn(max = 136.dp)) {
                Text(
                    homeAgendaAmountLabel(item, valuesVisible),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (item.target is HomeAgendaTarget.Entry) palette.coral else palette.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun homeAgendaStatusLabel(item: HomeAgendaItem): String? = when {
    item.target is HomeAgendaTarget.Entry -> "Despesa manual pendente"
    item.amountStatus == AmountStatus.PENDING -> "Valor pendente"
    item.amountStatus == AmountStatus.ESTIMATED -> "Valor estimado"
    else -> null
}

private fun homeAgendaAmountLabel(item: HomeAgendaItem, visible: Boolean): String = when {
    !visible -> "R$ ••••••"
    item.amountStatus == AmountStatus.PENDING -> "A definir"
    else -> money(item.amount).breakableCurrency()
}

@Composable
private fun HomeAccountsSection(
    accounts: List<LedgerAccount>,
    balances: Map<String, Long>,
    valuesVisible: Boolean,
    onOpenAccount: (LedgerAccount) -> Unit,
    onSeeAll: () -> Unit,
) {
    val palette = pistachePalette()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Minhas contas",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 21.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = palette.onSurface,
            )
            TextButton(
                onClick = onSeeAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    "Ver todas",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent,
                    maxLines = 1,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            accounts.forEach { account ->
                key(account.name) {
                    HomeAccountCard(
                        name = account.name.trim().ifEmpty { "Conta" },
                        balance = balances[account.name] ?: account.openingBalance,
                        valuesVisible = valuesVisible,
                        onClick = { onOpenAccount(account) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeAccountCard(
    name: String,
    balance: Long,
    valuesVisible: Boolean,
    onClick: () -> Unit,
) {
    val colors = homeAccountPastelColors(name)
    val amount = homeMoneyText(balance, valuesVisible)
    Surface(
        modifier = Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = colors.background,
        contentColor = colors.content,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                val fontSize = (maxWidth.value / ((amount.length.coerceAtLeast(1) * 0.58f) * fontScale))
                    .coerceIn(12f, 18f)
                Text(
                    amount,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.1f).sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = colors.content,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private data class HomePastelColors(val background: Color, val content: Color)

private enum class HomePastelFamily(
    val light: HomePastelColors,
    val dark: HomePastelColors,
) {
    LILAC(
        light = HomePastelColors(Color(0xFFECEAFE), Color(0xFF5A50B5)),
        dark = HomePastelColors(Color(0xFF302C4A), Color(0xFFC9C3FF)),
    ),
    PEACH(
        light = HomePastelColors(Color(0xFFFFE8D9), Color(0xFF7A3B16)),
        dark = HomePastelColors(Color(0xFF4A2C27), Color(0xFFFFB4A3)),
    ),
    MINT(
        light = HomePastelColors(Color(0xFFDDF5EF), Color(0xFF0B5E4F)),
        dark = HomePastelColors(Color(0xFF1E4A3B), Color(0xFF8DE6C4)),
    ),
    SKY(
        light = HomePastelColors(Color(0xFFDCEEFF), Color(0xFF0B4A7A)),
        dark = HomePastelColors(Color(0xFF17384F), Color(0xFF9BD4FF)),
    ),
    ROSE(
        light = HomePastelColors(Color(0xFFFFE1E7), Color(0xFF7A1630)),
        dark = HomePastelColors(Color(0xFF4A1B27), Color(0xFFFFB3C2)),
    ),
    YELLOW(
        light = HomePastelColors(Color(0xFFFFF4C2), Color(0xFF6B5200)),
        dark = HomePastelColors(Color(0xFF44380B), Color(0xFFFFE08A)),
    ),
}

private fun homePastelFamily(name: String): HomePastelFamily = when (cardBrand(name)) {
    CardBrand.NUBANK -> HomePastelFamily.LILAC
    CardBrand.SANTANDER -> HomePastelFamily.PEACH
    CardBrand.ITAU, CardBrand.BANCO_DO_BRASIL -> HomePastelFamily.YELLOW
    CardBrand.CAIXA -> HomePastelFamily.SKY
    CardBrand.BRADESCO -> HomePastelFamily.ROSE
    CardBrand.INTER, CardBrand.MERCADO_PAGO, CardBrand.NEON, CardBrand.C6 -> HomePastelFamily.MINT
    CardBrand.OTHER -> HomePastelFamily.MINT
}

@Composable
private fun homeAccountPastelColors(name: String): HomePastelColors {
    val family = homePastelFamily(name)
    return if (LocalClearlyMode.current == ClearlyThemeMode.DARK) family.dark else family.light
}

@Composable
private fun HomeEmptyAccountsCard(onAddAccount: () -> Unit) {
    val palette = pistachePalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PistacheIconCircle(
                    icon = ClearlyIcon.ACCOUNT_BALANCE,
                    size = 48.dp,
                    containerColor = palette.mintPanel,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Comece pelas suas contas",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.onSurface,
                    )
                    Text(
                        "Cadastre uma conta com nome e saldo inicial para ver seu saldo disponível e suas transações.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                    )
                }
            }
            PistachePrimaryButton(
                text = "Adicionar conta",
                onClick = onAddAccount,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HomeNewTransactionButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = ClearlyColors.Pistachio,
            contentColor = ClearlyColors.PistachioInk,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            "+ Nova transação",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}
