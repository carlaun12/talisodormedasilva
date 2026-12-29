package com.clearly

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistacheHost
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.Symbol
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.screens.ScreenColumn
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
            backIcon = { Symbol(ClearlyIcon.ARROW_BACK, "Voltar", tint = pistachePalette().accent) },
            storageDialog = { _, onClose -> DesktopStorageDialog(location, onClose) },
            remindersDialog = { onClose -> DesktopRemindersDialog(onClose) },
        )
    }
}

@Composable
private fun AmbiguousDatabaseWindow(candidates: List<Path>, onExit: () -> Unit) {
    val mode = remember {
        val preferences = Preferences.userRoot().node("com/clearly/desktop")
        preferences.get("theme", null)?.let { name ->
            ClearlyThemeMode.entries.find { it.name == name }
        } ?: ClearlyThemeMode.SYSTEM
    }
    Window(
        onCloseRequest = onExit,
        title = "Clearly",
        state = rememberWindowState(size = DesktopWindowSize),
    ) {
        ClearlyTheme(mode) {
            val palette = pistachePalette()
            PistacheHost {
                ScreenColumn(bottomPadding = 32.dp) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PistacheIconCircle(
                            icon = ClearlyIcon.WALLET,
                            size = 48.dp,
                            containerColor = palette.mintDeep,
                        )
                        Text(
                            "Escolha o banco de dados",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = palette.onSurface,
                        )
                    }
                    Text(
                        "Foram encontrados vários bancos sincronizados. Defina CLEARLY_DB com o caminho do banco desejado antes de abrir o Clearly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                    )
                    Surface(
                        shape = PistachePanelShape,
                        color = palette.mintSoft,
                        contentColor = palette.onSurface,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Bancos encontrados",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.onSurfaceVariant,
                            )
                            candidates.forEachIndexed { index, path ->
                                if (index > 0) {
                                    HorizontalDivider(color = palette.outlineVariant)
                                }
                                Text(
                                    path.toString(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    color = palette.onSurface,
                                )
                            }
                        }
                    }
                    Surface(
                        shape = PistachePanelShape,
                        color = palette.mintPanel,
                        contentColor = palette.onSurface,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "Como escolher",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.onSurface.copy(alpha = 0.78f),
                            )
                            Text(
                                "Exemplo: CLEARLY_DB=\"${candidates.first()}\" ./gradlew :desktop:run",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = palette.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopStorageDialog(location: DatabaseLocation.Ready, onClose: () -> Unit) {
    val palette = pistachePalette()
    PistacheDialog(
        onDismissRequest = onClose,
        title = "Dados e sincronização",
        icon = ClearlyIcon.WALLET,
        content = {
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        location.description,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                    )
                    Text(
                        location.path.toString(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = palette.onSurfaceVariant,
                    )
                }
            }
            Text(
                "O Clearly desktop lê este arquivo local. Alterações feitas pelo script de sincronização do Android são detectadas automaticamente e recarregadas sem substituir os dados.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
            Text(
                "Para usar outro banco, defina a variável CLEARLY_DB antes de iniciar o aplicativo.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
            )
        },
        actions = {
            PistachePrimaryButton(
                text = "Concluir",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun DesktopRemindersDialog(onClose: () -> Unit) {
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
                        "Os lembretes de pagamento estão disponíveis no aplicativo Android. No desktop, acompanhe os vencimentos pela linha do tempo e pelo calendário de pagamentos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                    )
                }
            }
        },
        actions = {
            PistachePrimaryButton(
                text = "Concluir",
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
            )
        },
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
