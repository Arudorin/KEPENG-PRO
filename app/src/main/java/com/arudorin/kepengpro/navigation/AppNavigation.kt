package com.arudorin.kepengpro.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arudorin.kepengpro.MainViewModel
import com.arudorin.kepengpro.core.database.TransactionEntity
import com.arudorin.kepengpro.core.database.Budget
import com.arudorin.kepengpro.feature.account.AccountListScreen
import com.arudorin.kepengpro.feature.auth.AuthScreen
import com.arudorin.kepengpro.feature.budget.BudgetScreen
import com.arudorin.kepengpro.feature.budget.BudgetSection
import com.arudorin.kepengpro.feature.budget.BudgetViewModel
import com.arudorin.kepengpro.feature.home.HomeScreen
import com.arudorin.kepengpro.feature.onboarding.OnboardingScreen
import com.arudorin.kepengpro.feature.report.ReportScreen
import com.arudorin.kepengpro.feature.settings.PinLockScreen
import com.arudorin.kepengpro.feature.settings.SettingsScreen
import com.arudorin.kepengpro.feature.transaction.TransactionFormScreen
import com.arudorin.kepengpro.feature.transaction.TransactionListScreen
import androidx.compose.ui.graphics.Color
import com.arudorin.kepengpro.ui.theme.AmbientBackground
import com.arudorin.kepengpro.ui.theme.BackgroundRoot
import com.arudorin.kepengpro.ui.theme.NeonCrimson
import com.arudorin.kepengpro.ui.theme.PlusJakartaSans
import com.arudorin.kepengpro.ui.theme.PrimaryAccent
import com.arudorin.kepengpro.ui.theme.PrimaryAccentHover
import com.arudorin.kepengpro.ui.theme.SecondaryAccent
import com.arudorin.kepengpro.ui.theme.SurfaceElevated
import com.arudorin.kepengpro.ui.theme.SurfaceBase
import com.arudorin.kepengpro.ui.theme.TextPrimary
import com.arudorin.kepengpro.ui.theme.TextTertiary
import com.arudorin.kepengpro.ui.theme.NavGlassBottom
import com.arudorin.kepengpro.ui.theme.NavGlassTop
import kotlinx.coroutines.launch

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Beranda", Icons.Default.Home),
    TRANSACTIONS("Transaksi", Icons.Default.Receipt),
    BUDGET("Anggaran & Kewajiban", Icons.Default.CreditCard),
    REPORTS("Laporan", Icons.Default.Assessment)
}

@Composable
fun MainApp(viewModel: MainViewModel) {
    val isOnboardingDone by viewModel.isOnboardingDone.collectAsStateWithLifecycle()
    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsStateWithLifecycle()
    val appPin by viewModel.appPin.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()

    // Read once, early: every overlay branch below paints its own background.
    val isBackgroundAnimated by viewModel.isBackgroundAnimated.collectAsStateWithLifecycle()

    // Hoisted above the overlay branches so the visible tab survives the add/edit form.
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingUndo by remember { mutableStateOf<TransactionEntity?>(null) }

    // Undo lives here, not in the list screen: a delete confirmed from the edit form
    // must still be undoable after the form closes on whichever tab is showing.
    LaunchedEffect(pendingUndo) {
        val deleted = pendingUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Transaksi dihapus",
            actionLabel = "Urungkan",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.restoreTransaction(deleted)
        }
        pendingUndo = null
    }

    // Overlay screen states
    var isSettingsOpen by remember { mutableStateOf(false) }
    var isAccountsOpen by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<TransactionEntity?>(null) }
    var isAddingTransaction by remember { mutableStateOf(false) }

    // If lock is enabled and not unlocked yet
    val pin = appPin
    if (isAppLockEnabled && !isUnlocked && !pin.isNullOrBlank()) {
        AmbientBackground(animated = isBackgroundAnimated) {
            PinLockScreen(
                correctPin = pin!!,
                onUnlocked = { viewModel.unlockApp() }
            )
        }
        return
    }

    // Step 1: sign-in (skippable). Step 2: setup awal. Both are one-time.
    val isAuthResolved by viewModel.isAuthResolved.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    if (!isAuthResolved || syncStatus.hasPendingConflict) {
        AmbientBackground(animated = isBackgroundAnimated) {
            AuthScreen(
                status = syncStatus,
                onGoogleSignIn = { token -> viewModel.signInWithGoogle(token) },
                onConflictChoice = { choice -> viewModel.resolveSyncConflict(choice) },
                onSkip = { viewModel.skipAuth() },
                onSignOut = { viewModel.signOut() },
                onRetry = { viewModel.retrySync() }
            )
        }
        return
    }

    // If onboarding not completed yet
    if (!isOnboardingDone) {
        AmbientBackground(animated = isBackgroundAnimated) {
            OnboardingScreen(
                onComplete = { startDay, accountName, initialBalance ->
                    viewModel.completeOnboarding(startDay, accountName, initialBalance)
                }
            )
        }
        return
    }

    // If Transaction Form is open (Add or Edit)
    if (isAddingTransaction || transactionToEdit != null) {
        BackHandler {
            isAddingTransaction = false
            transactionToEdit = null
        }
        val activeAccounts by viewModel.activeAccounts.collectAsStateWithLifecycle()
        val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
        val lastUsedAcc by viewModel.lastUsedAccountId.collectAsStateWithLifecycle()
        val lastUsedCat by viewModel.lastUsedCategoryId.collectAsStateWithLifecycle()

        AmbientBackground(animated = isBackgroundAnimated) {
        TransactionFormScreen(
            accounts = activeAccounts,
            categories = allCategories,
            lastUsedAccountId = lastUsedAcc,
            lastUsedCategoryId = lastUsedCat,
            initialTransaction = transactionToEdit,
            onSave = { entity, addAnother ->
                if (transactionToEdit != null) {
                    viewModel.updateTransaction(entity)
                    transactionToEdit = null
                } else {
                    viewModel.addTransaction(entity, addAnother)
                    if (!addAnother) {
                        isAddingTransaction = false
                    }
                }
            },
            onDelete = transactionToEdit?.let { tx ->
                {
                    viewModel.deleteTransaction(tx)
                    pendingUndo = tx
                    transactionToEdit = null
                }
            },
            onBack = {
                isAddingTransaction = false
                transactionToEdit = null
            }
        )
        }
        return
    }

    // If Account Management Screen is open (accessible from Settings)
    if (isAccountsOpen) {
        val allAccounts by viewModel.allAccounts.collectAsStateWithLifecycle()

        BackHandler { isAccountsOpen = false }

        AmbientBackground(animated = isBackgroundAnimated) {
        AccountListScreen(
            accounts = allAccounts,
            onAddAccount = { acc -> viewModel.addAccount(acc) },
            onUpdateAccount = { acc -> viewModel.updateAccount(acc) },
            onArchiveAccount = { accId -> viewModel.archiveAccount(accId) },
            onUnarchiveAccount = { accId -> viewModel.unarchiveAccount(accId) },
            onDeleteAccountPermanently = { accId -> viewModel.deleteAccountPermanently(accId) },
            onReconcile = { accId, actual -> viewModel.reconcileAccount(accId, actual) }
        )
        }
        return
    }

    // If Settings Screen is open (accessible from Home top right)
    if (isSettingsOpen) {
        val startDay by viewModel.startDay.collectAsStateWithLifecycle()
        val isBalanceHidden by viewModel.isBalanceHidden.collectAsStateWithLifecycle()

        BackHandler { isSettingsOpen = false }

        AmbientBackground(animated = isBackgroundAnimated) {
        SettingsScreen(
            startDay = startDay,
            onStartDayChange = { day -> viewModel.setStartDay(day) },
            isBalanceHidden = isBalanceHidden,
            onToggleBalanceHidden = { viewModel.toggleBalanceHidden() },
            isBackgroundAnimated = isBackgroundAnimated,
            onToggleBackgroundAnimated = { viewModel.setBackgroundAnimated(it) },
            isAppLockEnabled = isAppLockEnabled,
            onSetAppPin = { pin -> viewModel.setAppPin(pin) },
            onExportJson = { viewModel.exportJson() },
            onImportJson = { json -> viewModel.importJson(json) },
            onExportCsv = { viewModel.exportCsv() },
            onWriteTextToUri = { uri, content -> viewModel.writeTextToUri(uri, content) },
            onReadTextFromUri = { uri -> viewModel.readTextFromUri(uri) },
            onDeleteSampleData = { viewModel.deleteSampleData() },
            onSeedSampleData = { viewModel.seedSampleData() },
            onNavigateAccounts = { isAccountsOpen = true },
            onNavigateBack = { isSettingsOpen = false },
            syncStatus = syncStatus,
            onSyncNow = { viewModel.syncNow() },
            onRestoreFromCloud = { viewModel.restoreFromCloud() },
            onSignInRequest = {
                viewModel.launchGoogleSignIn()
            },
            onSignOut = { viewModel.signOut() }
        )
        }
        return
    }

    // Handle back button when on sub-tabs
    BackHandler(enabled = pagerState.currentPage != 0) {
        coroutineScope.launch {
            pagerState.animateScrollToPage(0)
        }
    }

    val totalBalance by viewModel.totalBalance.collectAsStateWithLifecycle()
    val isBalanceHidden by viewModel.isBalanceHidden.collectAsStateWithLifecycle()
    val periodSummary by viewModel.periodSummary.collectAsStateWithLifecycle()
    val currentPeriod by viewModel.currentPeriod.collectAsStateWithLifecycle()
    val recentTransactions by viewModel.recentTransactions.collectAsStateWithLifecycle()
    val periodTransactions by viewModel.periodTransactions.collectAsStateWithLifecycle()
    val activeAccounts by viewModel.activeAccounts.collectAsStateWithLifecycle()
    val allAccounts by viewModel.allAccounts.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val categorySpends by viewModel.categorySpends.collectAsStateWithLifecycle()
    val periodBudgets by viewModel.periodBudgets.collectAsStateWithLifecycle()
    val totalBudget by viewModel.totalBudget.collectAsStateWithLifecycle()

    // Section internal tab gabungan, di-hoist agar tautan dari Beranda bisa langsung
    // membuka mode kewajiban.
    var budgetSection by remember { mutableStateOf(BudgetSection.BUDGET) }

    // ViewModel tab gabungan "Anggaran & Kewajiban": satu-satunya pintu operasi
    // hutang/piutang/cicilan (data tetap di Room).
    val budgetViewModel: BudgetViewModel = viewModel()
    val allDebts by budgetViewModel.allDebts.collectAsStateWithLifecycle()

    AmbientBackground(animated = isBackgroundAnimated) {
    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceElevated,
                    contentColor = TextPrimary,
                    actionColor = NeonCrimson,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        bottomBar = {
            AuroraGlassNavBar(
                tabs = MainTab.values().toList(),
                selectedIndex = pagerState.currentPage,
                onSelect = { index ->
                    coroutineScope.launch { pagerState.animateScrollToPage(index) }
                }
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> {
                    HomeScreen(
                        totalBalance = totalBalance,
                        isBalanceHidden = isBalanceHidden,
                        onToggleBalanceHidden = { viewModel.toggleBalanceHidden() },
                        periodSummary = periodSummary,
                        currentPeriod = currentPeriod,
                        debts = allDebts,
                        recentTransactions = recentTransactions,
                        accounts = activeAccounts,
                        categories = allCategories,
                        onAddTransaction = { isAddingTransaction = true },
                        onNavigateTransactions = {
                            coroutineScope.launch { pagerState.animateScrollToPage(1) }
                        },
                        onNavigateDebts = {
                            budgetSection = BudgetSection.DEBT
                            coroutineScope.launch { pagerState.animateScrollToPage(2) }
                        },
                        onNavigateSettings = { isSettingsOpen = true },
                        onEditTransaction = { tx -> transactionToEdit = tx },
                        totalBudget = totalBudget
                    )
                }

                1 -> {
                    TransactionListScreen(
                        transactions = periodTransactions,
                        accounts = allAccounts,
                        categories = allCategories,
                        currentPeriod = currentPeriod,
                        onAddTransaction = { isAddingTransaction = true },
                        onEditTransaction = { tx -> transactionToEdit = tx },
                    )
                }

                2 -> {
                    // Tab 3: "Anggaran & Kewajiban" — anggaran + hutang/piutang/cicilan dalam satu layar.
                    BudgetScreen(
                        currentPeriod = currentPeriod,
                        budgets = periodBudgets,
                        totalBudget = totalBudget,
                        totalSpent = periodSummary.totalExpense,
                        categorySpends = categorySpends,
                        categories = allCategories,
                        debts = allDebts,
                        accounts = activeAccounts,
                        selectedSection = budgetSection,
                        onSectionSelected = { budgetSection = it },
                        onUpsertBudget = { budget -> viewModel.upsertBudget(budget) },
                        onDeleteBudget = { id -> viewModel.deleteBudget(id) },
                        onCopyFromPrevious = { viewModel.copyBudgetsFromPreviousPeriod() },
                        onAddDebt = { debt -> budgetViewModel.insertDebt(debt) },
                        onDeleteDebt = { id -> budgetViewModel.deleteDebt(id) },
                        onRecordPayment = { debt, amount, accId, note ->
                            budgetViewModel.recordDebtPayment(debt, amount, accId, note)
                        }
                    )
                }

                3 -> {
                    ReportScreen(
                        currentPeriod = currentPeriod,
                        periodSummary = periodSummary,
                        categorySpends = categorySpends,
                        categories = allCategories,
                        allPeriodTransactions = periodTransactions,
                        accounts = activeAccounts,
                        totalBalance = totalBalance,
                        onPreviousPeriod = { viewModel.previousPeriod() },
                        onNextPeriod = { viewModel.nextPeriod() },
                        onCategoryDrillDown = {
                            coroutineScope.launch { pagerState.animateScrollToPage(1) }
                        }
                    )
                }
            }
        }
    }
    }
}

/**
 * Floating glass navigation pill. Mirrors the mockup: translucent track, glowing
 * 3dp gradient marker above the active item, indigo-tinted label and icon.
 */
@Composable
private fun AuroraGlassNavBar(
    tabs: List<MainTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(NavGlassTop, NavGlassBottom)
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = index == selectedIndex
                val tint = if (isSelected) PrimaryAccentHover else TextTertiary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 6.dp)
                        .testTag("nav_item_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // Active marker sits inside the item so it tracks the selection.
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(0.dp, 0.dp, 4.dp, 4.dp))
                            .background(
                                if (isSelected) Brush.horizontalGradient(listOf(PrimaryAccent, SecondaryAccent))
                                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            )
                    )
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = tab.label,
                        fontFamily = PlusJakartaSans,
                        fontSize = if (tab == MainTab.BUDGET) 9.sp else 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        color = tint
                    )
                }
            }
        }
    }
}
