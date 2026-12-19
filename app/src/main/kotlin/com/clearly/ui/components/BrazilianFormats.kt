package com.clearly.ui.components

import com.clearly.domain.AmountStatus
import com.clearly.domain.CreditCard
import com.clearly.domain.Payment
import com.clearly.domain.PaymentMethod
import com.clearly.domain.UpcomingPayment
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

internal val BrazilianLocale: Locale = Locale.forLanguageTag("pt-BR")

private val fullDate = DateTimeFormatter.ofPattern("dd/MM/uuuu", BrazilianLocale)
    .withResolverStyle(ResolverStyle.STRICT)
private val numericDate = DateTimeFormatter.ofPattern("ddMMuuuu", BrazilianLocale)
    .withResolverStyle(ResolverStyle.STRICT)
private val shortDate = DateTimeFormatter.ofPattern("d MMM", BrazilianLocale)
private val brazilianAmount = Regex("""(?:[0-9]{1,9}|[0-9]{1,3}(?:\.[0-9]{3}){1,2})(?:,[0-9]{1,2})?""")
private val decimalWithDot = Regex("""[0-9]{1,9}\.[0-9]{1,2}""")

fun money(cents: Long): String =
    NumberFormat.getCurrencyInstance(BrazilianLocale).format(BigDecimal.valueOf(cents, 2))

fun compactMoney(cents: Long): String = money(cents).removeSuffix(",00")

internal fun UpcomingPayment.amountLabel(): String = when (amountStatus) {
    AmountStatus.CONFIRMED -> money(amount)
    AmountStatus.ESTIMATED -> "${money(amount)} (estimado)"
    AmountStatus.PENDING -> "Valor pendente"
}

fun Payment.methodLabel(cards: List<CreditCard>): String? {
    val method = method ?: return null
    if (method != PaymentMethod.CREDIT_CARD) return method.label
    val card = cards.find { it.id == cardId } ?: return method.label
    return "${method.label} · ${card.name} •••• ${card.last4}"
}

internal fun parseBrlCents(input: String): Long? {
    val amount = input.trim().removePrefix("R$").trim()
    val decimal = when {
        brazilianAmount.matches(amount) -> amount.replace(".", "").replace(',', '.')
        decimalWithDot.matches(amount) -> amount
        else -> return null
    }
    return decimal.toBigDecimal().movePointRight(2).longValueExact()
}

internal fun parseDateInput(input: String): LocalDate? {
    val date = input.trim()
    val formatter = when {
        '/' in date -> fullDate
        '-' in date -> DateTimeFormatter.ISO_LOCAL_DATE
        else -> numericDate
    }
    return try {
        LocalDate.parse(date, formatter).takeIf { it.year in 1900..2200 }
    } catch (_: DateTimeParseException) {
        null
    }
}

fun percent(ratio: Double): String = NumberFormat.getPercentInstance(BrazilianLocale).format(ratio)

fun aprLabel(apr: Double): String = NumberFormat.getPercentInstance(BrazilianLocale).apply {
    maximumFractionDigits = 2
}.format(apr / 100)

fun LocalDate.shortLabel(): String = format(shortDate).removeSuffix(".")

fun LocalDate.fullLabel(): String = format(fullDate)

fun LocalDate.relativeTo(today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(today, this)) {
    0L -> "Hoje"
    1L -> "Amanhã"
    -1L -> "Venceu há 1 dia"
    in Long.MIN_VALUE..-2L -> "Venceu há ${-days} dias"
    else -> "em $days dias"
}

fun durationLabel(months: Int): String {
    val years = months / 12
    val remainder = months % 12
    return listOfNotNull(
        if (years > 0) "$years ${if (years == 1) "ano" else "anos"}" else null,
        if (remainder > 0 || years == 0) "$remainder ${if (remainder == 1) "mês" else "meses"}" else null,
    ).joinToString(" e ")
}
