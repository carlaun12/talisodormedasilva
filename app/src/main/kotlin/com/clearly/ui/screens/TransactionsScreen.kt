package com.clearly.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.HorizontalEllipsisGlyph
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.breakableCurrency
import com.clearly.ui.components.cardBrand
import com.clearly.ui.components.foldedForMatching
import com.clearly.ui.components.money
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import kotlin.math.abs
import kotlinx.coroutines.launch

private val AccountCardShape = RoundedCornerShape(28.dp)
private val TransactionRowShape = RoundedCornerShape(18.dp)

@Composable
internal fun TransactionsScreen(
    data: PortfolioContent.Ready,
    selectedAccount: String?,
    onSelectedAccountChange: (String?) -> Unit,
    onAddAccount: () -> Unit,
    onEditEntry: (LedgerEntry) -> Unit,
    onDeleteEntry: (LedgerEntry) -> Unit,
) {
    val palette = pistachePalette()
    val portfolio = data.portfolio
    val accounts = portfolio.accounts
    var filter by rememberSaveable { mutableStateOf(TransactionsFilter.ALL) }
    var balancesVisible by rememberSaveable { mutableStateOf(true) }
    val activeAccount = accounts.find { it.name.trim() == selectedAccount?.trim() }

    LaunchedEffect(accounts, selectedAccount) {
        if (selectedAccount != null && activeAccount == null) {
            onSelectedAccountChange(null)
        }
    }

    val balances = remember(portfolio) { accountBalances(portfolio) }
    val totalBalance = balances.values.sum()
    val items = remember(portfolio, activeAccount?.name, filter) {
        transactionRows(portfolio, activeAccount?.name, filter)
    }
    val days = remember(items, data.today) { groupTransactionsByDay(items, data.today) }

    PistacheHost {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 120.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (accounts.isEmpty()) {
                    item(key = "transactions-onboarding") {
                        TransactionsOnboarding(onAddAccount = onAddAccount)
                    }
                } else {
                    item(key = "accounts-carousel") {
                        AccountsCarousel(
                            accounts = accounts,
                            balances = balances,
                            totalBalance = totalBalance,
                            selectedAccount = activeAccount?.name,
                            onSelectedAccountChange = onSelectedAccountChange,
                            balancesVisible = balancesVisible,
                            onToggleBalances = { balancesVisible = !balancesVisible },
                            onAddAccount = onAddAccount,
                        )
                    }
                    item(key = "transactions-filter") {
                        TransactionsFilterTabs(
                            selected = filter,
                            onSelect = { filter = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (days.isEmpty()) {
                    if (accounts.isNotEmpty()) {
                        item(key = "empty-transactions") {
                            EmptyTransactionsMessage(
                                filter = filter,
                                hasAccountFilter = activeAccount != null,
                            )
                        }
                    }
                } else {
                    days.forEach { day ->
                        item(key = "day-header-${day.date}") {
                            TransactionsDayHeader(day)
                        }
                        items(day.items, key = { it.key }) { item ->
                            TransactionRow(
                                item = item,
                                onEdit = onEditEntry,
                                onDelete = onDeleteEntry,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionsOnboarding(onAddAccount: () -> Unit) {
    val palette = pistachePalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PistacheIconCircle(
                icon = ClearlyIcon.ACCOUNT_BALANCE,
                size = 64.dp,
                containerColor = palette.mintPanel,
            )
            Text(
                "Comece pelas suas contas",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = palette.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                "Cadastre uma conta com nome e saldo inicial para acompanhar o saldo disponível e suas transações.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            PistachePrimaryButton(
                text = "Adicionar conta",
                onClick = onAddAccount,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AccountsCarousel(
    accounts: List<LedgerAccount>,
    balances: Map<String, Long>,
    totalBalance: Long,
    selectedAccount: String?,
    onSelectedAccountChange: (String?) -> Unit,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    val pages = remember(accounts) { listOf<LedgerAccount?>(null) + accounts }
    val initialIndex = accounts.indexOfFirst { it.name.trim() == selectedAccount?.trim() }
    val initialPage = if (initialIndex >= 0) initialIndex + 1 else 0
    key(accounts.map { it.name }) {
        val pagerState = rememberPagerState(
            initialPage = initialPage,
            pageCount = { pages.size },
        )
        val scope = rememberCoroutineScope()
        val settledPage = pagerState.settledPage
        LaunchedEffect(settledPage, pages) {
            val name = pages.getOrNull(settledPage)?.name
            if (name?.trim() != selectedAccount?.trim()) {
                onSelectedAccountChange(name)
            }
        }
        Column(
            modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val pageWidth = minOf(maxWidth * 0.82f, 340.dp)
                val horizontalPadding = ((maxWidth - pageWidth) / 2).coerceAtLeast(0.dp)
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    pageSize = PageSize.Fixed(pageWidth),
                    pageSpacing = 12.dp,
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                ) { page ->
                    val account = pages.getOrNull(page)
                    val balance = if (account == null) {
                        totalBalance
                    } else {
                        balances[account.name] ?: account.openingBalance
                    }
                    AccountCarouselCard(
                        accountName = account?.name,
                        consolidated = account == null,
                        balance = balance,
                        balanceVisible = balancesVisible,
                        onToggleBalance = onToggleBalances,
                        modifier = Modifier.fillMaxWidth().graphicsLayer {
                            val offset = (
                                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            ).coerceIn(-1f, 1f)
                            val distance = abs(offset)
                            val scale = 1f - 0.05f * distance
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.12f * distance
                        },
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(pages.size) { index ->
                        val active = index == pagerState.currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 22.dp else 7.dp,
                            animationSpec = tween(durationMillis = 240),
                            label = "accountIndicatorWidth",
                        )
                        val label = pages.getOrNull(index)?.name ?: "Todas as contas"
                        Box(
                            modifier = Modifier.size(width = 32.dp, height = 32.dp)
                                .clip(CircleShape)
                                .selectable(
                                    selected = active,
                                    role = Role.Tab,
                                    onClick = {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    },
                                )
                                .semantics { contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.width(dotWidth).height(7.dp).clip(CircleShape)
                                    .background(
                                        if (active) palette.accent
                                        else palette.onSurfaceVariant.copy(alpha = 0.30f),
                                    ),
                            )
                        }
                    }
                }
                AddAccountButton(
                    onClick = onAddAccount,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}

@Composable
private fun AddAccountButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Box(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .border(1.dp, palette.accent, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Adicionar conta" }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "+ Conta",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.accent,
            maxLines = 1,
        )
    }
}

private data class AccountCardColors(
    val background: Color,
    val content: Color,
    val muted: Color,
    val wave: Color,
)

private data class PastelColors(val background: Color, val content: Color)

private enum class PastelFamily(
    val light: PastelColors,
    val dark: PastelColors,
) {
    LILAC(
        light = PastelColors(Color(0xFFECEAFE), Color(0xFF5A50B5)),
        dark = PastelColors(Color(0xFF302C4A), Color(0xFFC9C3FF)),
    ),
    MINT(
        light = PastelColors(Color(0xFFDDF5EF), Color(0xFF0B5E4F)),
        dark = PastelColors(Color(0xFF1E4A3B), Color(0xFF8DE6C4)),
    ),
    PEACH(
        light = PastelColors(Color(0xFFFFE8D9), Color(0xFF7A3B16)),
        dark = PastelColors(Color(0xFF4A2C27), Color(0xFFFFB4A3)),
    ),
    SKY(
        light = PastelColors(Color(0xFFDCEEFF), Color(0xFF0B4A7A)),
        dark = PastelColors(Color(0xFF17384F), Color(0xFF9BD4FF)),
    ),
    ROSE(
        light = PastelColors(Color(0xFFFFE1E7), Color(0xFF7A1630)),
        dark = PastelColors(Color(0xFF4A1B27), Color(0xFFFFB3C2)),
    ),
    YELLOW(
        light = PastelColors(Color(0xFFFFF4C2), Color(0xFF6B5200)),
        dark = PastelColors(Color(0xFF44380B), Color(0xFFFFE08A)),
    ),
    ORANGE(
        light = PastelColors(Color(0xFFFFE8D2), Color(0xFF8A4400)),
        dark = PastelColors(Color(0xFF4A2D12), Color(0xFFFFC78A)),
    ),
    CORAL(
        light = PastelColors(Color(0xFFFFE3DD), Color(0xFF8B1E1E)),
        dark = PastelColors(Color(0xFF4A211D), Color(0xFFFFB4A8)),
    ),
    AQUA(
        light = PastelColors(Color(0xFFD9F4F6), Color(0xFF005B66)),
        dark = PastelColors(Color(0xFF103B43), Color(0xFF9BE8F0)),
    ),
    SLATE(
        light = PastelColors(Color(0xFFECECF0), Color(0xFF2B2B33)),
        dark = PastelColors(Color(0xFF2E2E35), Color(0xFFE2E2EA)),
    ),
}

private val FallbackPastelFamilies = listOf(
    PastelFamily.MINT,
    PastelFamily.PEACH,
    PastelFamily.SKY,
    PastelFamily.ROSE,
    PastelFamily.LILAC,
    PastelFamily.YELLOW,
    PastelFamily.AQUA,
)

private fun stablePastelHash(value: String): Int {
    var hash = 0x811C9DC5.toInt()
    value.forEach { char ->
        hash = hash xor char.code
        hash *= 0x01000193
    }
    return hash
}

private fun fallbackPastelFamily(value: String): PastelFamily {
    val key = value.trim().foldedForMatching().ifEmpty { "conta" }
    val index = (stablePastelHash(key) and Int.MAX_VALUE) % FallbackPastelFamilies.size
    return FallbackPastelFamilies[index]
}

private fun accountPastelFamily(accountName: String?): PastelFamily {
    val name = accountName?.trim().orEmpty()
    if (name.isEmpty()) return PastelFamily.MINT
    return when (cardBrand(name)) {
        com.clearly.ui.components.CardBrand.NUBANK -> PastelFamily.LILAC
        com.clearly.ui.components.CardBrand.ITAU -> PastelFamily.ORANGE
        com.clearly.ui.components.CardBrand.BANCO_DO_BRASIL -> PastelFamily.YELLOW
        com.clearly.ui.components.CardBrand.CAIXA -> PastelFamily.SKY
        com.clearly.ui.components.CardBrand.BRADESCO -> PastelFamily.ROSE
        com.clearly.ui.components.CardBrand.SANTANDER -> PastelFamily.CORAL
        com.clearly.ui.components.CardBrand.INTER -> PastelFamily.PEACH
        com.clearly.ui.components.CardBrand.C6 -> PastelFamily.SLATE
        com.clearly.ui.components.CardBrand.MERCADO_PAGO -> PastelFamily.AQUA
        com.clearly.ui.components.CardBrand.NEON -> PastelFamily.MINT
        else -> fallbackPastelFamily(name)
    }
}

@Composable
private fun rememberAccountCardColors(accountName: String?, consolidated: Boolean): AccountCardColors {
    val palette = pistachePalette()
    if (consolidated) {
        return AccountCardColors(
            background = palette.mintPanel,
            content = palette.onSurface,
            muted = palette.onSurfaceVariant,
            wave = palette.waveMint,
        )
    }
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    val family = accountPastelFamily(accountName)
    val colors = if (dark) family.dark else family.light
    val waveAlpha = if (family == PastelFamily.LILAC) 0.72f else 0.42f
    return AccountCardColors(
        background = colors.background,
        content = colors.content,
        muted = colors.content.copy(alpha = 0.72f),
        wave = colors.content.copy(alpha = waveAlpha),
    )
}

@Composable
private fun AccountCarouselCard(
    accountName: String?,
    consolidated: Boolean,
    balance: Long,
    balanceVisible: Boolean,
    onToggleBalance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberAccountCardColors(accountName, consolidated)
    val title = accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Todas as contas"
    val subtitle = if (consolidated) "Visão consolidada" else "Conta corrente"
    val amountText = if (balanceVisible) {
        money(balance).breakableCurrency()
    } else {
        "R$ ••••••"
    }
    Box(
        modifier = modifier
            .heightIn(min = 172.dp)
            .clip(AccountCardShape)
            .background(colors.background),
    ) {
        AccountWaves(
            color = colors.wave,
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 19.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = colors.content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.muted,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Saldo disponível",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.muted,
                )
                EyeToggleButton(
                    visible = balanceVisible,
                    onClick = onToggleBalance,
                    tint = colors.content,
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                val estimated = maxWidth.value / ((amountText.length.coerceAtLeast(1) * 0.58f) * fontScale)
                val fontSize = estimated.coerceIn(18f, 28f)
                Text(
                    amountText,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.headlineMedium.copy(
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

@Composable
private fun AccountWaves(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val strokeWidth = 1.dp.toPx()
        val lineCount = 7
        val half = (lineCount - 1) / 2f
        for (index in 0 until lineCount) {
            val spread = (index - half) / half
            val path = Path().apply {
                moveTo(-width * 0.04f, height * (0.78f + spread * 0.10f))
                cubicTo(
                    width * 0.24f,
                    height * (0.34f + spread * 0.22f),
                    width * 0.58f,
                    height * (0.78f + spread * 0.14f),
                    width * 1.04f,
                    height * (0.26f + spread * 0.20f),
                )
            }
            val alphaFactor = (0.62f - index * 0.055f).coerceIn(0.20f, 0.62f)
            drawPath(
                path = path,
                color = color.copy(alpha = color.alpha * alphaFactor),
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
private fun EyeToggleButton(
    visible: Boolean,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val description = if (visible) "Ocultar saldos" else "Mostrar saldos"
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.12f))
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
private fun TransactionsFilterTabs(
    selected: TransactionsFilter,
    onSelect: (TransactionsFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Box(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(palette.surfaceVariant)
            .padding(4.dp),
    ) {
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            TransactionsFilter.entries.forEach { option ->
                val active = option == selected
                Box(
                    modifier = Modifier.weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(CircleShape)
                        .background(if (active) ClearlyColors.Pistachio else Color.Transparent)
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = { onSelect(option) },
                        )
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (active) ClearlyColors.PistachioInk else palette.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionsDayHeader(day: TransactionsDay) {
    val palette = pistachePalette()
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            day.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.mintSoft,
            contentColor = palette.onSurface,
        ) {
            Text(
                day.chipLabel,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.onSurface,
            )
        }
    }
}

@Composable
private fun EmptyTransactionsMessage(
    filter: TransactionsFilter,
    hasAccountFilter: Boolean,
) {
    val palette = pistachePalette()
    val title = if (filter == TransactionsFilter.ALL) "Nenhuma transação ainda" else "Nada neste filtro"
    val description = when {
        hasAccountFilter -> "Ainda não há transações para esta conta. Use o botão + para adicionar."
        filter == TransactionsFilter.ALL -> "Use o botão + para registrar sua primeira entrada, saída ou transferência."
        else -> "Escolha outro filtro ou use o botão + para adicionar uma transação."
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PistachePanelShape,
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = palette.onSurface,
            )
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
        }
    }
}

private data class CategoryVisual(
    val icon: ClearlyIcon,
    val background: Color,
    val tint: Color,
)

@Composable
private fun categoryVisual(category: String): CategoryVisual {
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    val folded = category.foldedForMatching()
    val family = when {
        folded.contains("aliment") || folded.contains("mercado") -> PastelFamily.PEACH
        folded.contains("moradia") || folded.contains("casa") -> PastelFamily.MINT
        folded.contains("transp") -> PastelFamily.SKY
        folded.contains("saude") -> PastelFamily.CORAL
        folded.contains("educ") -> PastelFamily.YELLOW
        folded.contains("lazer") -> PastelFamily.LILAC
        folded.contains("compra") -> PastelFamily.ROSE
        folded.contains("assin") -> PastelFamily.AQUA
        folded.contains("salar") || folded.contains("receit") -> PastelFamily.MINT
        folded.contains("transfer") -> PastelFamily.SKY
        folded.contains("fatura") -> PastelFamily.LILAC
        folded.contains("emprest") -> PastelFamily.PEACH
        folded.contains("recorr") -> PastelFamily.YELLOW
        else -> fallbackPastelFamily(category)
    }
    val colors = if (dark) family.dark else family.light
    val icon = when {
        folded.contains("aliment") || folded.contains("mercado") -> ClearlyIcon.WALLET
        folded.contains("moradia") || folded.contains("casa") -> ClearlyIcon.HOME
        folded.contains("transp") -> ClearlyIcon.ACCOUNT_BALANCE
        folded.contains("saude") -> ClearlyIcon.PERSON
        folded.contains("educ") -> ClearlyIcon.SETTINGS
        folded.contains("lazer") -> ClearlyIcon.CREDIT_CARD
        folded.contains("compra") -> ClearlyIcon.WALLET
        folded.contains("assin") -> ClearlyIcon.AUTORENEW
        folded.contains("salar") || folded.contains("receit") -> ClearlyIcon.HAND_COIN
        folded.contains("transfer") -> ClearlyIcon.ACCOUNT_BALANCE
        folded.contains("fatura") -> ClearlyIcon.CREDIT_CARD
        folded.contains("emprest") -> ClearlyIcon.HAND_COIN
        folded.contains("recorr") -> ClearlyIcon.AUTORENEW
        else -> ClearlyIcon.HAND_COIN
    }
    return CategoryVisual(icon = icon, background = colors.background, tint = colors.content)
}

@Composable
private fun TransactionRow(
    item: TransactionItem,
    onEdit: (LedgerEntry) -> Unit,
    onDelete: (LedgerEntry) -> Unit,
) {
    val palette = pistachePalette()
    val visual = categoryVisual(item.category)
    var menuExpanded by remember { mutableStateOf(false) }
    val editableEntry = item.entry?.takeIf { !item.readOnly }
    val rowModifier = if (editableEntry != null) {
        Modifier.clickable(role = Role.Button) { onEdit(editableEntry) }
    } else {
        Modifier
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(TransactionRowShape)
            .background(palette.surface)
            .then(rowModifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PistacheIconCircle(
            icon = visual.icon,
            size = 44.dp,
            containerColor = visual.background,
            tint = visual.tint,
            description = item.category,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                item.description,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = palette.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.subtitle,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = palette.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!item.hasAccount || item.pending || item.creditOnly) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!item.hasAccount) {
                        TransactionTag(
                            text = "Sem conta",
                            background = palette.surfaceVariant,
                            content = palette.onSurfaceVariant,
                        )
                    }
                    if (item.pending) {
                        TransactionTag(
                            text = "Pendente",
                            background = palette.pastelPeach,
                            content = palette.onPastelPeach,
                        )
                    }
                    if (item.creditOnly) {
                        TransactionTag(
                            text = "Na fatura",
                            background = palette.pastelLavender,
                            content = palette.onPastelLavender,
                        )
                    }
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val amountColor = when (item.flow) {
                TransactionFlow.INCOME -> palette.onPastelMint
                TransactionFlow.TRANSFER -> palette.onSurfaceVariant
                TransactionFlow.EXPENSE -> palette.onSurface
            }
            Text(
                transactionAmountLabel(item),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = amountColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
            )
            if (editableEntry != null) {
                Box {
                    Box(
                        modifier = Modifier.size(28.dp).clip(CircleShape)
                            .clickable(role = Role.Button) { menuExpanded = true }
                            .semantics { contentDescription = "Ações da transação" },
                        contentAlignment = Alignment.Center,
                    ) {
                        HorizontalEllipsisGlyph(
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Editar transação",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.onSurface,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit(editableEntry)
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Excluir transação",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.danger,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete(editableEntry)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionTag(
    text: String,
    background: Color,
    content: Color,
) {
    Surface(
        shape = CircleShape,
        color = background,
        contentColor = content,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = content,
            maxLines = 1,
        )
    }
}

private fun transactionAmountLabel(item: TransactionItem): String {
    val prefix = when (item.flow) {
        TransactionFlow.INCOME -> "+ "
        TransactionFlow.EXPENSE -> "− "
        TransactionFlow.TRANSFER -> ""
    }
    return prefix + money(item.amount).breakableCurrency()
}

@Composable
internal fun AddAccountDialog(
    accounts: List<LedgerAccount>,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (LedgerAccount) -> Unit,
) {
    val palette = pistachePalette()
    var nameInput by rememberSaveable { mutableStateOf("") }
    var balanceInput by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val validation = validateAccountDraft(nameInput, balanceInput, accounts)
    val nameError = validation.errors[AccountField.NAME]?.takeIf { submitted }
    val balanceError = validation.errors[AccountField.OPENING_BALANCE]?.takeIf { submitted }

    PistacheDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = "Adicionar conta",
        icon = ClearlyIcon.ACCOUNT_BALANCE,
        dismissEnabled = !saving,
        content = {
            Text(
                "Informe o nome do banco ou da conta e o saldo inicial.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
            FormTextField(
                value = nameInput,
                onValueChange = { nameInput = it.take(80) },
                enabled = !saving,
                label = "Nome da conta",
                placeholder = "Ex.: Nubank",
                error = nameError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
            FormTextField(
                value = balanceInput,
                onValueChange = { balanceInput = it.take(80) },
                enabled = !saving,
                label = "Saldo inicial",
                placeholder = "0,00",
                prefix = "R\$",
                error = balanceError,
                help = "Valor disponível no momento em que a conta é criada.",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            error?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.danger,
                )
            }
        },
        actions = {
            PistachePrimaryButton(
                text = if (saving) "Salvando…" else "Adicionar conta",
                onClick = {
                    submitted = true
                    if (validation.isValid) {
                        validation.account?.let(onSave)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            PistacheTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
        },
    )
}
