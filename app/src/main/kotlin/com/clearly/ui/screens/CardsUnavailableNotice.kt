package com.clearly.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clearly.ui.CARDS_UNAVAILABLE_MESSAGE
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.pistachePalette

@Composable
fun CardsUnavailableNotice(modifier: Modifier = Modifier) {
    val palette = pistachePalette()
    Surface(
        modifier.fillMaxWidth(),
        shape = PistachePanelShape,
        color = palette.mintSoft,
        contentColor = palette.onSurface,
    ) {
        Text(
            CARDS_UNAVAILABLE_MESSAGE,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.titleMedium,
            color = palette.onSurface,
        )
    }
}
