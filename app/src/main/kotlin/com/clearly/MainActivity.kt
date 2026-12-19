package com.clearly

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.ui.ClearlyViewModel
import com.clearly.ui.components.BrazilianLocale
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.Symbol
import com.clearly.ui.screens.DatabaseStorageDialog
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val configuration = Configuration(newBase.resources.configuration).apply { setLocale(BrazilianLocale) }
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ClearlyAndroidApp(hiltViewModel()) }
    }
}

@Composable
private fun ClearlyAndroidApp(model: ClearlyViewModel) {
    LifecycleResumeEffect(Unit) {
        model.resume()
        model.refreshReminders()
        onPauseOrDispose { }
    }
    ClearlyApp(
        controller = model.controller,
        backIcon = { Symbol(ClearlyIcon.ARROW_BACK, "Voltar") },
        storageDialog = { state, onClose ->
            val storage by model.storageState.collectAsStateWithLifecycle()
            DatabaseStorageDialog(
                storage, state.saving, state.actionMessage,
                onMirroring = model::setDatabaseMirroring,
                onExport = model::exportDatabase,
                onRestore = model::restoreDatabase,
                onRetry = model::retryDatabaseMirror,
                onClose = onClose,
            )
        },
        remindersDialog = { onClose ->
            ReminderDialog(model::refreshReminders, onClose)
        },
    )
}

@Composable
private fun ReminderDialog(onPermission: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onPermission()
        onClose()
    }
    AlertDialog(
        onDismissRequest = onClose, title = { Text("Lembretes de pagamento") },
        text = { Text(if (allowed) "Os lembretes estão ativos. O Clearly pode avisar 3 dias e 1 dia antes de cada vencimento. Desative os lembretes de um item nos detalhes."
            else "Ative as notificações para receber lembretes 3 dias e 1 dia antes de cada vencimento.") },
        confirmButton = {
            TextButton({
                if (!allowed && Build.VERSION.SDK_INT >= 33) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else onClose()
            }) { Text(if (!allowed && Build.VERSION.SDK_INT >= 33) "Ativar" else "Concluir") }
        },
        dismissButton = {
            TextButton({
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                onClose()
            }) { Text("Configurações do Android") }
        },
    )
}
