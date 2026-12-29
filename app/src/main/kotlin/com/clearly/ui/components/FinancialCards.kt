package com.clearly.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clearly.domain.AmountStatus
import com.clearly.domain.CreditCard
import com.clearly.domain.Loan
import com.clearly.domain.Payment
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.normalizeBank
import com.clearly.ui.MonthlyProgress
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
import com.clearly.ui.monthlyProgress
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private const val CurrencyWidthEm = 6.9f

data class HeroNumbers(
    val total: Long,
    val due: Long,
    val paid: Long,
    val next: String,
    val trend: String?,
    val forecastNote: String? = null,
) {
    val monthly: MonthlyProgress get() = monthlyProgress(due, paid)
}

@Composable
fun SummaryHeroCard(
    numbers: HeroNumbers,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(palette.mintSoft),
            contentAlignment = Alignment.Center,
        ) {
            StackedCoinsGlyph(palette.accent, palette.mintSoft)
        }
        Box(Modifier.width(1.dp).height(44.dp).background(palette.outlineVariant))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Total em aberto",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.onSurface.copy(alpha = 0.86f),
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                val amountFontSize = (maxWidth.value / (CurrencyWidthEm * fontScale))
                    .coerceAtMost(29f)
                    .coerceAtLeast(18f)
                Text(
                    money(numbers.total).breakableCurrency(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = amountFontSize.sp,
                        lineHeight = (amountFontSize * 1.1f).sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = palette.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun StackedCoinsGlyph(tint: Color, background: Color) {
    Canvas(
        Modifier.size(46.dp).semantics { contentDescription = "Total em aberto" },
    ) {
        val coinWidth = size.width * 0.58f
        val coinHeight = size.height * 0.24f
        val left = (size.width - coinWidth) / 2f
        val strokeWidth = 1.4.dp.toPx()
        listOf(0.70f, 0.54f, 0.38f).forEach { centerYFraction ->
            val top = size.height * centerYFraction - coinHeight / 2f
            drawOval(
                color = tint,
                topLeft = Offset(left, top),
                size = Size(coinWidth, coinHeight),
            )
            drawOval(
                color = background,
                topLeft = Offset(left, top),
                size = Size(coinWidth, coinHeight),
                style = Stroke(strokeWidth),
            )
        }
        val insetX = coinWidth * 0.20f
        val insetY = coinHeight * 0.22f
        drawOval(
            color = background.copy(alpha = 0.85f),
            topLeft = Offset(left + insetX, size.height * 0.38f - coinHeight / 2f + insetY),
            size = Size(coinWidth - insetX * 2f, coinHeight - insetY * 2f),
            style = Stroke(strokeWidth),
        )
    }
}

@Composable
internal fun FittedAmountText(
    amount: Long,
    color: Color,
    modifier: Modifier = Modifier,
    maxFontSizeSp: Float = 30f,
    minFontSizeSp: Float = 14f,
    textAlign: TextAlign = TextAlign.Start,
) {
    val text = money(amount).breakableCurrency()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale
        val estimatedEm = (text.length * 0.62f).coerceAtLeast(1f)
        val fittedSize = (maxWidth.value / (estimatedEm * fontScale))
            .coerceIn(minFontSizeSp, maxFontSizeSp)
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = fittedSize.sp,
                lineHeight = (fittedSize * 1.12f).sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = color,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
        )
    }
}

internal val Loan.hasInstallmentPlan: Boolean
    get() = totalInstallments != null

internal data class PendingLoanInstallment(
    val loan: Loan,
    val amount: Long,
    val dueDate: LocalDate,
)

internal fun nextLoanInstallment(loans: List<Loan>): PendingLoanInstallment? =
    loans.asSequence()
        .filter { it.remaining > 0 }
        .minWithOrNull(compareBy<Loan> { it.dueDate }.thenBy { it.id })
        ?.let { PendingLoanInstallment(it, it.amountDue, it.dueDate) }

internal fun loanProgressFraction(loan: Loan): Double {
    val total = loan.totalInstallments
    return when {
        total != null && total > 0 -> (loan.paidInstallments ?: 0).toDouble() / total
        loan.principal > 0 -> (loan.principal - loan.remaining).toDouble() / loan.principal
        else -> 0.0
    }.coerceIn(0.0, 1.0)
}

internal fun loanProgressCaption(loan: Loan): String {
    val total = loan.totalInstallments
    return if (total != null && total > 0) {
        val paid = (loan.paidInstallments ?: 0).coerceIn(0, total)
        "$paid de $total parcelas pagas"
    } else {
        "${percent(loanProgressFraction(loan))} pago"
    }
}

internal fun loanInstallmentCaption(loan: Loan): String {
    val total = loan.totalInstallments
    return if (total != null && total > 0) {
        val paid = (loan.paidInstallments ?: 0).coerceIn(0, total)
        val suffix = if (total == 1) "paga" else "pagas"
        "$paid de $total $suffix"
    } else {
        loanProgressCaption(loan)
    }
}

internal const val MaxLoanProgressSegments = 24

internal data class LoanProgressSegments(
    val segmentCount: Int,
    val filledSegments: Double,
)

internal fun loanProgressSegments(
    loan: Loan,
    maxSegments: Int = MaxLoanProgressSegments,
): LoanProgressSegments {
    val segmentCap = maxSegments.coerceAtLeast(1)
    val total = loan.totalInstallments
    return if (total != null && total > 0 && total <= segmentCap) {
        val paid = (loan.paidInstallments ?: 0).coerceIn(0, total)
        LoanProgressSegments(total, paid.toDouble())
    } else {
        // Contratos longos e antigos mantêm a proporção distribuída entre os segmentos visíveis.
        LoanProgressSegments(segmentCap, loanProgressFraction(loan) * segmentCap)
    }
}

internal enum class LoanBankBrand { MERCADO_PAGO, NEON, OTHER }

internal fun loanBankBrand(bank: String?): LoanBankBrand {
    val folded = bank?.let(::normalizeBank)?.foldedForMatching().orEmpty()
    return when {
        folded.contains("mercado pago") || folded.contains("mercadopago") -> LoanBankBrand.MERCADO_PAGO
        folded == "neon" || folded.startsWith("neon ") || folded.endsWith(" neon") ||
            folded.contains("banco neon") -> LoanBankBrand.NEON
        else -> LoanBankBrand.OTHER
    }
}

internal fun loanBankMonogram(bank: String?): String? = when (loanBankBrand(bank)) {
    LoanBankBrand.MERCADO_PAGO -> "MP"
    LoanBankBrand.NEON -> "N"
    LoanBankBrand.OTHER -> bankMonogram(bank)
}

private fun loanIcon(loan: Loan): ClearlyIcon =
    if (loan.type.equals("Imobiliário", ignoreCase = true) ||
        loan.type.equals("Mortgage", ignoreCase = true)
    ) {
        ClearlyIcon.HOME
    } else {
        ClearlyIcon.HAND_COIN
    }

private val LoansPanelShape = RoundedCornerShape(22.dp)
private val LoanHeroCream = Color(0xFFFFF0DA)
private val LoanHeroMint = Color(0xFF8DE6C4)

internal fun isCompactLoanLayout(availableWidth: Dp, fontScale: Float): Boolean =
    availableWidth < 400.dp && fontScale <= 1.05f

@Composable
internal fun LoansSummaryPanel(loans: List<Loan>, modifier: Modifier = Modifier) {
    val totalRemaining = remember(loans) { loans.sumOf { it.remaining.coerceAtLeast(0) } }
    val nextInstallment = remember(loans) { nextLoanInstallment(loans) }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(LoansPanelShape).background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF0A261C), Color(0xFF12382A), Color(0xFF1B4B37)),
            ),
        ),
    ) {
        val compact = isCompactLoanLayout(maxWidth, fontScale)
        val stacked = maxWidth < 300.dp || fontScale > 1.3f
        if (stacked) {
            Column(Modifier.fillMaxWidth()) {
                LoanHeroContent(
                    totalRemaining = totalRemaining,
                    nextInstallment = nextInstallment,
                    modifier = Modifier.fillMaxWidth().padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                    ),
                )
                LoanBankIllustration(
                    Modifier.fillMaxWidth().height(118.dp).padding(
                        start = 12.dp,
                        end = 10.dp,
                        top = 4.dp,
                        bottom = 6.dp,
                    ),
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LoanHeroContent(
                    totalRemaining = totalRemaining,
                    nextInstallment = nextInstallment,
                    modifier = Modifier.weight(0.62f).padding(
                        start = 18.dp,
                        end = 6.dp,
                        top = 16.dp,
                        bottom = 16.dp,
                    ),
                )
                LoanBankIllustration(
                    Modifier.weight(0.38f).height(if (compact) 158.dp else 178.dp).padding(
                        start = 2.dp,
                        end = 4.dp,
                        top = 6.dp,
                        bottom = 6.dp,
                    ),
                )
            }
        }
    }
}

@Composable
private fun LoanHeroContent(
    totalRemaining: Long,
    nextInstallment: PendingLoanInstallment?,
    modifier: Modifier = Modifier,
) {
    val cream = LoanHeroCream
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Symbol(ClearlyIcon.HAND_COIN, null, tint = LoanHeroMint, size = 28.dp)
            Text(
                "Saldo devedor",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = cream.copy(alpha = 0.80f),
            )
        }
        FittedAmountText(
            amount = totalRemaining,
            color = cream,
            maxFontSizeSp = 32f,
            minFontSizeSp = 16f,
        )
        Box(
            Modifier.fillMaxWidth(0.74f).height(1.dp)
                .background(cream.copy(alpha = 0.18f)),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Symbol(ClearlyIcon.CALENDAR_MONTH, null, tint = LoanHeroMint, size = 22.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    "Próxima parcela",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = cream.copy(alpha = 0.72f),
                )
                if (nextInstallment != null) {
                    Text(
                        "${money(nextInstallment.amount).breakableCurrency()} · ${nextInstallment.dueDate.shortLabel()}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = cream,
                        maxLines = 2,
                    )
                } else {
                    Text(
                        "Sem parcelas pendentes",
                        style = MaterialTheme.typography.titleSmall,
                        color = cream.copy(alpha = 0.76f),
                    )
                }
            }
        }
    }
}

private data class LoanCardColors(
    val container: Color,
    val border: Color,
    val title: Color,
    val amount: Color,
    val muted: Color,
    val track: Color,
    val fill: Color,
    val fallbackBadge: Color,
    val fallbackBadgeContent: Color,
)

@Composable
private fun loanCardColors(): LoanCardColors {
    val mode = LocalClearlyMode.current
    val palette = pistachePalette()
    return if (mode == ClearlyThemeMode.LIGHT || mode == ClearlyThemeMode.SYSTEM) {
        LoanCardColors(
            container = palette.surface,
            border = palette.outlineVariant.copy(alpha = 0.8f),
            title = palette.onSurface,
            amount = palette.onSurface,
            muted = palette.onSurfaceVariant,
            track = Color(0xFFE3EFEC),
            fill = LoanHeroMint,
            fallbackBadge = palette.mintSoft,
            fallbackBadgeContent = palette.onSurfaceVariant,
        )
    } else if (mode == ClearlyThemeMode.EDITORIAL) {
        LoanCardColors(
            container = palette.graphite,
            border = Color(0xFF3A4D43),
            title = palette.onGraphite,
            amount = palette.onGraphite,
            muted = palette.onGraphiteMuted,
            track = Color(0xFF35483F),
            fill = LoanHeroMint,
            fallbackBadge = Color(0xFF35483F),
            fallbackBadgeContent = palette.onGraphite,
        )
    } else {
        LoanCardColors(
            container = palette.graphite,
            border = Color(0xFF323438),
            title = palette.onGraphite,
            amount = palette.onGraphite,
            muted = palette.onGraphiteMuted,
            track = Color(0xFF2E3135),
            fill = LoanHeroMint,
            fallbackBadge = Color(0xFF303338),
            fallbackBadgeContent = Color(0xFFDAD4CB),
        )
    }
}

private val LoanCategoryCardShape = RoundedCornerShape(16.dp)

@Composable
internal fun LoanCategoryCard(
    loan: Loan,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = loanCardColors()
    val progress = remember(loan) { loanProgressSegments(loan) }
    val caption = remember(loan) { loanInstallmentCaption(loan) }
    val settled = loan.remaining <= 0
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(LoanCategoryCardShape)
            .background(colors.container)
            .border(1.dp, colors.border, LoanCategoryCardShape)
            .pressable(onClick),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val compact = isCompactLoanLayout(maxWidth, fontScale)
        val horizontalPadding = if (compact) 10.dp else 14.dp
        val verticalPadding = if (compact) 10.dp else 14.dp
        val rowSpacing = if (compact) 8.dp else 12.dp
        val contentSpacing = if (compact) 6.dp else 8.dp
        val nameStyle = if (compact) {
            MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        } else {
            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        }
        val amountStyle = if (compact) {
            MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        } else {
            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(rowSpacing),
        ) {
            LoanBankBadge(bank = loan.bank, colors = colors, compact = compact)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(contentSpacing)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val stacked = maxWidth < 190.dp || fontScale > 1.25f
                    val name: @Composable (Modifier) -> Unit = { nameModifier ->
                        Text(
                            loan.displayName,
                            modifier = nameModifier,
                            style = nameStyle,
                            color = colors.title,
                        )
                    }
                    val amount: @Composable (Modifier) -> Unit = { amountModifier ->
                        Text(
                            money(loan.remaining).breakableCurrency(),
                            modifier = amountModifier,
                            style = amountStyle,
                            color = if (settled) colors.muted else colors.amount,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            name(Modifier.fillMaxWidth())
                            amount(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                        ) {
                            name(Modifier.weight(1f))
                            amount(Modifier)
                        }
                    }
                }
                LoanSegmentedProgressBar(
                    segments = progress,
                    fill = colors.fill,
                    track = colors.track,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.muted,
                    maxLines = 2,
                )
            }
            ChevronRight(tint = colors.muted)
        }
    }
}

@Composable
private fun LoanBankBadge(bank: String?, colors: LoanCardColors, compact: Boolean = false) {
    val brand = loanBankBrand(bank)
    val monogram = loanBankMonogram(bank)
    val background: Color
    val content: Color
    when (brand) {
        LoanBankBrand.MERCADO_PAGO -> {
            background = Color(0xFF009EE3)
            content = Color.White
        }
        LoanBankBrand.NEON -> {
            background = Color(0xFF00E5E5)
            content = Color(0xFF0A0A0A)
        }
        LoanBankBrand.OTHER -> {
            background = colors.fallbackBadge
            content = colors.fallbackBadgeContent
        }
    }
    val badgeSize = if (compact) 38.dp else 44.dp
    val badgeCorner = if (compact) 10.dp else 12.dp
    Box(
        Modifier.size(badgeSize).clip(RoundedCornerShape(badgeCorner)).background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (monogram != null) {
            val monogramSize = when {
                monogram.length == 1 && compact -> 16.sp
                monogram.length == 1 -> 18.sp
                compact -> 12.sp
                else -> 14.sp
            }
            Text(
                monogram,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = monogramSize,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = content,
                maxLines = 1,
            )
        } else {
            Symbol(ClearlyIcon.ACCOUNT_BALANCE, null, tint = content, size = if (compact) 20.dp else 22.dp)
        }
    }
}

@Composable
private fun LoanSegmentedProgressBar(
    segments: LoanProgressSegments,
    fill: Color,
    track: Color,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    var started by remember { mutableStateOf(isPreview) }
    LaunchedEffect(Unit) { started = true }
    val animatedFill by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "Loan installments progress",
    )
    Canvas(modifier.height(5.dp)) {
        val count = segments.segmentCount.coerceAtLeast(1)
        val preferredGap = 2.dp.toPx()
        val gap = if (count > 1) {
            preferredGap.coerceAtMost(size.width * 0.28f / (count - 1))
        } else {
            0f
        }
        val segmentWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val radius = size.height / 2f
        for (index in 0 until count) {
            val left = index * (segmentWidth + gap)
            drawRoundRect(
                color = track,
                topLeft = Offset(left, 0f),
                size = Size(segmentWidth, size.height),
                cornerRadius = CornerRadius(radius),
            )
            val segmentFill = ((segments.filledSegments * animatedFill) - index)
                .coerceIn(0.0, 1.0)
                .toFloat()
            if (segmentFill > 0f) {
                val width = (segmentWidth * segmentFill).coerceAtLeast(1f)
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(left, 0f),
                    size = Size(width, size.height),
                    cornerRadius = CornerRadius(minOf(radius, width / 2f)),
                )
            }
        }
    }
}

@Composable
fun LoanCard(loan: Loan, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    val progress = loanProgressFraction(loan)
    val caption = loanProgressCaption(loan)
    val settled = loan.remaining <= 0
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .pressable(onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(palette.pastelMint),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(loanIcon(loan), null, tint = palette.accent, size = 26.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 210.dp || LocalDensity.current.fontScale > 1.25f
                val nameBlock: @Composable (Modifier) -> Unit = { nameModifier ->
                    Text(
                        loan.displayName,
                        modifier = nameModifier,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val amountBlock: @Composable (Modifier) -> Unit = { amountModifier ->
                    Text(
                        money(loan.remaining).breakableCurrency(),
                        modifier = amountModifier,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (settled) palette.onSurfaceVariant else palette.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        nameBlock(Modifier.fillMaxWidth())
                        amountBlock(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        nameBlock(Modifier.weight(1f))
                        amountBlock(Modifier)
                    }
                }
            }
            AnimatedBar(
                fraction = progress,
                fill = SolidColor(palette.accent),
                trackColor = palette.outlineVariant,
                modifier = Modifier.fillMaxWidth(),
                height = 6.dp,
            )
            Text(
                caption,
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceVariant,
            )
        }
        ChevronRight(tint = palette.onSurfaceVariant)
    }
}

@Composable
fun CreditCardTile(
    card: CreditCard,
    utilization: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    warm: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CreditCardFace(
            card = card,
            warm = warm,
            modifier = Modifier.fillMaxWidth().pressable(onClick),
        )
        CreditCardLimitBlock(
            card = card,
            utilization = utilization,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun bankMonogram(bank: String?): String? {
    val normalized = bank?.let(::normalizeBank).orEmpty()
    if (normalized.isEmpty()) return null
    val words = normalized.split(' ').filter { it.isNotBlank() }
    val letters = if (words.size >= 2) {
        words.take(2).mapNotNull { word -> word.firstOrNull { it.isLetter() } }
    } else {
        words.first().filter { it.isLetter() }.take(2).toList()
    }
    return letters.joinToString("").uppercase(BrazilianLocale).ifEmpty { null }
}

@Composable
private fun CardBankMark(
    brand: CardBrand,
    bank: String,
    palette: CardBrandPalette,
) {
    when (brand) {
        CardBrand.NUBANK -> {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(palette.badgeBackground),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "nu",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 18.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    ),
                    color = palette.badgeContent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        CardBrand.MERCADO_PAGO -> MercadoPagoMark(palette)
        else -> {
            val monogram = bankMonogram(bank)
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    .background(palette.badgeBackground),
                contentAlignment = Alignment.Center,
            ) {
                if (monogram != null) {
                    Text(
                        monogram,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = if (monogram.length <= 1) 16.sp else 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = palette.badgeContent,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Symbol(
                        ClearlyIcon.ACCOUNT_BALANCE,
                        null,
                        tint = palette.badgeContent,
                        size = 20.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun MercadoPagoMark(palette: CardBrandPalette) {
    Canvas(Modifier.size(width = 38.dp, height = 28.dp)) {
        val width = size.width
        val height = size.height
        drawOval(color = palette.badgeBackground)
        val handColor = palette.badgeContent
        val stroke = (width * 0.065f).coerceAtLeast(1.4.dp.toPx())
        val leftArm = Path().apply {
            moveTo(width * 0.20f, height * 0.44f)
            cubicTo(
                width * 0.30f, height * 0.28f,
                width * 0.44f, height * 0.33f,
                width * 0.50f, height * 0.45f,
            )
        }
        drawPath(
            leftArm,
            handColor,
            style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val rightArm = Path().apply {
            moveTo(width * 0.80f, height * 0.44f)
            cubicTo(
                width * 0.70f, height * 0.28f,
                width * 0.56f, height * 0.33f,
                width * 0.50f, height * 0.45f,
            )
        }
        drawPath(
            rightArm,
            handColor,
            style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val clasp = Path().apply {
            moveTo(width * 0.40f, height * 0.50f)
            cubicTo(
                width * 0.44f, height * 0.57f,
                width * 0.50f, height * 0.64f,
                width * 0.58f, height * 0.68f,
            )
        }
        drawPath(
            clasp,
            handColor,
            style = Stroke(stroke * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawLine(
            handColor,
            Offset(width * 0.47f, height * 0.48f),
            Offset(width * 0.59f, height * 0.59f),
            stroke * 0.8f,
            StrokeCap.Round,
        )
        drawLine(
            handColor,
            Offset(width * 0.53f, height * 0.38f),
            Offset(width * 0.66f, height * 0.50f),
            stroke * 0.8f,
            StrokeCap.Round,
        )
    }
}

@Composable
internal fun CreditCardFace(
    card: CreditCard,
    @Suppress("UNUSED_PARAMETER") warm: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bank = card.bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() }
    val brand = remember(card.bank) { cardBrand(card.bank) }
    val palette = remember(brand, card.bank, card.name) {
        cardBrandPalette(brand, card.bank ?: card.name)
    }
    val nextInvoice = pendingInvoices(card).firstOrNull()
    val displayedAmount = nextInvoice?.amount ?: 0L
    val hasBalance = displayedAmount > 0
    val faceName = remember(card.name, card.bank, card.last4) { cardFaceName(card) }
    val shape = RoundedCornerShape(16.dp)
    val identifier = "•••• ${card.last4}"
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(shape).background(
            Brush.linearGradient(listOf(palette.gradientStart, palette.gradientEnd)),
        ),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val width = size.width
            val height = size.height
            val curveStroke = 1.2.dp.toPx()
            val curveColor = palette.accent.copy(alpha = 0.34f)
            val upperCurve = Path().apply {
                moveTo(width * 0.58f, -height * 0.10f)
                cubicTo(
                    width * 0.78f, height * 0.08f,
                    width * 0.70f, height * 0.36f,
                    width * 1.06f, height * 0.46f,
                )
            }
            drawPath(
                upperCurve,
                curveColor,
                style = Stroke(curveStroke, cap = StrokeCap.Round),
            )
            val lowerCurve = Path().apply {
                moveTo(-width * 0.06f, height * 0.80f)
                cubicTo(
                    width * 0.18f, height * 0.62f,
                    width * 0.36f, height * 0.84f,
                    width * 0.60f, height * 1.08f,
                )
            }
            drawPath(
                lowerCurve,
                curveColor.copy(alpha = curveColor.alpha * 0.72f),
                style = Stroke(curveStroke, cap = StrokeCap.Round),
            )
        }
        val fontScale = LocalDensity.current.fontScale
        val stackedBottom = fontScale > 1.35f || maxWidth < 235.dp
        Column(
            Modifier.fillMaxWidth().heightIn(min = 138.dp)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CardBankMark(brand, bank ?: card.name, palette)
                Box(
                    Modifier.width(1.dp).height(28.dp)
                        .background(palette.content.copy(alpha = 0.32f)),
                )
                Text(
                    faceName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = palette.content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (stackedBottom) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        identifier,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp,
                        ),
                        color = palette.content.copy(alpha = 0.92f),
                        maxLines = 1,
                        softWrap = false,
                    )
                    CardFaceInvoiceBlock(
                        amount = displayedAmount,
                        hasBalance = hasBalance,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        identifier,
                        modifier = Modifier.weight(0.35f),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp,
                        ),
                        color = palette.content.copy(alpha = 0.92f),
                        maxLines = 1,
                        softWrap = false,
                    )
                    CardFaceInvoiceBlock(
                        amount = displayedAmount,
                        hasBalance = hasBalance,
                        palette = palette,
                        modifier = Modifier.weight(0.65f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CardFaceInvoiceBlock(
    amount: Long,
    hasBalance: Boolean,
    palette: CardBrandPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            "Fatura atual",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.content.copy(alpha = 0.82f),
            maxLines = 1,
        )
        if (hasBalance) {
            val amountText = remember(amount) { money(amount).breakableCurrency() }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val fontScale = LocalDensity.current.fontScale
                val estimatedEm = (amountText.length * 0.60f).coerceAtLeast(1f)
                val fittedSize = (maxWidth.value / (estimatedEm * fontScale))
                    .coerceIn(13f, 28f)
                Text(
                    amountText,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = fittedSize.sp,
                        lineHeight = (fittedSize * 1.08f).sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = palette.content,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Text(
                "Sem fatura atual",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = palette.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun CreditCardLimitBlock(
    card: CreditCard,
    utilization: Double,
    modifier: Modifier = Modifier,
) {
    val summary = remember(card.balance, card.limit) {
        cardLimitSummary(card.balance, card.limit)
    }
    val palette = pistachePalette()
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    val container = when {
        dark && summary.exceeded -> Color(0xFF45131B)
        dark -> Color(0xFF103B2A)
        summary.exceeded -> palette.pastelPeach
        else -> palette.pastelMint
    }
    val accent = when {
        dark && summary.exceeded -> Color(0xFFFF8C78)
        dark -> Color(0xFF74E3A5)
        summary.exceeded -> palette.onPastelPeach
        else -> palette.onPastelMint
    }
    val content = if (dark) Color(0xFFFFF0DA) else palette.onSurface
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(container)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            if (summary.exceeded) {
                AlertTriangleGlyph(accent, Modifier.size(24.dp))
            } else {
                CheckGlyph(tint = accent, modifier = Modifier.size(22.dp))
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                "Limite utilizado",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = content.copy(alpha = 0.76f),
                maxLines = 1,
            )
            Text(
                cardLimitUsageText(summary),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = content,
                maxLines = 2,
            )
            Text(
                cardLimitStatusText(summary),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun AlertTriangleGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        val triangle = Path().apply {
            moveTo(width * 0.50f, height * 0.14f)
            lineTo(width * 0.92f, height * 0.84f)
            lineTo(width * 0.08f, height * 0.84f)
            close()
        }
        drawPath(
            triangle,
            tint,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawLine(
            tint,
            Offset(width * 0.50f, height * 0.39f),
            Offset(width * 0.50f, height * 0.60f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(tint, radius = 1.2.dp.toPx(), center = Offset(width * 0.50f, height * 0.72f))
    }
}

private val RecurringSummaryShape = RoundedCornerShape(22.dp)
private val RecurringGroupShape = RoundedCornerShape(20.dp)
private val RecurringPausedPanelShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val RecurringHeroCream = Color(0xFFFFF0DA)
private val RecurringHeroAmber = Color(0xFFF3D58A)
private val RecurringHeroCoral = Color(0xFFFFB4A3)
private val RecurringCompactHeroHeight = 135.dp
private val RecurringRegularHeroHeight = 156.dp

internal fun isCompactRecurringSummaryLayout(availableWidth: Dp, fontScale: Float): Boolean =
    availableWidth < 300.dp || fontScale > 1.3f

internal fun isCompactRecurringLayout(availableWidth: Dp, fontScale: Float): Boolean =
    availableWidth in 300.dp..480.dp && fontScale <= 1.1f

internal fun isCompactRecurringRowLayout(
    availableWidth: Dp,
    fontScale: Float,
    amountTextLength: Int,
): Boolean = availableWidth >= 320.dp && fontScale <= 1.1f && amountTextLength <= 11

@Composable
internal fun RecurringSummaryPanel(
    overview: RecurringOverview,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(RecurringSummaryShape).background(
            Brush.linearGradient(
                colors = listOf(Color(0xFF0A261C), Color(0xFF12382A), Color(0xFF1B4B37)),
            ),
        ),
    ) {
        val stacked = isCompactRecurringSummaryLayout(maxWidth, fontScale)
        val compact = isCompactRecurringLayout(maxWidth, fontScale)
        if (stacked) {
            Column(Modifier.fillMaxWidth()) {
                RecurringHeroContent(
                    overview = overview,
                    compact = false,
                    modifier = Modifier.fillMaxWidth().padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                    ),
                )
                RecurringSummaryIllustration(
                    Modifier.fillMaxWidth().height(124.dp).padding(
                        start = 12.dp,
                        end = 10.dp,
                        top = 4.dp,
                        bottom = 6.dp,
                    ),
                )
            }
        } else {
            val heroHeight = if (compact) RecurringCompactHeroHeight else RecurringRegularHeroHeight
            Row(
                Modifier.fillMaxWidth().heightIn(min = heroHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RecurringHeroContent(
                    overview = overview,
                    compact = compact,
                    modifier = Modifier.weight(if (compact) 0.54f else 0.58f).padding(
                        start = if (compact) 14.dp else 18.dp,
                        end = if (compact) 2.dp else 6.dp,
                        top = if (compact) 10.dp else 16.dp,
                        bottom = if (compact) 10.dp else 16.dp,
                    ),
                )
                RecurringSummaryIllustration(
                    Modifier.weight(if (compact) 0.46f else 0.42f).height(heroHeight),
                )
            }
        }
    }
}

@Composable
private fun RecurringHeroContent(
    overview: RecurringOverview,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp),
    ) {
        Text(
            "Soma das ativas",
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = if (compact) 13.sp else 14.sp,
                lineHeight = if (compact) 16.sp else 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = RecurringHeroCream.copy(alpha = 0.80f),
        )
        FittedAmountText(
            amount = overview.total,
            color = RecurringHeroCream,
            maxFontSizeSp = if (compact) 29f else 32f,
            minFontSizeSp = 15f,
        )
        Text(
            activeRecurringLabel(overview.activeCount),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (compact) 11.sp else 12.sp,
                lineHeight = if (compact) 13.sp else 16.sp,
            ),
            color = RecurringHeroCream.copy(alpha = 0.78f),
        )
        if (overview.hasEstimated) {
            Text(
                "Inclui estimativa",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = if (compact) 11.sp else 12.sp,
                    lineHeight = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = RecurringHeroAmber,
            )
        }
        if (overview.hasPending) {
            Text(
                "Há valores pendentes",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = if (compact) 11.sp else 12.sp,
                    lineHeight = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = RecurringHeroCoral,
            )
        }
    }
}

private data class RecurringCardColors(
    val container: Color,
    val border: Color,
    val title: Color,
    val muted: Color,
    val divider: Color,
    val mint: Color,
    val amber: Color,
)

@Composable
private fun recurringCardColors(): RecurringCardColors {
    val mode = LocalClearlyMode.current
    val palette = pistachePalette()
    return if (mode == ClearlyThemeMode.DARK) {
        RecurringCardColors(
            container = palette.graphite,
            border = Color(0xFF323438),
            title = palette.onGraphite,
            muted = palette.onGraphiteMuted,
            divider = Color(0xFF2E3135),
            mint = Color(0xFF8DE6C4),
            amber = Color(0xFFF3D58A),
        )
    } else {
        RecurringCardColors(
            container = palette.surface,
            border = palette.outlineVariant.copy(alpha = 0.85f),
            title = palette.onSurface,
            muted = palette.onSurfaceVariant,
            divider = palette.outlineVariant,
            mint = Color(0xFF45B89A),
            amber = Color(0xFFB26A00),
        )
    }
}

@Composable
internal fun RecurringGroupCard(
    group: RecurringGroup,
    today: LocalDate,
    onOpen: (RecurringExpense) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = recurringCardColors()
    val fontScale = LocalDensity.current.fontScale
    var expanded by rememberSaveable(group.title) { mutableStateOf(true) }
    Surface(
        modifier.fillMaxWidth(),
        shape = RecurringGroupShape,
        color = colors.container,
        contentColor = colors.title,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = isCompactRecurringLayout(maxWidth, fontScale)
                val stackedHeader = maxWidth < 270.dp || fontScale > 1.25f
                Row(
                    Modifier.fillMaxWidth().clickable { expanded = !expanded }
                        .heightIn(min = if (compact) 46.dp else 52.dp)
                        .padding(
                            horizontal = if (compact) 10.dp else 12.dp,
                            vertical = if (compact) 8.dp else 10.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
                ) {
                    RecurringGroupBadge(
                        title = group.title,
                        size = if (compact) 28.dp else 32.dp,
                    )
                    if (stackedHeader) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                group.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.title,
                            )
                            Text(
                                money(group.subtotal).breakableCurrency(),
                                modifier = Modifier.align(Alignment.End),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = colors.title,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        Text(
                            group.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (compact) 14.sp else 15.sp,
                                lineHeight = if (compact) 18.sp else 20.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            money(group.subtotal).breakableCurrency(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (compact) 13.5.sp else 14.sp,
                                lineHeight = if (compact) 18.sp else 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = colors.title,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    ChevronRight(
                        tint = colors.muted,
                        modifier = Modifier.rotate(if (expanded) -90f else 90f),
                    )
                }
            }
            if (expanded) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider.copy(alpha = 0.8f))
                group.items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            thickness = 0.5.dp,
                            color = colors.divider.copy(alpha = 0.75f),
                        )
                    }
                    RecurringRow(
                        projection = item,
                        today = today,
                        onClick = { onOpen(item.expense) },
                        onToggle = { onToggle(item.expense, it) },
                        modifier = Modifier.fillMaxWidth(),
                        isFirst = index == 0,
                        isLast = index == group.items.lastIndex,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecurringGroupBadge(
    title: String,
    size: Dp = 28.dp,
) {
    val palette = pistachePalette()
    val house = title == RecurringHouseGroup
    val container = if (house) palette.pastelMint else palette.pastelLavender
    val content = if (house) palette.onPastelMint else palette.onPastelLavender
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.31f)).background(container),
        contentAlignment = Alignment.Center,
    ) {
        if (house) {
            Symbol(
                icon = ClearlyIcon.HOME_FILLED,
                description = null,
                modifier = Modifier.size(size * 0.58f),
                tint = content,
            )
        } else {
            RecurringLayersGlyph(
                tint = content,
                modifier = Modifier.size(size * 0.62f),
            )
        }
    }
}

@Composable
private fun RecurringLayersGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val top = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.92f, h * 0.32f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.08f, h * 0.32f)
            close()
        }
        drawPath(top, tint)
        val stroke = (w * 0.12f).coerceAtLeast(1.2f)
        drawLine(tint, Offset(w * 0.10f, h * 0.48f), Offset(w * 0.50f, h * 0.70f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.90f, h * 0.48f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.10f, h * 0.68f), Offset(w * 0.50f, h * 0.90f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.90f), Offset(w * 0.90f, h * 0.68f), stroke, StrokeCap.Round)
    }
}

@Composable
internal fun PausedRecurringPanel(
    expenses: List<RecurringExpense>,
    today: LocalDate,
    payments: List<Payment>,
    onOpen: (RecurringExpense) -> Unit,
    onToggle: (RecurringExpense, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = recurringCardColors()
    val sorted = remember(expenses) { pausedRecurringExpenses(expenses) }
    Surface(
        modifier.fillMaxWidth(),
        shape = RecurringPausedPanelShape,
        color = colors.container,
        contentColor = colors.title,
        border = BorderStroke(1.dp, colors.border),
        shadowElevation = 6.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                "Pausadas",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.title,
            )
            if (sorted.isEmpty()) {
                Text(
                    "Nenhuma despesa pausada.",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            } else {
                sorted.forEachIndexed { index, expense ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            thickness = 0.5.dp,
                            color = colors.divider.copy(alpha = 0.75f),
                        )
                    }
                    RecurringRow(
                        expense = expense,
                        today = today,
                        onClick = { onOpen(expense) },
                        onToggle = { onToggle(expense, it) },
                        modifier = Modifier.fillMaxWidth(),
                        payments = payments,
                        isFirst = index == 0,
                        isLast = index == sorted.lastIndex,
                    )
                }
            }
        }
    }
}

private data class RecurringServiceColors(val background: Color, val foreground: Color)

@Composable
private fun recurringServiceColors(service: RecurringService, active: Boolean): RecurringServiceColors {
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    if (!active) {
        return RecurringServiceColors(
            background = if (dark) Color(0xFF303234) else Color(0xFFF0F1F2),
            foreground = if (dark) Color(0xFFB8BCC2) else Color(0xFF6B7178),
        )
    }
    return when (service) {
        RecurringService.INTERNET -> RecurringServiceColors(Color(0xFF2F6FE4), Color.White)
        RecurringService.WATER -> RecurringServiceColors(Color(0xFF0E9DBD), Color.White)
        RecurringService.HOME -> RecurringServiceColors(Color(0xFF2C9A68), Color.White)
        RecurringService.BOT -> RecurringServiceColors(Color(0xFF0E9276), Color.White)
        RecurringService.BAG -> RecurringServiceColors(Color(0xFFE0A100), Color(0xFF2B2000))
        RecurringService.STREAMING -> RecurringServiceColors(Color(0xFFE5533D), Color.White)
        RecurringService.GYM -> RecurringServiceColors(Color(0xFF4B63D8), Color.White)
        RecurringService.MUSIC -> RecurringServiceColors(Color(0xFF6C52D9), Color.White)
        RecurringService.OTHER -> RecurringServiceColors(Color(0xFF0D9887), Color.White)
    }
}

@Composable
private fun RecurringServiceBadge(
    service: RecurringService,
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val colors = recurringServiceColors(service, active)
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.30f)).background(colors.background),
        contentAlignment = Alignment.Center,
    ) {
        RecurringServiceGlyph(
            service = service,
            tint = colors.foreground,
            cutout = colors.background,
            modifier = Modifier.size(size * 0.60f),
        )
    }
}

@Composable
private fun RecurringServiceGlyph(
    service: RecurringService,
    tint: Color,
    cutout: Color,
    modifier: Modifier = Modifier,
) {
    when (service) {
        RecurringService.INTERNET -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val stroke = 2.1.dp.toPx()
            val cx = w * 0.5f
            val cy = h * 0.74f
            listOf(0.20f, 0.38f, 0.56f).forEach { fraction ->
                val radius = w * fraction
                drawArc(
                    color = tint,
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            drawCircle(tint, radius = stroke * 0.72f, center = Offset(cx, cy))
        }
        RecurringService.WATER -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val drop = Path().apply {
                moveTo(w * 0.50f, h * 0.10f)
                cubicTo(w * 0.72f, h * 0.40f, w * 0.82f, h * 0.56f, w * 0.82f, h * 0.66f)
                cubicTo(w * 0.82f, h * 0.84f, w * 0.68f, h * 0.92f, w * 0.50f, h * 0.92f)
                cubicTo(w * 0.32f, h * 0.92f, w * 0.18f, h * 0.84f, w * 0.18f, h * 0.66f)
                cubicTo(w * 0.18f, h * 0.56f, w * 0.28f, h * 0.40f, w * 0.50f, h * 0.10f)
                close()
            }
            drawPath(drop, tint)
            drawCircle(cutout.copy(alpha = 0.55f), radius = w * 0.07f, center = Offset(w * 0.38f, h * 0.66f))
        }
        RecurringService.HOME -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val house = Path().apply {
                moveTo(w * 0.50f, h * 0.10f)
                lineTo(w * 0.90f, h * 0.46f)
                lineTo(w * 0.79f, h * 0.46f)
                lineTo(w * 0.79f, h * 0.86f)
                lineTo(w * 0.21f, h * 0.86f)
                lineTo(w * 0.21f, h * 0.46f)
                lineTo(w * 0.10f, h * 0.46f)
                close()
            }
            drawPath(house, tint)
            drawRoundRect(
                color = cutout.copy(alpha = 0.72f),
                topLeft = Offset(w * 0.42f, h * 0.58f),
                size = Size(w * 0.16f, h * 0.28f),
                cornerRadius = CornerRadius(w * 0.04f),
            )
        }
        RecurringService.BOT -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val headLeft = w * 0.12f
            val headTop = h * 0.30f
            val headWidth = w * 0.76f
            val headHeight = h * 0.54f
            drawLine(
                tint,
                Offset(w * 0.50f, h * 0.14f),
                Offset(w * 0.50f, headTop),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.12f))
            drawRoundRect(
                color = tint,
                topLeft = Offset(headLeft, headTop),
                size = Size(headWidth, headHeight),
                cornerRadius = CornerRadius(w * 0.17f),
            )
            drawCircle(cutout, radius = w * 0.075f, center = Offset(w * 0.34f, h * 0.54f))
            drawCircle(cutout, radius = w * 0.075f, center = Offset(w * 0.66f, h * 0.54f))
            drawLine(
                cutout,
                Offset(w * 0.37f, h * 0.70f),
                Offset(w * 0.63f, h * 0.70f),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        RecurringService.STREAMING -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val play = Path().apply {
                moveTo(w * 0.28f, h * 0.16f)
                lineTo(w * 0.84f, h * 0.50f)
                lineTo(w * 0.28f, h * 0.84f)
                close()
            }
            drawPath(play, tint)
        }
        RecurringService.BAG -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val stroke = 2.dp.toPx()
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.31f, h * 0.12f),
                size = Size(w * 0.38f, h * 0.48f),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.16f, h * 0.38f),
                size = Size(w * 0.68f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.12f),
            )
            drawCircle(cutout.copy(alpha = 0.72f), radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.62f))
        }
        RecurringService.GYM -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val stroke = 2.2.dp.toPx()
            val plate = 3.2.dp.toPx()
            drawLine(tint, Offset(w * 0.20f, h * 0.52f), Offset(w * 0.80f, h * 0.52f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.22f, h * 0.30f), Offset(w * 0.22f, h * 0.74f), plate, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.78f, h * 0.30f), Offset(w * 0.78f, h * 0.74f), plate, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.36f, h * 0.37f), Offset(w * 0.36f, h * 0.67f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.64f, h * 0.37f), Offset(w * 0.64f, h * 0.67f), stroke, StrokeCap.Round)
        }
        RecurringService.MUSIC -> Canvas(modifier) {
            val w = size.width
            val h = size.height
            val stroke = 2.dp.toPx()
            drawLine(tint, Offset(w * 0.40f, h * 0.68f), Offset(w * 0.40f, h * 0.24f), stroke, StrokeCap.Round)
            drawLine(tint, Offset(w * 0.80f, h * 0.16f), Offset(w * 0.80f, h * 0.62f), stroke, StrokeCap.Round)
            val beam = Path().apply {
                moveTo(w * 0.40f, h * 0.24f)
                lineTo(w * 0.80f, h * 0.16f)
                lineTo(w * 0.80f, h * 0.30f)
                lineTo(w * 0.40f, h * 0.38f)
                close()
            }
            drawPath(beam, tint)
            drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.30f, h * 0.72f))
            drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.70f, h * 0.64f))
        }
        RecurringService.OTHER -> Symbol(
            icon = ClearlyIcon.AUTORENEW,
            description = null,
            modifier = modifier,
            tint = tint,
        )
    }
}

@Composable
internal fun PauseGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val barWidth = size.width * 0.20f
        val radius = CornerRadius(barWidth / 2f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.28f, size.height * 0.20f),
            size = Size(barWidth, size.height * 0.60f),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.52f, size.height * 0.20f),
            size = Size(barWidth, size.height * 0.60f),
            cornerRadius = radius,
        )
    }
}

@Composable
private fun RecurringDaySeal(day: Int, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    val dark = LocalClearlyMode.current == ClearlyThemeMode.DARK
    val background = if (dark) Color(0xFF263B32) else palette.mintSoft
    val border = if (dark) Color(0xFF365346) else palette.outlineVariant
    Box(
        modifier.size(25.dp).clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = palette.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecurringStatusPill(text: String, tint: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.clip(CircleShape).background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 1.dp),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
        ),
        color = tint,
        maxLines = 1,
    )
}

@Composable
private fun RecurringRowSecondary(
    legend: String?,
    estimated: Boolean,
    colors: RecurringCardColors,
    compact: Boolean,
) {
    if (legend == null && !estimated) return
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (legend != null) {
            Text(
                legend,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 10.5.sp else 11.sp,
                    lineHeight = if (compact) 12.sp else 14.sp,
                ),
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (estimated) {
            RecurringStatusPill("Estimado", colors.amber)
        }
    }
}

@Composable
private fun RecurringAmountText(
    amount: Long,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: Float = 13f,
    minFontSize: Float = 10f,
    textAlign: TextAlign = TextAlign.Start,
) {
    val text = remember(amount) { money(amount).breakableCurrency() }
    BoxWithConstraints(modifier) {
        val scale = LocalDensity.current.fontScale
        val estimatedEm = (text.length * 0.62f).coerceAtLeast(1f)
        val fitted = (maxWidth.value / (estimatedEm * scale)).coerceIn(minFontSize, fontSize)
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = fitted.sp,
                lineHeight = (fitted * 1.2f).sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = color,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun RecurringRowSwitch(
    checked: Boolean,
    description: String,
    colors: RecurringCardColors,
    palette: PistachePalette,
    compact: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Box(
        Modifier.size(
            width = if (compact) 46.dp else 52.dp,
            height = if (compact) 40.dp else 48.dp,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.scale(if (compact) 0.80f else 1f)) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.semantics {
                    contentDescription = "Despesa ativa: $description"
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF0B2A20),
                    checkedTrackColor = colors.mint,
                    checkedBorderColor = colors.mint,
                    uncheckedThumbColor = palette.outline,
                    uncheckedTrackColor = palette.outlineVariant,
                    uncheckedBorderColor = palette.outline,
                ),
            )
        }
    }
}

@Composable
fun RecurringRow(
    expense: RecurringExpense,
    today: LocalDate,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    payments: List<Payment> = emptyList(),
    isFirst: Boolean = true,
    isLast: Boolean = true,
) {
    val projection = remember(expense, payments) { recurringProjection(expense, payments) }
    RecurringRowContent(
        expense = expense,
        projection = projection,
        today = today,
        onClick = onClick,
        onToggle = onToggle,
        modifier = modifier,
        isFirst = isFirst,
        isLast = isLast,
    )
}

@Composable
internal fun RecurringRow(
    projection: RecurringProjection,
    today: LocalDate,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isFirst: Boolean = true,
    isLast: Boolean = true,
) {
    RecurringRowContent(
        expense = projection.expense,
        projection = projection,
        today = today,
        onClick = onClick,
        onToggle = onToggle,
        modifier = modifier,
        isFirst = isFirst,
        isLast = isLast,
    )
}

@Suppress("UNUSED_PARAMETER")
@Composable
private fun RecurringRowContent(
    expense: RecurringExpense,
    projection: RecurringProjection,
    today: LocalDate,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isFirst: Boolean = true,
    isLast: Boolean = true,
) {
    val palette = pistachePalette()
    val colors = recurringCardColors()
    val haptics = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val service = remember(expense) { recurringService(expense) }
    val legend = remember(expense) { recurringRowLegend(expense) }
    val pending = projection.status == AmountStatus.PENDING
    val estimated = projection.status == AmountStatus.ESTIMATED
    val amountText = remember(projection.amount) { money(projection.amount).breakableCurrency() }
    val amountColor = if (expense.active) colors.title else colors.muted
    val onSwitchChange: (Boolean) -> Unit = { next ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onToggle(next)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val compact = isCompactRecurringRowLayout(
            availableWidth = maxWidth,
            fontScale = fontScale,
            amountTextLength = if (pending) 0 else amountText.length,
        )
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) {
                val x = 7.dp.toPx()
                val centerY = size.height / 2f
                val top = if (isFirst) centerY else 0f
                val bottom = if (isLast) centerY else size.height
                val timeline = if (expense.active) colors.mint else colors.muted
                drawLine(
                    color = timeline.copy(alpha = 0.45f),
                    start = Offset(x, top),
                    end = Offset(x, bottom),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = timeline,
                    radius = 3.5.dp.toPx(),
                    center = Offset(x, centerY),
                )
            }
            if (compact) {
                Row(
                    Modifier.fillMaxWidth().pressable(onClick)
                        .heightIn(min = 52.dp)
                        .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RecurringDaySeal(expense.dueDate.dayOfMonth)
                    RecurringServiceBadge(service, active = expense.active, size = 32.dp)
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            expense.name,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (expense.active) colors.title else colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        RecurringRowSecondary(
                            legend = legend,
                            estimated = estimated,
                            colors = colors,
                            compact = true,
                        )
                    }
                    if (pending) {
                        RecurringStatusPill("Pendente", colors.amber)
                    } else {
                        Text(
                            amountText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = amountColor,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    RecurringRowSwitch(
                        checked = expense.active,
                        description = expense.name,
                        colors = colors,
                        palette = palette,
                        compact = true,
                        onCheckedChange = onSwitchChange,
                    )
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().pressable(onClick)
                        .heightIn(min = 62.dp)
                        .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RecurringDaySeal(expense.dueDate.dayOfMonth)
                    RecurringServiceBadge(service, active = expense.active, size = 32.dp)
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            expense.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 14.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (expense.active) colors.title else colors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        RecurringRowSecondary(
                            legend = legend,
                            estimated = estimated,
                            colors = colors,
                            compact = false,
                        )
                        if (pending) {
                            RecurringStatusPill("Pendente", colors.amber)
                        } else {
                            RecurringAmountText(
                                amount = projection.amount,
                                color = amountColor,
                                modifier = Modifier.fillMaxWidth(),
                                fontSize = 13f,
                                minFontSize = 10f,
                            )
                        }
                    }
                    RecurringRowSwitch(
                        checked = expense.active,
                        description = expense.name,
                        colors = colors,
                        palette = palette,
                        compact = false,
                        onCheckedChange = onSwitchChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedBar(
    fraction: Double,
    fill: Brush,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
) {
    val isPreview = LocalInspectionMode.current
    var started by remember { mutableStateOf(isPreview) }
    LaunchedEffect(Unit) { started = true }
    val animatedFraction by animateFloatAsState(
        targetValue = if (started) fraction.toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "Animated bar",
    )
    Box(modifier.height(height).clip(CircleShape).background(trackColor)) {
        if (animatedFraction > 0f) {
            Box(
                Modifier.fillMaxWidth(animatedFraction).fillMaxHeight().clip(CircleShape)
                    .background(fill),
            )
        }
    }
}

@Composable
fun DebtFreeCountdownCard(remaining: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    val info: @Composable (Modifier) -> Unit = { infoModifier ->
        Column(infoModifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Previsão de quitação",
                style = MaterialTheme.typography.labelMedium,
                color = palette.onSurfaceVariant,
            )
            Text(
                remaining,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onSurface,
            )
        }
    }
    val action: @Composable () -> Unit = {
        TextButton(onClick = onOpen) {
            Text(
                "Ver plano de quitação",
                style = MaterialTheme.typography.labelLarge,
                color = palette.primary,
            )
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stacked = maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
        if (stacked) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                info(Modifier.fillMaxWidth())
                action()
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                info(Modifier.weight(1f))
                action()
            }
        }
    }
}

@Composable
internal fun IconTile(icon: ClearlyIcon, accent: Color, circle: Boolean = false) {
    Box(
        Modifier.size(44.dp).clip(if (circle) CircleShape else MaterialTheme.shapes.small)
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, null, tint = accent)
    }
}
