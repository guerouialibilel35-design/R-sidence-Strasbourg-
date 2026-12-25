package com.example.data.repository

import com.example.data.local.SeedDataProvider
import com.example.data.local.SyndicDatabase
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.MonthStatus
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ReminderLogEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentType
import com.example.data.model.SyncLogEntity
import com.example.data.model.UserRole
import com.example.util.Formatters
import com.example.util.MonthUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

data class ResidentMonthSummary(
    val resident: ResidentEntity,
    val selectedMonthKey: String,
    val paidForMonth: Double,
    val remainingForMonth: Double,
    val statusForMonth: MonthStatus,
    val totalArrears: Double,
    val unpaidMonths: List<String>,
    val totalPaidAllTime: Double
)

data class MonthlyCashflowPoint(
    val monthKey: String,
    val shortLabel: String,
    val income: Double,
    val expense: Double
)

data class CategoryBreakdown(
    val category: LedgerCategory,
    val amount: Double,
    val share: Float
)

data class SyncDeltaSnapshot(
    val residents: List<ResidentEntity>,
    val payments: List<PaymentEntity>,
    val ledgerEntries: List<LedgerEntryEntity>
)

data class MergeResult(
    val residentsApplied: Int,
    val paymentsApplied: Int,
    val ledgerApplied: Int
) {
    val totalApplied: Int get() = residentsApplied + paymentsApplied + ledgerApplied
}

class SyndicRepository(private val database: SyndicDatabase) {

    private val residentDao = database.residentDao()
    private val paymentDao = database.paymentDao()
    private val ledgerDao = database.ledgerDao()
    private val reminderLogDao = database.reminderLogDao()
    private val syncLogDao = database.syncLogDao()

    val residentsFlow: Flow<List<ResidentEntity>> = residentDao.observeActiveResidents()
    val paymentsFlow: Flow<List<PaymentEntity>> = paymentDao.observeActivePayments()
    val ledgerEntriesFlow: Flow<List<LedgerEntryEntity>> = ledgerDao.observeActiveEntries()
    val reminderLogsFlow: Flow<List<ReminderLogEntity>> = reminderLogDao.observeLogs()
    val syncLogsFlow: Flow<List<SyncLogEntity>> = syncLogDao.observeLogs()

    val pendingSyncCountFlow: Flow<Int> = combine(
        residentDao.observePendingCount(),
        paymentDao.observePendingCount(),
        ledgerDao.observePendingCount()
    ) { r, p, l -> r + p + l }

    suspend fun ensureSeeded(force: Boolean = false) {
        SeedDataProvider.seedIfEmpty(database, forceSeed = force)
    }

    suspend fun clearAllData() {
        residentDao.clearAll()
        paymentDao.clearAll()
        ledgerDao.clearAll()
        reminderLogDao.clearAll()
        syncLogDao.clearAll()
    }

    suspend fun saveResident(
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
        notes: String,
        originRole: UserRole
    ): ResidentEntity {
        val entity = ResidentEntity(
            syncId = existingSyncId ?: UUID.randomUUID().toString(),
            apartmentNumber = apartmentNumber.trim().uppercase(),
            building = building.trim().ifEmpty { "Bât. A" },
            floor = floor,
            fullName = fullName.trim(),
            phone = phone.trim(),
            email = email.trim(),
            residentType = residentType.name,
            monthlyFee = monthlyFee.coerceAtLeast(0.0),
            moveInDate = moveInDate.trim().ifEmpty { "2026-01-01" },
            notes = notes.trim(),
            updatedAt = System.currentTimeMillis(),
            isDeleted = false,
            originDevice = originRole.name,
            isPendingSync = true
        )
        residentDao.upsert(entity)
        return entity
    }

    suspend fun deleteResident(resident: ResidentEntity, originRole: UserRole) {
        val tombstone = resident.copy(
            isDeleted = true,
            updatedAt = System.currentTimeMillis(),
            originDevice = originRole.name,
            isPendingSync = true
        )
        residentDao.upsert(tombstone)
    }

    suspend fun recordPayment(
        resident: ResidentEntity,
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        collectedByRole: UserRole,
        notes: String
    ): PaymentEntity {
        val now = System.currentTimeMillis()
        val paymentId = UUID.randomUUID().toString()
        val receipt = Formatters.buildReceiptRef(periodMonth, resident.apartmentNumber)
        val payment = PaymentEntity(
            syncId = paymentId,
            residentSyncId = resident.syncId,
            periodMonth = periodMonth,
            amountPaid = amountPaid.coerceAtLeast(0.0),
            expectedAmount = resident.monthlyFee,
            paymentDate = now,
            method = method.name,
            receiptRef = receipt,
            collectedByRole = collectedByRole.name,
            notes = notes.trim(),
            updatedAt = now,
            isDeleted = false,
            originDevice = collectedByRole.name,
            isPendingSync = true
        )
        paymentDao.upsert(payment)

        val ledgerEntry = LedgerEntryEntity(
            syncId = "led-$paymentId",
            type = LedgerType.RECETTE.name,
            category = LedgerCategory.COTISATION.name,
            title = "Cotisation ${resident.apartmentNumber} · ${resident.fullName}",
            description = buildString {
                append("Mensualité ${MonthUtils.formatMonthLabel(periodMonth)}")
                if (notes.isNotBlank()) append(" — ${notes.trim()}")
            },
            amount = amountPaid.coerceAtLeast(0.0),
            entryDate = now,
            method = method.name,
            receiptRef = receipt,
            recordedByRole = collectedByRole.name,
            linkedPaymentSyncId = paymentId,
            updatedAt = now,
            isDeleted = false,
            originDevice = collectedByRole.name,
            isPendingSync = true
        )
        ledgerDao.upsert(ledgerEntry)
        return payment
    }

    suspend fun deletePayment(payment: PaymentEntity, originRole: UserRole) {
        val now = System.currentTimeMillis()
        paymentDao.upsert(
            payment.copy(
                isDeleted = true,
                updatedAt = now,
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
        ledgerDao.getByLinkedPaymentId(payment.syncId)?.let { linked ->
            ledgerDao.upsert(
                linked.copy(
                    isDeleted = true,
                    updatedAt = now,
                    originDevice = originRole.name,
                    isPendingSync = true
                )
            )
        }
    }

    suspend fun saveLedgerEntry(
        existing: LedgerEntryEntity?,
        type: LedgerType,
        category: LedgerCategory,
        title: String,
        description: String,
        amount: Double,
        method: PaymentMethod,
        receiptRef: String,
        recordedByRole: UserRole
    ): LedgerEntryEntity {
        val now = System.currentTimeMillis()
        val entry = LedgerEntryEntity(
            syncId = existing?.syncId ?: UUID.randomUUID().toString(),
            type = type.name,
            category = category.name,
            title = title.trim(),
            description = description.trim(),
            amount = amount.coerceAtLeast(0.0),
            entryDate = existing?.entryDate ?: now,
            method = method.name,
            receiptRef = receiptRef.trim(),
            recordedByRole = existing?.recordedByRole ?: recordedByRole.name,
            linkedPaymentSyncId = existing?.linkedPaymentSyncId,
            updatedAt = now,
            isDeleted = false,
            originDevice = recordedByRole.name,
            isPendingSync = true
        )
        ledgerDao.upsert(entry)
        return entry
    }

    suspend fun deleteLedgerEntry(entry: LedgerEntryEntity, originRole: UserRole) {
        ledgerDao.upsert(
            entry.copy(
                isDeleted = true,
                updatedAt = System.currentTimeMillis(),
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
    }

    suspend fun logReminder(
        resident: ResidentEntity,
        amountDue: Double,
        channel: String,
        message: String
    ) {
        reminderLogDao.insert(
            ReminderLogEntity(
                residentSyncId = resident.syncId,
                residentName = resident.fullName,
                apartmentNumber = resident.apartmentNumber,
                amountDue = amountDue,
                channel = channel,
                message = message,
                sentAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun logSyncEvent(
        transport: String,
        direction: String,
        peerName: String,
        recordsCount: Int,
        success: Boolean,
        summary: String
    ) {
        syncLogDao.insert(
            SyncLogEntity(
                timestamp = System.currentTimeMillis(),
                transport = transport,
                direction = direction,
                peerName = peerName,
                recordsCount = recordsCount,
                success = success,
                summary = summary
            )
        )
    }

    // --- Export / Import pour synchronisation temps réel P2P ---

    suspend fun getSnapshotForSync(fullSync: Boolean): SyncDeltaSnapshot {
        return if (fullSync) {
            SyncDeltaSnapshot(
                residents = residentDao.getAllForFullSync(),
                payments = paymentDao.getAllForFullSync(),
                ledgerEntries = ledgerDao.getAllForFullSync()
            )
        } else {
            SyncDeltaSnapshot(
                residents = residentDao.getPending(),
                payments = paymentDao.getPending(),
                ledgerEntries = ledgerDao.getPending()
            )
        }
    }

    suspend fun markSnapshotSynced(snapshot: SyncDeltaSnapshot) {
        if (snapshot.residents.isNotEmpty()) residentDao.markSynced(snapshot.residents.map { it.syncId })
        if (snapshot.payments.isNotEmpty()) paymentDao.markSynced(snapshot.payments.map { it.syncId })
        if (snapshot.ledgerEntries.isNotEmpty()) ledgerDao.markSynced(snapshot.ledgerEntries.map { it.syncId })
    }

    suspend fun mergeIncomingSnapshot(remote: SyncDeltaSnapshot): MergeResult {
        var rApplied = 0
        var pApplied = 0
        var lApplied = 0

        for (r in remote.residents) {
            val local = residentDao.getById(r.syncId)
            if (local == null || r.updatedAt > local.updatedAt) {
                residentDao.upsert(r.copy(isPendingSync = false))
                rApplied++
            }
        }
        for (p in remote.payments) {
            val local = paymentDao.getById(p.syncId)
            if (local == null || p.updatedAt > local.updatedAt) {
                paymentDao.upsert(p.copy(isPendingSync = false))
                pApplied++
            }
        }
        for (l in remote.ledgerEntries) {
            val local = ledgerDao.getById(l.syncId)
            if (local == null || l.updatedAt > local.updatedAt) {
                ledgerDao.upsert(l.copy(isPendingSync = false))
                lApplied++
            }
        }
        return MergeResult(rApplied, pApplied, lApplied)
    }
}
