package com.clearly.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.clearly.domain.Portfolio
import com.clearly.domain.normalizeBank
import java.util.Locale

internal val FormFieldShape = RoundedCornerShape(16.dp)

@Composable
internal fun formFieldColors(): TextFieldColors = TextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
    errorTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    errorContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
    errorCursorColor = MaterialTheme.colorScheme.error,
    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = MaterialTheme.colorScheme.error,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    errorLabelColor = MaterialTheme.colorScheme.error,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    errorPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPrefixColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPrefixColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledPrefixColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    errorPrefixColor = MaterialTheme.colorScheme.error,
    focusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
    errorSupportingTextColor = MaterialTheme.colorScheme.error,
)

@Composable
internal fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
    help: String? = null,
    placeholder: String? = null,
    prefix: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val placeholderText = placeholder
    val placeholderContent: (@Composable () -> Unit)? = if (placeholderText != null) {
        { Text(placeholderText) }
    } else null
    val prefixText = prefix
    val prefixContent: (@Composable () -> Unit)? = if (prefixText != null) {
        {
            Text(
                text = prefixText,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
        }
    } else null
    val supportingMessage = error ?: help
    val supportingContent: (@Composable () -> Unit)? = if (supportingMessage != null) {
        { Text(supportingMessage) }
    } else null
    TextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        placeholder = placeholderContent,
        prefix = prefixContent,
        supportingText = supportingContent,
        isError = error != null,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        singleLine = true,
        shape = FormFieldShape,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        colors = formFieldColors(),
    )
}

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
    refined: Boolean = false,
) {
    if (refined) {
        RefinedBankInput(value, onValueChange, modifier, suggestions, enabled, error)
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BankTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            error = error,
            modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun RefinedBankInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    suggestions: List<String>,
    enabled: Boolean,
    error: String?,
) {
    var focused by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }
    val query = value.trim()
    val matches = suggestions.filter { bank ->
        !bank.equals(query, ignoreCase = true) &&
            (query.isEmpty() || bank.contains(query, ignoreCase = true))
    }
    Box(modifier) {
        BankTextField(
            value = value,
            onValueChange = { input ->
                dismissed = false
                onValueChange(input)
            },
            enabled = enabled,
            error = error,
            modifier = Modifier.fillMaxWidth().onFocusChanged { state ->
                focused = state.isFocused
                if (state.isFocused) dismissed = false
            },
        )
        DropdownMenu(
            expanded = focused && enabled && !dismissed && matches.isNotEmpty(),
            onDismissRequest = { dismissed = true },
            properties = PopupProperties(focusable = false),
            shape = FormFieldShape,
        ) {
            matches.forEach { bank ->
                DropdownMenuItem(
                    text = { Text(bank) },
                    onClick = {
                        onValueChange(bank)
                        dismissed = true
                    },
                )
            }
        }
    }
}

@Composable
private fun BankTextField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
) {
    FormTextField(
        value = value,
        onValueChange = onValueChange,
        label = "Banco",
        modifier = modifier,
        enabled = enabled,
        error = error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
    )
}
