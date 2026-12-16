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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.clearly.data.ClearlyStorageFolder
import com.clearly.data.DatabaseStorageState
import com.clearly.data.hasClearlyStorageAccess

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

    AlertDialog(
        onDismissRequest = { if (!saving) onClose() },
        title = { Text("Dados e backup") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(ClearlyStorageFolder, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Manter cópia externa", Modifier.weight(1f))
                    Switch(
                        checked = state.mirroring,
                        onCheckedChange = { if (it) requestWrite(StorageAction.MIRROR) else onMirroring(false) },
                        enabled = !saving,
                        modifier = Modifier.semantics { contentDescription = "Manter cópia externa" },
                    )
                }
                Text("Quando ativa, a opção atualiza clearly.db nessa pasta após cada alteração. O banco interno também é mantido.",
                    style = MaterialTheme.typography.bodySmall)
                if (state.mirrorOutdated) {
                    Text("A cópia externa está desatualizada.", color = MaterialTheme.colorScheme.error)
                    TextButton({ requestWrite(StorageAction.RETRY) }, enabled = !saving) { Text("Atualizar cópia") }
                }
                TextButton({ requestWrite(StorageAction.EXPORT) }, enabled = !saving) { Text("Exportar backup") }
                TextButton({
                    val initialFolder = DocumentsContract.buildDocumentUri(
                        "com.android.externalstorage.documents", "primary:$ClearlyStorageFolder",
                    )
                    chooseDatabase.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialFolder)
                    })
                }, enabled = !saving) { Text("Restaurar backup") }
                if (permissionDenied) Text("Autorize o acesso ao armazenamento para gravar nessa pasta.")
                if (saving) Text("Aguarde…")
                message?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(onClose, enabled = !saving) { Text("Concluir") } },
    )
    restoreUri?.let { selected ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restaurar backup?") },
            text = { Text("Os registros do Clearly serão substituídos pelos dados do arquivo escolhido.") },
            confirmButton = {
                TextButton({
                    restoreUri = null
                    onRestore(Uri.parse(selected))
                }, enabled = !saving) { Text("Restaurar") }
            },
            dismissButton = { TextButton({ restoreUri = null }) { Text("Cancelar") } },
        )
    }
}
