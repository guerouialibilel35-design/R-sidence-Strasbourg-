package com.example.sync

import com.example.data.model.AttachmentEntity
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.SyncTransport
import com.example.data.repository.SyncDeltaSnapshot
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class SyncResidentDto(
    val syncId: String,
    val apartmentNumber: String,
    val building: String,
    val floor: Int,
    val fullName: String,
    val tenantName: String = "",
    val phone: String,
    val email: String,
    val residentType: String,
    val monthlyFee: Double,
    val moveInDate: String,
    val notes: String,
    val colorTagHex: String = "#0F5C4D",
    val updatedAt: Long,
    val isDeleted: Boolean,
    val originDevice: String
)

data class SyncPaymentDto(
    val syncId: String,
    val residentSyncId: String,
    val periodMonth: String,
    val amountPaid: Double,
    val expectedAmount: Double,
    val paymentDate: Long,
    val method: String,
    val receiptRef: String,
    val collectedByRole: String,
    val notes: String,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val originDevice: String
)

data class SyncLedgerDto(
    val syncId: String,
    val type: String,
    val category: String,
    val title: String,
    val description: String,
    val amount: Double,
    val entryDate: Long,
    val method: String,
    val receiptRef: String,
    val recordedByRole: String,
    val linkedPaymentSyncId: String?,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val originDevice: String
)

data class SyncExtraAssessmentDto(
    val syncId: String,
    val title: String,
    val category: String,
    val urgency: String,
    val description: String,
    val totalTargetAmount: Double,
    val perResidentAmount: Double,
    val targetScope: String,
    val participantIdsCsv: String,
    val expenseRecordedInLedger: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val originDevice: String
)

data class SyncExtraContributionDto(
    val syncId: String,
    val assessmentSyncId: String,
    val residentSyncId: String,
    val amountPaid: Double,
    val paymentDate: Long,
    val method: String,
    val receiptRef: String,
    val collectedByRole: String,
    val notes: String,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val originDevice: String
)

data class SyncAttachmentDto(
    val syncId: String,
    val ownerType: String,
    val ownerSyncId: String,
    val displayName: String,
    val mimeType: String,
    val localFileName: String,
    val byteSize: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val originDevice: String,
    val contentBase64: String? = null
) {
    fun toEntity(): AttachmentEntity = AttachmentEntity(
        syncId = syncId,
        ownerType = ownerType,
        ownerSyncId = ownerSyncId,
        displayName = displayName,
        mimeType = mimeType,
        localFileName = localFileName,
        byteSize = byteSize,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isDeleted = isDeleted,
        originDevice = originDevice,
        isPendingSync = false
    )

    companion object {
        fun fromEntity(att: AttachmentEntity, contentBase64: String? = null) = SyncAttachmentDto(
            syncId = att.syncId,
            ownerType = att.ownerType,
            ownerSyncId = att.ownerSyncId,
            displayName = att.displayName,
            mimeType = att.mimeType,
            localFileName = att.localFileName,
            byteSize = att.byteSize,
            createdAt = att.createdAt,
            updatedAt = att.updatedAt,
            isDeleted = att.isDeleted,
            originDevice = att.originDevice,
            contentBase64 = contentBase64
        )
    }
}

data class SyncPacket(
    val packetType: String, // "SYNC_FULL", "SYNC_DELTA", "SYNC_ATTACHMENT", "SYNC_ACK"
    val senderName: String,
    val senderRole: String,
    val timestamp: Long,
    val residents: List<SyncResidentDto> = emptyList(),
    val payments: List<SyncPaymentDto> = emptyList(),
    val ledgerEntries: List<SyncLedgerDto> = emptyList(),
    val extraAssessments: List<SyncExtraAssessmentDto> = emptyList(),
    val extraContributions: List<SyncExtraContributionDto> = emptyList(),
    val attachments: List<SyncAttachmentDto> = emptyList(),
    val attachmentPayload: SyncAttachmentDto? = null,
    val ackCount: Int = 0,
    val adminPinHash: String? = null,
    val adminPinSalt: String? = null,
    val adminPinUpdatedAt: Long = 0L
) {
    fun toSnapshot(): SyncDeltaSnapshot = SyncDeltaSnapshot(
        residents = residents.map {
            ResidentEntity(
                syncId = it.syncId, apartmentNumber = it.apartmentNumber,
                building = it.building, floor = it.floor, fullName = it.fullName,
                tenantName = it.tenantName,
                phone = it.phone, email = it.email, residentType = it.residentType,
                monthlyFee = it.monthlyFee, moveInDate = it.moveInDate,
                notes = it.notes, colorTagHex = it.colorTagHex,
                updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                originDevice = it.originDevice, isPendingSync = false
            )
        },
        payments = payments.map {
            PaymentEntity(
                syncId = it.syncId, residentSyncId = it.residentSyncId,
                periodMonth = it.periodMonth, amountPaid = it.amountPaid,
                expectedAmount = it.expectedAmount, paymentDate = it.paymentDate,
                method = it.method, receiptRef = it.receiptRef,
                collectedByRole = it.collectedByRole, notes = it.notes,
                updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                originDevice = it.originDevice, isPendingSync = false
            )
        },
        ledgerEntries = ledgerEntries.map {
            LedgerEntryEntity(
                syncId = it.syncId, type = it.type, category = it.category,
                title = it.title, description = it.description, amount = it.amount,
                entryDate = it.entryDate, method = it.method, receiptRef = it.receiptRef,
                recordedByRole = it.recordedByRole, linkedPaymentSyncId = it.linkedPaymentSyncId,
                updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                originDevice = it.originDevice, isPendingSync = false
            )
        },
        extraAssessments = extraAssessments.map {
            ExtraAssessmentEntity(
                syncId = it.syncId, title = it.title, category = it.category,
                urgency = it.urgency, description = it.description,
                totalTargetAmount = it.totalTargetAmount, perResidentAmount = it.perResidentAmount,
                targetScope = it.targetScope, participantIdsCsv = it.participantIdsCsv,
                expenseRecordedInLedger = it.expenseRecordedInLedger,
                createdAt = it.createdAt, updatedAt = it.updatedAt,
                isDeleted = it.isDeleted, originDevice = it.originDevice,
                isPendingSync = false
            )
        },
        extraContributions = extraContributions.map {
            ExtraContributionEntity(
                syncId = it.syncId, assessmentSyncId = it.assessmentSyncId,
                residentSyncId = it.residentSyncId, amountPaid = it.amountPaid,
                paymentDate = it.paymentDate, method = it.method, receiptRef = it.receiptRef,
                collectedByRole = it.collectedByRole, notes = it.notes,
                updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                originDevice = it.originDevice, isPendingSync = false
            )
        },
        attachments = attachments.map { it.toEntity() }
    )

    companion object {
        fun fromSnapshot(
            type: String,
            senderName: String,
            senderRole: String,
            snapshot: SyncDeltaSnapshot,
            adminPinHash: String? = null,
            adminPinSalt: String? = null,
            adminPinUpdatedAt: Long = 0L
        ): SyncPacket = SyncPacket(
            packetType = type,
            senderName = senderName,
            senderRole = senderRole,
            timestamp = System.currentTimeMillis(),
            adminPinHash = adminPinHash,
            adminPinSalt = adminPinSalt,
            adminPinUpdatedAt = adminPinUpdatedAt,
            residents = snapshot.residents.map {
                SyncResidentDto(
                    syncId = it.syncId, apartmentNumber = it.apartmentNumber,
                    building = it.building, floor = it.floor, fullName = it.fullName,
                    tenantName = it.tenantName,
                    phone = it.phone, email = it.email, residentType = it.residentType,
                    monthlyFee = it.monthlyFee, moveInDate = it.moveInDate,
                    notes = it.notes, colorTagHex = it.colorTagHex,
                    updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                    originDevice = it.originDevice
                )
            },
            payments = snapshot.payments.map {
                SyncPaymentDto(
                    syncId = it.syncId, residentSyncId = it.residentSyncId,
                    periodMonth = it.periodMonth, amountPaid = it.amountPaid,
                    expectedAmount = it.expectedAmount, paymentDate = it.paymentDate,
                    method = it.method, receiptRef = it.receiptRef,
                    collectedByRole = it.collectedByRole, notes = it.notes,
                    updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                    originDevice = it.originDevice
                )
            },
            ledgerEntries = snapshot.ledgerEntries.map {
                SyncLedgerDto(
                    syncId = it.syncId, type = it.type, category = it.category,
                    title = it.title, description = it.description, amount = it.amount,
                    entryDate = it.entryDate, method = it.method, receiptRef = it.receiptRef,
                    recordedByRole = it.recordedByRole, linkedPaymentSyncId = it.linkedPaymentSyncId,
                    updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                    originDevice = it.originDevice
                )
            },
            extraAssessments = snapshot.extraAssessments.map {
                SyncExtraAssessmentDto(
                    syncId = it.syncId, title = it.title, category = it.category,
                    urgency = it.urgency, description = it.description,
                    totalTargetAmount = it.totalTargetAmount, perResidentAmount = it.perResidentAmount,
                    targetScope = it.targetScope, participantIdsCsv = it.participantIdsCsv,
                    expenseRecordedInLedger = it.expenseRecordedInLedger,
                    createdAt = it.createdAt, updatedAt = it.updatedAt,
                    isDeleted = it.isDeleted, originDevice = it.originDevice
                )
            },
            extraContributions = snapshot.extraContributions.map {
                SyncExtraContributionDto(
                    syncId = it.syncId, assessmentSyncId = it.assessmentSyncId,
                    residentSyncId = it.residentSyncId, amountPaid = it.amountPaid,
                    paymentDate = it.paymentDate, method = it.method, receiptRef = it.receiptRef,
                    collectedByRole = it.collectedByRole, notes = it.notes,
                    updatedAt = it.updatedAt, isDeleted = it.isDeleted,
                    originDevice = it.originDevice
                )
            },
            attachments = snapshot.attachments.map { SyncAttachmentDto.fromEntity(it, contentBase64 = null) }
        )
    }
}

object SyncJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(SyncPacket::class.java)

    fun encode(packet: SyncPacket): String = adapter.toJson(packet)
    fun decode(rawJson: String): SyncPacket? = runCatching { adapter.fromJson(rawJson) }.getOrNull()
}

data class PeerDevice(
    val id: String,
    val name: String,
    val address: String,
    val transport: SyncTransport,
    val isPaired: Boolean = false
)

enum class ConnectionPhase(val labelFr: String) {
    IDLE("Hors ligne · Prêt"),
    DISCOVERING("Recherche d'appareils…"),
    LISTENING("En attente de connexion…"),
    CONNECTING("Connexion en cours…"),
    CONNECTED("Connecté en temps réel"),
    ERROR("Erreur de connexion")
}

data class SyncUiState(
    val activeTransport: SyncTransport = SyncTransport.BLUETOOTH,
    val phase: ConnectionPhase = ConnectionPhase.IDLE,
    val connectedPeerName: String? = null,
    val connectedPeerTransport: SyncTransport? = null,
    val statusMessage: String = "Mode hors ligne actif · Toutes les données sont enregistrées localement.",
    val isScanning: Boolean = false,
    val isListening: Boolean = false,
    val isSyncingNow: Boolean = false,
    val bluetoothPeers: List<PeerDevice> = emptyList(),
    val wifiDirectPeers: List<PeerDevice> = emptyList()
)
