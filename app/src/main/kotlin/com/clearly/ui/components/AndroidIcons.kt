package com.clearly.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.clearly.R

@Composable
internal fun rememberIconPainter(icon: ClearlyIcon): Painter = painterResource(icon.drawableRes())

@Composable
internal fun rememberSantanderPainter(): Painter = painterResource(R.drawable.card_santander)

@DrawableRes
private fun ClearlyIcon.drawableRes(): Int = when (this) {
    ClearlyIcon.ACCOUNT_BALANCE -> R.drawable.symbol_account_balance
    ClearlyIcon.ADD -> R.drawable.symbol_add
    ClearlyIcon.ARROW_BACK -> R.drawable.symbol_arrow_back
    ClearlyIcon.AUTORENEW -> R.drawable.symbol_autorenew
    ClearlyIcon.CALENDAR_MONTH -> R.drawable.symbol_calendar_month
    ClearlyIcon.CREDIT_CARD -> R.drawable.symbol_credit_card
    ClearlyIcon.HAND_COIN -> R.drawable.symbol_hand_coin
    ClearlyIcon.HOME -> R.drawable.symbol_home
    ClearlyIcon.HOME_FILLED -> R.drawable.symbol_home_filled
    ClearlyIcon.NOTIFICATIONS -> R.drawable.symbol_notifications
    ClearlyIcon.PERSON -> R.drawable.symbol_person
    ClearlyIcon.SETTINGS -> R.drawable.symbol_settings
    ClearlyIcon.WALLET -> R.drawable.symbol_wallet
    ClearlyIcon.WIFI -> R.drawable.symbol_wifi
}
