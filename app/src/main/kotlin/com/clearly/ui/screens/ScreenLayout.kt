package com.clearly.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.clearly.ui.theme.ClearlySpacing

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = ClearlySpacing.screen, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ClearlySpacing.gap),
            content = content,
        )
    }
}

@Composable
fun SectionTitle(title: String) = Text(title, style = MaterialTheme.typography.titleLarge)

@Composable
fun ContentMessage(title: String, description: String, action: String? = null, onAction: () -> Unit = {}) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null) TextButton(onAction) { Text(action) }
        }
    }
}

@Composable
fun LoadingScreen() {
    val loading = rememberInfiniteTransition(label = "Loading")
    val offset by loading.animateFloat(
        initialValue = -450f, targetValue = 1200f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "Shimmer",
    )
    val surface = MaterialTheme.colorScheme.surfaceVariant
    val brush = Brush.linearGradient(
        listOf(surface, MaterialTheme.colorScheme.surface, surface),
        start = Offset(offset - 250f, 0f), end = Offset(offset, 180f),
    )
    ScreenColumn(Modifier.semantics { contentDescription = "Carregando seus itens" }) {
        listOf(200, 56, 104, 104).forEach { height ->
            Box(Modifier.fillMaxWidth().height(height.dp).clip(MaterialTheme.shapes.large).background(brush))
        }
    }
}
