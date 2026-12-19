package com.clearly.ui.theme

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView

@Composable
internal fun ClearlySystemBars(dark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? ComponentActivity)?.let { activity ->
                val bar = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                activity.enableEdgeToEdge(bar, bar)
            }
        }
    }
}
