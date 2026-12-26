package com.simpleopen.finance.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.simpleopen.finance.R
import com.simpleopen.finance.domain.model.TransactionDetail
import com.simpleopen.finance.ui.FinanceUiState
import com.simpleopen.finance.ui.FinanceViewModel
import com.simpleopen.finance.ui.overview.OverviewScreen
import com.simpleopen.finance.ui.planning.CategoriesManagerSheet
import com.simpleopen.finance.ui.planning.PlanningScreen
import com.simpleopen.finance.ui.planning.PlanningTab
import com.simpleopen.finance.ui.settings.SettingsScreen
import com.simpleopen.finance.ui.transactions.RecurringRulesSheet
import com.simpleopen.finance.ui.transactions.TransactionEditorSheet
import com.simpleopen.finance.ui.transactions.TransactionsScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object OverviewRoute

@Serializable
data object TransactionsRoute

@Serializable
data object PlanningRoute

@Serializable
data object SettingsRoute

private data class TopDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

@Composable
fun SimpleFinanceNavHost(
    uiState: FinanceUiState,
    viewModel: FinanceViewModel,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionDetail?>(null) }
    var showRecurringSheet by remember { mutableStateOf(false) }
    var showCategoriesSheet by remember { mutableStateOf(false) }
    var selectedPlanningTab by remember { mutableStateOf(PlanningTab.ACCOUNTS) }

    val destinations = remember {
        listOf(
            TopDestination(
                route = OverviewRoute,
                labelRes = R.string.nav_overview,
                selectedIcon = Icons.Rounded.PieChart,
                unselectedIcon = Icons.Outlined.PieChart,
                tag = "nav_overview",
            ),
            TopDestination(
                route = TransactionsRoute,
                labelRes = R.string.nav_transactions,
                selectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
                unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
                tag = "nav_transactions",
            ),
            TopDestination(
                route = PlanningRoute,
                labelRes = R.string.nav_planning,
                selectedIcon = Icons.Rounded.AccountBalanceWallet,
                unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                tag = "nav_planning",
            ),
            TopDestination(
                route = SettingsRoute,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                tag = "nav_settings",
            ),
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showFab = currentDestination?.hasRoute<OverviewRoute>() == true ||
        currentDestination?.hasRoute<TransactionsRoute>() == true

    fun navigateTop(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (showFab) {
                    FloatingActionButton(
                        onClick = {
                            editingTransaction = null
                            showTransactionSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_transaction_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.transactions_add_title),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        destinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = OverviewRoute,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<OverviewRoute> {
                        OverviewScreen(
                            uiState = uiState,
                            onSpaceFilterChange = viewModel::setSpaceFilter,
                            onPreviousMonth = viewModel::previousMonth,
                            onNextMonth = viewModel::nextMonth,
                            onOpenTransaction = { tx ->
                                editingTransaction = tx
                                showTransactionSheet = true
                            },
                            onSeeAllTransactions = { navigateTop(TransactionsRoute) },
                            onSeeGoals = {
                                selectedPlanningTab = PlanningTab.GOALS
                                navigateTop(PlanningRoute)
                            },
                            onReviewRecurring = { showRecurringSheet = true },
                        )
                    }

                    composable<TransactionsRoute> {
                        TransactionsScreen(
                            uiState = uiState,
                            onSpaceFilterChange = viewModel::setSpaceFilter,
                            onPreviousMonth = viewModel::previousMonth,
                            onNextMonth = viewModel::nextMonth,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onTypeFilterChange = viewModel::setTypeFilter,
                            onOpenTransaction = { tx ->
                                editingTransaction = tx
                                showTransactionSheet = true
                            },
                            onOpenRecurring = { showRecurringSheet = true },
                        )
                    }

                    composable<PlanningRoute> {
                        PlanningScreen(
                            uiState = uiState,
                            selectedTab = selectedPlanningTab,
                            onSelectTab = { selectedPlanningTab = it },
                            onSpaceFilterChange = viewModel::setSpaceFilter,
                            onPreviousMonth = viewModel::previousMonth,
                            onNextMonth = viewModel::nextMonth,
                            onSaveAccount = viewModel::saveAccount,
                            onDeleteAccount = viewModel::deleteAccount,
                            onUpsertBudget = viewModel::upsertBudget,
                            onDeleteBudget = viewModel::deleteBudget,
                            onSaveGoal = viewModel::saveGoal,
                            onDeleteGoal = viewModel::deleteGoal,
                            onContributeToGoal = viewModel::contributeToGoal,
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            uiState = uiState,
                            onThemeModeChange = viewModel::setThemeMode,
                            onDynamicColorChange = viewModel::setDynamicColor,
                            onLanguageChange = viewModel::setLanguage,
                            onCurrencyChange = viewModel::setCurrencyCode,
                            onSaveExchangeRate = viewModel::saveExchangeRate,
                            onDeleteExchangeRate = viewModel::deleteExchangeRate,
                            onOpenCategories = { showCategoriesSheet = true },
                            onOpenRecurring = { showRecurringSheet = true },
                            onEnableAppLock = viewModel::enableAppLock,
                            onVerifyAndDisableAppLock = viewModel::verifyAndDisableAppLock,
                            onBiometricChange = viewModel::setBiometricEnabled,
                            onLockTimeoutChange = viewModel::setLockTimeout,
                            onHideInRecentsChange = viewModel::setHideInRecents,
                            onExportEncryptedVault = viewModel::buildEncryptedVault,
                            onRestoreEncryptedVault = viewModel::restoreEncryptedVault,
                            onExportCsv = viewModel::buildCsvExport,
                            onImportCsv = viewModel::importCsvContent,
                            onShowSnackbar = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showTransactionSheet) {
        TransactionEditorSheet(
            editing = editingTransaction,
            defaultSpaceFilter = uiState.spaceFilter,
            mainCurrencyCode = uiState.preferences.currencyCode,
            accounts = uiState.accounts,
            categories = uiState.categories,
            savedRates = uiState.exchangeRates,
            onDismiss = { showTransactionSheet = false },
            onSave = { entity, saveRate ->
                viewModel.saveTransaction(entity, saveRate)
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.transactions_saved))
                }
            },
            onDelete = { detail ->
                viewModel.deleteTransaction(detail)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.transactions_deleted),
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeleteTransaction()
                    }
                }
            },
        )
    }

    if (showRecurringSheet) {
        RecurringRulesSheet(
            rules = uiState.recurringRules,
            accounts = uiState.accounts,
            categories = uiState.categories,
            currencyCode = uiState.preferences.currencyCode,
            onDismiss = { showRecurringSheet = false },
            onSaveRule = viewModel::saveRecurringRule,
            onDeleteRule = viewModel::deleteRecurringRule,
            onPostNow = { rule ->
                viewModel.postRecurringRuleNow(rule)
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.recurring_posted_snackbar))
                }
            },
            onSkip = viewModel::skipRecurringRule,
        )
    }

    if (showCategoriesSheet) {
        CategoriesManagerSheet(
            categories = uiState.categories,
            onDismiss = { showCategoriesSheet = false },
            onSaveCategory = viewModel::saveCategory,
            onDeleteCategory = viewModel::deleteCategory,
        )
    }
}
