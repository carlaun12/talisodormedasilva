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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clearly.ui.ClearlyViewModel
import com.clearly.ui.components.BrazilianLocale
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.Symbol
import com.clearly.ui.components.pistachePalette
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
        backIcon = { Symbol(ClearlyIcon.ARROW_BACK, "Voltar", tint = pistachePalette().accent) },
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
    val palette = pistachePalette()
    PistacheDialog(
        onDismissRequest = onClose,
        title = "Lembretes de pagamento",
        icon = ClearlyIcon.NOTIFICATIONS,
        content = {
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PistacheIconCircle(
                        icon = ClearlyIcon.NOTIFICATIONS,
                        size = 40.dp,
                        containerColor = palette.mintPanel,
                    )
                    Text(
                        if (allowed) {
                            "Os lembretes estão ativos. O Clearly pode avisar 3 dias e 1 dia antes de cada vencimento. Desative os lembretes de um item nos detalhes."
                        } else {
                            "Ative as notificações para receber lembretes 3 dias e 1 dia antes de cada vencimento."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                    )
                }
            }
        },
        actions = {
            PistachePrimaryButton(
                text = if (!allowed && Build.VERSION.SDK_INT >= 33) "Ativar" else "Concluir",
                onClick = {
                    if (!allowed && Build.VERSION.SDK_INT >= 33) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            PistacheTextButton(
                text = "Configurações do Android",
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}
