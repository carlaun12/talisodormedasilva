package com.clearly

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.Loan
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.canRecordPayment
import com.clearly.domain.canReopenAfterRemoving
import com.clearly.ui.ClearlyController
import com.clearly.ui.ClearlyUiState
import com.clearly.ui.PortfolioContent
import com.clearly.ui.isCardManagementBlocked
import com.clearly.ui.components.BottomNavBar
import com.clearly.ui.components.Destination
import com.clearly.ui.components.bankSuggestions
import com.clearly.ui.components.durationLabel
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.screens.AddItemSheet
import com.clearly.ui.screens.BankDialog
import com.clearly.ui.screens.CardInvoiceDialog
import com.clearly.ui.screens.CardsUnavailableNotice
import com.clearly.ui.screens.CategoryScreen
import com.clearly.ui.screens.ContentMessage
import com.clearly.ui.screens.DetailScreen
import com.clearly.ui.screens.LoadingScreen
import com.clearly.ui.screens.OverviewScreen
import com.clearly.ui.screens.PayoffPlanScreen
import com.clearly.ui.screens.RecurringPaymentDialog
import com.clearly.ui.screens.RenameLoanDialog
import com.clearly.ui.screens.ScreenColumn
import com.clearly.ui.screens.TimelineScreen
import com.clearly.ui.theme.ClearlyTheme
import com.clearly.ui.theme.ClearlyThemeMode
import java.time.LocalDate
import java.time.YearMonth

private const val TIMELINE = "timeline"
private const val PAYOFF = "payoff"
private const val DETAILS = "detail/{type}/{id}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClearlyApp(
    controller: ClearlyController,
    backIcon: @Composable () -> Unit,
    storageDialog: @Composable (state: ClearlyUiState, onClose: () -> Unit) -> Unit,
    remindersDialog: @Composable (onClose: () -> Unit) -> Unit,
) {
    val state by controller.state.collectAsState()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Destination.HOME.route
    val selected = Destination.entries.find { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    var addType by rememberSaveable { mutableStateOf<SourceType?>(null) }
    var themeDialog by rememberSaveable { mutableStateOf(false) }
    var databaseDialog by rememberSaveable { mutableStateOf(false) }
    var remindersVisible by rememberSaveable { mutableStateOf(false) }
    var paymentKey by rememberSaveable { mutableStateOf<String?>(null) }
    var amountKey by rememberSaveable { mutableStateOf<String?>(null) }
    var editRecurringKey by rememberSaveable { mutableStateOf<String?>(null) }
    var renameLoanId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteLoanRequest by remember { mutableStateOf<Pair<Loan, Int>?>(null) }
    var bankKey by rememberSaveable { mutableStateOf<String?>(null) }
    var invoiceCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var paymentToRemoveId by rememberSaveable { mutableStateOf<Long?>(null) }
    val ready = state.content as? PortfolioContent.Ready
    val sourceToPay = ready?.portfolio?.sources?.find {
        keyString(it) == paymentKey && !isCardManagementBlocked(it)
    }
    val expenseToConfirm = ready?.portfolio?.recurring?.find { keyString(it) == amountKey && it.active }
    val recurringToEdit = ready?.portfolio?.recurring?.find { keyString(it) == editRecurringKey }
    val loanToRename = ready?.portfolio?.loans?.find { it.id == renameLoanId }
    val bankSource = ready?.portfolio?.sources?.find {
        keyString(it) == bankKey && (it is Loan || it is CreditCard) && !isCardManagementBlocked(it)
    }
    val invoiceCard = ready?.portfolio?.cards?.find {
        it.id == invoiceCardId && !isCardManagementBlocked(it)
    }
    val suggestedBanks = bankSuggestions(ready?.portfolio)
    val paymentToRemove = ready?.portfolio?.payments?.find { it.id == paymentToRemoveId }
    val formType = if (recurringToEdit == null) addType else SourceType.RECURRING

    LaunchedEffect(
        state.actionMessage, formType, renameLoanId, deleteLoanRequest, bankKey, invoiceCardId,
        paymentToRemove, databaseDialog,
    ) {
        val message = state.actionMessage ?: return@LaunchedEffect
        if (formType == null && renameLoanId == null && deleteLoanRequest == null && bankKey == null &&
            invoiceCardId == null && paymentToRemove == null && !databaseDialog) {
            snackbar.showSnackbar(message)
            controller.dismissMessage()
        }
    }

    fun open(source: FinancialSource) {
        if (isCardManagementBlocked(source)) return
        nav.navigate("detail/${source.key.type.name}/${source.id}") { launchSingleTop = true }
    }
    fun showAdd(type: SourceType = SourceType.LOAN) {
        controller.dismissMessage()
        addType = type
    }
    val utilization: (CreditCard) -> Double = { card -> controller.utilization(card.balance, card.limit) }

    ClearlyTheme(state.theme) {
        Scaffold(
            topBar = {
                if (selected == null) {
                    TopAppBar(
                        title = { Text(when (route) {
                            TIMELINE -> "Calendário de pagamentos"
                            PAYOFF -> "Plano de quitação"
                            else -> "Detalhes"
                        }) },
                        navigationIcon = {
                            IconButton({ nav.navigateUp() }) { backIcon() }
                        },
                    )
                }
            },
            bottomBar = {
                if (selected != null) {
                    BottomNavBar(selected, onSelect = { destination ->
                        nav.navigate(destination.route) {
                            popUpTo(Destination.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }, onAdd = { showAdd(selected.category ?: SourceType.LOAN) })
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                NavHost(nav, startDestination = Destination.HOME.route) {
                    composable(Destination.HOME.route) {
                        ContentOrStatus(state.content, controller::retry) { data ->
                            val debtFree = remember(data.portfolio, data.today) {
                                controller.payoff.portfolio(data.portfolio, data.today)?.let {
                                    if (it.months == 0) "Sem dívidas" else durationLabel(it.months)
                                } ?: "Sem estimativa"
                            }
                            OverviewScreen(
                                data, utilization, debtFree, ::open, controller::toggle,
                                onTimeline = { nav.navigate(TIMELINE) },
                                onReminders = { remindersVisible = true },
                                onTheme = { themeDialog = true },
                                onPlan = { nav.navigate(PAYOFF) },
                                onAdd = { showAdd() },
                            )
                        }
                    }
                    Destination.entries.filter { it.category != null }.forEach { destination ->
                        composable(destination.route) {
                            ContentOrStatus(state.content, controller::retry) { data ->
                                val category = requireNotNull(destination.category)
                                CategoryScreen(category, data, utilization, ::open, controller::toggle) { showAdd(category) }
                            }
                        }
                    }
                    composable(TIMELINE) {
                        ContentOrStatus(state.content, controller::retry) { data ->
                            TimelineScreen(data, ::open) { source ->
                                if (!isCardManagementBlocked(source)) paymentKey = keyString(source)
                            }
                        }
                    }
                    composable(PAYOFF) {
                        ContentOrStatus(state.content, controller::retry) { data ->
                            val estimate = remember(data.portfolio, data.today) {
                                controller.payoff.portfolio(data.portfolio, data.today)
                            }
                            val text = when {
                                estimate == null -> "Pelo menos uma dívida não tem prazo de quitação com o pagamento atual."
                                estimate.months == 0 -> "Suas dívidas atuais estão quitadas."
                                else -> "${durationLabel(estimate.months)} com os pagamentos atuais"
                            }
                            PayoffPlanScreen(data, text, utilization, ::open)
                        }
                    }
                    composable(DETAILS, arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("id") { type = NavType.LongType },
                    )) { entry ->
                        ContentOrStatus(state.content, controller::retry) { data ->
                            val args = requireNotNull(entry.arguments)
                            val type = SourceType.valueOf(args.read { getString("type") })
                            if (isCardManagementBlocked(type)) {
                                ScreenColumn { CardsUnavailableNotice() }
                            } else {
                                val key = SourceKey(type, args.read { getLong("id") })
                                val source = data.portfolio.sources.find { it.key == key }
                                if (source == null) {
                                    ScreenColumn { ContentMessage("Item indisponível", "Volte ao início para escolher outro item.") }
                                } else {
                                    DetailScreen(source, data, utilization, controller.payoff, state.saving,
                                        { if (!isCardManagementBlocked(source)) paymentKey = keyString(source) },
                                        { controller.mute(source, it) },
                                        { if (source is RecurringExpense) controller.toggle(source, it) },
                                        { amountKey = keyString(source) },
                                        onEditRecurring = {
                                            controller.dismissMessage()
                                            editRecurringKey = keyString(source)
                                        },
                                        onRenameLoan = {
                                            controller.dismissMessage()
                                            renameLoanId = source.id
                                        },
                                        onDeleteLoan = {
                                            controller.dismissMessage()
                                            (source as? Loan)?.let { loan ->
                                                deleteLoanRequest = loan to data.portfolio.payments.count { it.key == loan.key }
                                            }
                                        },
                                        onEditBank = {
                                            if (!isCardManagementBlocked(source)) {
                                                controller.dismissMessage()
                                                bankKey = keyString(source)
                                            }
                                        },
                                        onRemovePayment = { payment ->
                                            controller.dismissMessage()
                                            paymentToRemoveId = payment.id
                                        },
                                        onEditInvoices = {
                                            if (!isCardManagementBlocked(source)) {
                                                controller.dismissMessage()
                                                invoiceCardId = source.id
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        formType?.let { type ->
            val lastPaidDueDate = recurringToEdit?.let { expense ->
                ready?.portfolio?.payments?.asSequence()?.filter { it.key == expense.key }?.maxOfOrNull { it.dueDate }
            }
            AddItemSheet(type, state.saving, state.actionMessage,
                onDismiss = {
                    addType = null
                    editRecurringKey = null
                    controller.dismissMessage()
                },
                onSave = { source ->
                    if (recurringToEdit != null && source is RecurringExpense) {
                        controller.editRecurring(recurringToEdit, source) { editRecurringKey = null }
                    } else {
                        controller.add(source) { addType = null }
                    }
                },
                recurringToEdit = recurringToEdit,
                lastPaidDueDate = lastPaidDueDate,
                bankSuggestions = suggestedBanks,
                today = ready?.today ?: LocalDate.now(),
            )
        }
        if (invoiceCard != null) {
            val payments = ready?.portfolio?.payments.orEmpty()
            key(invoiceCard) {
                val paidMonths = remember(invoiceCard.id, payments) {
                    payments.asSequence()
                        .filter { it.sourceType == SourceType.CARD && it.sourceId == invoiceCard.id }
                        .map { YearMonth.from(it.dueDate) }
                        .toSet()
                }
                CardInvoiceDialog(
                    card = invoiceCard,
                    today = ready?.today ?: LocalDate.now(),
                    paidMonths = paidMonths,
                    saving = state.saving,
                    error = state.actionMessage,
                    onDismiss = {
                        if (!state.saving) {
                            invoiceCardId = null
                            controller.dismissMessage()
                        }
                    },
                    onSave = { closingDay, dueDay, invoices ->
                        controller.updateCardInvoices(invoiceCard, closingDay, dueDay, invoices) {
                            invoiceCardId = null
                        }
                    },
                )
            }
        }
        if (sourceToPay != null && sourceToPay.canRecordPayment) {
            if (sourceToPay is RecurringExpense) {
                key(paymentKey) {
                    RecurringPaymentDialog(
                        expense = sourceToPay,
                        cards = ready?.portfolio?.cards.orEmpty(),
                        today = ready?.today ?: LocalDate.now(),
                        saving = state.saving,
                        onDismiss = { paymentKey = null },
                        onSave = { amount, date, method, cardId ->
                            controller.pay(sourceToPay, amount, date, method, cardId) { paymentKey = null }
                        },
                    )
                }
            } else {
                AlertDialog(
                    onDismissRequest = { paymentKey = null },
                    title = { Text("Registrar pagamento?") },
                    text = { Text("Registrar ${money(sourceToPay.amountDue)} como pago para ${sourceToPay.name}.") },
                    confirmButton = {
                        TextButton({ controller.pay(sourceToPay); paymentKey = null }, enabled = !state.saving) {
                            Text("Registrar pagamento")
                        }
                    },
                    dismissButton = { TextButton({ paymentKey = null }) { Text("Cancelar") } },
                )
            }
        }
        if (loanToRename != null) {
            key(loanToRename.id) {
                RenameLoanDialog(
                    loan = loanToRename,
                    saving = state.saving,
                    error = state.actionMessage,
                    onDismiss = {
                        if (!state.saving) {
                            renameLoanId = null
                            controller.dismissMessage()
                        }
                    },
                    onSave = { name ->
                        controller.renameLoan(loanToRename, name) { renameLoanId = null }
                    },
                )
            }
        }
        if (bankSource != null) {
            key(bankSource.key) {
                BankDialog(
                    source = bankSource,
                    suggestions = suggestedBanks,
                    saving = state.saving,
                    error = state.actionMessage,
                    onDismiss = {
                        if (!state.saving) {
                            bankKey = null
                            controller.dismissMessage()
                        }
                    },
                    onSave = { bank ->
                        controller.setBank(bankSource, bank) { bankKey = null }
                    },
                )
            }
        }
        if (ready != null) {
            deleteLoanRequest?.let { (loan, paymentCount) ->
                val closeDeleteDialog = {
                    deleteLoanRequest = null
                    controller.dismissMessage()
                }
                key(loan.id) {
                    AlertDialog(
                        onDismissRequest = { if (!state.saving) closeDeleteDialog() },
                        title = { Text("Excluir empréstimo?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Excluir ${loan.displayName}?")
                                Text(
                                    if (paymentCount == 1) "Há 1 pagamento vinculado a este empréstimo."
                                    else "Há $paymentCount pagamentos vinculados a este empréstimo.",
                                )
                                Text(
                                    "Esta ação é irreversível e também excluirá os pagamentos vinculados e os lembretes deste empréstimo.",
                                )
                                state.actionMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    if (!state.saving) {
                                        controller.deleteLoan(loan, paymentCount) {
                                            deleteLoanRequest = null
                                            nav.popBackStack()
                                        }
                                    }
                                },
                                enabled = !state.saving,
                            ) { Text(if (state.saving) "Excluindo…" else "Excluir empréstimo") }
                        },
                        dismissButton = {
                            TextButton(closeDeleteDialog, enabled = !state.saving) { Text("Cancelar") }
                        },
                    )
                }
            }
        }
        if (expenseToConfirm != null) {
            key(amountKey) {
                RecurringAmountDialog(expenseToConfirm, saving = state.saving,
                    onDismiss = { amountKey = null },
                    onSave = { amount -> controller.confirmAmount(expenseToConfirm, amount) { amountKey = null } })
            }
        }
        if (ready != null && paymentToRemove != null) {
            val expense = ready.portfolio.recurring.find { it.key == paymentToRemove.key }
            if (expense != null) {
                val lastPaidDueDate = ready.portfolio.payments.asSequence()
                    .filter { it.key == expense.key }.maxOfOrNull { it.dueDate }
                val reopen = expense.canReopenAfterRemoving(paymentToRemove, lastPaidDueDate)
                val close = {
                    paymentToRemoveId = null
                    controller.dismissMessage()
                }
                AlertDialog(
                    onDismissRequest = { if (!state.saving) close() },
                    title = { Text("Excluir pagamento?") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${money(paymentToRemove.amount)} pagos em ${paymentToRemove.date.fullLabel()}.")
                            if (reopen) Text("O vencimento de ${paymentToRemove.dueDate.fullLabel()} voltará a ficar em aberto.")
                            state.actionMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        }
                    },
                    confirmButton = {
                        TextButton({
                            controller.removeRecurringPayment(paymentToRemove, reopen) { paymentToRemoveId = null }
                        }, enabled = !state.saving) { Text("Excluir") }
                    },
                    dismissButton = { TextButton(close, enabled = !state.saving) { Text("Cancelar") } },
                )
            }
        }
        if (themeDialog) ThemeDialog(state.theme, controller::changeTheme, onStorage = {
            controller.dismissMessage()
            themeDialog = false
            databaseDialog = true
        }) { themeDialog = false }
        if (databaseDialog) {
            storageDialog(state) {
                databaseDialog = false
                controller.dismissMessage()
            }
        }
        if (remindersVisible) {
            remindersDialog { remindersVisible = false }
        }
    }
}

@Composable
private fun RecurringAmountDialog(
    expense: RecurringExpense,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
) {
    var input by rememberSaveable {
        mutableStateOf(expense.confirmedAmount?.let { money(it).removePrefix("R$").trim() }.orEmpty())
    }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val amount = parseBrlCents(input)
    val invalid = submitted && amount == null
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Informar valor da conta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${expense.name} · Vencimento em ${expense.dueDate.fullLabel()}")
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(80) },
                    enabled = !saving,
                    label = { Text("Valor real (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = invalid,
                    supportingText = if (invalid) { { Text("Informe um valor igual ou maior que zero.") } } else null,
                )
            }
        },
        confirmButton = {
            TextButton({
                submitted = true
                amount?.let(onSave)
            }, enabled = !saving) { Text("Salvar") }
        },
        dismissButton = { TextButton(onDismiss, enabled = !saving) { Text("Cancelar") } },
    )
}

private fun keyString(source: FinancialSource) = "${source.key.type.name}/${source.id}/${source.dueDate}"

@Composable
private fun ContentOrStatus(content: PortfolioContent, retry: () -> Unit, show: @Composable (PortfolioContent.Ready) -> Unit) {
    when (content) {
        PortfolioContent.Loading -> LoadingScreen()
        PortfolioContent.Error -> ScreenColumn {
            ContentMessage("Não foi possível carregar seus itens", "Tente abrir o banco de dados local novamente.", "Tentar novamente", retry)
        }
        is PortfolioContent.Ready -> show(content)
    }
}

@Composable
private fun ThemeDialog(
    selected: ClearlyThemeMode, onSelect: (ClearlyThemeMode) -> Unit, onStorage: () -> Unit, onClose: () -> Unit,
) {
    AlertDialog(onDismissRequest = onClose, title = { Text("Configurações") },
        text = {
            Column {
                Text("Aparência", style = MaterialTheme.typography.titleSmall)
                ClearlyThemeMode.entries.forEach { mode ->
                    Row(Modifier.fillMaxWidth().clickable { onSelect(mode) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RadioButton(selected == mode, onClick = { onSelect(mode) })
                        Text(mode.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Concluir") } },
        dismissButton = { TextButton(onStorage) { Text("Dados e backup") } },
    )
}
