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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.clearly.domain.CreditCard
import com.clearly.domain.FinancialSource
import com.clearly.domain.RecurringAmountMode
import com.clearly.domain.RecurringExpense
import com.clearly.domain.SourceKey
import com.clearly.domain.SourceType
import com.clearly.domain.canRecordPayment
import com.clearly.domain.canReopenAfterRemoving
import com.clearly.ui.ClearlyViewModel
import com.clearly.ui.PortfolioContent
import com.clearly.ui.components.BottomNavBar
import com.clearly.ui.components.BrazilianLocale
import com.clearly.ui.components.Destination
import com.clearly.ui.components.Symbol
import com.clearly.ui.components.durationLabel
import com.clearly.ui.components.fullLabel
import com.clearly.ui.components.money
import com.clearly.ui.components.parseBrlCents
import com.clearly.ui.screens.AddItemSheet
import com.clearly.ui.screens.CategoryScreen
import com.clearly.ui.screens.ContentMessage
import com.clearly.ui.screens.DatabaseStorageDialog
import com.clearly.ui.screens.DetailScreen
import com.clearly.ui.screens.LoadingScreen
import com.clearly.ui.screens.OverviewScreen
import com.clearly.ui.screens.PayoffPlanScreen
import com.clearly.ui.screens.ScreenColumn
import com.clearly.ui.screens.TimelineScreen
import com.clearly.ui.theme.ClearlyTheme
import com.clearly.ui.theme.ClearlyThemeMode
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
        setContent { ClearlyApp(hiltViewModel()) }
    }
}

private const val TIMELINE = "timeline"
private const val PAYOFF = "payoff"
private const val DETAILS = "detail/{type}/{id}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClearlyApp(model: ClearlyViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Destination.HOME.route
    val selected = Destination.entries.find { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    var addType by rememberSaveable { mutableStateOf<SourceType?>(null) }
    var themeDialog by rememberSaveable { mutableStateOf(false) }
    var databaseDialog by rememberSaveable { mutableStateOf(false) }
    var remindersDialog by rememberSaveable { mutableStateOf(false) }
    var paymentKey by rememberSaveable { mutableStateOf<String?>(null) }
    var amountKey by rememberSaveable { mutableStateOf<String?>(null) }
    var editRecurringKey by rememberSaveable { mutableStateOf<String?>(null) }
    var paymentToRemoveId by rememberSaveable { mutableStateOf<Long?>(null) }
    val ready = state.content as? PortfolioContent.Ready
    val sourceToPay = ready?.portfolio?.sources?.find { keyString(it) == paymentKey }
    val expenseToConfirm = ready?.portfolio?.recurring?.find { keyString(it) == amountKey && it.active }
    val recurringToEdit = ready?.portfolio?.recurring?.find { keyString(it) == editRecurringKey }
    val paymentToRemove = ready?.portfolio?.payments?.find { it.id == paymentToRemoveId }
    val formType = if (recurringToEdit == null) addType else SourceType.RECURRING

    LifecycleResumeEffect(Unit) {
        model.resume()
        model.refreshReminders()
        onPauseOrDispose { }
    }
    LaunchedEffect(state.actionMessage, formType, paymentToRemove, databaseDialog) {
        val message = state.actionMessage ?: return@LaunchedEffect
        if (formType == null && paymentToRemove == null && !databaseDialog) {
            snackbar.showSnackbar(message)
            model.dismissMessage()
        }
    }

    fun open(source: FinancialSource) {
        nav.navigate("detail/${source.key.type.name}/${source.id}") { launchSingleTop = true }
    }
    fun showAdd(type: SourceType = SourceType.LOAN) {
        model.dismissMessage()
        addType = type
    }
    val utilization: (CreditCard) -> Double = { card -> model.utilization(card.balance, card.limit) }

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
                            IconButton({ nav.navigateUp() }) { Symbol(R.drawable.symbol_arrow_back, "Voltar") }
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
                        ContentOrStatus(state.content, model::retry) { data ->
                            val debtFree = remember(data.portfolio, data.today) {
                                model.payoff.portfolio(data.portfolio, data.today)?.let {
                                    if (it.months == 0) "Sem dívidas" else durationLabel(it.months)
                                } ?: "Sem estimativa"
                            }
                            OverviewScreen(
                                data, utilization, debtFree, ::open, model::toggle,
                                onTimeline = { nav.navigate(TIMELINE) },
                                onReminders = { remindersDialog = true },
                                onTheme = { themeDialog = true },
                                onPlan = { nav.navigate(PAYOFF) },
                                onAdd = { showAdd() },
                            )
                        }
                    }
                    Destination.entries.filter { it.category != null }.forEach { destination ->
                        composable(destination.route) {
                            ContentOrStatus(state.content, model::retry) { data ->
                                val category = requireNotNull(destination.category)
                                CategoryScreen(category, data, utilization, ::open, model::toggle) { showAdd(category) }
                            }
                        }
                    }
                    composable(TIMELINE) {
                        ContentOrStatus(state.content, model::retry) { data ->
                            TimelineScreen(data, ::open) { paymentKey = keyString(it) }
                        }
                    }
                    composable(PAYOFF) {
                        ContentOrStatus(state.content, model::retry) { data ->
                            val estimate = remember(data.portfolio, data.today) {
                                model.payoff.portfolio(data.portfolio, data.today)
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
                        ContentOrStatus(state.content, model::retry) { data ->
                            val args = requireNotNull(entry.arguments)
                            val type = SourceType.valueOf(requireNotNull(args.getString("type")))
                            val key = SourceKey(type, args.getLong("id"))
                            val source = data.portfolio.sources.find { it.key == key }
                            if (source == null) {
                                ScreenColumn { ContentMessage("Item indisponível", "Volte ao início para escolher outro item.") }
                            } else {
                                DetailScreen(source, data, utilization, model.payoff, state.saving,
                                    { paymentKey = keyString(source) },
                                    { model.mute(source, it) },
                                    { if (source is RecurringExpense) model.toggle(source, it) },
                                    { amountKey = keyString(source) },
                                    onEditRecurring = {
                                        model.dismissMessage()
                                        editRecurringKey = keyString(source)
                                    },
                                    onRemovePayment = { payment ->
                                        model.dismissMessage()
                                        paymentToRemoveId = payment.id
                                    },
                                )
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
                    model.dismissMessage()
                },
                onSave = { source ->
                    if (recurringToEdit != null && source is RecurringExpense) {
                        model.editRecurring(recurringToEdit, source) { editRecurringKey = null }
                    } else {
                        model.add(source) { addType = null }
                    }
                },
                recurringToEdit = recurringToEdit,
                lastPaidDueDate = lastPaidDueDate,
            )
        }
        if (sourceToPay != null && sourceToPay.canRecordPayment) {
            if (sourceToPay is RecurringExpense && sourceToPay.amountMode != RecurringAmountMode.FIXED) {
                key(paymentKey) {
                    RecurringAmountDialog(sourceToPay, isPayment = true, saving = state.saving,
                        onDismiss = { paymentKey = null },
                        onSave = { amount -> model.pay(sourceToPay, amount) { paymentKey = null } })
                }
            } else {
                AlertDialog(
                    onDismissRequest = { paymentKey = null },
                    title = { Text("Registrar pagamento?") },
                    text = { Text("Registrar ${money(sourceToPay.amountDue)} como pago para ${sourceToPay.name}.") },
                    confirmButton = {
                        TextButton({ model.pay(sourceToPay); paymentKey = null }, enabled = !state.saving) {
                            Text("Registrar pagamento")
                        }
                    },
                    dismissButton = { TextButton({ paymentKey = null }) { Text("Cancelar") } },
                )
            }
        }
        if (expenseToConfirm != null) {
            key(amountKey) {
                RecurringAmountDialog(expenseToConfirm, isPayment = false, saving = state.saving,
                    onDismiss = { amountKey = null },
                    onSave = { amount -> model.confirmAmount(expenseToConfirm, amount) { amountKey = null } })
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
                    model.dismissMessage()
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
                            model.removeRecurringPayment(paymentToRemove, reopen) { paymentToRemoveId = null }
                        }, enabled = !state.saving) { Text("Excluir") }
                    },
                    dismissButton = { TextButton(close, enabled = !state.saving) { Text("Cancelar") } },
                )
            }
        }
        if (themeDialog) ThemeDialog(state.theme, model::changeTheme, onStorage = {
            model.dismissMessage()
            themeDialog = false
            databaseDialog = true
        }) { themeDialog = false }
        if (databaseDialog) {
            val storage by model.storageState.collectAsStateWithLifecycle()
            DatabaseStorageDialog(
                storage, state.saving, state.actionMessage,
                onMirroring = model::setDatabaseMirroring,
                onExport = model::exportDatabase,
                onRestore = model::restoreDatabase,
                onRetry = model::retryDatabaseMirror,
                onClose = { databaseDialog = false; model.dismissMessage() },
            )
        }
        if (remindersDialog) ReminderDialog(model::refreshReminders) { remindersDialog = false }
    }
}

@Composable
private fun RecurringAmountDialog(
    expense: RecurringExpense,
    isPayment: Boolean,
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
        title = { Text(if (isPayment) "Registrar pagamento" else "Informar valor da conta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${expense.name} · Vencimento em ${expense.dueDate.fullLabel()}")
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(80) },
                    enabled = !saving,
                    label = { Text(if (isPayment) "Valor pago (R$)" else "Valor real (R$)") },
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
            }, enabled = !saving) { Text(if (isPayment) "Registrar" else "Salvar") }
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
