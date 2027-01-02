package com.clearly

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.LedgerAccount
import com.clearly.domain.LedgerEntry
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
import com.clearly.ui.components.ChevronRight
import com.clearly.ui.components.ClearlyIcon
import com.clearly.ui.components.Destination
import com.clearly.ui.components.FormTextField
import com.clearly.ui.components.HorizontalEllipsisGlyph
import com.clearly.ui.components.PausedRecurringPanel
import com.clearly.ui.components.PauseGlyph
import com.clearly.ui.components.PistacheDangerButton
import com.clearly.ui.components.PistacheDialog
import com.clearly.ui.components.PistacheIconCircle
import com.clearly.ui.components.PistacheOptionRow
import com.clearly.ui.components.PistachePanelShape
import com.clearly.ui.components.PistachePrimaryButton
import com.clearly.ui.components.PistacheTextButton
import com.clearly.ui.components.Symbol
import com.clearly.ui.components.TRANSACTIONS_ROUTE
import com.clearly.ui.components.bankSuggestions
import com.clearly.ui.components.durationLabel
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.components.pistachePalette
import com.clearly.ui.screens.AddAccountDialog
import com.clearly.ui.screens.AddItemSheet
import com.clearly.ui.screens.BankDialog
import com.clearly.ui.screens.CardInvoiceDialog
import com.clearly.ui.screens.CardsUnavailableNotice
import com.clearly.ui.screens.CategoryScreen
import com.clearly.ui.screens.LedgerEntryDialog
import com.clearly.ui.screens.TransactionsScreen
import com.clearly.ui.screens.ContentMessage
import com.clearly.ui.screens.DetailScreen
import com.clearly.ui.screens.LoadingScreen
import com.clearly.ui.screens.LoansPlanButton
import com.clearly.ui.screens.OverviewScreen
import com.clearly.ui.screens.PayoffPlanScreen
import com.clearly.ui.screens.RecurringPaymentDialog
import com.clearly.ui.screens.RenameLoanDialog
import com.clearly.ui.screens.ScreenColumn
import com.clearly.ui.screens.TimelineScreen
import com.clearly.ui.theme.ClearlyColors
import com.clearly.ui.theme.ClearlyTheme
import com.clearly.ui.theme.ClearlyThemeMode
import com.clearly.ui.theme.LocalClearlyMode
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
    val isTransactions = route == TRANSACTIONS_ROUTE
    val isMainDestination = selected != null || isTransactions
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
    var pausedExpanded by rememberSaveable { mutableStateOf(false) }
    var addAccountDialog by rememberSaveable { mutableStateOf(false) }
    var ledgerDialogVisible by rememberSaveable { mutableStateOf(false) }
    var ledgerEditingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var transactionsAccount by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    val ready = state.content as? PortfolioContent.Ready
    val showLoansFooter = selected == Destination.LOANS &&
        ready?.portfolio?.loans?.isNotEmpty() == true
    val showRecurringFooter = selected == Destination.RECURRING
    val recurringPausedCount = ready?.portfolio?.recurring?.count { !it.active } ?: 0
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
    val ledgerEditingEntry = ledgerEditingId?.let { id ->
        ready?.portfolio?.entries?.find { it.id == id }
    }
    val entryToDelete = deleteEntryId?.let { id ->
        ready?.portfolio?.entries?.find { it.id == id }
    }
    val formType = if (recurringToEdit == null) addType else SourceType.RECURRING
    val detailLoan = if (route == DETAILS) {
        runCatching {
            val args = requireNotNull(backStack?.arguments)
            val type = SourceType.valueOf(args.read { getString("type") })
            val id = args.read { getLong("id") }
            ready?.portfolio?.sources?.find { it.key == SourceKey(type, id) } as? Loan
        }.getOrNull()
    } else {
        null
    }

    LaunchedEffect(selected) {
        if (selected != Destination.RECURRING) pausedExpanded = false
    }

    LaunchedEffect(ready, ledgerEditingId, deleteEntryId) {
        if (ready == null) return@LaunchedEffect
        if (ledgerEditingId != null && ledgerEditingEntry == null) {
            ledgerDialogVisible = false
            ledgerEditingId = null
        }
        if (deleteEntryId != null && entryToDelete == null) {
            deleteEntryId = null
        }
    }

    LaunchedEffect(
        state.actionMessage, formType, renameLoanId, deleteLoanRequest, bankKey, invoiceCardId,
        paymentToRemove, databaseDialog, addAccountDialog, ledgerDialogVisible, deleteEntryId,
    ) {
        val message = state.actionMessage ?: return@LaunchedEffect
        if (formType == null && renameLoanId == null && deleteLoanRequest == null && bankKey == null &&
            invoiceCardId == null && paymentToRemove == null && !databaseDialog &&
            !addAccountDialog && !ledgerDialogVisible && deleteEntryId == null) {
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
    val requestLoanRename: (Loan) -> Unit = { loan ->
        controller.dismissMessage()
        renameLoanId = loan.id
    }
    val requestBankChange: (FinancialSource) -> Unit = { source ->
        if (!isCardManagementBlocked(source)) {
            controller.dismissMessage()
            bankKey = keyString(source)
        }
    }
    val requestLoanDeletion: (Loan) -> Unit = { loan ->
        controller.dismissMessage()
        deleteLoanRequest = loan to (ready?.portfolio?.payments?.count { it.key == loan.key } ?: 0)
    }
    val utilization: (CreditCard) -> Double = { card -> controller.utilization(card.balance, card.limit) }

    ClearlyTheme(state.theme) {
        val palette = pistachePalette()
        Scaffold(
            topBar = {
                if (isMainDestination) {
                    PistacheTopBar(
                        title = if (isTransactions) {
                            "Transações"
                        } else {
                            when (selected) {
                                Destination.HOME -> "Clearly"
                                Destination.LOANS -> "Empréstimos"
                                Destination.CARDS -> "Cartões"
                                Destination.RECURRING -> "Recorrentes"
                                null -> "Clearly"
                            }
                        },
                        onCalendar = { nav.navigate(TIMELINE) { launchSingleTop = true } },
                        onSettings = {
                            controller.dismissMessage()
                            themeDialog = true
                        },
                    )
                } else {
                    SecondaryTopBar(
                        title = when (route) {
                            TIMELINE -> "Calendário de pagamentos"
                            PAYOFF -> "Plano de quitação"
                            DETAILS -> if (detailLoan != null) "Empréstimo" else "Detalhes"
                            else -> "Detalhes"
                        },
                        onBack = { nav.navigateUp() },
                        backIcon = backIcon,
                        trailing = if (detailLoan != null) {
                            val loan = detailLoan
                            {
                                LoanDetailActionsMenu(
                                    enabled = !state.saving,
                                    onRename = { requestLoanRename(loan) },
                                    onChangeBank = { requestBankChange(loan) },
                                    onDelete = { requestLoanDeletion(loan) },
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            },
            bottomBar = {
                if (isMainDestination) {
                    Column {
                        if (showLoansFooter) {
                            LoansActionFooter(
                                onPlan = { nav.navigate(PAYOFF) { launchSingleTop = true } },
                                onAdd = { showAdd(SourceType.LOAN) },
                            )
                        }
                        if (showRecurringFooter) {
                            if (pausedExpanded) {
                                PausedRecurringPanel(
                                    expenses = ready?.portfolio?.recurring.orEmpty(),
                                    today = ready?.today ?: LocalDate.now(),
                                    payments = ready?.portfolio?.payments.orEmpty(),
                                    onOpen = { expense ->
                                        pausedExpanded = false
                                        open(expense)
                                    },
                                    onToggle = controller::toggle,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            RecurringActionFooter(
                                pausedCount = recurringPausedCount,
                                pausedExpanded = pausedExpanded,
                                onTogglePaused = { pausedExpanded = !pausedExpanded },
                                onAdd = { showAdd(SourceType.RECURRING) },
                            )
                        }
                        BottomNavBar(
                            selectedRoute = if (isTransactions) {
                                TRANSACTIONS_ROUTE
                            } else {
                                selected?.route ?: Destination.HOME.route
                            },
                            onSelect = { destinationRoute ->
                                nav.navigate(destinationRoute) {
                                    popUpTo(Destination.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                }
            },
            floatingActionButton = {
                when {
                    isTransactions && ready?.portfolio?.accounts?.isNotEmpty() == true -> {
                        AddFloatingButton(
                            onClick = {
                                controller.dismissMessage()
                                ledgerEditingId = null
                                ledgerDialogVisible = true
                            },
                            transactionsStyle = true,
                        )
                    }
                    selected != null && selected != Destination.HOME &&
                        !showLoansFooter && !showRecurringFooter -> {
                        AddFloatingButton(
                            onClick = { showAdd(selected.category ?: SourceType.LOAN) },
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                NavHost(nav, startDestination = Destination.HOME.route) {
                    composable(Destination.HOME.route) {
                        ContentOrStatus(state.content, controller::retry) { data ->
                            OverviewScreen(
                                data = data,
                                onOpenSource = ::open,
                                onEditEntry = { entry ->
                                    controller.dismissMessage()
                                    ledgerEditingId = entry.id
                                    ledgerDialogVisible = true
                                },
                                onTimeline = { nav.navigate(TIMELINE) },
                                onAddTransaction = {
                                    controller.dismissMessage()
                                    if (data.portfolio.accounts.isEmpty()) {
                                        addAccountDialog = true
                                    } else {
                                        ledgerEditingId = null
                                        ledgerDialogVisible = true
                                    }
                                },
                                onAddAccount = {
                                    controller.dismissMessage()
                                    addAccountDialog = true
                                },
                                onOpenAccount = { account ->
                                    controller.dismissMessage()
                                    transactionsAccount = account.name
                                    nav.navigate(TRANSACTIONS_ROUTE) { launchSingleTop = true }
                                },
                                onSeeAllTransactions = {
                                    controller.dismissMessage()
                                    transactionsAccount = null
                                    nav.navigate(TRANSACTIONS_ROUTE) { launchSingleTop = true }
                                },
                                upcomingBetween = { portfolio, from, to, includeOverdue ->
                                    controller.upcomingBetween(portfolio, from, to, includeOverdue)
                                },
                            )
                        }
                    }
                    composable(TRANSACTIONS_ROUTE) {
                        ContentOrStatus(state.content, controller::retry) { data ->
                            TransactionsScreen(
                                data = data,
                                selectedAccount = transactionsAccount,
                                onSelectedAccountChange = { transactionsAccount = it },
                                onAddAccount = {
                                    controller.dismissMessage()
                                    addAccountDialog = true
                                },
                                onEditEntry = { entry ->
                                    controller.dismissMessage()
                                    ledgerEditingId = entry.id
                                    ledgerDialogVisible = true
                                },
                                onDeleteEntry = { entry ->
                                    controller.dismissMessage()
                                    deleteEntryId = entry.id
                                },
                            )
                        }
                    }
                    Destination.entries.filter { it.category != null }.forEach { destination ->
                        composable(destination.route) {
                            ContentOrStatus(state.content, controller::retry) { data ->
                                val category = requireNotNull(destination.category)
                                CategoryScreen(
                                    type = category,
                                    data = data,
                                    utilization = utilization,
                                    onOpen = ::open,
                                    onToggle = controller::toggle,
                                    onEditInvoices = { invoiceCardId = it.id },
                                    onAdd = { showAdd(category) },
                                )
                            }
                        }
                    }
                    composable(TIMELINE) {
                        ContentOrStatus(state.content, controller::retry) { data ->
                            val debtFree = remember(data.portfolio, data.today) {
                                controller.payoff.portfolio(data.portfolio, data.today)?.let {
                                    if (it.months == 0) "Sem dívidas" else durationLabel(it.months)
                                } ?: "Sem estimativa"
                            }
                            TimelineScreen(
                                data = data,
                                debtFree = debtFree,
                                onOpen = ::open,
                                onPlan = { nav.navigate(PAYOFF) },
                                onPay = { source ->
                                    if (!isCardManagementBlocked(source)) paymentKey = keyString(source)
                                },
                                monthProgress = { portfolio, month -> controller.monthProgress(portfolio, month) },
                                upcomingBetween = { portfolio, from, to, includeOverdue ->
                                    controller.upcomingBetween(portfolio, from, to, includeOverdue)
                                },
                            )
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
                                        onEditBank = {
                                            requestBankChange(source)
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
                PistacheDialog(
                    onDismissRequest = { paymentKey = null },
                    title = "Registrar pagamento?",
                    icon = ClearlyIcon.WALLET,
                    content = {
                        Text(
                            "Registrar ${money(sourceToPay.amountDue)} como pago para ${sourceToPay.name}.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.onSurfaceVariant,
                        )
                    },
                    actions = {
                        PistachePrimaryButton(
                            text = "Registrar pagamento",
                            onClick = { controller.pay(sourceToPay); paymentKey = null },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.saving,
                        )
                        PistacheTextButton(
                            text = "Cancelar",
                            onClick = { paymentKey = null },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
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
                    PistacheDialog(
                        onDismissRequest = { if (!state.saving) closeDeleteDialog() },
                        title = "Excluir empréstimo?",
                        icon = ClearlyIcon.HAND_COIN,
                        dismissEnabled = !state.saving,
                        content = {
                            Text(
                                "Excluir ${loan.displayName}?",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.onSurface,
                            )
                            Text(
                                if (paymentCount == 1) "Há 1 pagamento vinculado a este empréstimo."
                                else "Há $paymentCount pagamentos vinculados a este empréstimo.",
                                color = palette.onSurfaceVariant,
                            )
                            Text(
                                "Esta ação é irreversível e também excluirá os pagamentos vinculados e os lembretes deste empréstimo.",
                                color = palette.onSurfaceVariant,
                            )
                            state.actionMessage?.let { Text(it, color = palette.danger) }
                        },
                        actions = {
                            PistacheDangerButton(
                                text = if (state.saving) "Excluindo…" else "Excluir empréstimo",
                                onClick = {
                                    if (!state.saving) {
                                        controller.deleteLoan(loan, paymentCount) {
                                            deleteLoanRequest = null
                                            nav.popBackStack()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.saving,
                                filled = true,
                            )
                            PistacheTextButton(
                                text = "Cancelar",
                                onClick = closeDeleteDialog,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.saving,
                            )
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
                PistacheDialog(
                    onDismissRequest = { if (!state.saving) close() },
                    title = "Excluir pagamento?",
                    icon = ClearlyIcon.CALENDAR_MONTH,
                    dismissEnabled = !state.saving,
                    content = {
                        Text(
                            "${money(paymentToRemove.amount)} pagos em ${paymentToRemove.date.fullLabel()}.",
                            color = palette.onSurface,
                        )
                        if (reopen) {
                            Text(
                                "O vencimento de ${paymentToRemove.dueDate.fullLabel()} voltará a ficar em aberto.",
                                color = palette.onSurfaceVariant,
                            )
                        }
                        state.actionMessage?.let { Text(it, color = palette.danger) }
                    },
                    actions = {
                        PistacheDangerButton(
                            text = "Excluir",
                            onClick = {
                                controller.removeRecurringPayment(paymentToRemove, reopen) { paymentToRemoveId = null }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.saving,
                            filled = true,
                        )
                        PistacheTextButton(
                            text = "Cancelar",
                            onClick = close,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.saving,
                        )
                    },
                )
            }
        }
        if (addAccountDialog) {
            AddAccountDialog(
                accounts = ready?.portfolio?.accounts.orEmpty(),
                saving = state.saving,
                error = state.actionMessage,
                onDismiss = {
                    if (!state.saving) {
                        addAccountDialog = false
                        controller.dismissMessage()
                    }
                },
                onSave = { account: LedgerAccount ->
                    controller.addAccount(account) { addAccountDialog = false }
                },
            )
        }
        if (ledgerDialogVisible) {
            val original = if (ledgerEditingId == null) null else ledgerEditingEntry
            if (ledgerEditingId == null || original != null) {
                key(ledgerEditingId ?: "new-${transactionsAccount.orEmpty()}") {
                    LedgerEntryDialog(
                        original = original,
                        cards = ready?.portfolio?.cards.orEmpty(),
                        today = ready?.today ?: LocalDate.now(),
                        saving = state.saving,
                        onSave = { entry: LedgerEntry ->
                            controller.saveEntry(original, entry) {
                                ledgerDialogVisible = false
                                ledgerEditingId = null
                            }
                        },
                        onDismiss = {
                            if (!state.saving) {
                                ledgerDialogVisible = false
                                ledgerEditingId = null
                                controller.dismissMessage()
                            }
                        },
                        error = state.actionMessage,
                        accounts = ready?.portfolio?.accounts.orEmpty(),
                        selectedAccount = if (original == null) transactionsAccount else null,
                    )
                }
            }
        }
        if (entryToDelete != null) {
            val entry = entryToDelete
            val closeDeleteDialog = {
                deleteEntryId = null
                controller.dismissMessage()
            }
            key(entry.id) {
                PistacheDialog(
                    onDismissRequest = { if (!state.saving) closeDeleteDialog() },
                    title = "Excluir transação?",
                    icon = ClearlyIcon.WALLET,
                    dismissEnabled = !state.saving,
                    content = {
                        Text(
                            "Excluir “${entry.description}”?",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onSurface,
                        )
                        Text(
                            "${money(entry.amount)} em ${entry.date.fullLabel()} · ${entry.account}",
                            color = palette.onSurfaceVariant,
                        )
                        Text(
                            "Esta ação é irreversível e também remove a transação do saldo da conta.",
                            color = palette.onSurfaceVariant,
                        )
                        state.actionMessage?.let { Text(it, color = palette.danger) }
                    },
                    actions = {
                        PistacheDangerButton(
                            text = if (state.saving) "Excluindo…" else "Excluir transação",
                            onClick = {
                                if (!state.saving) {
                                    controller.deleteEntry(entry) { deleteEntryId = null }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.saving,
                            filled = true,
                        )
                        PistacheTextButton(
                            text = "Cancelar",
                            onClick = closeDeleteDialog,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.saving,
                        )
                    },
                )
            }
        }
        if (themeDialog) ThemeDialog(
            selected = state.theme,
            onSelect = controller::changeTheme,
            onReminders = {
                controller.dismissMessage()
                themeDialog = false
                remindersVisible = true
            },
            onStorage = {
                controller.dismissMessage()
                themeDialog = false
                databaseDialog = true
            },
            onClose = { themeDialog = false },
        )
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
private fun LoansActionFooter(
    onPlan: () -> Unit,
    onAdd: () -> Unit,
) {
    val palette = pistachePalette()
    Row(
        Modifier.fillMaxWidth().background(palette.background)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LoansPlanButton(onClick = onPlan, modifier = Modifier.weight(1f))
        AddFloatingButton(onClick = onAdd)
    }
}

@Composable
private fun RecurringActionFooter(
    pausedCount: Int,
    pausedExpanded: Boolean,
    onTogglePaused: () -> Unit,
    onAdd: () -> Unit,
) {
    val palette = pistachePalette()
    Row(
        Modifier.fillMaxWidth().background(palette.background)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RecurringPausedButton(
            count = pausedCount,
            expanded = pausedExpanded,
            onClick = onTogglePaused,
            modifier = Modifier.weight(1f),
        )
        AddFloatingButton(onClick = onAdd)
    }
}

@Composable
private fun RecurringPausedButton(
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = pistachePalette()
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.mintPanel,
            contentColor = palette.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        PauseGlyph(tint = palette.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "Pausadas ($count)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(6.dp))
        ChevronRight(
            tint = palette.accent,
            modifier = Modifier.rotate(if (expanded) 90f else -90f),
        )
    }
}

@Composable
private fun AddFloatingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transactionsStyle: Boolean = false,
) {
    val palette = pistachePalette()
    val containerColor = if (transactionsStyle) ClearlyColors.Pistachio else palette.coral
    val contentColor = if (transactionsStyle) ClearlyColors.PistachioInk else Color.White
    val shape = if (transactionsStyle) CircleShape else RoundedCornerShape(18.dp)
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.size(56.dp),
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = 3.dp,
            pressedElevation = 5.dp,
            focusedElevation = 3.dp,
            hoveredElevation = 3.dp,
        ),
    ) {
        Symbol(ClearlyIcon.ADD, "Adicionar", tint = contentColor)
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
    val palette = pistachePalette()
    PistacheDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = "Informar valor da conta",
        icon = ClearlyIcon.AUTORENEW,
        dismissEnabled = !saving,
        content = {
            Text(
                "${expense.name} · Vencimento em ${expense.dueDate.fullLabel()}",
                color = palette.onSurfaceVariant,
            )
            FormTextField(
                value = input,
                onValueChange = { input = it.take(80) },
                enabled = !saving,
                label = "Valor real (R$)",
                error = if (invalid) "Informe um valor igual ou maior que zero." else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        actions = {
            PistachePrimaryButton(
                text = "Salvar",
                onClick = {
                    submitted = true
                    amount?.let(onSave)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
            PistacheTextButton(
                text = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving,
            )
        },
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
private fun PistacheTopBar(title: String, onCalendar: () -> Unit, onSettings: () -> Unit) {
    val palette = pistachePalette()
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = palette.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HeaderCircleButton(ClearlyIcon.CALENDAR_MONTH, "Calendário de pagamentos", onCalendar)
        HeaderCircleButton(ClearlyIcon.SETTINGS, "Configurações", onSettings)
    }
}

@Composable
private fun SecondaryTopBar(
    title: String,
    onBack: () -> Unit,
    backIcon: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = pistachePalette()
    Row(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(palette.mintSoft)
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            backIcon()
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 23.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = palette.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

@Composable
private fun LoanDetailActionsMenu(
    enabled: Boolean,
    onRename: () -> Unit,
    onChangeBank: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = pistachePalette()
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(palette.mintSoft)
                .clickable(enabled = enabled, role = Role.Button) { expanded = true }
                .semantics { contentDescription = "Ações do empréstimo" },
            contentAlignment = Alignment.Center,
        ) {
            HorizontalEllipsisGlyph(
                tint = if (enabled) palette.accent else palette.onSurfaceVariant,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        "Renomear empréstimo",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.onSurface,
                    )
                },
                onClick = {
                    expanded = false
                    onRename()
                },
                enabled = enabled,
            )
            DropdownMenuItem(
                text = {
                    Text(
                        "Alterar banco",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.onSurface,
                    )
                },
                onClick = {
                    expanded = false
                    onChangeBank()
                },
                enabled = enabled,
            )
            DropdownMenuItem(
                text = {
                    Text(
                        "Excluir empréstimo",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.danger,
                    )
                },
                onClick = {
                    expanded = false
                    onDelete()
                },
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun HeaderCircleButton(icon: ClearlyIcon, description: String, onClick: () -> Unit) {
    val palette = pistachePalette()
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(palette.mintSoft)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, description, tint = palette.accent)
    }
}

@Composable
private fun ThemeDialog(
    selected: ClearlyThemeMode,
    onSelect: (ClearlyThemeMode) -> Unit,
    onReminders: () -> Unit,
    onStorage: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = pistachePalette()
    PistacheDialog(
        onDismissRequest = onClose,
        title = "Configurações",
        icon = ClearlyIcon.SETTINGS,
        content = {
            Text(
                "Aparência",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.onSurfaceVariant,
            )
            Surface(
                shape = PistachePanelShape,
                color = palette.mintSoft,
                contentColor = palette.onSurface,
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                    ClearlyThemeMode.entries.forEachIndexed { index, mode ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                color = palette.onSurface.copy(alpha = 0.08f),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .selectable(
                                    selected = selected == mode,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(mode) },
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(
                                selected = selected == mode,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = palette.primary,
                                    unselectedColor = palette.outline,
                                ),
                            )
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.onSurface,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }
            PistacheOptionRow(
                icon = ClearlyIcon.NOTIFICATIONS,
                title = "Notificações e lembretes",
                onClick = onReminders,
            )
            PistacheOptionRow(
                icon = ClearlyIcon.WALLET,
                title = "Dados e backup",
                onClick = onStorage,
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
