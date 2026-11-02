package com.talisodormedasilva.platform

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.talisodormedasilva.R
import com.talisodormedasilva.presentation.CalendarScreen
import com.talisodormedasilva.presentation.CalendarTheme
import com.talisodormedasilva.presentation.CalendarViewModel
import com.talisodormedasilva.presentation.SettingsScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        val repository = (application as CalendarApplication).repository
        setContent {
            val model: CalendarViewModel = viewModel(factory = viewModelFactory {
                initializer { CalendarViewModel(repository, createSavedStateHandle()) }
            })
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            var exporting by remember { mutableStateOf(false) }
            var exportMessage by remember { mutableStateOf<Int?>(null) }
            val exportScope = rememberCoroutineScope()
            val exportPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
            ) { destination ->
                if (destination != null) {
                    exporting = true
                    exportMessage = null
                    exportScope.launch {
                        try {
                            (application as CalendarApplication).exportDatabase(destination)
                            exportMessage = R.string.export_success
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            exportMessage = R.string.export_error
                        } finally {
                            exporting = false
                        }
                    }
                }
            }
            BackHandler(enabled = settingsOpen) { settingsOpen = false }
            CalendarTheme {
                Scaffold { padding ->
                    if (settingsOpen) {
                        SettingsScreen(
                            isExporting = exporting,
                            exportMessage = exportMessage,
                            onBack = { settingsOpen = false },
                            onExport = { exportPicker.launch(getString(R.string.database_export_filename)) },
                            modifier = Modifier.padding(padding),
                        )
                    } else {
                        CalendarScreen(
                            state = model.state.collectAsStateWithLifecycle().value,
                            onPreviousMonth = model::previousMonth,
                            onNextMonth = model::nextMonth,
                            onSelectDate = model::selectDate,
                            onCloseDayItems = model::closeDayItems,
                            onOpenAddItem = model::openAddItem,
                            onCloseAddItem = model::closeAddItem,
                            onSaveItem = model::addItem,
                            onOpenUpcomingDate = model::openUpcomingDate,
                            onOpenSettings = { settingsOpen = true },
                            modifier = Modifier.padding(padding),
                        )
                    }
                }
            }
        }
    }
}
