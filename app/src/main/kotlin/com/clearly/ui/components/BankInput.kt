package com.clearly.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearly.domain.Portfolio
import com.clearly.domain.normalizeBank
import java.util.Locale

fun bankSuggestions(portfolio: Portfolio?): List<String> =
    (portfolio?.loans.orEmpty().map { it.bank } + portfolio?.cards.orEmpty().map { it.bank })
        .mapNotNull { bank -> bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() } }
        .distinctBy { it.lowercase(Locale.ROOT) }

fun bankLabel(bank: String?): String =
    bank?.let(::normalizeBank)?.takeIf { it.isNotEmpty() } ?: "Banco não informado"

fun bankActionLabel(bank: String?): String =
    if (bank?.let(::normalizeBank).isNullOrEmpty()) "Vincular banco" else "Alterar banco"

@Composable
fun BankInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suggestions: List<String> = emptyList(),
    enabled: Boolean = true,
    error: String? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Banco") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            singleLine = true,
        )
        if (suggestions.isNotEmpty()) {
            Text(
                "Bancos usados",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { bank ->
                    FilterChip(
                        selected = value.trim().equals(bank, ignoreCase = true),
                        onClick = { onValueChange(bank) },
                        label = { Text(bank) },
                        enabled = enabled,
                    )
                }
            }
        }
    }
}
