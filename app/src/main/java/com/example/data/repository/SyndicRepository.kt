package com.example.data.repository

import com.example.data.local.SeedDataProvider
import com.example.data.local.SyndicDatabase
import com.example.data.model.AttachmentEntity
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.ExtraUrgency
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
import com.example.data.model.occupantName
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
    val totalPaidAllTime: Double,
    // Progression sur 1 année (12 mois de l'année sélectionnée)
    val selectedYear: Int,
    val yearPaidAmount: Double,
    val yearExpectedAmount: Double,
    val yearPaidMonthsCount: Int,
    val yearMonthsStatuses: List<Pair<String, MonthStatus>>,
    val yearProgress: Float
)

data class ExtraParticipantSummary(
    val resident: ResidentEntity,
    val expectedShare: Double,
    val paidAmount: Double,
    val remainingAmount: Double,
    val status: MonthStatus,
    val contributions: List<ExtraContributionEntity>
)

data class ExtraAssessmentSummary(
    val assessment: ExtraAssessmentEntity,
    val participants: List<ExtraParticipantSummary>,
    val collectedAmount: Double,
    val expectedTotal: Double,
    val remainingAmount: Double,
    val paidCount: Int,
    val partialCount: Int,
    val unpaidCount: Int,
    val progress: Float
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
    val ledgerEntries: List<LedgerEntryEntity>,
    val extraAssessments: List<ExtraAssessmentEntity>,
    val extraContributions: List<ExtraContributionEntity>,
    val attachments: List<AttachmentEntity> = emptyList()
)

data class MergeResult(
    val residentsApplied: Int,
    val paymentsApplied: Int,
    val ledgerApplied: Int,
    val extrasApplied: Int,
    val attachmentsApplied: Int = 0
) {
    val totalApplied: Int get() = residentsApplied + paymentsApplied + ledgerApplied + extrasApplied + attachmentsApplied
}

class SyndicRepository(private val database: SyndicDatabase) {

    private val residentDao = database.residentDao()
    private val paymentDao = database.paymentDao()
    private val ledgerDao = database.ledgerDao()
    private val extraAssessmentDao = database.extraAssessmentDao()
    private val extraContributionDao = database.extraContributionDao()
    private val attachmentDao = database.attachmentDao()
    private val reminderLogDao = database.reminderLogDao()
    private val syncLogDao = database.syncLogDao()

    val residentsFlow: Flow<List<ResidentEntity>> = residentDao.observeActiveResidents()
    val paymentsFlow: Flow<List<PaymentEntity>> = paymentDao.observeActivePayments()
    val ledgerEntriesFlow: Flow<List<LedgerEntryEntity>> = ledgerDao.observeActiveEntries()
    val extraAssessmentsFlow: Flow<List<ExtraAssessmentEntity>> = extraAssessmentDao.observeActiveAssessments()
    val extraContributionsFlow: Flow<List<ExtraContributionEntity>> = extraContributionDao.observeActiveContributions()
    val attachmentsFlow: Flow<List<AttachmentEntity>> = attachmentDao.observeActiveAttachments()
    val reminderLogsFlow: Flow<List<ReminderLogEntity>> = reminderLogDao.observeLogs()
    val syncLogsFlow: Flow<List<SyncLogEntity>> = syncLogDao.observeLogs()

    val pendingSyncCountFlow: Flow<Int> = combine(
        combine(
            residentDao.observePendingCount(),
            paymentDao.observePendingCount(),
            ledgerDao.observePendingCount()
        ) { r, p, l -> r + p + l },
        combine(
            extraAssessmentDao.observePendingCount(),
            extraContributionDao.observePendingCount(),
            attachmentDao.observePendingCount()
        ) { ea, ec, att -> ea + ec + att }
    ) { base, extras -> base + extras }

    suspend fun ensureSeeded(force: Boolean = false) {
        SeedDataProvider.seedIfEmpty(database, forceSeed = force)
    }

    suspend fun clearAllData() {
        residentDao.clearAll()
        paymentDao.clearAll()
        ledgerDao.clearAll()
        extraAssessmentDao.clearAll()
        extraContributionDao.clearAll()
        attachmentDao.clearAll()
        reminderLogDao.clearAll()
        syncLogDao.clearAll()
    }

    suspend fun saveResident(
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
        originRole: UserRole
    ): ResidentEntity {
        val entity = ResidentEntity(
            syncId = existingSyncId ?: UUID.randomUUID().toString(),
            apartmentNumber = apartmentNumber.trim().uppercase(),
            building = building.trim().ifEmpty { "Bloc A" },
            floor = floor,
            fullName = fullName.trim(),
            tenantName = tenantName.trim(),
            phone = phone.trim(),
            email = email.trim(),
            residentType = residentType.name,
            monthlyFee = monthlyFee.coerceAtLeast(0.0),
            moveInDate = moveInDate.trim().ifEmpty { "2026-01-01" },
            notes = notes.trim(),
            colorTagHex = colorTagHex.ifBlank { "#0F5C4D" },
            updatedAt = System.currentTimeMillis(),
            isDeleted = false,
            originDevice = originRole.name,
            isPendingSync = true
        )
        residentDao.upsert(entity)
        return entity
    }

    suspend fun saveAttachment(entity: AttachmentEntity): AttachmentEntity {
        attachmentDao.upsert(entity)
        return entity
    }

    suspend fun deleteAttachment(attachment: AttachmentEntity, originRole: UserRole) {
        attachmentDao.upsert(
            attachment.copy(
                isDeleted = true,
                updatedAt = System.currentTimeMillis(),
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
    }

    suspend fun getAttachmentsForOwner(ownerType: String, ownerSyncId: String): List<AttachmentEntity> {
        return attachmentDao.getForOwner(ownerType, ownerSyncId)
    }

    suspend fun deleteResident(resident: ResidentEntity, originRole: UserRole) {
        residentDao.upsert(
            resident.copy(
                isDeleted = true,
                updatedAt = System.currentTimeMillis(),
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
    }

    suspend fun recordPayment(
        resident: ResidentEntity,
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        collectedByRole: UserRole,
        notes: String,
        payerName: String = resident.occupantName(),
        paymentDateMillis: Long = System.currentTimeMillis()
    ): PaymentEntity {
        val now = System.currentTimeMillis()
        val effectiveDate = paymentDateMillis.takeIf { it > 0L } ?: now
        val paymentId = UUID.randomUUID().toString()
        val receipt = Formatters.buildReceiptRef(periodMonth, resident.apartmentNumber)
        val resolvedPayer = payerName.trim().ifBlank { resident.occupantName() }
        val payment = PaymentEntity(
            syncId = paymentId,
            residentSyncId = resident.syncId,
            periodMonth = periodMonth,
            amountPaid = amountPaid.coerceAtLeast(0.0),
            expectedAmount = resident.monthlyFee,
            paymentDate = effectiveDate,
            method = method.name,
            receiptRef = receipt,
            collectedByRole = collectedByRole.name,
            notes = notes.trim(),
            payerName = resolvedPayer,
            updatedAt = now,
            isDeleted = false,
            originDevice = collectedByRole.name,
            isPendingSync = true
        )
        paymentDao.upsert(payment)

        ledgerDao.upsert(
            LedgerEntryEntity(
                syncId = "led-$paymentId",
                type = LedgerType.RECETTE.name,
                category = LedgerCategory.COTISATION.name,
                title = "Cotisation ${resident.apartmentNumber} · $resolvedPayer",
                description = buildString {
                    append("Mensualité ${MonthUtils.formatMonthLabel(periodMonth)}")
                    if (notes.isNotBlank()) append(" — ${notes.trim()}")
                },
                amount = amountPaid.coerceAtLeast(0.0),
                entryDate = effectiveDate,
                method = method.name,
                receiptRef = receipt,
                recordedByRole = collectedByRole.name,
                linkedPaymentSyncId = paymentId,
                updatedAt = now,
                isDeleted = false,
                originDevice = collectedByRole.name,
                isPendingSync = true
            )
        )
        return payment
    }

    /** Modifie un paiement existant (date, mois, montant, payeur, mode, note) et synchronise son écriture comptable liée. */
    suspend fun updatePayment(
        existing: PaymentEntity,
        resident: ResidentEntity,
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        payerName: String,
        paymentDateMillis: Long,
        originRole: UserRole
    ): PaymentEntity {
        val now = System.currentTimeMillis()
        val effectiveDate = paymentDateMillis.takeIf { it > 0L } ?: existing.paymentDate
        val resolvedPayer = payerName.trim().ifBlank { existing.payerName.ifBlank { resident.occupantName() } }
        val updated = existing.copy(
            periodMonth = periodMonth,
            amountPaid = amountPaid.coerceAtLeast(0.0),
            paymentDate = effectiveDate,
            method = method.name,
            notes = notes.trim(),
            payerName = resolvedPayer,
            updatedAt = now,
            originDevice = originRole.name,
            isPendingSync = true
        )
        paymentDao.upsert(updated)

        val linked = ledgerDao.getByLinkedPaymentId(existing.syncId)
        if (linked != null) {
            ledgerDao.upsert(
                linked.copy(
                    title = "Cotisation ${resident.apartmentNumber} · $resolvedPayer",
                    description = buildString {
                        append("Mensualité ${MonthUtils.formatMonthLabel(periodMonth)}")
                        if (notes.isNotBlank()) append(" — ${notes.trim()}")
                    },
                    amount = amountPaid.coerceAtLeast(0.0),
                    entryDate = effectiveDate,
                    method = method.name,
                    updatedAt = now,
                    originDevice = originRole.name,
                    isPendingSync = true
                )
            )
        }
        return updated
    }

    /** Enregistre plusieurs mensualités en une seule validation (un reçu distinct par mois). */
    suspend fun recordMultiplePayments(
        resident: ResidentEntity,
        allocations: List<Pair<String, Double>>,
        method: PaymentMethod,
        collectedByRole: UserRole,
        notes: String,
        payerName: String = resident.occupantName(),
        paymentDateMillis: Long = System.currentTimeMillis()
    ): List<PaymentEntity> {
        val created = mutableListOf<PaymentEntity>()
        val cleanNotes = notes.trim()
        val multiTag = if (allocations.size > 1) "Paiement groupé (${allocations.size} mois)" else ""
        val combinedNotes = listOf(multiTag, cleanNotes).filter { it.isNotBlank() }.joinToString(" · ")
        for ((monthKey, amount) in allocations) {
            if (amount <= 0.009) continue
            created.add(
                recordPayment(
                    resident = resident,
                    periodMonth = monthKey,
                    amountPaid = amount,
                    method = method,
                    collectedByRole = collectedByRole,
                    notes = combinedNotes,
                    payerName = payerName,
                    paymentDateMillis = paymentDateMillis
                )
            )
        }
        return created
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
        recordedByRole: UserRole,
        entryDateMillis: Long? = null
    ): LedgerEntryEntity {
        val now = System.currentTimeMillis()
        val effectiveDate = entryDateMillis?.takeIf { it > 0L } ?: existing?.entryDate ?: now
        val entry = LedgerEntryEntity(
            syncId = existing?.syncId ?: UUID.randomUUID().toString(),
            type = type.name,
            category = category.name,
            title = title.trim(),
            description = description.trim(),
            amount = amount.coerceAtLeast(0.0),
            entryDate = effectiveDate,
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

        // Si l'écriture est liée à un paiement ou à une participation extra, synchroniser aussi sa date et son montant.
        val linkedId = existing?.linkedPaymentSyncId
        if (!linkedId.isNullOrBlank()) {
            paymentDao.getById(linkedId)?.let { pay ->
                paymentDao.upsert(
                    pay.copy(
                        amountPaid = amount.coerceAtLeast(0.0),
                        paymentDate = effectiveDate,
                        method = method.name,
                        updatedAt = now,
                        originDevice = recordedByRole.name,
                        isPendingSync = true
                    )
                )
            }
            extraContributionDao.getById(linkedId)?.let { contrib ->
                extraContributionDao.upsert(
                    contrib.copy(
                        amountPaid = amount.coerceAtLeast(0.0),
                        paymentDate = effectiveDate,
                        method = method.name,
                        updatedAt = now,
                        originDevice = recordedByRole.name,
                        isPendingSync = true
                    )
                )
            }
        }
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

    // --- Cotisations hors mensualités (urgences, citernes d'eau, réparations...) ---

    suspend fun saveExtraAssessment(
        existing: ExtraAssessmentEntity?,
        title: String,
        category: ExtraCategory,
        urgency: ExtraUrgency,
        description: String,
        totalTargetAmount: Double,
        perResidentAmount: Double,
        targetScope: String,
        participantIdsCsv: String,
        originRole: UserRole,
        createdAtMillis: Long? = null
    ): ExtraAssessmentEntity {
        val now = System.currentTimeMillis()
        val effectiveDate = createdAtMillis?.takeIf { it > 0L } ?: existing?.createdAt ?: now
        val entity = ExtraAssessmentEntity(
            syncId = existing?.syncId ?: UUID.randomUUID().toString(),
            title = title.trim(),
            category = category.name,
            urgency = urgency.name,
            description = description.trim(),
            totalTargetAmount = totalTargetAmount.coerceAtLeast(0.0),
            perResidentAmount = perResidentAmount.coerceAtLeast(0.0),
            targetScope = targetScope,
            participantIdsCsv = participantIdsCsv,
            expenseRecordedInLedger = existing?.expenseRecordedInLedger ?: false,
            createdAt = effectiveDate,
            updatedAt = now,
            isDeleted = false,
            originDevice = originRole.name,
            isPendingSync = true
        )
        extraAssessmentDao.upsert(entity)
        return entity
    }

    suspend fun toggleExtraUrgency(assessment: ExtraAssessmentEntity, urgency: ExtraUrgency, originRole: UserRole) {
        extraAssessmentDao.upsert(
            assessment.copy(
                urgency = urgency.name,
                updatedAt = System.currentTimeMillis(),
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
    }

    suspend fun deleteExtraAssessment(assessment: ExtraAssessmentEntity, originRole: UserRole) {
        extraAssessmentDao.upsert(
            assessment.copy(
                isDeleted = true,
                updatedAt = System.currentTimeMillis(),
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
    }

    suspend fun recordExtraContribution(
        assessment: ExtraAssessmentEntity,
        resident: ResidentEntity,
        amountPaid: Double,
        method: PaymentMethod,
        collectedByRole: UserRole,
        notes: String,
        paymentDateMillis: Long = System.currentTimeMillis()
    ): ExtraContributionEntity {
        val now = System.currentTimeMillis()
        val effectiveDate = paymentDateMillis.takeIf { it > 0L } ?: now
        val id = UUID.randomUUID().toString()
        val receipt = "EXT-${resident.apartmentNumber.replace("-", "")}-${(now % 900 + 100)}"
        val contrib = ExtraContributionEntity(
            syncId = id,
            assessmentSyncId = assessment.syncId,
            residentSyncId = resident.syncId,
            amountPaid = amountPaid.coerceAtLeast(0.0),
            paymentDate = effectiveDate,
            method = method.name,
            receiptRef = receipt,
            collectedByRole = collectedByRole.name,
            notes = notes.trim(),
            updatedAt = now,
            isDeleted = false,
            originDevice = collectedByRole.name,
            isPendingSync = true
        )
        extraContributionDao.upsert(contrib)

        // Enregistrer automatiquement en recette dans la comptabilité
        ledgerDao.upsert(
            LedgerEntryEntity(
                syncId = "led-$id",
                type = LedgerType.RECETTE.name,
                category = LedgerCategory.COTISATION_EXTRA.name,
                title = "Extra · ${assessment.title} (${resident.apartmentNumber})",
                description = "${resident.fullName}${if (notes.isNotBlank()) " — ${notes.trim()}" else ""}",
                amount = amountPaid.coerceAtLeast(0.0),
                entryDate = effectiveDate,
                method = method.name,
                receiptRef = receipt,
                recordedByRole = collectedByRole.name,
                linkedPaymentSyncId = id,
                updatedAt = now,
                isDeleted = false,
                originDevice = collectedByRole.name,
                isPendingSync = true
            )
        )
        return contrib
    }

    /** Modifie une participation extra existante (date, montant, mode, note) et synchronise son écriture comptable liée. */
    suspend fun updateExtraContribution(
        existing: ExtraContributionEntity,
        assessment: ExtraAssessmentEntity,
        resident: ResidentEntity,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        paymentDateMillis: Long,
        originRole: UserRole
    ): ExtraContributionEntity {
        val now = System.currentTimeMillis()
        val effectiveDate = paymentDateMillis.takeIf { it > 0L } ?: existing.paymentDate
        val updated = existing.copy(
            amountPaid = amountPaid.coerceAtLeast(0.0),
            paymentDate = effectiveDate,
            method = method.name,
            notes = notes.trim(),
            updatedAt = now,
            originDevice = originRole.name,
            isPendingSync = true
        )
        extraContributionDao.upsert(updated)
        ledgerDao.getByLinkedPaymentId(existing.syncId)?.let { linked ->
            ledgerDao.upsert(
                linked.copy(
                    title = "Extra · ${assessment.title} (${resident.apartmentNumber})",
                    description = "${resident.fullName}${if (notes.isNotBlank()) " — ${notes.trim()}" else ""}",
                    amount = amountPaid.coerceAtLeast(0.0),
                    entryDate = effectiveDate,
                    method = method.name,
                    updatedAt = now,
                    originDevice = originRole.name,
                    isPendingSync = true
                )
            )
        }
        return updated
    }

    suspend fun deleteExtraContribution(contrib: ExtraContributionEntity, originRole: UserRole) {
        val now = System.currentTimeMillis()
        extraContributionDao.upsert(
            contrib.copy(
                isDeleted = true,
                updatedAt = now,
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
        ledgerDao.getByLinkedPaymentId(contrib.syncId)?.let { linked ->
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

    suspend fun recordExtraExpenseInvoice(
        assessment: ExtraAssessmentEntity,
        actualCost: Double,
        method: PaymentMethod,
        supplierRef: String,
        originRole: UserRole,
        invoiceDateMillis: Long? = null
    ): LedgerEntryEntity {
        val now = System.currentTimeMillis()
        val existingInvoice = ledgerDao.getById("exp-ext-${assessment.syncId}")
        val effectiveDate = invoiceDateMillis?.takeIf { it > 0L } ?: existingInvoice?.entryDate ?: now
        val cat = ExtraCategory.fromName(assessment.category)
        val entry = LedgerEntryEntity(
            syncId = "exp-ext-${assessment.syncId}",
            type = LedgerType.DEPENSE.name,
            category = cat.ledgerCategory.name,
            title = "Dépense · ${assessment.title}",
            description = assessment.description.ifBlank { "Dépense hors mensualités (${cat.labelFr})" },
            amount = actualCost.coerceAtLeast(0.0),
            entryDate = effectiveDate,
            method = method.name,
            receiptRef = supplierRef.trim(),
            recordedByRole = existingInvoice?.recordedByRole ?: originRole.name,
            updatedAt = now,
            isDeleted = false,
            originDevice = originRole.name,
            isPendingSync = true
        )
        ledgerDao.upsert(entry)
        extraAssessmentDao.upsert(
            assessment.copy(
                expenseRecordedInLedger = true,
                updatedAt = now,
                originDevice = originRole.name,
                isPendingSync = true
            )
        )
        return entry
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
                ledgerEntries = ledgerDao.getAllForFullSync(),
                extraAssessments = extraAssessmentDao.getAllForFullSync(),
                extraContributions = extraContributionDao.getAllForFullSync(),
                attachments = attachmentDao.getAllForFullSync()
            )
        } else {
            SyncDeltaSnapshot(
                residents = residentDao.getPending(),
                payments = paymentDao.getPending(),
                ledgerEntries = ledgerDao.getPending(),
                extraAssessments = extraAssessmentDao.getPending(),
                extraContributions = extraContributionDao.getPending(),
                attachments = attachmentDao.getPending()
            )
        }
    }

    suspend fun markSnapshotSynced(snapshot: SyncDeltaSnapshot) {
        if (snapshot.residents.isNotEmpty()) residentDao.markSynced(snapshot.residents.map { it.syncId })
        if (snapshot.payments.isNotEmpty()) paymentDao.markSynced(snapshot.payments.map { it.syncId })
        if (snapshot.ledgerEntries.isNotEmpty()) ledgerDao.markSynced(snapshot.ledgerEntries.map { it.syncId })
        if (snapshot.extraAssessments.isNotEmpty()) extraAssessmentDao.markSynced(snapshot.extraAssessments.map { it.syncId })
        if (snapshot.extraContributions.isNotEmpty()) extraContributionDao.markSynced(snapshot.extraContributions.map { it.syncId })
        if (snapshot.attachments.isNotEmpty()) attachmentDao.markSynced(snapshot.attachments.map { it.syncId })
    }

    suspend fun mergeIncomingSnapshot(remote: SyncDeltaSnapshot): MergeResult {
        var rApplied = 0
        var pApplied = 0
        var lApplied = 0
        var eApplied = 0
        var aApplied = 0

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
        for (ea in remote.extraAssessments) {
            val local = extraAssessmentDao.getById(ea.syncId)
            if (local == null || ea.updatedAt > local.updatedAt) {
                extraAssessmentDao.upsert(ea.copy(isPendingSync = false))
                eApplied++
            }
        }
        for (ec in remote.extraContributions) {
            val local = extraContributionDao.getById(ec.syncId)
            if (local == null || ec.updatedAt > local.updatedAt) {
                extraContributionDao.upsert(ec.copy(isPendingSync = false))
                eApplied++
            }
        }
        for (att in remote.attachments) {
            val local = attachmentDao.getById(att.syncId)
            if (local == null || att.updatedAt > local.updatedAt) {
                attachmentDao.upsert(att.copy(isPendingSync = false))
                aApplied++
            }
        }
        return MergeResult(rApplied, pApplied, lApplied, eApplied, aApplied)
    }

    suspend fun upsertSyncedAttachment(att: AttachmentEntity) {
        val local = attachmentDao.getById(att.syncId)
        if (local == null || att.updatedAt >= local.updatedAt) {
            attachmentDao.upsert(att.copy(isPendingSync = false))
        }
    }
}
