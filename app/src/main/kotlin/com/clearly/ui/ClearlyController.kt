package com.clearly.ui

import com.clearly.domain.AmountStatus
import com.clearly.domain.CardInvoice
import com.clearly.domain.ComputePayoffDate
import com.clearly.domain.ComputeUtilization
import com.clearly.domain.CreditCard
import com.clearly.domain.FinanceRepository
import com.clearly.domain.FinancialSource
import com.clearly.domain.GetDueThisMonth
import com.clearly.domain.GetTotalOwed
import com.clearly.domain.GetUpcomingPayments
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
import com.clearly.domain.Loan
import com.clearly.domain.MarkPaid
import com.clearly.domain.Payment
import com.clearly.domain.PaymentMethod
import com.clearly.domain.Portfolio
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.ToggleRecurring
import com.clearly.domain.UpcomingPayment
import com.clearly.ui.components.HeroNumbers
import com.clearly.ui.components.compactMoney
import com.clearly.ui.components.shortLabel
import com.clearly.ui.theme.ClearlyThemeMode
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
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

data class MonthlyProgress(
    val due: Long,
    val paid: Long,
    val remaining: Long,
    val ratio: Double,
)

fun monthlyProgress(due: Long, paid: Long): MonthlyProgress {
    val safeDue = due.coerceAtLeast(0L)
    val safePaid = paid.coerceAtLeast(0L)
    val remaining = (safeDue - safePaid).coerceAtLeast(0L)
    val ratio = if (safeDue > 0L) {
        (safePaid.toDouble() / safeDue.toDouble()).coerceIn(0.0, 1.0)
    } else {
        0.0
    }
    return MonthlyProgress(safeDue, safePaid, remaining, ratio)
}

fun paidDueInMonth(payments: List<Payment>, month: YearMonth): Long =
    payments.filter { YearMonth.from(it.dueDate) == month }.sumOf(Payment::amount)

data class ClearlyUiState(
    val content: PortfolioContent = PortfolioContent.Loading,
    val theme: ClearlyThemeMode = ClearlyThemeMode.LIGHT,
    val saving: Boolean = false,
    val actionMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ClearlyController(
    private val scope: CoroutineScope,
    private val repository: FinanceRepository,
    private val markPaid: MarkPaid,
    private val toggleRecurring: ToggleRecurring,
    private val getTotalOwed: GetTotalOwed,
    private val getDueThisMonth: GetDueThisMonth,
    private val getUpcomingPayments: GetUpcomingPayments,
    val utilization: ComputeUtilization,
    val payoff: ComputePayoffDate,
    readTheme: () -> ClearlyThemeMode? = { null },
    private val writeTheme: (ClearlyThemeMode) -> Unit = {},
    private val onRefreshReminders: () -> Unit = {},
    private val onRefreshMirror: suspend () -> Boolean = { true },
    private val onLoanDeleted: (SourceKey) -> Unit = {},
) {
    private val theme = MutableStateFlow(readTheme() ?: ClearlyThemeMode.LIGHT)
    private val refresh = MutableStateFlow(0)
    private val today = MutableStateFlow(LocalDate.now())
    private val status = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    private val content = refresh.flatMapLatest {
        flow<PortfolioContent> {
            emit(PortfolioContent.Loading)
            repository.seedIfNeeded()
            onRefreshMirror()
            onRefreshReminders()
            emitAll(combine(repository.observe(), today, ::summarize))
        }.catch { emit(PortfolioContent.Error) }
    }

    val state: StateFlow<ClearlyUiState> = combine(content, theme, status) { loaded, mode, (saving, message) ->
        ClearlyUiState(loaded, mode, saving, message)
    }.stateIn(scope, SharingStarted.Eagerly, ClearlyUiState(theme = theme.value))

    fun changeTheme(mode: ClearlyThemeMode) {
        theme.value = mode
        writeTheme(mode)
    }

    fun monthProgress(portfolio: Portfolio, month: YearMonth): MonthlyProgress =
        monthlyProgress(
            due = getDueThisMonth(portfolio, month),
            paid = paidDueInMonth(portfolio.payments, month),
        )

    fun upcomingBetween(
        portfolio: Portfolio,
        from: LocalDate,
        to: LocalDate,
        includeOverdue: Boolean = false,
    ): List<UpcomingPayment> = getUpcomingPayments(portfolio, from, to, includeOverdue)

    fun resume() {
        today.value = LocalDate.now()
    }

    fun retry() = refresh.update { it + 1 }
    fun dismissMessage() = status.update { (saving, _) -> saving to null }
    fun refreshReminders() = onRefreshReminders()

    fun add(source: FinancialSource, onSuccess: () -> Unit) = update("Item adicionado", onSuccess) {
        repository.add(source)
    }

    fun renameLoan(loan: Loan, name: String, onSuccess: () -> Unit) =
        update("Empréstimo renomeado", onSuccess) {
            repository.renameLoan(loan.id, name)
        }

    fun deleteLoan(loan: Loan, paymentCount: Int, onSuccess: () -> Unit) =
        update(
            message = "Empréstimo excluído",
            onSuccess = {
                onLoanDeleted(loan.key)
                onSuccess()
            },
            failureMessage = "Não foi possível excluir o empréstimo. Reabra a confirmação e tente novamente.",
        ) {
            repository.deleteLoan(loan, paymentCount)
        }

    fun setBank(source: FinancialSource, bank: String, onSuccess: () -> Unit = {}) =
        setBank(source.key, bank, onSuccess)

    fun setBank(key: SourceKey, bank: String, onSuccess: () -> Unit = {}) =
        update("Banco atualizado", onSuccess) {
            repository.setBank(key, bank)
        }

    fun editRecurring(original: RecurringExpense, edited: RecurringExpense, onSuccess: () -> Unit) =
        update("Recorrência atualizada", onSuccess) {
            repository.updateRecurring(original, edited)
        }

    fun updateCardInvoices(
        card: CreditCard,
        closingDay: Int,
        dueDay: Int,
        invoices: List<CardInvoice>,
        onSuccess: () -> Unit,
    ) = update("Faturas do cartão atualizadas", onSuccess) {
        repository.updateCardInvoices(card, closingDay, dueDay, invoices)
    }

    fun pay(
        source: FinancialSource,
        actualAmount: Long? = null,
        date: LocalDate = LocalDate.now(),
        method: PaymentMethod? = null,
        cardId: Long? = null,
        onSuccess: () -> Unit = {},
    ) = update("Pagamento registrado", onSuccess) {
        markPaid(source.key, source.dueDate, date, actualAmount, method, cardId)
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

    fun addAccount(account: LedgerAccount, onSuccess: () -> Unit) =
        update("Conta adicionada", onSuccess) {
            repository.addAccount(account)
        }

    fun saveEntry(original: LedgerEntry?, entry: LedgerEntry, onSuccess: () -> Unit) =
        update(if (original == null) "Transação adicionada" else "Transação atualizada", onSuccess) {
            repository.saveEntry(original, entry)
        }

    fun deleteEntry(entry: LedgerEntry, onSuccess: () -> Unit) =
        update("Transação excluída", onSuccess) {
            repository.deleteEntry(entry)
        }

    fun update(
        message: String? = null,
        onSuccess: () -> Unit = {},
        refreshMirror: Boolean = true,
        failureMessage: String = "Não foi possível salvar a alteração. Tente novamente.",
        action: suspend () -> Unit,
    ) {
        if (status.value.first) return
        status.value = true to null
        scope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                status.value = false to failureMessage
                return@launch
            }
            val mirrorUpToDate = !refreshMirror || onRefreshMirror()
            onSuccess()
            status.value = false to if (mirrorUpToDate) message else
                "Dados salvos no app. A cópia externa está desatualizada."
            onRefreshReminders()
        }
    }

    private fun summarize(portfolio: Portfolio, today: LocalDate): PortfolioContent.Ready {
        val month = YearMonth.from(today)
        val paidThisMonth = paidDueInMonth(portfolio.payments, month)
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
                paid = paidThisMonth,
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
