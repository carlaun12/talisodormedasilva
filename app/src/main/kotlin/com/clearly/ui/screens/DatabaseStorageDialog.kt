package com.clearly.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.clearly.data.ClearlyStorageFolder
import com.clearly.data.DatabaseStorageState
import com.clearly.data.hasClearlyStorageAccess
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.PistacheDangerButton
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheSecondaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.pistachePalette

private enum class StorageAction { MIRROR, EXPORT, RETRY }

@Composable
fun DatabaseStorageDialog(
    state: DatabaseStorageState,
    saving: Boolean,
    message: String?,
    onMirroring: (Boolean) -> Unit,
    onExport: () -> Unit,
    onRestore: (Uri) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = pistachePalette()
    val context = LocalContext.current
    var permissionAction by rememberSaveable { mutableStateOf<StorageAction?>(null) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var restoreUri by rememberSaveable { mutableStateOf<String?>(null) }

    fun perform(action: StorageAction) {
        when (action) {
            StorageAction.MIRROR -> onMirroring(true)
            StorageAction.EXPORT -> onExport()
            StorageAction.RETRY -> onRetry()
        }
    }
    fun finishPermissionRequest() {
        val action = permissionAction
        permissionAction = null
        if (action != null) {
            permissionDenied = !hasClearlyStorageAccess(context)
            if (!permissionDenied) perform(action)
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        finishPermissionRequest()
    }
    val manageFiles = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finishPermissionRequest()
    }
    val chooseDatabase = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) restoreUri = result.data?.data?.toString()
    }

    fun requestWrite(action: StorageAction) {
        permissionDenied = false
        if (hasClearlyStorageAccess(context)) {
            perform(action)
        } else {
            permissionAction = action
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manageFiles.launch(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.fromParts("package", context.packageName, null)))
            } else {
                storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    PistacheDialog(
        onDismissRequest = { if (!saving) onClose() },
        title = "Dados e backup",
        icon = ClearlyIcon.WALLET,
        dismissEnabled = !saving,
        content = {
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PistacheIconCircle(
                            icon = ClearlyIcon.WALLET,
                            size = 40.dp,
                            containerColor = palette.mintPanel,
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Pasta da cópia externa",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurfaceVariant,
                            )
                            Text(
                                ClearlyStorageFolder,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.onSurface,
                            )
                        }
                    }
                    HorizontalDivider(color = palette.onSurface.copy(alpha = 0.12f))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Manter cópia externa",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.onSurface,
                            )
                            Text(
                                "Quando ativa, a opção atualiza clearly.db nessa pasta após cada alteração. O banco interno também é mantido.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.mirroring,
                            onCheckedChange = { if (it) requestWrite(StorageAction.MIRROR) else onMirroring(false) },
                            enabled = !saving,
                            modifier = Modifier.semantics { contentDescription = "Manter cópia externa" },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimary,
                                checkedTrackColor = palette.accent,
                                checkedBorderColor = palette.accent,
                                uncheckedThumbColor = palette.outline,
                                uncheckedTrackColor = palette.outlineVariant,
                                uncheckedBorderColor = palette.outline,
                            ),
                        )
                    }
                }
            }
            if (state.mirrorOutdated) {
                Text(
                    "A cópia externa está desatualizada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.danger,
                )
                PistacheSecondaryButton(
                    text = "Atualizar cópia",
                    onClick = { requestWrite(StorageAction.RETRY) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                )
            }
            PistacheSecondaryButton(
                text = "Exportar backup",
                onClick = { requestWrite(StorageAction.EXPORT) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            PistacheSecondaryButton(
                text = "Restaurar backup",
                onClick = {
                    val initialFolder = DocumentsContract.buildDocumentUri(
                        "com.android.externalstorage.documents", "primary:$ClearlyStorageFolder",
                    )
                    chooseDatabase.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialFolder)
                    })
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            if (permissionDenied) {
                Text(
                    "Autorize o acesso ao armazenamento para gravar nessa pasta.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.danger,
                )
            }
            if (saving) {
                Text(
                    "Aguarde…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
            }
            message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
            }
        },
        actions = {
            PistachePrimaryButton(
                text = "Concluir",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
        },
    )
    restoreUri?.let { selected ->
        PistacheDialog(
            onDismissRequest = { restoreUri = null },
            title = "Restaurar backup?",
            icon = ClearlyIcon.WALLET,
            content = {
                Text(
                    "Os registros do Clearly serão substituídos pelos dados do arquivo escolhido.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onSurfaceVariant,
                )
            },
            actions = {
                PistacheDangerButton(
                    text = "Restaurar",
                    onClick = {
                        restoreUri = null
                        onRestore(Uri.parse(selected))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                    filled = true,
                )
                PistacheTextButton(
                    text = "Cancelar",
                    onClick = { restoreUri = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
}
