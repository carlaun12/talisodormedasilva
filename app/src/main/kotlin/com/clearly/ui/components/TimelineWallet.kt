package com.clearly.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.SourceType
import com.clearly.domain.UpcomingPayment
import com.clearly.domain.onDay
import com.clearly.ui.shortMonthLabel
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

internal fun paymentTimelineSubtitle(payment: UpcomingPayment, source: FinancialSource?): String {
    val dateLabel = payment.date.shortLabel()
    val installment = (source as? Loan)?.let { loan ->
        val total = loan.totalInstallments
        if (total != null && total > 0) {
            val current = ((loan.paidInstallments ?: 0) + 1).coerceAtMost(total)
            "Parcela $current de $total"
        } else {
            null
        }
    }
    return if (installment != null) "$dateLabel · $installment" else dateLabel
}

private data class TimelineTileColors(val background: Color, val icon: Color)

@Composable
private fun timelineTileColors(type: SourceType): TimelineTileColors {
    val palette = pistachePalette()
    return when (type) {
        SourceType.LOAN -> TimelineTileColors(palette.pastelMint, palette.onPastelMint)
        SourceType.CARD -> TimelineTileColors(palette.pastelLavender, palette.onPastelLavender)
        SourceType.RECURRING -> TimelineTileColors(palette.pastelMint, palette.onPastelMint)
    }
}

@Composable
fun TimelineItem(
    date: LocalDate,
    payments: List<UpcomingPayment>,
    onOpen: (UpcomingPayment) -> Unit,
    onPay: (UpcomingPayment) -> Unit,
    canPay: (UpcomingPayment) -> Boolean,
    modifier: Modifier = Modifier,
    canOpen: (UpcomingPayment) -> Boolean = { true },
    today: LocalDate? = null,
    sources: Map<com.clearly.domain.SourceKey, FinancialSource> = emptyMap(),
) {
    val palette = pistachePalette()
    val haptics = LocalHapticFeedback.current
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.width(36.dp).padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.onSurface,
            )
            Text(
                shortMonthLabel(date),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.onSurfaceVariant,
            )
        }
        Box(Modifier.width(16.dp).fillMaxHeight()) {
            Box(
                Modifier.align(Alignment.TopCenter).width(1.5.dp).fillMaxHeight()
                    .background(palette.outlineVariant),
            )
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = 18.dp).size(8.dp)
                    .clip(CircleShape).background(palette.accent),
            )
        }
        Column(
            Modifier.weight(1f).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            payments.forEach { payment ->
                val openModifier = if (canOpen(payment)) {
                    Modifier.pressable { onOpen(payment) }
                } else {
                    Modifier
                }
                val overdue = today != null && payment.date < today
                Row(
                    Modifier.fillMaxWidth().then(openModifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val tileColors = timelineTileColors(payment.source.type)
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                            .background(tileColors.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = if (payment.source.type == SourceType.LOAN) {
                            ClearlyIcon.HAND_COIN
                        } else {
                            sourceIcon(payment.source.type, payment.name)
                        }
                        Symbol(icon, null, tint = tileColors.icon)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            payment.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            paymentTimelineSubtitle(payment, sources[payment.source]),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (overdue) palette.coral else palette.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            if (payment.amountStatus == com.clearly.domain.AmountStatus.PENDING) {
                                "Pendente"
                            } else {
                                money(payment.amount).breakableCurrency()
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (overdue) palette.coral else palette.onSurface,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (payment.amountStatus == com.clearly.domain.AmountStatus.ESTIMATED) {
                            Text(
                                "estimado",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = palette.onSurfaceVariant,
                            )
                        }
                        if (canPay(payment)) {
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPay(payment)
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            ) {
                                Text(
                                    "Pagar",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accent,
                                )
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
    onEditInvoices: (CreditCard) -> Unit = {},
) {
    if (cards.isEmpty()) return
    val cardIds = cards.map { it.id }
    var selectedId by rememberSaveable { mutableStateOf(cards.first().id) }
    val activeSelectedId = selectedId.takeIf { id -> cards.any { it.id == id } } ?: cards.first().id
    key(cardIds) {
        StackedCardsWalletContent(
            cards = cards,
            selectedId = activeSelectedId,
            onSelectedIdChange = { selectedId = it },
            utilization = utilization,
            onOpen = onOpen,
            onEditInvoices = onEditInvoices,
            modifier = modifier,
        )
    }
}

@Composable
private fun StackedCardsWalletContent(
    cards: List<CreditCard>,
    selectedId: Long,
    onSelectedIdChange: (Long) -> Unit,
    utilization: (CreditCard) -> Double,
    onOpen: (CreditCard) -> Unit,
    onEditInvoices: (CreditCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialCardIndex = selectedCardIndex(cards, selectedId)
    val initialPage = if (cards.size > 1) {
        virtualPageForCardIndex(initialCardIndex, cards.size)
    } else {
        0
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { if (cards.size > 1) cards.size * CardCarouselCycleCount else 1 },
    )
    val selectedIndex = selectedCardIndex(
        cards = cards,
        selectedId = selectedId,
        fallbackIndex = if (cards.size > 1) cardIndexAtPage(pagerState.currentPage, cards.size) else 0,
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (cards.size > 1) {
                val settledIndex = cardIndexAtPage(page, cards.size)
                onSelectedIdChange(cards[settledIndex].id)
                recenteredVirtualPage(page, cards.size)?.let { centeredPage ->
                    pagerState.scrollToPage(centeredPage)
                }
            } else {
                onSelectedIdChange(cards.first().id)
            }
        }
    }

    val selectIndex: (Int) -> Unit = { index ->
        if (index in cards.indices && cards.size > 1) {
            val targetPage = nearestVirtualPageToCard(
                currentPage = pagerState.currentPage,
                targetCardIndex = index,
                cardCount = cards.size,
            )
            if (pagerState.currentPage != targetPage) {
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = targetPage,
                        animationSpec = walletCarouselAnimation(),
                    )
                }
            }
        }
    }
    val openOrSelectPage: (CreditCard, Int) -> Unit = { card, page ->
        if (pagerState.currentPage == page) {
            onOpen(card)
        } else {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = page,
                    animationSpec = walletCarouselAnimation(),
                )
            }
        }
    }
    val selectedCard = cards[selectedIndex]
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (cards.size == 1) {
            WalletCardFace(
                card = selectedCard,
                onClick = { onOpen(selectedCard) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val pageWidth = minOf(WalletCardMaxWidth, maxWidth * 0.75f)
                val horizontalPadding = ((maxWidth - pageWidth) / 2).coerceAtLeast(0.dp)
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().mousePagerDrag(
                        pagerState = pagerState,
                        pageCount = cards.size * CardCarouselCycleCount,
                        scope = scope,
                    ),
                    pageSize = PageSize.Fixed(pageWidth),
                    pageSpacing = 12.dp,
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                ) { page ->
                    val card = cards[cardIndexAtPage(page, cards.size)]
                    WalletCardFace(
                        card = card,
                        onClick = { openOrSelectPage(card, page) },
                        modifier = Modifier.fillMaxWidth().graphicsLayer {
                            val offset = (
                                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            ).coerceIn(-1f, 1f)
                            val distance = abs(offset)
                            val scale = 1f - 0.11f * distance
                            scaleX = scale
                            scaleY = scale
                            rotationY = -offset * 14f
                            cameraDistance = 14f * density
                            alpha = 1f - 0.24f * distance
                        },
                    )
                }
            }
        }
        WalletCardDetails(card = selectedCard, modifier = Modifier.fillMaxWidth())
        if (cards.size > 1) {
            CardWalletIndicators(
                count = cards.size,
                selectedIndex = selectedIndex,
                onSelect = selectIndex,
            )
        }
        CreditCardDateTiles(card = selectedCard, modifier = Modifier.fillMaxWidth())
        CreditCardLimitBlock(
            card = selectedCard,
            utilization = utilization(selectedCard),
            modifier = Modifier.fillMaxWidth(),
        )
        PendingInvoices(card = selectedCard, onEditInvoices = onEditInvoices, modifier = Modifier.fillMaxWidth())
    }
}

private fun walletCarouselAnimation() = tween<Float>(
    durationMillis = 350,
    easing = FastOutSlowInEasing,
)

private fun Modifier.mousePagerDrag(
    pagerState: PagerState,
    pageCount: Int,
    scope: CoroutineScope,
): Modifier =
    pointerInput(pagerState, pageCount) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type != PointerType.Mouse) return@awaitEachGesture
            val touchSlop = viewConfiguration.touchSlop
            var horizontal = 0f
            var vertical = 0f
            var dragging = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) {
                    if (dragging) {
                        change.consume()
                        val direction = when {
                            horizontal < 0f -> 1
                            horizontal > 0f -> -1
                            else -> 0
                        }
                        val target = (pagerState.currentPage + direction).coerceIn(0, pageCount - 1)
                        if (target != pagerState.currentPage) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = target,
                                    animationSpec = walletCarouselAnimation(),
                                )
                            }
                        }
                    }
                    break
                }
                val delta = change.positionChange()
                horizontal += delta.x
                vertical += delta.y
                if (!dragging) {
                    val horizontalDistance = abs(horizontal)
                    val verticalDistance = abs(vertical)
                    if (horizontalDistance > touchSlop && horizontalDistance > verticalDistance) {
                        dragging = true
                    } else if (verticalDistance > touchSlop && verticalDistance > horizontalDistance) {
                        break
                    }
                }
                if (dragging) change.consume()
            }
        }
    }

@Composable
private fun CardWalletIndicators(
    count: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val palette = pistachePalette()
    val inactive = palette.onSurfaceVariant.copy(alpha = 0.35f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val slotWidth = if (count > 0) {
            minOf(28.dp, maxWidth / count.toFloat())
        } else {
            28.dp
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(count) { index ->
                val active = index == selectedIndex
                val targetWidth = if (active) {
                    minOf(22.dp, (slotWidth - 4.dp).coerceAtLeast(1.dp))
                } else {
                    minOf(6.dp, (slotWidth - 2.dp).coerceAtLeast(1.dp))
                }
                val targetHeight = if (active) 5.dp else 6.dp
                val dotWidth by animateDpAsState(
                    targetValue = targetWidth,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "cardIndicatorWidth",
                )
                val dotHeight by animateDpAsState(
                    targetValue = targetHeight,
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                    label = "cardIndicatorHeight",
                )
                Box(
                    Modifier.width(slotWidth).height(28.dp).clip(CircleShape)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(index) })
                        .semantics { contentDescription = "Cartão ${index + 1} de $count" },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(dotWidth)
                            .height(dotHeight)
                            .clip(CircleShape)
                            .background(if (active) palette.accent else inactive),
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditCardDateTiles(
    card: CreditCard,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CardDateTile(
            label = "Fecha dia",
            value = card.closingDay?.toString() ?: "Não definido",
            calendar = true,
            modifier = Modifier.weight(1f),
        )
        CardDateTile(
            label = "Vence dia",
            value = card.dueDay.toString(),
            calendar = false,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CardDateTile(
    label: String,
    value: String,
    calendar: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.clip(shape).background(palette.mintSoft)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (calendar) {
            Symbol(ClearlyIcon.CALENDAR_MONTH, null, tint = palette.accent, size = 22.dp)
        } else {
            Box(
                Modifier.size(22.dp).border(1.5.dp, palette.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CheckGlyph(tint = palette.accent, modifier = Modifier.size(12.dp))
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.onSurface.copy(alpha = 0.76f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val longValue = value.length > 4
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (longValue) 13.sp else 18.sp,
                    lineHeight = if (longValue) 17.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal data class PendingInvoice(
    val month: YearMonth,
    val dueDate: LocalDate,
    val amount: Long,
)

internal fun pendingInvoices(card: CreditCard): List<PendingInvoice> {
    val openInvoices = card.invoices.filter { it.amount > 0 }.sortedBy { it.month }
    if (openInvoices.isNotEmpty()) {
        return openInvoices.map { invoice ->
            PendingInvoice(
                month = invoice.month,
                dueDate = invoice.month.onDay(card.dueDay),
                amount = invoice.amount,
            )
        }
    }
    return if (card.balance > 0) {
        listOf(PendingInvoice(YearMonth.from(card.dueDate), card.dueDate, card.balance))
    } else {
        emptyList()
    }
}

@Composable
private fun PendingInvoices(
    card: CreditCard,
    onEditInvoices: (CreditCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    val rows = pendingInvoices(card)
    val panelColor = if (dark) Color(0xFF1D1D20) else palette.surfaceVariant
    val invoiceText = if (dark) Color(0xFFFFF7EA) else palette.onSurface
    val invoiceMuted = if (dark) Color(0xFFCDC5BB) else palette.onSurfaceVariant
    val invoiceMint = if (dark) Color(0xFF8DE6C4) else palette.accent
    val dividerColor = if (dark) Color.White.copy(alpha = 0.12f) else palette.outlineVariant
    val panelShape = RoundedCornerShape(18.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Faturas",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = palette.onSurface,
            )
            Box(
                Modifier.clip(CircleShape)
                    .clickable(role = Role.Button) { onEditInvoices(card) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    "Editar",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.accent,
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(panelShape).background(panelColor),
        ) {
            if (rows.isEmpty()) {
                Text(
                    "Nenhuma fatura pendente.",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = invoiceMuted,
                )
            } else {
                rows.forEachIndexed { index, invoice ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 36.dp, end = 12.dp),
                            thickness = 0.5.dp,
                            color = dividerColor,
                        )
                    }
                    InvoiceTimelineRow(
                        invoice = invoice,
                        index = index,
                        total = rows.size,
                        mint = invoiceMint,
                        textColor = invoiceText,
                    )
                }
                Box(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun InvoiceTimelineRow(
    invoice: PendingInvoice,
    index: Int,
    total: Int,
    mint: Color,
    textColor: Color,
) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(14.dp).fillMaxHeight()) {
            Canvas(Modifier.matchParentSize()) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                if (total > 1) {
                    val top = if (index == 0) centerY else 0f
                    val bottom = if (index == total - 1) centerY else size.height
                    drawLine(
                        color = mint.copy(alpha = 0.62f),
                        start = Offset(centerX, top),
                        end = Offset(centerX, bottom),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(
                    color = mint,
                    radius = 3.2.dp.toPx(),
                    center = Offset(centerX, centerY),
                )
            }
        }
        Text(
            invoiceMonthTitle(invoice.month),
            modifier = Modifier.weight(1f).padding(vertical = 9.dp),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            money(invoice.amount).breakableCurrency(),
            modifier = Modifier.padding(vertical = 9.dp),
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = textColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
    }
}

private val invoiceMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", BrazilianLocale)

private fun invoiceMonthTitle(month: YearMonth): String =
    month.format(invoiceMonthFormatter).replaceFirstChar { it.uppercaseChar() }
