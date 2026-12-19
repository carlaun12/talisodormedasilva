package com.clearly

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.clearly.data.DesktopFinanceRepository
import com.clearly.data.RoomFinanceRepository
import com.clearly.data.clearlyDatabase
import com.clearly.domain.ComputePayoffDate
import com.clearly.domain.ComputeUtilization
import com.clearly.domain.GetDueThisMonth
import com.clearly.domain.GetTotalOwed
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.MarkPaid
import com.clearly.domain.ToggleRecurring
import com.clearly.ui.ClearlyController
import com.clearly.ui.components.BrazilianLocale
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.Symbol
import com.clearly.ui.theme.ClearlyTheme
import com.clearly.ui.theme.ClearlyThemeMode
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.prefs.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

private val DesktopWindowSize = DpSize(650.dp, 840.dp)
private const val ClearlyFolderName = "clearly"

private sealed interface DatabaseLocation {
    data class Ready(val path: Path, val description: String) : DatabaseLocation
    data class Ambiguous(val candidates: List<Path>) : DatabaseLocation
}

fun main() {
    Locale.setDefault(BrazilianLocale)
    application {
        val exit = { exitApplication() }
        when (val location = remember { resolveDatabaseLocation() }) {
            is DatabaseLocation.Ready -> ClearlyDesktop(location, exit)
            is DatabaseLocation.Ambiguous -> AmbiguousDatabaseWindow(location.candidates, exit)
        }
    }
}

@Composable
private fun ClearlyDesktop(location: DatabaseLocation.Ready, onExit: () -> Unit) {
    val database = remember(location.path) { clearlyDatabase(location.path) }
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val repository = remember(database, location.path) {
        DesktopFinanceRepository(RoomFinanceRepository(database), location.path)
    }
    val preferences = remember { Preferences.userRoot().node("com/clearly/desktop") }
    val controller = remember(repository, scope) {
        val upcoming = GetUpcomingPayments()
        ClearlyController(
            scope = scope,
            repository = repository,
            markPaid = MarkPaid(repository),
            toggleRecurring = ToggleRecurring(repository),
            getTotalOwed = GetTotalOwed(),
            getDueThisMonth = GetDueThisMonth(upcoming),
            getUpcomingPayments = upcoming,
            utilization = ComputeUtilization(),
            payoff = ComputePayoffDate(),
            readTheme = {
                preferences.get("theme", null)?.let { name ->
                    ClearlyThemeMode.entries.find { it.name == name }
                }
            },
            writeTheme = { mode ->
                preferences.put("theme", mode.name)
                runCatching { preferences.flush() }
            },
        )
    }
    DisposableEffect(database, scope) {
        onDispose {
            scope.cancel()
            database.close()
        }
    }
    Window(
        onCloseRequest = onExit,
        title = "Clearly",
        state = rememberWindowState(size = DesktopWindowSize),
    ) {
        DisposableEffect(window, controller) {
            val listener = object : WindowAdapter() {
                override fun windowGainedFocus(event: WindowEvent?) {
                    controller.resume()
                    repository.requestExternalCheck()
                }
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }
        ClearlyApp(
            controller = controller,
            backIcon = { Symbol(ClearlyIcon.ARROW_BACK, "Voltar") },
            storageDialog = { _, onClose -> DesktopStorageDialog(location, onClose) },
            remindersDialog = { onClose -> DesktopRemindersDialog(onClose) },
        )
    }
}

@Composable
private fun AmbiguousDatabaseWindow(candidates: List<Path>, onExit: () -> Unit) {
    Window(
        onCloseRequest = onExit,
        title = "Clearly",
        state = rememberWindowState(size = DesktopWindowSize),
    ) {
        ClearlyTheme(ClearlyThemeMode.LIGHT) {
            Surface(Modifier.fillMaxSize()) {
                Column(
                    Modifier.padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Escolha o banco de dados", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Foram encontrados vários bancos sincronizados. Defina CLEARLY_DB com o caminho do banco desejado antes de abrir o Clearly.",
                    )
                    candidates.forEach { path ->
                        Text(path.toString(), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "Exemplo: CLEARLY_DB=\"${candidates.first()}\" ./gradlew :desktop:run",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopStorageDialog(location: DatabaseLocation.Ready, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Dados e sincronização") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(location.description, style = MaterialTheme.typography.titleSmall)
                Text(location.path.toString(), style = MaterialTheme.typography.bodySmall)
                Text(
                    "O Clearly desktop lê este arquivo local. Alterações feitas pelo script de sincronização do Android são detectadas automaticamente e recarregadas sem substituir os dados.",
                )
                Text("Para usar outro banco, defina a variável CLEARLY_DB antes de iniciar o aplicativo.")
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Concluir") } },
    )
}

@Composable
private fun DesktopRemindersDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Lembretes de pagamento") },
        text = {
            Text(
                "Os lembretes de pagamento estão disponíveis no aplicativo Android. No desktop, acompanhe os vencimentos pela linha do tempo e pelo calendário de pagamentos.",
            )
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Concluir") } },
    )
}

private fun resolveDatabaseLocation(): DatabaseLocation {
    val configured = System.getenv("CLEARLY_DB")?.trim().orEmpty()
    if (configured.isNotEmpty()) {
        return DatabaseLocation.Ready(
            Path.of(configured).toAbsolutePath().normalize(),
            "Banco indicado por CLEARLY_DB",
        )
    }
    val home = System.getProperty("user.home") ?: "."
    val root = Path.of(home, ".local", "share", ClearlyFolderName)
    val candidates = if (Files.isDirectory(root)) {
        Files.list(root).use { entries ->
            entries
                .filter { Files.isDirectory(it) && Files.isRegularFile(it.resolve("clearly.db")) }
                .sorted()
                .toList()
        }
    } else {
        emptyList()
    }
    return when (candidates.size) {
        0 -> DatabaseLocation.Ready(root.resolve("desktop.db"), "Banco local do desktop")
        1 -> DatabaseLocation.Ready(
            candidates.single().resolve("clearly.db"),
            "Cópia sincronizada do Android (${candidates.single().fileName})",
        )
        else -> DatabaseLocation.Ambiguous(candidates.map { it.resolve("clearly.db") })
    }
}
