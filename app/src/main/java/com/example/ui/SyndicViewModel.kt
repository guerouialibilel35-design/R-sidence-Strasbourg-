package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.AppSettings
import com.example.data.local.SyndicDatabase
import com.example.data.model.AccountingFilter
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.MonthStatus
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ReminderLogEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentFilter
import com.example.data.model.ResidentType
import com.example.data.model.SyncLogEntity
import com.example.data.model.SyncTransport
import com.example.data.model.UserRole
import com.example.data.repository.CategoryBreakdown
import com.example.data.repository.MonthlyCashflowPoint
import com.example.data.repository.ResidentMonthSummary
import com.example.data.repository.SyndicRepository
import com.example.sync.PeerDevice
import com.example.sync.SyncCoordinator
import com.example.sync.SyncUiState
import com.example.util.Formatters
import com.example.util.MonthUtils
import com.example.util.NotificationHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SyndicUiState(
    val settings: AppSettings = AppSettings(),
    val selectedMonthKey: String = MonthUtils.currentMonthKey(),
    val searchQuery: String = "",
    val residentFilter: ResidentFilter = ResidentFilter.TOUS,
    val accountingFilter: AccountingFilter = AccountingFilter.TOUT,
    val residents: List<ResidentEntity> = emptyList(),
    val residentSummaries: List<ResidentMonthSummary> = emptyList(),
    val filteredSummaries: List<ResidentMonthSummary> = emptyList(),
    val arrearsSummaries: List<ResidentMonthSummary> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val ledgerEntries: List<LedgerEntryEntity> = emptyList(),
    val filteredLedgerEntries: List<LedgerEntryEntity> = emptyList(),
    val reminderLogs: List<ReminderLogEntity> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val syncState: SyncUiState = SyncUiState(),
    // KPI du tableau de bord
    val netBalance: Double = 0.0,
    val totalIncomeAllTime: Double = 0.0,
    val totalExpenseAllTime: Double = 0.0,
    val monthIncome: Double = 0.0,
    val monthExpense: Double = 0.0,
    val monthExpectedDues: Double = 0.0,
    val monthCollectedDues: Double = 0.0,
    val totalArrearsAmount: Double = 0.0,
    val unpaidResidentsCount: Int = 0,
    val totalUnpaidMonthsCount: Int = 0,
    val cashflowSeries: List<MonthlyCashflowPoint> = emptyList(),
    val expenseBreakdown: List<CategoryBreakdown> = emptyList(),
    val isReady: Boolean = false
)

class SyndicViewModel(application: Application) : AndroidViewModel(application) {

    private val database = SyndicDatabase.getInstance(application)
    private val preferences = AppPreferences(application)
    private val repository = SyndicRepository(database)
    val syncCoordinator = SyncCoordinator(application, repository, preferences)

    private val _selectedMonthKey = MutableStateFlow(MonthUtils.currentMonthKey())
    private val _searchQuery = MutableStateFlow("")
    private val _residentFilter = MutableStateFlow(ResidentFilter.TOUS)
    private val _accountingFilter = MutableStateFlow(AccountingFilter.TOUT)
    private val _isReady = MutableStateFlow(false)

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    init {
        NotificationHelper.ensureChannels(application)
        viewModelScope.launch {
            val prefs = preferences.settingsFlow.first()
            if (!prefs.hasSeededOnce) {
                repository.ensureSeeded(force = false)
                preferences.markSeededOnce()
            }
            syncCoordinator.selectTransport(prefs.preferredTransport)
            _isReady.value = true
        }
    }

    private val baseDataFlow = combine(
        repository.residentsFlow,
        repository.paymentsFlow,
        repository.ledgerEntriesFlow,
        preferences.settingsFlow,
        _selectedMonthKey
    ) { residents, payments, ledger, settings, selectedMonth ->
        BaseDataBundle(residents, payments, ledger, settings, selectedMonth)
    }

    private val filterFlow = combine(
        _searchQuery,
        _residentFilter,
        _accountingFilter,
        repository.pendingSyncCountFlow,
        _isReady
    ) { query, rFilter, aFilter, pending, ready ->
        FilterBundle(query, rFilter, aFilter, pending, ready)
    }

    private val auxFlow = combine(
        repository.reminderLogsFlow,
        repository.syncLogsFlow,
        syncCoordinator.uiState
    ) { reminders, syncLogs, syncState ->
        Triple(reminders, syncLogs, syncState)
    }

    val uiState: StateFlow<SyndicUiState> = combine(baseDataFlow, filterFlow, auxFlow) { base, filters, aux ->
        val (reminders, syncLogs, syncState) = aux
        val currentMonth = MonthUtils.currentMonthKey()
        val trackedMonths = (0..5).map { MonthUtils.offsetMonth(currentMonth, -it) }
        val paymentsByResident = base.payments.groupBy { it.residentSyncId }

        val summaries = base.residents.map { resident ->
            val resPayments = paymentsByResident[resident.syncId].orEmpty()
            val paidForSelected = resPayments
                .filter { it.periodMonth == base.selectedMonthKey }
                .sumOf { it.amountPaid }
            val remainingSelected = (resident.monthlyFee - paidForSelected).coerceAtLeast(0.0)
            val status = when {
                paidForSelected >= resident.monthlyFee - 0.01 && resident.monthlyFee > 0 -> MonthStatus.PAYE
                paidForSelected > 0.01 -> MonthStatus.PARTIEL
                else -> MonthStatus.IMPAYE
            }

            // Calcul des impayés sur les 6 derniers mois
            val unpaidMonths = mutableListOf<String>()
            var arrears = 0.0
            for (mKey in trackedMonths) {
                val paidForM = resPayments.filter { it.periodMonth == mKey }.sumOf { it.amountPaid }
                val diff = (resident.monthlyFee - paidForM).coerceAtLeast(0.0)
                if (diff > 0.01) {
                    unpaidMonths.add(mKey)
                    arrears += diff
                }
            }

            ResidentMonthSummary(
                resident = resident,
                selectedMonthKey = base.selectedMonthKey,
                paidForMonth = paidForSelected,
                remainingForMonth = remainingSelected,
                statusForMonth = status,
                totalArrears = arrears,
                unpaidMonths = unpaidMonths,
                totalPaidAllTime = resPayments.sumOf { it.amountPaid }
            )
        }

        val q = filters.query.trim().lowercase(Locale.FRENCH)
        val filteredSummaries = summaries.filter { summary ->
            val matchesQuery = q.isEmpty() ||
                summary.resident.fullName.lowercase(Locale.FRENCH).contains(q) ||
                summary.resident.apartmentNumber.lowercase(Locale.FRENCH).contains(q) ||
                summary.resident.building.lowercase(Locale.FRENCH).contains(q)
            val matchesStatus = when (filters.residentFilter) {
                ResidentFilter.TOUS -> true
                ResidentFilter.IMPAYES -> summary.statusForMonth == MonthStatus.IMPAYE
                ResidentFilter.PARTIELS -> summary.statusForMonth == MonthStatus.PARTIEL
                ResidentFilter.A_JOUR -> summary.statusForMonth == MonthStatus.PAYE
            }
            matchesQuery && matchesStatus
        }

        val arrearsList = summaries
            .filter { it.totalArrears > 0.01 }
            .sortedByDescending { it.totalArrears }

        val filteredLedger = base.ledger.filter { entry ->
            when (filters.accountingFilter) {
                AccountingFilter.TOUT -> true
                AccountingFilter.RECETTES -> entry.type == LedgerType.RECETTE.name
                AccountingFilter.DEPENSES -> entry.type == LedgerType.DEPENSE.name
            }
        }

        // Calculs globaux
        val totalIncomeAll = base.ledger.filter { it.type == LedgerType.RECETTE.name }.sumOf { it.amount }
        val totalExpenseAll = base.ledger.filter { it.type == LedgerType.DEPENSE.name }.sumOf { it.amount }
        val ymFormat = SimpleDateFormat("yyyy-MM", Locale.US)

        val monthIncome = base.ledger
            .filter { it.type == LedgerType.RECETTE.name && ymFormat.format(Date(it.entryDate)) == base.selectedMonthKey }
            .sumOf { it.amount }
        val monthExpense = base.ledger
            .filter { it.type == LedgerType.DEPENSE.name && ymFormat.format(Date(it.entryDate)) == base.selectedMonthKey }
            .sumOf { it.amount }

        val monthExpected = base.residents.sumOf { it.monthlyFee }
        val monthCollected = summaries.sumOf { it.paidForMonth.coerceAtMost(it.resident.monthlyFee) }

        val cashflowSeries = (3 downTo 0).map { offset ->
            val mk = MonthUtils.offsetMonth(currentMonth, -offset)
            val inc = base.ledger
                .filter { it.type == LedgerType.RECETTE.name && ymFormat.format(Date(it.entryDate)) == mk }
                .sumOf { it.amount }
            val exp = base.ledger
                .filter { it.type == LedgerType.DEPENSE.name && ymFormat.format(Date(it.entryDate)) == mk }
                .sumOf { it.amount }
            MonthlyCashflowPoint(
                monthKey = mk,
                shortLabel = MonthUtils.formatMonthShort(mk),
                income = inc,
                expense = exp
            )
        }

        val expenseEntries = base.ledger.filter { it.type == LedgerType.DEPENSE.name }
        val expTotalSafe = expenseEntries.sumOf { it.amount }.coerceAtLeast(1.0)
        val breakdown = expenseEntries
            .groupBy { LedgerCategory.fromName(it.category) }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdown(cat, sum, (sum / expTotalSafe).toFloat())
            }
            .sortedByDescending { it.amount }

        SyndicUiState(
            settings = base.settings,
            selectedMonthKey = base.selectedMonthKey,
            searchQuery = filters.query,
            residentFilter = filters.residentFilter,
            accountingFilter = filters.accountingFilter,
            residents = base.residents,
            residentSummaries = summaries,
            filteredSummaries = filteredSummaries,
            arrearsSummaries = arrearsList,
            payments = base.payments,
            ledgerEntries = base.ledger,
            filteredLedgerEntries = filteredLedger,
            reminderLogs = reminders,
            syncLogs = syncLogs,
            pendingSyncCount = filters.pendingCount,
            syncState = syncState,
            netBalance = totalIncomeAll - totalExpenseAll,
            totalIncomeAllTime = totalIncomeAll,
            totalExpenseAllTime = totalExpenseAll,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            monthExpectedDues = monthExpected,
            monthCollectedDues = monthCollected,
            totalArrearsAmount = arrearsList.sumOf { it.totalArrears },
            unpaidResidentsCount = arrearsList.size,
            totalUnpaidMonthsCount = arrearsList.sumOf { it.unpaidMonths.size },
            cashflowSeries = cashflowSeries,
            expenseBreakdown = breakdown,
            isReady = filters.ready
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SyndicUiState()
    )

    // --- Actions de filtre & navigation mois ---
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setResidentFilter(filter: ResidentFilter) { _residentFilter.value = filter }
    fun setAccountingFilter(filter: AccountingFilter) { _accountingFilter.value = filter }
    fun shiftSelectedMonth(delta: Int) {
        _selectedMonthKey.value = MonthUtils.offsetMonth(_selectedMonthKey.value, delta)
    }
    fun selectMonth(monthKey: String) { _selectedMonthKey.value = monthKey }

    // --- CRUD Voisins ---
    fun saveResident(
        existingSyncId: String?,
        apartmentNumber: String,
        building: String,
        floor: Int,
        fullName: String,
        phone: String,
        email: String,
        residentType: ResidentType,
        monthlyFee: Double,
        moveInDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            repository.saveResident(
                existingSyncId, apartmentNumber, building, floor, fullName,
                phone, email, residentType, monthlyFee, moveInDate, notes, role
            )
            syncCoordinator.notifyLocalChange()
            _toastMessage.tryEmit(
                if (existingSyncId == null) "Voisin ajouté et enregistré hors ligne." else "Fiche voisin mise à jour."
            )
        }
    }

    fun deleteResident(resident: ResidentEntity) {
        viewModelScope.launch {
            repository.deleteResident(resident, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            _toastMessage.tryEmit("Voisin ${resident.fullName} supprimé.")
        }
    }

    // --- Paiements ---
    fun recordPayment(
        resident: ResidentEntity,
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            val payment = repository.recordPayment(resident, periodMonth, amountPaid, method, role, notes)
            syncCoordinator.notifyLocalChange()
            _toastMessage.tryEmit(
                "Paiement enregistré · Reçu ${payment.receiptRef}"
            )
        }
    }

    fun deletePayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            _toastMessage.tryEmit("Paiement annulé.")
        }
    }

    // --- Comptabilité ---
    fun saveLedgerEntry(
        existing: LedgerEntryEntity?,
        type: LedgerType,
        category: LedgerCategory,
        title: String,
        description: String,
        amount: Double,
        method: PaymentMethod,
        receiptRef: String
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            repository.saveLedgerEntry(existing, type, category, title, description, amount, method, receiptRef, role)
            syncCoordinator.notifyLocalChange()
            _toastMessage.tryEmit(
                if (type == LedgerType.RECETTE) "Recette enregistrée." else "Dépense enregistrée."
            )
        }
    }

    fun deleteLedgerEntry(entry: LedgerEntryEntity) {
        viewModelScope.launch {
            repository.deleteLedgerEntry(entry, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            _toastMessage.tryEmit("Écriture supprimée.")
        }
    }

    // --- Rappels & Notifications ---
    fun sendReminderNotification(context: Context, summary: ResidentMonthSummary) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val monthsLabel = summary.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) }
            val title = "Rappel impayé · Apt. ${summary.resident.apartmentNumber}"
            val body = "${summary.resident.fullName} — ${Formatters.money(summary.totalArrears, settings.currencySymbol)} dus ($monthsLabel)."
            val posted = NotificationHelper.showReminderNotification(
                context = context,
                title = title,
                body = body,
                notificationId = summary.resident.syncId.hashCode()
            )
            repository.logReminder(summary.resident, summary.totalArrears, "NOTIFICATION", body)
            _toastMessage.tryEmit(
                if (posted) "Notification de rappel envoyée." else "Rappel journalisé (activez les notifications)."
            )
        }
    }

    fun sendGlobalArrearsNotification(context: Context) {
        viewModelScope.launch {
            val state = uiState.value
            if (state.arrearsSummaries.isEmpty()) {
                _toastMessage.tryEmit("Aucun impayé à notifier !")
                return@launch
            }
            val title = "Récapitulatif impayés · ${state.settings.residenceName}"
            val body = "${state.unpaidResidentsCount} voisin(s) en attente pour un total de " +
                "${Formatters.money(state.totalArrearsAmount, state.settings.currencySymbol)}."
            val posted = NotificationHelper.showReminderNotification(context, title, body, 8800)
            _toastMessage.tryEmit(
                if (posted) "Notification récapitulative envoyée." else "Activez la permission Notifications."
            )
        }
    }

    fun openSmsReminder(context: Context, summary: ResidentMonthSummary) {
        val settings = uiState.value.settings
        val monthsLabel = summary.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) }
        val smsBody = Formatters.buildSmsReminder(
            residentName = summary.resident.fullName,
            apartmentNumber = summary.resident.apartmentNumber,
            residenceName = settings.residenceName,
            unpaidMonthsLabel = monthsLabel.ifBlank { MonthUtils.formatMonthLabel(uiState.value.selectedMonthKey) },
            amountDue = summary.totalArrears.coerceAtLeast(summary.remainingForMonth),
            currency = settings.currencySymbol
        )
        viewModelScope.launch {
            repository.logReminder(summary.resident, summary.totalArrears, "SMS", smsBody)
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${summary.resident.phone}")
            putExtra("sms_body", smsBody)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { _toastMessage.tryEmit("Aucune application SMS disponible.") }
    }

    fun callResident(context: Context, phone: String) {
        if (phone.isBlank()) {
            _toastMessage.tryEmit("Aucun numéro de téléphone renseigné.")
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        runCatching { context.startActivity(intent) }
            .onFailure { _toastMessage.tryEmit("Impossible d'ouvrir le composeur téléphonique.") }
    }

    // --- Synchronisation Bluetooth / Wi-Fi Direct ---
    fun setUserRole(role: UserRole) {
        viewModelScope.launch {
            preferences.setUserRole(role)
            _toastMessage.tryEmit("Rôle actif : ${role.labelFr}")
        }
    }
    fun selectSyncTransport(transport: SyncTransport) = syncCoordinator.selectTransport(transport)
    fun refreshBluetoothPeers() = syncCoordinator.refreshBluetoothPaired()
    fun startPeerDiscovery(transport: SyncTransport) = syncCoordinator.startDiscovery(transport)
    fun toggleBluetoothListening() = syncCoordinator.toggleListeningMode()
    fun connectToPeer(peer: PeerDevice) = syncCoordinator.connectToPeer(peer)
    fun disconnectPeer() = syncCoordinator.disconnect()
    fun triggerManualSync() = syncCoordinator.triggerManualSync(fullSync = true)

    // --- Paramètres ---
    fun updateResidenceSettings(name: String, address: String, defaultFee: Double, currency: String, deviceLabel: String) {
        viewModelScope.launch {
            preferences.updateResidenceInfo(name, address, defaultFee, currency)
            preferences.setDeviceLabel(deviceLabel)
            _toastMessage.tryEmit("Paramètres enregistrés.")
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSyncEnabled(enabled) }
    }

    fun setRemindersConfig(enabled: Boolean, dayOfMonth: Int) {
        viewModelScope.launch {
            preferences.setRemindersConfig(enabled, dayOfMonth)
            _toastMessage.tryEmit("Planification des rappels mise à jour.")
        }
    }

    fun resetToSampleData() {
        viewModelScope.launch {
            repository.clearAllData()
            repository.ensureSeeded(force = true)
            _toastMessage.tryEmit("Données de démonstration réinitialisées.")
        }
    }

    fun clearAllResidenceData() {
        viewModelScope.launch {
            repository.clearAllData()
            _toastMessage.tryEmit("Toutes les données locales ont été effacées.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        syncCoordinator.release()
    }

    private data class BaseDataBundle(
        val residents: List<ResidentEntity>,
        val payments: List<PaymentEntity>,
        val ledger: List<LedgerEntryEntity>,
        val settings: AppSettings,
        val selectedMonthKey: String
    )

    private data class FilterBundle(
        val query: String,
        val residentFilter: ResidentFilter,
        val accountingFilter: AccountingFilter,
        val pendingCount: Int,
        val ready: Boolean
    )
}
