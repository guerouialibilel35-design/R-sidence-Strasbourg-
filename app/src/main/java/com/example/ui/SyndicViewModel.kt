package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudBackupRepository
import com.example.data.local.AppPreferences
import com.example.data.local.AppSettings
import com.example.data.local.AppSettingsJson
import com.example.data.local.SavedTitleHelper
import com.example.data.local.SyndicDatabase
import com.example.data.model.AccountingCategoryGroup
import com.example.data.model.AccountingFilter
import com.example.data.model.AttachmentEntity
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.ExtraUrgency
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerCategoryResolver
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
import com.example.data.model.occupantName
import com.example.data.repository.CategoryBreakdown
import com.example.data.repository.ExtraAssessmentSummary
import com.example.data.repository.ExtraParticipantSummary
import com.example.data.repository.MonthlyCashflowPoint
import com.example.data.repository.ResidentMonthSummary
import com.example.data.repository.SyndicRepository
import com.example.sync.PeerDevice
import com.example.sync.SyncCoordinator
import com.example.sync.SyncUiState
import com.example.util.AccountingReportExporter
import com.example.util.AdminPinHelper
import com.example.util.AttachmentStorage
import com.example.util.Formatters
import com.example.util.GeneratedReport
import com.example.util.MonthUtils
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class SyndicUiState(
    val settings: AppSettings = AppSettings(),
    val selectedMonthKey: String = MonthUtils.currentMonthKey(),
    val selectedYear: Int = MonthUtils.parseMonthKey(MonthUtils.currentMonthKey()).first,
    val searchQuery: String = "",
    val residentFilter: ResidentFilter = ResidentFilter.TOUS,
    val selectedBuilding: String? = null, // null = Tous les blocs
    val availableBuildings: List<String> = emptyList(),
    val accountingFilter: AccountingFilter = AccountingFilter.TOUT,
    val selectedAccountingGroups: Set<AccountingCategoryGroup> = AccountingCategoryGroup.entries.toSet(),
    val residents: List<ResidentEntity> = emptyList(),
    val residentSummaries: List<ResidentMonthSummary> = emptyList(),
    val filteredSummaries: List<ResidentMonthSummary> = emptyList(),
    val arrearsSummaries: List<ResidentMonthSummary> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val ledgerEntries: List<LedgerEntryEntity> = emptyList(),
    val filteredLedgerEntries: List<LedgerEntryEntity> = emptyList(),
    // Cotisations hors mensualités (urgences, citernes d'eau, réparations...)
    val extraSummaries: List<ExtraAssessmentSummary> = emptyList(),
    val totalExtrasCollected: Double = 0.0,
    val totalExtrasExpected: Double = 0.0,
    val totalExtrasRemaining: Double = 0.0,
    val activeExtrasCount: Int = 0,
    val reminderLogs: List<ReminderLogEntity> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val syncState: SyncUiState = SyncUiState(),
    // Sauvegarde Cloud (Compte Google + Firestore)
    val cloudUserEmail: String? = null,
    val cloudUserDisplayName: String? = null,
    val isCloudSignedIn: Boolean = false,
    val isCloudBusy: Boolean = false,
    val cloudStatusMessage: String? = null,
    val pendingCloudChangesCount: Int = 0,
    val lastCloudDiffSummary: String? = null,
    // KPI du tableau de bord
    val netBalance: Double = 0.0,
    val totalIncomeAllTime: Double = 0.0,
    val totalMonthlyIncomeAllTime: Double = 0.0,
    val totalExtraIncomeAllTime: Double = 0.0,
    val totalOtherIncomeAllTime: Double = 0.0,
    val totalExpenseAllTime: Double = 0.0,
    val monthIncome: Double = 0.0,
    val monthExpense: Double = 0.0,
    val monthExpectedDues: Double = 0.0,
    val monthCollectedDues: Double = 0.0,
    val yearTotalCollectedDues: Double = 0.0,
    val yearTotalExpectedDues: Double = 0.0,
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
    private val cloudBackupRepo = CloudBackupRepository(application)
    val syncCoordinator = SyncCoordinator(application, repository, preferences)

    private val _selectedMonthKey = MutableStateFlow(MonthUtils.currentMonthKey())
    private val _searchQuery = MutableStateFlow("")
    private val _residentFilter = MutableStateFlow(ResidentFilter.TOUS)
    private val _selectedBuilding = MutableStateFlow<String?>(null)
    private val _accountingFilter = MutableStateFlow(AccountingFilter.TOUT)
    private val _selectedAccountingGroups = MutableStateFlow(AccountingCategoryGroup.entries.toSet())
    private val _isReady = MutableStateFlow(false)
    private val _cloudState = MutableStateFlow(CloudUiState())
    private val cloudOpMutex = Mutex()
    private val autoBackupRunning = AtomicBoolean(false)
    private val autoBackupQueued = AtomicBoolean(false)

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    init {
        NotificationHelper.ensureChannels(application)
        syncCloudUser(runCatching { Firebase.auth.currentUser }.getOrNull(), triggerAutoBackup = false)
        viewModelScope.launch {
            val prefs = preferences.settingsFlow.first()
            repository.ensureSeeded(force = false)
            if (!prefs.hasSeededOnce) {
                preferences.markSeededOnce()
            }
            syncCoordinator.selectTransport(prefs.preferredTransport)
            _isReady.value = true
            if (runCatching { Firebase.auth.currentUser }.getOrNull() != null) {
                maybeAutoCloudBackup(onlyIfPending = true, skipIfLocalEmpty = true)
            }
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
        _selectedBuilding,
        _selectedAccountingGroups,
        repository.pendingSyncCountFlow
    ) { query, rFilter, building, groups, pending ->
        FilterBundle(query, rFilter, building, groups, pending)
    }

    private val extrasFlow = combine(
        repository.extraAssessmentsFlow,
        repository.extraContributionsFlow,
        _isReady
    ) { assessments, contributions, ready ->
        Triple(assessments, contributions, ready)
    }

    private val auxFlow = combine(
        repository.reminderLogsFlow,
        repository.syncLogsFlow,
        syncCoordinator.uiState,
        repository.attachmentsFlow,
        _cloudState
    ) { reminders, syncLogs, syncState, attachments, cloud ->
        AuxBundle(reminders, syncLogs, syncState, attachments, cloud)
    }

    val uiState: StateFlow<SyndicUiState> = combine(baseDataFlow, filterFlow, extrasFlow, auxFlow) { base, filters, extras, aux ->
        val (extraAssessments, extraContributions, isReady) = extras
        val reminders = aux.reminders
        val syncLogs = aux.syncLogs
        val syncState = aux.syncState
        val attachments = aux.attachments
        val cloud = aux.cloud

        val currentMonth = MonthUtils.currentMonthKey()
        val selectedYear = MonthUtils.parseMonthKey(base.selectedMonthKey).first
        val yearMonthKeys = (1..12).map { m -> String.format(Locale.US, "%04d-%02d", selectedYear, m) }
        val trackedArrearsMonths = (0..5).map { MonthUtils.offsetMonth(currentMonth, -it) }
        val paymentsByResident = base.payments.groupBy { it.residentSyncId }
        val availableBuildings = base.residents.map { it.building.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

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
            for (mKey in trackedArrearsMonths) {
                val paidForM = resPayments.filter { it.periodMonth == mKey }.sumOf { it.amountPaid }
                val diff = (resident.monthlyFee - paidForM).coerceAtLeast(0.0)
                if (diff > 0.01) {
                    unpaidMonths.add(mKey)
                    arrears += diff
                }
            }

            // Progression sur 1 année (12 mois)
            var yearPaid = 0.0
            var yearPaidMonths = 0
            val yearStatuses = yearMonthKeys.map { mk ->
                val pM = resPayments.filter { it.periodMonth == mk }.sumOf { it.amountPaid }
                yearPaid += pM.coerceAtMost(resident.monthlyFee)
                val s = when {
                    pM >= resident.monthlyFee - 0.01 && resident.monthlyFee > 0 -> {
                        yearPaidMonths++
                        MonthStatus.PAYE
                    }
                    pM > 0.01 -> MonthStatus.PARTIEL
                    else -> MonthStatus.IMPAYE
                }
                mk to s
            }
            val yearExpected = resident.monthlyFee * 12.0
            val yearProgress = if (yearExpected > 0) (yearPaid / yearExpected).toFloat().coerceIn(0f, 1f) else 0f

            ResidentMonthSummary(
                resident = resident,
                selectedMonthKey = base.selectedMonthKey,
                paidForMonth = paidForSelected,
                remainingForMonth = remainingSelected,
                statusForMonth = status,
                totalArrears = arrears,
                unpaidMonths = unpaidMonths,
                totalPaidAllTime = resPayments.sumOf { it.amountPaid },
                selectedYear = selectedYear,
                yearPaidAmount = yearPaid,
                yearExpectedAmount = yearExpected,
                yearPaidMonthsCount = yearPaidMonths,
                yearMonthsStatuses = yearStatuses,
                yearProgress = yearProgress
            )
        }

        val activeBuildingFilter = filters.selectedBuilding?.takeIf { it in availableBuildings }
        val q = filters.query.trim().lowercase(Locale.FRENCH)
        val filteredSummaries = summaries.filter { summary ->
            val matchesBuilding = activeBuildingFilter == null || summary.resident.building == activeBuildingFilter
            val matchesQuery = q.isEmpty() ||
                summary.resident.fullName.lowercase(Locale.FRENCH).contains(q) ||
                summary.resident.tenantName.lowercase(Locale.FRENCH).contains(q) ||
                summary.resident.apartmentNumber.lowercase(Locale.FRENCH).contains(q) ||
                summary.resident.building.lowercase(Locale.FRENCH).contains(q)
            val matchesStatus = when (filters.residentFilter) {
                ResidentFilter.TOUS -> true
                ResidentFilter.IMPAYES -> summary.statusForMonth == MonthStatus.IMPAYE
                ResidentFilter.PARTIELS -> summary.statusForMonth == MonthStatus.PARTIEL
                ResidentFilter.A_JOUR -> summary.statusForMonth == MonthStatus.PAYE
            }
            matchesBuilding && matchesQuery && matchesStatus
        }

        val arrearsList = summaries
            .filter { it.totalArrears > 0.01 }
            .sortedByDescending { it.totalArrears }

        // Calcul des cotisations hors mensualités
        val contribByAssessment = extraContributions.groupBy { it.assessmentSyncId }
        val extraSummaries = extraAssessments.map { assessment ->
            val targetIds = assessment.participantIdsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            val participants = when {
                targetIds.isNotEmpty() -> base.residents.filter { it.syncId in targetIds }
                assessment.targetScope != "TOUS" && assessment.targetScope != "SELECTION" ->
                    base.residents.filter { it.building == assessment.targetScope }
                else -> base.residents
            }.ifEmpty { base.residents }

            val assessmentContribs = contribByAssessment[assessment.syncId].orEmpty()
            val contribsByRes = assessmentContribs.groupBy { it.residentSyncId }

            val sharePerRes = if (assessment.perResidentAmount > 0.01) {
                assessment.perResidentAmount
            } else if (participants.isNotEmpty()) {
                assessment.totalTargetAmount / participants.size
            } else 0.0

            val participantSummaries = participants.map { res ->
                val list = contribsByRes[res.syncId].orEmpty().sortedByDescending { it.paymentDate }
                val paid = list.sumOf { it.amountPaid }
                val rem = (sharePerRes - paid).coerceAtLeast(0.0)
                val st = when {
                    paid >= sharePerRes - 0.01 && sharePerRes > 0 -> MonthStatus.PAYE
                    paid > 0.01 -> MonthStatus.PARTIEL
                    else -> MonthStatus.IMPAYE
                }
                ExtraParticipantSummary(
                    resident = res,
                    expectedShare = sharePerRes,
                    paidAmount = paid,
                    remainingAmount = rem,
                    status = st,
                    contributions = list
                )
            }
            val expectedTotal = sharePerRes * participants.size
            val collected = participantSummaries.sumOf { it.paidAmount.coerceAtMost(it.expectedShare) }
            val rem = (expectedTotal - collected).coerceAtLeast(0.0)

            ExtraAssessmentSummary(
                assessment = assessment,
                participants = participantSummaries,
                collectedAmount = collected,
                expectedTotal = expectedTotal,
                remainingAmount = rem,
                paidCount = participantSummaries.count { it.status == MonthStatus.PAYE },
                partialCount = participantSummaries.count { it.status == MonthStatus.PARTIEL },
                unpaidCount = participantSummaries.count { it.status == MonthStatus.IMPAYE },
                progress = if (expectedTotal > 0) (collected / expectedTotal).toFloat().coerceIn(0f, 1f) else 0f
            )
        }

        val filteredLedger = base.ledger.filter { entry ->
            AccountingCategoryGroup.of(entry) in filters.selectedAccountingGroups
        }

        val totalMonthlyIncomeAll = base.ledger
            .filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.MENSUALITES }
            .sumOf { it.amount }
        val totalExtraIncomeAll = base.ledger
            .filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.EXTRAS }
            .sumOf { it.amount }
        val totalOtherIncomeAll = base.ledger
            .filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.AUTRES_RECETTES }
            .sumOf { it.amount }
        val totalIncomeAll = totalMonthlyIncomeAll + totalExtraIncomeAll + totalOtherIncomeAll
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
            MonthlyCashflowPoint(mk, MonthUtils.formatMonthShort(mk), inc, exp)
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
            selectedYear = selectedYear,
            searchQuery = filters.query,
            residentFilter = filters.residentFilter,
            selectedBuilding = activeBuildingFilter,
            availableBuildings = availableBuildings,
            accountingFilter = _accountingFilter.value,
            selectedAccountingGroups = filters.selectedAccountingGroups,
            residents = base.residents,
            residentSummaries = summaries,
            filteredSummaries = filteredSummaries,
            arrearsSummaries = arrearsList,
            payments = base.payments,
            ledgerEntries = base.ledger,
            filteredLedgerEntries = filteredLedger,
            extraSummaries = extraSummaries,
            totalExtrasCollected = extraSummaries.sumOf { it.collectedAmount },
            totalExtrasExpected = extraSummaries.sumOf { it.expectedTotal },
            totalExtrasRemaining = extraSummaries.sumOf { it.remainingAmount },
            activeExtrasCount = extraSummaries.count { it.assessment.urgency != ExtraUrgency.CLOTURE.name },
            reminderLogs = reminders,
            syncLogs = syncLogs,
            attachments = attachments,
            pendingSyncCount = filters.pendingCount,
            syncState = syncState,
            cloudUserEmail = cloud.email,
            cloudUserDisplayName = cloud.displayName,
            isCloudSignedIn = cloud.isSignedIn,
            isCloudBusy = cloud.isBusy,
            cloudStatusMessage = cloud.statusMessage,
            pendingCloudChangesCount = run {
                val lastTs = base.settings.lastCloudBackupTimestamp
                base.residents.count { it.updatedAt > lastTs } +
                    base.payments.count { it.updatedAt > lastTs } +
                    base.ledger.count { it.updatedAt > lastTs } +
                    extraAssessments.count { it.updatedAt > lastTs } +
                    extraContributions.count { it.updatedAt > lastTs } +
                    attachments.count { it.updatedAt > lastTs }
            },
            lastCloudDiffSummary = base.settings.lastCloudSyncSummary.takeIf { it.isNotBlank() },
            netBalance = totalIncomeAll - totalExpenseAll,
            totalIncomeAllTime = totalIncomeAll,
            totalMonthlyIncomeAllTime = totalMonthlyIncomeAll,
            totalExtraIncomeAllTime = totalExtraIncomeAll,
            totalOtherIncomeAllTime = totalOtherIncomeAll,
            totalExpenseAllTime = totalExpenseAll,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            monthExpectedDues = monthExpected,
            monthCollectedDues = monthCollected,
            yearTotalCollectedDues = summaries.sumOf { it.yearPaidAmount },
            yearTotalExpectedDues = summaries.sumOf { it.yearExpectedAmount },
            totalArrearsAmount = arrearsList.sumOf { it.totalArrears },
            unpaidResidentsCount = arrearsList.size,
            totalUnpaidMonthsCount = arrearsList.sumOf { it.unpaidMonths.size },
            cashflowSeries = cashflowSeries,
            expenseBreakdown = breakdown,
            isReady = isReady
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SyndicUiState()
    )

    // --- Actions de filtre & navigation mois ---
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setResidentFilter(filter: ResidentFilter) { _residentFilter.value = filter }
    fun setBuildingFilter(building: String?) { _selectedBuilding.value = building }
    fun setAccountingFilter(filter: AccountingFilter) {
        _accountingFilter.value = filter
        _selectedAccountingGroups.value = when (filter) {
            AccountingFilter.TOUT -> AccountingCategoryGroup.entries.toSet()
            AccountingFilter.RECETTES -> setOf(
                AccountingCategoryGroup.MENSUALITES,
                AccountingCategoryGroup.EXTRAS,
                AccountingCategoryGroup.AUTRES_RECETTES
            )
            AccountingFilter.DEPENSES -> setOf(AccountingCategoryGroup.DEPENSES)
        }
    }
    fun toggleAccountingGroup(group: AccountingCategoryGroup) {
        val current = _selectedAccountingGroups.value
        _selectedAccountingGroups.value = if (group in current) current - group else current + group
    }
    fun selectAllAccountingGroups() {
        _selectedAccountingGroups.value = AccountingCategoryGroup.entries.toSet()
    }
    fun shiftSelectedMonth(delta: Int) {
        _selectedMonthKey.value = MonthUtils.offsetMonth(_selectedMonthKey.value, delta)
    }

    // --- CRUD Voisins ---
    fun saveResident(
        existingSyncId: String?,
        apartmentNumber: String,
        building: String,
        floor: Int,
        fullName: String,
        tenantName: String,
        phone: String,
        email: String,
        residentType: ResidentType,
        monthlyFee: Double,
        moveInDate: String,
        notes: String,
        colorTagHex: String,
        newAttachmentUris: List<Uri> = emptyList()
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            val saved = repository.saveResident(
                existingSyncId, apartmentNumber, building, floor, fullName, tenantName,
                phone, email, residentType, monthlyFee, moveInDate, notes, colorTagHex, role
            )
            var attachedCount = 0
            for (uri in newAttachmentUris) {
                val res = AttachmentStorage.importFromUri(
                    context = getApplication(),
                    uri = uri,
                    ownerType = "RESIDENT",
                    ownerSyncId = saved.syncId,
                    originRole = role
                )
                res.onSuccess {
                    repository.saveAttachment(it)
                    attachedCount++
                }.onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Impossible d'ajouter une pièce jointe.")
                }
            }
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit(
                buildString {
                    append(if (existingSyncId == null) "Voisin ajouté hors ligne." else "Fiche voisin mise à jour.")
                    if (attachedCount > 0) append(" ($attachedCount photo(s)/pièce(s) jointe(s))")
                }
            )
        }
    }

    fun addAttachmentsFromUris(ownerType: String, ownerSyncId: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            var added = 0
            for (uri in uris) {
                val res = AttachmentStorage.importFromUri(
                    context = getApplication(),
                    uri = uri,
                    ownerType = ownerType,
                    ownerSyncId = ownerSyncId,
                    originRole = role
                )
                res.onSuccess {
                    repository.saveAttachment(it)
                    added++
                }.onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Fichier refusé.")
                }
            }
            if (added > 0) {
                syncCoordinator.notifyLocalChange()
                maybeAutoCloudBackup()
                _toastMessage.tryEmit("$added pièce(s) jointe(s) ajoutée(s) et prête(s) à synchroniser.")
            }
        }
    }

    fun deleteAttachment(attachment: AttachmentEntity) {
        viewModelScope.launch {
            repository.deleteAttachment(attachment, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Pièce jointe supprimée.")
        }
    }

    fun deleteResident(resident: ResidentEntity) {
        viewModelScope.launch {
            repository.deleteResident(resident, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Voisin ${resident.fullName} supprimé.")
        }
    }

    // --- Paiements mensuels ---
    fun recordPayment(
        resident: ResidentEntity,
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        payerName: String = resident.occupantName(),
        paymentDateMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            val payment = repository.recordPayment(
                resident, periodMonth, amountPaid, method, role, notes, payerName, paymentDateMillis
            )
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Paiement enregistré · Reçu ${payment.receiptRef}")
        }
    }

    fun recordMultiplePayments(
        resident: ResidentEntity,
        allocations: List<Pair<String, Double>>,
        method: PaymentMethod,
        notes: String,
        payerName: String = resident.occupantName(),
        paymentDateMillis: Long = System.currentTimeMillis()
    ) {
        if (allocations.isEmpty()) return
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            val currency = uiState.value.settings.currencySymbol
            val payments = repository.recordMultiplePayments(
                resident = resident,
                allocations = allocations,
                method = method,
                collectedByRole = role,
                notes = notes,
                payerName = payerName,
                paymentDateMillis = paymentDateMillis
            )
            if (payments.isNotEmpty()) {
                syncCoordinator.notifyLocalChange()
                maybeAutoCloudBackup()
                val total = payments.sumOf { it.amountPaid }
                val message = if (payments.size == 1) {
                    "Paiement enregistré · Reçu ${payments.first().receiptRef}"
                } else {
                    "${payments.size} mensualités enregistrées (${Formatters.money(total, currency)})"
                }
                _toastMessage.tryEmit(message)
            }
        }
    }

    fun updatePayment(
        existing: PaymentEntity,
        resident: ResidentEntity,
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        payerName: String,
        paymentDateMillis: Long
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            repository.updatePayment(
                existing = existing,
                resident = resident,
                periodMonth = periodMonth,
                amountPaid = amountPaid,
                method = method,
                notes = notes,
                payerName = payerName,
                paymentDateMillis = paymentDateMillis,
                originRole = role
            )
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Paiement mis à jour (${Formatters.dateShort(paymentDateMillis)}).")
        }
    }

    fun deletePayment(payment: PaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Paiement annulé.")
        }
    }

    // --- Cotisations hors mensualités (Urgences / Citernes d'eau / Réparations) ---
    fun saveExtraAssessment(
        existing: ExtraAssessmentEntity?,
        title: String,
        category: ExtraCategory,
        urgency: ExtraUrgency,
        description: String,
        totalTargetAmount: Double,
        perResidentAmount: Double,
        targetScope: String,
        participantIdsCsv: String,
        createdAtMillis: Long? = null
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            repository.saveExtraAssessment(
                existing, title, category, urgency, description,
                totalTargetAmount, perResidentAmount, targetScope, participantIdsCsv, role, createdAtMillis
            )
            preferences.addSavedExtraTitle(title)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit(
                if (existing == null) "Collecte exceptionnelle créée !" else "Collecte mise à jour."
            )
        }
    }

    fun removeSavedExtraTitle(title: String) {
        viewModelScope.launch {
            preferences.removeSavedExtraTitle(title)
            maybeAutoCloudBackup(reason = "intitulés mis à jour")
        }
    }

    fun toggleExtraUrgency(assessment: ExtraAssessmentEntity, urgency: ExtraUrgency) {
        viewModelScope.launch {
            repository.toggleExtraUrgency(assessment, urgency, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Statut : ${urgency.labelFr}")
        }
    }

    fun deleteExtraAssessment(assessment: ExtraAssessmentEntity) {
        viewModelScope.launch {
            repository.deleteExtraAssessment(assessment, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Collecte supprimée.")
        }
    }

    fun recordExtraContribution(
        assessment: ExtraAssessmentEntity,
        resident: ResidentEntity,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        paymentDateMillis: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            val contrib = repository.recordExtraContribution(
                assessment, resident, amountPaid, method, uiState.value.settings.userRole, notes, paymentDateMillis
            )
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Participation enregistrée · ${contrib.receiptRef}")
        }
    }

    fun updateExtraContribution(
        existing: ExtraContributionEntity,
        assessment: ExtraAssessmentEntity,
        resident: ResidentEntity,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        paymentDateMillis: Long
    ) {
        viewModelScope.launch {
            repository.updateExtraContribution(
                existing = existing,
                assessment = assessment,
                resident = resident,
                amountPaid = amountPaid,
                method = method,
                notes = notes,
                paymentDateMillis = paymentDateMillis,
                originRole = uiState.value.settings.userRole
            )
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Participation mise à jour (${Formatters.dateShort(paymentDateMillis)}).")
        }
    }

    fun deleteExtraContribution(contrib: ExtraContributionEntity) {
        viewModelScope.launch {
            repository.deleteExtraContribution(contrib, uiState.value.settings.userRole)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Participation annulée.")
        }
    }

    fun recordExtraExpenseInvoice(
        assessment: ExtraAssessmentEntity,
        actualCost: Double,
        method: PaymentMethod,
        supplierRef: String,
        newAttachmentUris: List<Uri> = emptyList(),
        invoiceDateMillis: Long? = null
    ) {
        viewModelScope.launch {
            val role = uiState.value.settings.userRole
            val ledgerEntry = repository.recordExtraExpenseInvoice(
                assessment, actualCost, method, supplierRef, role, invoiceDateMillis
            )
            var attachedCount = 0
            for (uri in newAttachmentUris) {
                val res = AttachmentStorage.importFromUri(
                    context = getApplication(),
                    uri = uri,
                    ownerType = "LEDGER",
                    ownerSyncId = ledgerEntry.syncId,
                    originRole = role
                )
                res.onSuccess {
                    repository.saveAttachment(it)
                    attachedCount++
                }.onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Impossible d'ajouter une pièce jointe.")
                }
            }
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit(
                buildString {
                    append("Facture fournisseur ajoutée en comptabilité.")
                    if (attachedCount > 0) append(" ($attachedCount justificatif(s) joint(s))")
                }
            )
        }
    }

    fun sendExtraSmsReminder(context: Context, assessment: ExtraAssessmentEntity, participant: ExtraParticipantSummary) {
        val settings = uiState.value.settings
        val smsBody = Formatters.buildExtraSmsReminder(
            residentName = participant.resident.fullName,
            apartmentNumber = participant.resident.apartmentNumber,
            residenceName = settings.residenceName,
            assessmentTitle = assessment.title,
            amountDue = participant.remainingAmount,
            currency = settings.currencySymbol
        )
        viewModelScope.launch {
            repository.logReminder(participant.resident, participant.remainingAmount, "SMS", smsBody)
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${participant.resident.phone}")
            putExtra("sms_body", smsBody)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { _toastMessage.tryEmit("Aucune application SMS disponible.") }
    }

    fun addCustomCategory(label: String, type: LedgerType): String {
        val current = uiState.value.settings.customCategories
        val trimmed = label.trim()
        val existingByLabel = current.firstOrNull {
            it.type == type && it.label.equals(trimmed, ignoreCase = true)
        }
        if (existingByLabel != null) return existingByLabel.key
        val key = LedgerCategoryResolver.createKey(
            label = trimmed,
            existingKeys = current.map { it.key }.toSet()
        )
        val updated = current + CustomLedgerCategory(key = key, label = trimmed, type = type)
        viewModelScope.launch {
            preferences.setCustomCategories(updated)
            maybeAutoCloudBackup(reason = "catégorie ajoutée")
            _toastMessage.tryEmit("Catégorie « $trimmed » ajoutée.")
        }
        return key
    }

    fun deleteCustomCategory(category: CustomLedgerCategory) {
        val role = uiState.value.settings.userRole
        if (role != UserRole.SYNDIC) {
            _toastMessage.tryEmit("Action réservée à l'administrateur (Syndic).")
            return
        }
        val current = uiState.value.settings.customCategories
        val updated = current.filterNot { it.key == category.key }
        viewModelScope.launch {
            preferences.setCustomCategories(updated)
            maybeAutoCloudBackup(reason = "catégorie supprimée")
            _toastMessage.tryEmit("Catégorie « ${category.label} » supprimée.")
        }
    }

    // --- Comptabilité ---
    fun saveLedgerEntry(
        existing: LedgerEntryEntity?,
        type: LedgerType,
        categoryKey: String,
        title: String,
        description: String,
        amount: Double,
        method: PaymentMethod,
        receiptRef: String,
        newAttachmentUris: List<Uri> = emptyList(),
        entryDateMillis: Long? = null
    ) {
        val role = uiState.value.settings.userRole
        if (role != UserRole.SYNDIC) {
            _toastMessage.tryEmit("Action réservée à l'administrateur (Syndic).")
            return
        }
        viewModelScope.launch {
            val saved = repository.saveLedgerEntry(
                existing, type, categoryKey, title, description, amount, method, receiptRef, role, entryDateMillis
            )
            if (existing?.linkedPaymentSyncId.isNullOrBlank()) {
                preferences.addSavedLedgerTitle(title)
            }
            var attachedCount = 0
            for (uri in newAttachmentUris) {
                val res = AttachmentStorage.importFromUri(
                    context = getApplication(),
                    uri = uri,
                    ownerType = "LEDGER",
                    ownerSyncId = saved.syncId,
                    originRole = role
                )
                res.onSuccess {
                    repository.saveAttachment(it)
                    attachedCount++
                }.onFailure { err ->
                    _toastMessage.tryEmit(err.message ?: "Pièce jointe refusée.")
                }
            }
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit(
                buildString {
                    append(if (type == LedgerType.RECETTE) "Recette enregistrée." else "Dépense enregistrée.")
                    if (attachedCount > 0) append(" ($attachedCount justificatif(s) joint(s))")
                }
            )
        }
    }

    fun removeSavedLedgerTitle(title: String) {
        viewModelScope.launch {
            preferences.removeSavedLedgerTitle(title)
            maybeAutoCloudBackup(reason = "intitulés mis à jour")
        }
    }

    fun deleteLedgerEntry(entry: LedgerEntryEntity) {
        val role = uiState.value.settings.userRole
        if (role != UserRole.SYNDIC) {
            _toastMessage.tryEmit("Action réservée à l'administrateur (Syndic).")
            return
        }
        viewModelScope.launch {
            repository.deleteLedgerEntry(entry, role)
            syncCoordinator.notifyLocalChange()
            maybeAutoCloudBackup()
            _toastMessage.tryEmit("Écriture supprimée.")
        }
    }

    fun uploadAccountingReportToCloud(
        report: GeneratedReport,
        onResult: (Boolean, String) -> Unit
    ) {
        if (uiState.value.settings.userRole != UserRole.SYNDIC) {
            val msg = "Action réservée à l'administrateur (Syndic)."
            _toastMessage.tryEmit(msg)
            onResult(false, msg)
            return
        }
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            val msg = "Connectez-vous avec Google pour enregistrer le rapport en ligne."
            _toastMessage.tryEmit(msg)
            onResult(false, msg)
            return
        }
        viewModelScope.launch {
            cloudBackupRepo.uploadReportToCloud(report).onSuccess { storedFull ->
                AccountingReportExporter.markUploadedOnline(getApplication(), report.fileName)
                val msg = if (storedFull) {
                    "Rapport enregistré en ligne sur votre compte Google."
                } else {
                    "Métadonnées du rapport enregistrées en ligne (fichier > 512 Ko conservé localement)."
                }
                _toastMessage.tryEmit(msg)
                onResult(true, msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Échec de l'enregistrement en ligne du rapport."
                _toastMessage.tryEmit(msg)
                onResult(false, msg)
            }
        }
    }

    // --- Rappels & Notifications ---
    fun sendReminderNotification(context: Context, summary: ResidentMonthSummary) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val monthsLabel = summary.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) }
            val title = "Rappel impayé · Apt. ${summary.resident.apartmentNumber}"
            val body = "${summary.resident.fullName} — ${Formatters.money(summary.totalArrears, settings.currencySymbol)} dus ($monthsLabel)."
            val posted = NotificationHelper.showReminderNotification(context, title, body, summary.resident.syncId.hashCode())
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

    fun verifyAdminPin(pin: String): Boolean {
        val settings = uiState.value.settings
        if (!settings.isRoleLockEnabled) return true
        return AdminPinHelper.verifyPin(pin, settings.adminPinSalt, settings.adminPinHash)
    }

    fun setAdminPin(newPin: String): String? {
        if (!AdminPinHelper.isValidPinFormat(newPin)) {
            return "Choisissez un code de 4 à 8 chiffres."
        }
        val salt = AdminPinHelper.generateSaltHex()
        val hash = AdminPinHelper.hashPin(newPin, salt)
        viewModelScope.launch {
            preferences.setAdminPin(hash, salt)
            _toastMessage.tryEmit("Code admin activé. Synchronisez avec le gardien pour verrouiller son téléphone.")
        }
        return null
    }

    fun changeAdminPin(currentPin: String, newPin: String): String? {
        if (!verifyAdminPin(currentPin)) {
            return "Code admin actuel incorrect."
        }
        return setAdminPin(newPin)
    }

    fun removeAdminPin(currentPin: String): String? {
        if (!verifyAdminPin(currentPin)) {
            return "Code admin actuel incorrect."
        }
        viewModelScope.launch {
            preferences.clearAdminPin()
            _toastMessage.tryEmit("Protection par code admin désactivée.")
        }
        return null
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
            maybeAutoCloudBackup(reason = "paramètres mis à jour")
            _toastMessage.tryEmit("Paramètres enregistrés.")
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSyncEnabled(enabled) }
    }

    fun setAutoCloudBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoCloudBackupEnabled(enabled)
            if (enabled) {
                maybeAutoCloudBackup(onlyIfPending = true, skipIfLocalEmpty = true)
            }
        }
    }

    // --- Sauvegarde Cloud (Compte Google + Firestore) ---
    fun syncCloudUser(user: FirebaseUser?, triggerAutoBackup: Boolean = true) {
        val wasSignedIn = _cloudState.value.isSignedIn
        _cloudState.value = _cloudState.value.copy(
            isSignedIn = user != null,
            email = user?.email,
            displayName = user?.displayName,
            statusMessage = if (user != null) {
                "Connecté : ${user.email ?: user.displayName ?: "Compte Google"}"
            } else {
                "Non connecté · Activez le compte Google pour sauvegarder en ligne."
            }
        )
        if (triggerAutoBackup && user != null && !wasSignedIn && _isReady.value) {
            maybeAutoCloudBackup(onlyIfPending = true, skipIfLocalEmpty = true)
        }
    }

    fun onCloudUserSignedIn(user: FirebaseUser) {
        syncCloudUser(user, triggerAutoBackup = false)
        _toastMessage.tryEmit("Connecté au compte Google (${user.email ?: "OK"}).")
        maybeAutoCloudBackup(onlyIfPending = true, skipIfLocalEmpty = true)
    }

    fun onCloudSignedOut() {
        syncCloudUser(null, triggerAutoBackup = false)
        _toastMessage.tryEmit("Compte Google déconnecté.")
    }

    fun showToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    private fun hasPendingCloudRecords(
        lastTs: Long,
        snapshot: com.example.data.repository.SyncDeltaSnapshot
    ): Boolean {
        if (lastTs <= 0L) return true
        return snapshot.residents.any { it.updatedAt > lastTs } ||
            snapshot.payments.any { it.updatedAt > lastTs } ||
            snapshot.ledgerEntries.any { it.updatedAt > lastTs } ||
            snapshot.extraAssessments.any { it.updatedAt > lastTs } ||
            snapshot.extraContributions.any { it.updatedAt > lastTs } ||
            snapshot.attachments.any { it.updatedAt > lastTs }
    }

    private fun isLocalDataEmpty(
        snapshot: com.example.data.repository.SyncDeltaSnapshot,
        settings: AppSettings
    ): Boolean {
        return snapshot.residents.isEmpty() &&
            snapshot.payments.isEmpty() &&
            snapshot.ledgerEntries.isEmpty() &&
            snapshot.extraAssessments.isEmpty() &&
            snapshot.extraContributions.isEmpty() &&
            snapshot.attachments.isEmpty() &&
            settings.customCategories.isEmpty() &&
            settings.savedLedgerTitles.isEmpty() &&
            settings.savedExtraTitles.isEmpty()
    }

    private fun maybeAutoCloudBackup(
        onlyIfPending: Boolean = false,
        skipIfLocalEmpty: Boolean = false,
        reason: String? = null
    ) {
        if (!autoBackupRunning.compareAndSet(false, true)) {
            if (!onlyIfPending) {
                autoBackupQueued.set(true)
            }
            return
        }
        viewModelScope.launch {
            var currentOnlyIfPending = onlyIfPending
            var currentReason = reason
            try {
                do {
                    autoBackupQueued.set(false)
                    val settings = preferences.settingsFlow.first()
                    if (!settings.autoCloudBackupEnabled) break
                    if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) break
                    if (_cloudState.value.isBusy) break

                    cloudOpMutex.withLock {
                        val freshSettings = preferences.settingsFlow.first()
                        if (!freshSettings.autoCloudBackupEnabled) return@withLock
                        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) return@withLock
                        val prevTs = freshSettings.lastCloudBackupTimestamp
                        val snapshot = repository.getSnapshotForSync(fullSync = true)
                        if (skipIfLocalEmpty && prevTs <= 0L && isLocalDataEmpty(snapshot, freshSettings)) {
                            return@withLock
                        }
                        if (currentOnlyIfPending && !hasPendingCloudRecords(prevTs, snapshot)) {
                            return@withLock
                        }
                        cloudBackupRepo.uploadFullBackup(snapshot, freshSettings).onSuccess { stats ->
                            val rawSummary = buildCloudDiffSummary(prevTs, snapshot, stats)
                            val summary = if (currentReason != null && rawSummary.startsWith("Aucun nouveau changement")) {
                                "Sauvegarde automatique effectuée ($currentReason)."
                            } else {
                                rawSummary
                            }
                            preferences.setLastCloudBackupStatus(stats.backupTimestamp, summary)
                            _cloudState.value = _cloudState.value.copy(statusMessage = summary)
                        }
                    }
                    currentOnlyIfPending = false
                    currentReason = null
                } while (autoBackupQueued.get())
            } finally {
                autoBackupRunning.set(false)
                if (autoBackupQueued.getAndSet(false)) {
                    maybeAutoCloudBackup(onlyIfPending = false, reason = "modifications récentes")
                }
            }
        }
    }

    private fun buildCloudDiffSummary(
        prevTs: Long,
        snapshot: com.example.data.repository.SyncDeltaSnapshot,
        stats: com.example.cloud.CloudBackupStats
    ): String {
        val extraNote = if (stats.skippedLargeAttachments > 0) {
            " (${stats.skippedLargeAttachments} fichier(s) trop lourd(s) ignoré(s))"
        } else ""
        if (prevTs <= 0L) {
            return "Première synchronisation : ${stats.recordsUploaded} fiche(s), ${stats.attachmentsUploaded} pièce(s)$extraNote."
        }
        val newRes = snapshot.residents.count { it.updatedAt > prevTs }
        val newPay = snapshot.payments.count { it.updatedAt > prevTs }
        val newLed = snapshot.ledgerEntries.count { it.updatedAt > prevTs }
        val newExt = snapshot.extraAssessments.count { it.updatedAt > prevTs } +
            snapshot.extraContributions.count { it.updatedAt > prevTs }
        val newAtt = snapshot.attachments.count { it.updatedAt > prevTs }
        val total = newRes + newPay + newLed + newExt + newAtt
        if (total == 0) {
            return "Aucun nouveau changement depuis la dernière synchronisation (${Formatters.dateTime(prevTs)})."
        }
        val parts = buildList {
            if (newRes > 0) add("+$newRes voisin(s)")
            if (newPay > 0) add("+$newPay paiement(s)")
            if (newLed > 0) add("+$newLed écriture(s)")
            if (newExt > 0) add("+$newExt extra(s)")
            if (newAtt > 0) add("+$newAtt photo(s)/pièce(s)")
        }
        return "$total nouveau(x) changement(s) envoyé(s) : ${parts.joinToString(", ")}$extraNote."
    }

    fun backupToCloudNow() {
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            _toastMessage.tryEmit("Connectez-vous d'abord avec Google.")
            return
        }
        viewModelScope.launch {
            cloudOpMutex.withLock {
                _cloudState.value = _cloudState.value.copy(isBusy = true, statusMessage = "Synchronisation Google en cours…")
                val settings = preferences.settingsFlow.first()
                val prevTs = settings.lastCloudBackupTimestamp
                val snapshot = repository.getSnapshotForSync(fullSync = true)
                val result = cloudBackupRepo.uploadFullBackup(snapshot, settings)
                result.onSuccess { stats ->
                    val summary = buildCloudDiffSummary(prevTs, snapshot, stats)
                    preferences.setLastCloudBackupStatus(stats.backupTimestamp, summary)
                    _cloudState.value = _cloudState.value.copy(isBusy = false, statusMessage = summary)
                    _toastMessage.tryEmit(summary)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Échec de la synchronisation Google."
                    _cloudState.value = _cloudState.value.copy(isBusy = false, statusMessage = msg)
                    _toastMessage.tryEmit(msg)
                }
            }
        }
    }

    fun restoreFromCloudNow() {
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            _toastMessage.tryEmit("Connectez-vous d'abord avec Google.")
            return
        }
        viewModelScope.launch {
            cloudOpMutex.withLock {
                _cloudState.value = _cloudState.value.copy(isBusy = true, statusMessage = "Récupération depuis Google…")
                val result = cloudBackupRepo.downloadFullBackup()
                result.onSuccess { payload ->
                    var filesRestored = 0
                    for (att in payload.snapshot.attachments.filter { !it.isDeleted }) {
                        val b64 = payload.attachmentsBase64[att.syncId] ?: continue
                        val written = AttachmentStorage.writeBase64FromSync(getApplication(), att.localFileName, b64)
                        if (written != null) filesRestored++
                    }
                    val merged = repository.mergeIncomingSnapshot(payload.snapshot)
                    val curSettings = preferences.settingsFlow.first()
                    if (!payload.residenceName.isNullOrBlank()) {
                        preferences.updateResidenceInfo(
                            name = payload.residenceName,
                            address = payload.residenceAddress ?: curSettings.residenceAddress,
                            defaultFee = payload.defaultMonthlyFee ?: curSettings.defaultMonthlyFee,
                            currency = payload.currencySymbol ?: curSettings.currencySymbol
                        )
                    }
                    var prefsRestored = 0
                    val remoteCategories = AppSettingsJson.decodeCustomCategories(payload.customCategoriesJson)
                    if (remoteCategories.isNotEmpty()) {
                        val mergedCategories = AppSettingsJson.mergeCustomCategories(remoteCategories, curSettings.customCategories)
                        if (mergedCategories != curSettings.customCategories) {
                            preferences.setCustomCategories(mergedCategories)
                            prefsRestored++
                        }
                    }
                    val remoteLedgerTitles = AppSettingsJson.decodeStringList(payload.savedLedgerTitlesJson)
                    if (remoteLedgerTitles.isNotEmpty()) {
                        val mergedLedgerTitles = SavedTitleHelper.merge(remoteLedgerTitles, curSettings.savedLedgerTitles)
                        if (mergedLedgerTitles != curSettings.savedLedgerTitles) {
                            preferences.setSavedLedgerTitles(mergedLedgerTitles)
                            prefsRestored++
                        }
                    }
                    val remoteExtraTitles = AppSettingsJson.decodeStringList(payload.savedExtraTitlesJson)
                    if (remoteExtraTitles.isNotEmpty()) {
                        val mergedExtraTitles = SavedTitleHelper.merge(remoteExtraTitles, curSettings.savedExtraTitles)
                        if (mergedExtraTitles != curSettings.savedExtraTitles) {
                            preferences.setSavedExtraTitles(mergedExtraTitles)
                            prefsRestored++
                        }
                    }
                    val summary = if (merged.totalApplied == 0 && filesRestored == 0 && prefsRestored == 0) {
                        "Déjà à jour · Aucune nouveauté reçue depuis Google."
                    } else {
                        buildString {
                            append("Reçu depuis Google : +${merged.residentsApplied} voisin(s), +${merged.paymentsApplied} paiement(s), +${merged.ledgerApplied} écriture(s), +$filesRestored photo(s)/pièce(s)")
                            if (prefsRestored > 0) append(", catégories & intitulés synchronisés")
                            append(".")
                        }
                    }
                    preferences.setLastCloudBackupStatus(System.currentTimeMillis(), summary)
                    _cloudState.value = _cloudState.value.copy(isBusy = false, statusMessage = summary)
                    _toastMessage.tryEmit(summary)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Échec de la restauration Google."
                    _cloudState.value = _cloudState.value.copy(isBusy = false, statusMessage = msg)
                    _toastMessage.tryEmit(msg)
                }
            }
        }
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
        val selectedBuilding: String?,
        val selectedAccountingGroups: Set<AccountingCategoryGroup>,
        val pendingCount: Int
    )

    private data class AuxBundle(
        val reminders: List<ReminderLogEntity>,
        val syncLogs: List<SyncLogEntity>,
        val syncState: SyncUiState,
        val attachments: List<AttachmentEntity>,
        val cloud: CloudUiState
    )

    private data class CloudUiState(
        val isSignedIn: Boolean = false,
        val email: String? = null,
        val displayName: String? = null,
        val isBusy: Boolean = false,
        val statusMessage: String? = null
    )
}
