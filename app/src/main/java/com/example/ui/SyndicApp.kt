package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.cloud.CloudAuthHelper
import com.example.data.model.AttachmentEntity
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.SyncTransport
import com.example.data.model.UserRole
import com.example.data.repository.ExtraParticipantSummary
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.components.AccountingExportDialog
import com.example.ui.components.AddEditLedgerDialog
import com.example.ui.components.AddEditResidentDialog
import com.example.ui.components.AddExtraAssessmentDialog
import com.example.ui.components.AdminPinSetupDialog
import com.example.ui.components.AdminPinUnlockDialog
import com.example.ui.components.AttachmentPreviewDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EditPaymentDialog
import com.example.ui.components.ManageCategoriesDialog
import com.example.ui.components.RecordExtraContributionDialog
import com.example.ui.components.RecordExtraInvoiceDialog
import com.example.ui.components.RecordPaymentDialog
import com.example.ui.screens.AccountingScreen
import com.example.ui.screens.ArrearsScreen
import com.example.ui.screens.CaisseScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExtraExpensesScreen
import com.example.ui.screens.ResidentDetailScreen
import com.example.ui.screens.ResidentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SyncScreen
import com.example.ui.screens.TenantHistoryScreen
import com.example.data.local.SavedTitleHelper
import com.example.util.MonthUtils
import com.example.util.NotificationHelper

private object Routes {
    const val MAIN_TABS = "main_tabs"
    const val DASHBOARD = "dashboard"
    const val RESIDENTS = "residents"
    const val EXTRAS = "extras"
    const val CAISSE = "caisse"
    const val ACCOUNTING = "accounting"
    const val SYNC = "sync"
    const val ARREARS = "arrears"
    const val SETTINGS = "settings"
    const val TENANT_HISTORY = "tenant_history"
    const val RESIDENT_DETAIL = "resident_detail/{residentId}"
    fun residentDetail(id: String) = "resident_detail/$id"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    NavTab(Routes.DASHBOARD, "Tableau", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavTab(Routes.RESIDENTS, "Voisins", Icons.Rounded.Groups, Icons.Outlined.Groups),
    NavTab(Routes.EXTRAS, "Extras", Icons.Rounded.VolunteerActivism, Icons.Outlined.VolunteerActivism),
    NavTab(Routes.CAISSE, "Caisse", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
    NavTab(Routes.ACCOUNTING, "Compta", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavTab(Routes.SYNC, "Sync", Icons.Rounded.Sync, Icons.Outlined.Sync)
)

@Composable
fun SyndicApp(viewModel: SyndicViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.MAIN_TABS
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { primaryTabs.size })
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // États des modales
    var showAddEditResident by remember { mutableStateOf(false) }
    var editingResident by remember { mutableStateOf<ResidentEntity?>(null) }
    var paymentTarget by remember { mutableStateOf<Triple<ResidentEntity, String, Double>?>(null) }
    var editingPaymentTarget by remember { mutableStateOf<Pair<PaymentEntity, ResidentEntity>?>(null) }
    var showLedgerDialog by remember { mutableStateOf<Pair<LedgerType, LedgerEntryEntity?>?>(null) }
    var showAddExtraDialog by remember { mutableStateOf(false) }
    var editingExtra by remember { mutableStateOf<ExtraAssessmentEntity?>(null) }
    var extraContribTarget by remember { mutableStateOf<Triple<ExtraAssessmentEntity, ExtraParticipantSummary, ExtraContributionEntity?>?>(null) }
    var extraInvoiceTarget by remember { mutableStateOf<ExtraAssessmentEntity?>(null) }
    var deletingExtra by remember { mutableStateOf<ExtraAssessmentEntity?>(null) }
    var deletingResident by remember { mutableStateOf<ResidentEntity?>(null) }
    var deletingPayment by remember { mutableStateOf<PaymentEntity?>(null) }
    var deletingLedger by remember { mutableStateOf<LedgerEntryEntity?>(null) }
    var previewAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }
    var pendingRoleChange by remember { mutableStateOf<UserRole?>(null) }
    var showAdminPinSetup by remember { mutableStateOf(false) }
    var showAccountingExport by remember { mutableStateOf(false) }
    var showManageCategories by remember { mutableStateOf(false) }

    fun handleEditLedgerEntry(entry: LedgerEntryEntity) {
        val linkedId = entry.linkedPaymentSyncId
        if (!linkedId.isNullOrBlank()) {
            val matchedPayment = state.payments.firstOrNull { it.syncId == linkedId }
            val matchedResident = matchedPayment?.let { p -> state.residents.firstOrNull { it.syncId == p.residentSyncId } }
            if (matchedPayment != null && matchedResident != null) {
                editingPaymentTarget = matchedPayment to matchedResident
                return
            }
            for (extraSum in state.extraSummaries) {
                for (p in extraSum.participants) {
                    val matchedContrib = p.contributions.firstOrNull { it.syncId == linkedId }
                    if (matchedContrib != null) {
                        extraContribTarget = Triple(extraSum.assessment, p, matchedContrib)
                        return
                    }
                }
            }
        }
        showLedgerDialog = LedgerType.fromName(entry.type) to entry
    }

    fun requestRoleChange(targetRole: UserRole) {
        if (targetRole == state.settings.userRole) return
        if (state.settings.isRoleLockEnabled) {
            pendingRoleChange = targetRole
        } else {
            viewModel.setUserRole(targetRole)
        }
    }

    // Permissions runtime
    var pendingSyncAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val syncPermissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        pendingSyncAction?.invoke()
        pendingSyncAction = null
    }
    var pendingNotifAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        pendingNotifAction?.invoke()
        pendingNotifAction = null
    }

    fun withSyncPermissions(transport: SyncTransport, action: () -> Unit) {
        val perms = viewModel.syncCoordinator.requiredPermissionsFor(transport)
        pendingSyncAction = action
        syncPermissionsLauncher.launch(perms)
    }

    fun withNotifPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasNotificationPermission(context)) {
            pendingNotifAction = action
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(Unit) {
        CloudAuthHelper.attemptAutoSignIn(
            context = context,
            scope = this,
            onAuthSuccess = { user -> viewModel.syncCloudUser(user) }
        )
    }

    val showChrome = currentRoute == Routes.MAIN_TABS
    val activeTabIndex = pagerState.currentPage

    fun navigateTab(route: String) {
        val targetIndex = primaryTabs.indexOfFirst { it.route == route }
        if (targetIndex < 0) return
        if (currentRoute != Routes.MAIN_TABS) {
            navController.popBackStack(Routes.MAIN_TABS, inclusive = false)
        }
        coroutineScope.launch {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    BackHandler(enabled = currentRoute == Routes.MAIN_TABS && activeTabIndex != 0) {
        coroutineScope.launch {
            pagerState.animateScrollToPage(0)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        primaryTabs.forEachIndexed { index, tab ->
                            val selected = activeTabIndex == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { if (!selected) navigateTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        unpaidCount = state.unpaidResidentsCount,
                                        activeExtras = state.activeExtrasCount,
                                        pendingSync = state.pendingSyncCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        primaryTabs.forEachIndexed { index, tab ->
                            val selected = activeTabIndex == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { if (!selected) navigateTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        unpaidCount = state.unpaidResidentsCount,
                                        activeExtras = state.activeExtrasCount,
                                        pendingSync = state.pendingSyncCount
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(navController = navController, startDestination = Routes.MAIN_TABS) {
                        composable(Routes.MAIN_TABS) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("main_tabs_pager")
                            ) { page ->
                                when (primaryTabs[page].route) {
                                    Routes.DASHBOARD -> DashboardScreen(
                                state = state,
                                onOpenResidents = { navigateTab(Routes.RESIDENTS) },
                                onOpenExtras = { navigateTab(Routes.EXTRAS) },
                                onOpenArrears = { navController.navigate(Routes.ARREARS) },
                                onOpenAccounting = { navigateTab(Routes.ACCOUNTING) },
                                onOpenSync = { navigateTab(Routes.SYNC) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onQuickAddExpense = {
                                    if (state.settings.userRole == UserRole.SYNDIC) {
                                        showLedgerDialog = LedgerType.DEPENSE to null
                                    } else {
                                        viewModel.showToast("Action réservée à l'administrateur (Syndic).")
                                    }
                                },
                                onQuickRecordPayment = {
                                    val firstUnpaid = state.arrearsSummaries.firstOrNull() ?: state.residentSummaries.firstOrNull()
                                    if (firstUnpaid != null) {
                                        paymentTarget = Triple(
                                            firstUnpaid.resident,
                                            state.selectedMonthKey,
                                            firstUnpaid.remainingForMonth.coerceAtLeast(firstUnpaid.resident.monthlyFee)
                                        )
                                    } else {
                                        editingResident = null
                                        showAddEditResident = true
                                    }
                                },
                                onToggleRole = ::requestRoleChange
                            )

                                    Routes.RESIDENTS -> ResidentsScreen(
                                state = state,
                                onSearchChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setResidentFilter,
                                onBuildingFilterChange = viewModel::setBuildingFilter,
                                onPrevMonth = { viewModel.shiftSelectedMonth(-1) },
                                onNextMonth = { viewModel.shiftSelectedMonth(1) },
                                onOpenResidentDetail = { id -> navController.navigate(Routes.residentDetail(id)) },
                                onQuickPay = { summary: ResidentMonthSummary ->
                                    paymentTarget = Triple(
                                        summary.resident,
                                        state.selectedMonthKey,
                                        summary.remainingForMonth.coerceAtLeast(summary.resident.monthlyFee)
                                    )
                                },
                                onAddResident = {
                                    editingResident = null
                                    showAddEditResident = true
                                },
                                onOpenTenantHistory = { navController.navigate(Routes.TENANT_HISTORY) }
                            )

                                    Routes.EXTRAS -> ExtraExpensesScreen(
                                state = state,
                                onAddAssessment = {
                                    editingExtra = null
                                    showAddExtraDialog = true
                                },
                                onEditAssessment = { assessment ->
                                    editingExtra = assessment
                                    showAddExtraDialog = true
                                },
                                onRecordContribution = { assessment, participant ->
                                    extraContribTarget = Triple(assessment, participant, null)
                                },
                                onEditContribution = { assessment, participant, contrib ->
                                    extraContribTarget = Triple(assessment, participant, contrib)
                                },
                                onSendSmsReminder = { assessment, participant ->
                                    viewModel.sendExtraSmsReminder(context, assessment, participant)
                                },
                                onRecordInvoice = { assessment -> extraInvoiceTarget = assessment },
                                onToggleUrgency = { assessment, urgency -> viewModel.toggleExtraUrgency(assessment, urgency) },
                                onDeleteAssessment = { deletingExtra = it }
                            )

                                    Routes.CAISSE -> CaisseScreen(
                                ledgerEntries = state.ledgerEntries,
                                payments = state.payments,
                                attachments = state.attachments,
                                customCategories = state.settings.customCategories,
                                currency = state.settings.currencySymbol,
                                isAdmin = state.settings.userRole == UserRole.SYNDIC,
                                onAddEntry = { type -> showLedgerDialog = type to null },
                                onEditEntry = ::handleEditLedgerEntry,
                                onDeleteEntry = { deletingLedger = it },
                                onManageCategories = { showManageCategories = true }
                            )

                                    Routes.ACCOUNTING -> AccountingScreen(
                                state = state,
                                onToggleGroup = viewModel::toggleAccountingGroup,
                                onSelectAllGroups = viewModel::selectAllAccountingGroups,
                                onAddEntry = { type -> showLedgerDialog = type to null },
                                onEditEntry = ::handleEditLedgerEntry,
                                onDeleteEntry = { deletingLedger = it },
                                onOpenExport = { showAccountingExport = true }
                            )

                                    Routes.SYNC -> SyncScreen(
                                state = state,
                                onSelectTransport = { transport ->
                                    viewModel.selectSyncTransport(transport)
                                    if (transport == SyncTransport.BLUETOOTH) {
                                        withSyncPermissions(transport) { viewModel.refreshBluetoothPeers() }
                                    }
                                },
                                onSetRole = ::requestRoleChange,
                                onOpenAdminPinSetup = { showAdminPinSetup = true },
                                onToggleAutoSync = viewModel::setAutoSyncEnabled,
                                onStartScan = { transport ->
                                    withSyncPermissions(transport) { viewModel.startPeerDiscovery(transport) }
                                },
                                onToggleListening = {
                                    withSyncPermissions(SyncTransport.BLUETOOTH) { viewModel.toggleBluetoothListening() }
                                },
                                onConnectPeer = { peer ->
                                    withSyncPermissions(peer.transport) { viewModel.connectToPeer(peer) }
                                },
                                onDisconnect = viewModel::disconnectPeer,
                                onTriggerSync = viewModel::triggerManualSync,
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onCloudSignedIn = viewModel::onCloudUserSignedIn,
                                onCloudSignedOut = viewModel::onCloudSignedOut,
                                onCloudAuthError = viewModel::showToast,
                                onBackupCloudNow = viewModel::backupToCloudNow,
                                onRestoreCloudNow = viewModel::restoreFromCloudNow,
                                onToggleAutoCloudBackup = viewModel::setAutoCloudBackupEnabled
                            )
                                }
                            }
                        }

                        composable(Routes.ARREARS) {
                            ArrearsScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onNotifyAll = { withNotifPermission { viewModel.sendGlobalArrearsNotification(context) } },
                                onNotifyResident = { summary -> withNotifPermission { viewModel.sendReminderNotification(context, summary) } },
                                onSmsResident = { summary -> viewModel.openSmsReminder(context, summary) },
                                onQuickPay = { summary ->
                                    val targetMonth = summary.unpaidMonths.firstOrNull() ?: MonthUtils.currentMonthKey()
                                    paymentTarget = Triple(summary.resident, targetMonth, summary.resident.monthlyFee)
                                },
                                onOpenResident = { id -> navController.navigate(Routes.residentDetail(id)) }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            if (state.settings.userRole != UserRole.SYNDIC) {
                                LaunchedEffect(state.settings.userRole) {
                                    navController.popBackStack()
                                }
                            } else {
                                SettingsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveResidence = viewModel::updateResidenceSettings,
                                    onUpdateReminders = viewModel::setRemindersConfig,
                                    onTestNotification = { withNotifPermission { viewModel.sendGlobalArrearsNotification(context) } },
                                    onResetSampleData = viewModel::resetToSampleData,
                                    onClearAllData = viewModel::clearAllResidenceData,
                                    onCloudSignedIn = viewModel::onCloudUserSignedIn,
                                    onCloudSignedOut = viewModel::onCloudSignedOut,
                                    onCloudAuthError = viewModel::showToast,
                                    onBackupCloudNow = viewModel::backupToCloudNow,
                                    onRestoreCloudNow = viewModel::restoreFromCloudNow,
                                    onToggleAutoCloudBackup = viewModel::setAutoCloudBackupEnabled,
                                    onOpenAdminPinSetup = { showAdminPinSetup = true }
                                )
                            }
                        }

                        composable(
                            route = Routes.RESIDENT_DETAIL,
                            arguments = listOf(navArgument("residentId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val residentId = backStackEntry.arguments?.getString("residentId") ?: return@composable
                            val summary = state.residentSummaries.firstOrNull { it.resident.syncId == residentId }
                            if (summary != null) {
                                val resPayments = state.payments
                                    .filter { it.residentSyncId == residentId }
                                    .sortedByDescending { it.paymentDate }
                                val resAttachments = state.attachments.filter {
                                    !it.isDeleted && it.ownerType == "RESIDENT" && it.ownerSyncId == residentId
                                }
                                ResidentDetailScreen(
                                    summary = summary,
                                    payments = resPayments,
                                    attachments = resAttachments,
                                    currency = state.settings.currencySymbol,
                                    onBack = { navController.popBackStack() },
                                    onEdit = {
                                        editingResident = summary.resident
                                        showAddEditResident = true
                                    },
                                    onDelete = { deletingResident = summary.resident },
                                    onRecordPaymentForMonth = { mk, amt -> paymentTarget = Triple(summary.resident, mk, amt) },
                                    onEditPayment = { pay -> editingPaymentTarget = pay to summary.resident },
                                    onDeletePayment = { deletingPayment = it },
                                    onAddAttachments = { uris ->
                                        viewModel.addAttachmentsFromUris("RESIDENT", residentId, uris)
                                    },
                                    onPreviewAttachment = { previewAttachment = it },
                                    onDeleteAttachment = { viewModel.deleteAttachment(it) },
                                    onCall = { viewModel.callResident(context, summary.resident.phone) },
                                    onSendSms = { viewModel.openSmsReminder(context, summary) },
                                    onSendNotification = { withNotifPermission { viewModel.sendReminderNotification(context, summary) } },
                                    onOpenTenantHistory = { navController.navigate(Routes.TENANT_HISTORY) }
                                )
                            } else {
                                LaunchedEffect(residentId) { navController.popBackStack() }
                            }
                        }

                        composable(Routes.TENANT_HISTORY) {
                            TenantHistoryScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onOpenResidentDetail = { id -> navController.navigate(Routes.residentDetail(id)) },
                                onRecordPaymentForMonth = { resident, mk, amt ->
                                    paymentTarget = Triple(resident, mk, amt)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Modales ---
    if (showAddEditResident) {
        val currentAtts = editingResident?.let { res ->
            state.attachments.filter { !it.isDeleted && it.ownerType == "RESIDENT" && it.ownerSyncId == res.syncId }
        }.orEmpty()
        val lastVisibleResident = state.filteredSummaries.lastOrNull()?.resident ?: state.residents.lastOrNull()
        AddEditResidentDialog(
            existing = editingResident,
            existingResidents = state.residents,
            lastResident = lastVisibleResident,
            existingAttachments = currentAtts,
            defaultMonthlyFee = state.settings.defaultMonthlyFee,
            currency = state.settings.currencySymbol,
            onDeleteExistingAttachment = { viewModel.deleteAttachment(it) },
            onPreviewAttachment = { previewAttachment = it },
            onDismiss = { showAddEditResident = false; editingResident = null },
            onSave = { apt, bld, floor, name, tenantName, phone, email, type, fee, moveIn, notes, colorHex, newUris ->
                viewModel.saveResident(
                    editingResident?.syncId, apt, bld, floor, name, tenantName,
                    phone, email, type, fee, moveIn, notes, colorHex, newUris
                )
                showAddEditResident = false
                editingResident = null
            }
        )
    }

    if (showAddExtraDialog) {
        val extraSavedTitles = remember(state.settings.savedExtraTitles, state.extraSummaries) {
            SavedTitleHelper.merge(
                persisted = state.settings.savedExtraTitles,
                fromRecords = state.extraSummaries.map { it.assessment.title }
            )
        }
        val removableExtraTitles = remember(state.settings.savedExtraTitles) {
            state.settings.savedExtraTitles.toSet()
        }
        AddExtraAssessmentDialog(
            existing = editingExtra,
            residents = state.residents,
            availableBuildings = state.availableBuildings,
            currency = state.settings.currencySymbol,
            savedTitles = extraSavedTitles,
            removableTitles = removableExtraTitles,
            onRemoveSavedTitle = viewModel::removeSavedExtraTitle,
            onDismiss = {
                showAddExtraDialog = false
                editingExtra = null
            },
            onSave = { title, cat, urgency, desc, total, perRes, scope, csv, createdAtMillis ->
                viewModel.saveExtraAssessment(editingExtra, title, cat, urgency, desc, total, perRes, scope, csv, createdAtMillis)
                showAddExtraDialog = false
                editingExtra = null
            }
        )
    }

    extraContribTarget?.let { (assessment, participant, existingContrib) ->
        RecordExtraContributionDialog(
            assessmentTitle = assessment.title,
            resident = participant.resident,
            expectedShare = participant.expectedShare,
            remainingAmount = participant.remainingAmount,
            currency = state.settings.currencySymbol,
            existing = existingContrib,
            onDismiss = { extraContribTarget = null },
            onConfirm = { amt, method, notes, paymentDateMillis ->
                if (existingContrib == null) {
                    viewModel.recordExtraContribution(assessment, participant.resident, amt, method, notes, paymentDateMillis)
                } else {
                    viewModel.updateExtraContribution(existingContrib, assessment, participant.resident, amt, method, notes, paymentDateMillis)
                }
                extraContribTarget = null
            }
        )
    }

    extraInvoiceTarget?.let { assessment ->
        val invoiceLedgerId = "exp-ext-${assessment.syncId}"
        val existingInvoiceEntry = state.ledgerEntries.firstOrNull { it.syncId == invoiceLedgerId }
        val existingInvoiceAtts = state.attachments.filter {
            !it.isDeleted && it.ownerType == "LEDGER" && it.ownerSyncId == invoiceLedgerId
        }
        RecordExtraInvoiceDialog(
            assessment = assessment,
            existingLedgerEntry = existingInvoiceEntry,
            existingAttachments = existingInvoiceAtts,
            currency = state.settings.currencySymbol,
            onDeleteExistingAttachment = { viewModel.deleteAttachment(it) },
            onPreviewAttachment = { previewAttachment = it },
            onDismiss = { extraInvoiceTarget = null },
            onConfirm = { cost, method, ref, newUris, invoiceDateMillis ->
                viewModel.recordExtraExpenseInvoice(assessment, cost, method, ref, newUris, invoiceDateMillis)
                extraInvoiceTarget = null
            }
        )
    }

    paymentTarget?.let { (resident, monthKey, suggested) ->
        val resExistingPayments = remember(state.payments, resident.syncId) {
            state.payments.filter { it.residentSyncId == resident.syncId && !it.isDeleted }
        }
        RecordPaymentDialog(
            resident = resident,
            initialMonthKey = monthKey,
            suggestedAmount = suggested,
            currency = state.settings.currencySymbol,
            existingPayments = resExistingPayments,
            onDismiss = { paymentTarget = null },
            onConfirm = { allocations, method, notes, payerName, paymentDateMillis ->
                viewModel.recordMultiplePayments(resident, allocations, method, notes, payerName, paymentDateMillis)
                paymentTarget = null
            }
        )
    }

    editingPaymentTarget?.let { (payment, resident) ->
        EditPaymentDialog(
            payment = payment,
            resident = resident,
            currency = state.settings.currencySymbol,
            onDismiss = { editingPaymentTarget = null },
            onSave = { periodMonth, amt, method, notes, payerName, paymentDateMillis ->
                viewModel.updatePayment(payment, resident, periodMonth, amt, method, notes, payerName, paymentDateMillis)
                editingPaymentTarget = null
            }
        )
    }

    showLedgerDialog?.let { (initialType, existing) ->
        val existingAtts = existing?.let { entry ->
            state.attachments.filter { !it.isDeleted && it.ownerType == "LEDGER" && it.ownerSyncId == entry.syncId }
        }.orEmpty()
        val ledgerSavedTitles = remember(state.settings.savedLedgerTitles, state.ledgerEntries) {
            SavedTitleHelper.merge(
                persisted = state.settings.savedLedgerTitles,
                fromRecords = state.ledgerEntries
                    .filter { !it.isDeleted && it.linkedPaymentSyncId.isNullOrBlank() }
                    .sortedByDescending { it.entryDate }
                    .map { it.title }
            )
        }
        val removableLedgerTitles = remember(state.settings.savedLedgerTitles) {
            state.settings.savedLedgerTitles.toSet()
        }
        AddEditLedgerDialog(
            initialType = initialType,
            existing = existing,
            existingAttachments = existingAtts,
            currency = state.settings.currencySymbol,
            onDeleteExistingAttachment = { viewModel.deleteAttachment(it) },
            onPreviewAttachment = { previewAttachment = it },
            customCategories = state.settings.customCategories,
            onAddCustomCategory = viewModel::addCustomCategory,
            savedTitles = ledgerSavedTitles,
            removableTitles = removableLedgerTitles,
            onRemoveSavedTitle = viewModel::removeSavedLedgerTitle,
            onDismiss = { showLedgerDialog = null },
            onSave = { type, categoryKey, title, desc, amt, method, ref, newUris, entryDateMillis ->
                viewModel.saveLedgerEntry(existing, type, categoryKey, title, desc, amt, method, ref, newUris, entryDateMillis)
                showLedgerDialog = null
            }
        )
    }

    if (showManageCategories) {
        ManageCategoriesDialog(
            customCategories = state.settings.customCategories,
            onAddCategory = viewModel::addCustomCategory,
            onDeleteCategory = viewModel::deleteCustomCategory,
            onDismiss = { showManageCategories = false }
        )
    }

    previewAttachment?.let { att ->
        AttachmentPreviewDialog(
            attachment = att,
            onDismiss = { previewAttachment = null },
            onDelete = { viewModel.deleteAttachment(att) }
        )
    }

    pendingRoleChange?.let { targetRole ->
        AdminPinUnlockDialog(
            targetRole = targetRole,
            onVerifyPin = viewModel::verifyAdminPin,
            onUnlocked = {
                viewModel.setUserRole(targetRole)
                pendingRoleChange = null
            },
            onDismiss = { pendingRoleChange = null }
        )
    }

    if (showAdminPinSetup) {
        AdminPinSetupDialog(
            isAlreadyEnabled = state.settings.isRoleLockEnabled,
            onSetPin = viewModel::setAdminPin,
            onChangePin = viewModel::changeAdminPin,
            onRemovePin = viewModel::removeAdminPin,
            onDismiss = { showAdminPinSetup = false }
        )
    }

    if (showAccountingExport && state.settings.userRole == UserRole.SYNDIC) {
        AccountingExportDialog(
            state = state,
            onUploadOnline = viewModel::uploadAccountingReportToCloud,
            onShowMessage = viewModel::showToast,
            onDismiss = { showAccountingExport = false }
        )
    }

    deletingExtra?.let { assessment ->
        ConfirmDeleteDialog(
            title = "Supprimer cette collecte ?",
            message = "« ${assessment.title} » sera retirée des cotisations hors mensualités.",
            onDismiss = { deletingExtra = null },
            onConfirm = {
                viewModel.deleteExtraAssessment(assessment)
                deletingExtra = null
            }
        )
    }

    deletingResident?.let { res ->
        ConfirmDeleteDialog(
            title = "Supprimer ${res.fullName} ?",
            message = "L'appartement ${res.apartmentNumber} sera retiré de la liste (la suppression sera synchronisée au prochain échange P2P).",
            onDismiss = { deletingResident = null },
            onConfirm = {
                viewModel.deleteResident(res)
                deletingResident = null
                navController.popBackStack()
            }
        )
    }

    deletingPayment?.let { pay ->
        ConfirmDeleteDialog(
            title = "Annuler ce paiement ?",
            message = "Le reçu ${pay.receiptRef} sera annulé et retiré de la comptabilité.",
            confirmLabel = "Annuler le reçu",
            onDismiss = { deletingPayment = null },
            onConfirm = {
                viewModel.deletePayment(pay)
                deletingPayment = null
            }
        )
    }

    deletingLedger?.let { entry ->
        ConfirmDeleteDialog(
            title = "Supprimer cette écriture ?",
            message = "« ${entry.title} » sera retirée du livre comptable.",
            onDismiss = { deletingLedger = null },
            onConfirm = {
                viewModel.deleteLedgerEntry(entry)
                deletingLedger = null
            }
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: NavTab,
    selected: Boolean,
    unpaidCount: Int,
    activeExtras: Int,
    pendingSync: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val badgeValue = when (tab.route) {
        Routes.RESIDENTS -> unpaidCount
        Routes.EXTRAS -> activeExtras
        Routes.SYNC -> pendingSync
        else -> 0
    }
    if (badgeValue > 0) {
        BadgedBox(badge = { Badge { Text(badgeValue.toString()) } }) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
