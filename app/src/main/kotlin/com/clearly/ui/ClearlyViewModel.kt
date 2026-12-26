package com.clearly.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.data.DatabaseStorage
import com.clearly.data.ReminderScheduler
import com.clearly.domain.ComputePayoffDate
import com.clearly.domain.ComputeUtilization
import com.clearly.domain.FinanceRepository
import com.clearly.domain.GetDueThisMonth
import com.clearly.domain.GetTotalOwed
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.MarkPaid
import com.clearly.domain.ToggleRecurring
import com.clearly.ui.theme.ClearlyThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
class ClearlyViewModel @Inject constructor(
    @ApplicationContext context: Context,
    repository: FinanceRepository,
    reminders: ReminderScheduler,
    private val databaseStorage: DatabaseStorage,
    markPaid: MarkPaid,
    toggleRecurring: ToggleRecurring,
    getTotalOwed: GetTotalOwed,
    getDueThisMonth: GetDueThisMonth,
    getUpcomingPayments: GetUpcomingPayments,
    utilization: ComputeUtilization,
    payoff: ComputePayoffDate,
) : ViewModel() {
    private val preferences = context.getSharedPreferences("clearly-settings", Context.MODE_PRIVATE)

    val controller = ClearlyController(
        scope = viewModelScope,
        repository = repository,
        markPaid = markPaid,
        toggleRecurring = toggleRecurring,
        getTotalOwed = getTotalOwed,
        getDueThisMonth = getDueThisMonth,
        getUpcomingPayments = getUpcomingPayments,
        utilization = utilization,
        payoff = payoff,
        readTheme = {
            preferences.getString("theme", null)?.let { name ->
                ClearlyThemeMode.entries.find { it.name == name }
            }
        },
        writeTheme = { mode -> preferences.edit().putString("theme", mode.name).apply() },
        onRefreshReminders = reminders::refresh,
        onRefreshMirror = { databaseStorage.refreshMirror() },
        onLoanDeleted = reminders::cancel,
    )

    val storageState = databaseStorage.state

    fun resume() = controller.resume()
    fun refreshReminders() = controller.refreshReminders()

    fun setDatabaseMirroring(enabled: Boolean) = controller.update(
        message = if (enabled) "Cópia externa ativada" else "Cópia externa pausada",
        refreshMirror = false,
        failureMessage = "Não foi possível alterar a cópia externa. Verifique o acesso à pasta.",
    ) {
        databaseStorage.setMirroring(enabled)
    }

    fun exportDatabase() = controller.update(
        message = "Backup exportado",
        refreshMirror = false,
        failureMessage = "Não foi possível exportar o backup. Verifique o acesso e o espaço disponível.",
    ) {
        databaseStorage.export()
    }

    fun restoreDatabase(uri: Uri) = controller.update(
        message = "Backup restaurado",
        failureMessage = "Não foi possível restaurar. Escolha um banco SQLite válido do Clearly.",
    ) {
        databaseStorage.restore(uri)
    }

    fun retryDatabaseMirror() = controller.update(
        message = "Cópia externa atualizada",
        refreshMirror = false,
        failureMessage = "Não foi possível atualizar a cópia externa. Verifique o acesso à pasta.",
    ) {
        check(databaseStorage.refreshMirror(preserveExisting = true))
    }

}
