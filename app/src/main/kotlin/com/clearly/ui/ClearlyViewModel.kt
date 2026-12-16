package com.clearly.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearly.data.ReminderScheduler
import com.clearly.data.DatabaseStorage
import com.clearly.domain.AmountStatus
import com.clearly.domain.ComputePayoffDate
import com.clearly.domain.ComputeUtilization
import com.clearly.domain.FinanceRepository
import com.clearly.domain.FinancialSource
import com.clearly.domain.GetDueThisMonth
import com.clearly.domain.GetTotalOwed
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.MarkPaid
import com.clearly.domain.Payment
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceType
import com.clearly.domain.ToggleRecurring
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.components.HeroNumbers
import com.clearly.ui.components.compactMoney
import com.clearly.ui.components.shortLabel
import com.clearly.ui.theme.ClearlyThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PortfolioContent {
    data object Loading : PortfolioContent
    data object Error : PortfolioContent
    data class Ready(
        val portfolio: Portfolio,
        val today: LocalDate,
        val hero: HeroNumbers,
        val timeline: List<UpcomingPayment>,
        val recurringThisMonth: Long,
        val recurringForecastNote: String?,
    ) : PortfolioContent
}

data class ClearlyUiState(
    val content: PortfolioContent = PortfolioContent.Loading,
    val theme: ClearlyThemeMode = ClearlyThemeMode.SYSTEM,
    val saving: Boolean = false,
    val actionMessage: String? = null,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ClearlyViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val repository: FinanceRepository,
    private val reminders: ReminderScheduler,
    private val databaseStorage: DatabaseStorage,
    private val markPaid: MarkPaid,
    private val toggleRecurring: ToggleRecurring,
    private val getTotalOwed: GetTotalOwed,
    private val getDueThisMonth: GetDueThisMonth,
    private val getUpcomingPayments: GetUpcomingPayments,
    val utilization: ComputeUtilization,
    val payoff: ComputePayoffDate,
) : ViewModel() {
    private val preferences = context.getSharedPreferences("clearly-settings", Context.MODE_PRIVATE)
    private val theme = MutableStateFlow(
        ClearlyThemeMode.entries.find { it.name == preferences.getString("theme", null) } ?: ClearlyThemeMode.SYSTEM,
    )
    private val refresh = MutableStateFlow(0)
    private val today = MutableStateFlow(LocalDate.now())
    private val status = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    private val content = refresh.flatMapLatest {
        flow<PortfolioContent> {
            emit(PortfolioContent.Loading)
            repository.seedIfNeeded()
            databaseStorage.refreshMirror()
            reminders.refresh()
            emitAll(combine(repository.observe(), today, ::summarize))
        }.catch { emit(PortfolioContent.Error) }
    }

    val state: StateFlow<ClearlyUiState> = combine(content, theme, status) { loaded, mode, (saving, message) ->
        ClearlyUiState(loaded, mode, saving, message)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ClearlyUiState(theme = theme.value))

    val storageState = databaseStorage.state

    fun changeTheme(mode: ClearlyThemeMode) {
        theme.value = mode
        preferences.edit().putString("theme", mode.name).apply()
    }

    fun resume() {
        today.value = LocalDate.now()
    }

    fun retry() = refresh.update { it + 1 }
    fun dismissMessage() = status.update { (saving, _) -> saving to null }
    fun refreshReminders() = reminders.refresh()

    fun setDatabaseMirroring(enabled: Boolean) = update(
        message = if (enabled) "Cópia externa ativada" else "Cópia externa pausada",
        refreshMirror = false,
        failureMessage = "Não foi possível alterar a cópia externa. Verifique o acesso à pasta.",
    ) {
        databaseStorage.setMirroring(enabled)
    }

    fun exportDatabase() = update(
        message = "Backup exportado",
        refreshMirror = false,
        failureMessage = "Não foi possível exportar o backup. Verifique o acesso e o espaço disponível.",
    ) {
        databaseStorage.export()
    }

    fun restoreDatabase(uri: Uri) = update(
        message = "Backup restaurado",
        failureMessage = "Não foi possível restaurar. Escolha um banco SQLite válido do Clearly.",
    ) {
        databaseStorage.restore(uri)
    }

    fun retryDatabaseMirror() = update(
        message = "Cópia externa atualizada",
        refreshMirror = false,
        failureMessage = "Não foi possível atualizar a cópia externa. Verifique o acesso à pasta.",
    ) {
        check(databaseStorage.refreshMirror(preserveExisting = true))
    }

    fun add(source: FinancialSource, onSuccess: () -> Unit) = update("Item adicionado", onSuccess) {
        repository.add(source)
    }

    fun editRecurring(original: RecurringExpense, edited: RecurringExpense, onSuccess: () -> Unit) =
        update("Recorrência atualizada", onSuccess) {
            repository.updateRecurring(original, edited)
        }

    fun pay(source: FinancialSource, actualAmount: Long? = null, onSuccess: () -> Unit = {}) =
        update("Pagamento registrado", onSuccess) {
            markPaid(source.key, source.dueDate, LocalDate.now(), actualAmount)
        }

    fun removeRecurringPayment(payment: Payment, reopenDueDate: Boolean, onSuccess: () -> Unit) =
        update("Pagamento excluído", onSuccess) {
            repository.removeRecurringPayment(payment.id, reopenDueDate)
        }

    fun confirmAmount(expense: RecurringExpense, amount: Long, onSuccess: () -> Unit) = update(
        "Valor do vencimento atualizado", onSuccess,
    ) {
        repository.confirmRecurringAmount(expense.id, expense.dueDate, amount)
    }

    fun toggle(expense: RecurringExpense, active: Boolean) = update {
        toggleRecurring(expense.id, active)
    }

    fun mute(source: FinancialSource, muted: Boolean) = update {
        repository.setMuted(source.key, muted)
    }

    private fun update(
        message: String? = null,
        onSuccess: () -> Unit = {},
        refreshMirror: Boolean = true,
        failureMessage: String = "Não foi possível salvar a alteração. Tente novamente.",
        action: suspend () -> Unit,
    ) {
        if (status.value.first) return
        status.value = true to null
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.value = false to failureMessage
                return@launch
            }
            val mirrorUpToDate = !refreshMirror || databaseStorage.refreshMirror()
            onSuccess()
            status.value = false to if (mirrorUpToDate) message else
                "Dados salvos no app. A cópia externa está desatualizada."
            reminders.refresh()
        }
    }

    private fun summarize(portfolio: Portfolio, today: LocalDate): PortfolioContent.Ready {
        val month = YearMonth.from(today)
        val paidThisMonth = portfolio.payments.filter { YearMonth.from(it.date) == month }
        val timeline = getUpcomingPayments(portfolio, today, today.plusDays(90), includeOverdue = true)
        val recurringDue = getUpcomingPayments(portfolio, month.atDay(1), month.atEndOfMonth())
            .filter { it.source.type == SourceType.RECURRING }
        val recurringTotal = recurringDue.sumOf(UpcomingPayment::amount) +
            portfolio.payments.filter { it.sourceType == SourceType.RECURRING &&
                YearMonth.from(it.dueDate) == month }.sumOf(Payment::amount)
        val forecastNote = when {
            recurringDue.any { it.amountStatus == AmountStatus.PENDING } -> "Total parcial · há valores pendentes"
            recurringDue.any { it.amountStatus == AmountStatus.ESTIMATED } -> "Inclui valores estimados"
            else -> null
        }
        val change = getTotalOwed.changeSince(portfolio, month.atDay(1))
        return PortfolioContent.Ready(
            portfolio, today,
            HeroNumbers(
                total = getTotalOwed(portfolio),
                due = getDueThisMonth(portfolio, month),
                paid = paidThisMonth.sumOf(Payment::amount),
                next = timeline.firstOrNull()?.date?.shortLabel() ?: "Nenhum",
                forecastNote = forecastNote,
                trend = when {
                    change < 0 -> "↓ ${compactMoney(-change)} a menos que no mês passado"
                    change > 0 -> "↑ ${compactMoney(change)} a mais que no mês passado"
                    else -> "Sem alteração desde o mês passado"
                },
            ),
            timeline,
            recurringTotal,
            forecastNote,
        )
    }
}
