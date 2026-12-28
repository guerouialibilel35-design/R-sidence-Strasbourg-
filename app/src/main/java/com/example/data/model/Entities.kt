package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "residents",
    indices = [Index(value = ["apartmentNumber"])]
)
data class ResidentEntity(
    @PrimaryKey val syncId: String = UUID.randomUUID().toString(),
    val apartmentNumber: String,
    val building: String = "Bât. A",
    val floor: Int = 0,
    val fullName: String,
    val tenantName: String = "",
    val phone: String = "",
    val email: String = "",
    val residentType: String = ResidentType.PROPRIETAIRE.name,
    val monthlyFee: Double = 85.0,
    val moveInDate: String = "2024-01-01",
    val notes: String = "",
    val colorTagHex: String = "#0F5C4D",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

/** Indique si l'appartement a un locataire renseigné distinct du propriétaire. */
fun ResidentEntity.hasTenant(): Boolean = tenantName.isNotBlank()

/** Nom de l'occupant actuel affiché en priorité (locataire si présent, sinon propriétaire). */
fun ResidentEntity.occupantName(): String = tenantName.trim().ifBlank { fullName }

@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["residentSyncId"]),
        Index(value = ["periodMonth"])
    ]
)
data class PaymentEntity(
    @PrimaryKey val syncId: String = UUID.randomUUID().toString(),
    val residentSyncId: String,
    val periodMonth: String, // Format "YYYY-MM"
    val amountPaid: Double,
    val expectedAmount: Double,
    val paymentDate: Long = System.currentTimeMillis(),
    val method: String = PaymentMethod.ESPECES.name,
    val receiptRef: String,
    val collectedByRole: String = UserRole.SYNDIC.name,
    val notes: String = "",
    /** Nom figé de la personne ayant réellement payé ce mois (préserve l'historique lors d'un changement de locataire). */
    val payerName: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

@Entity(
    tableName = "ledger_entries",
    indices = [Index(value = ["entryDate"]), Index(value = ["type"])]
)
data class LedgerEntryEntity(
    @PrimaryKey val syncId: String = UUID.randomUUID().toString(),
    val type: String = LedgerType.DEPENSE.name,
    val category: String = LedgerCategory.TRAVAUX.name,
    val title: String,
    val description: String = "",
    val amount: Double,
    val entryDate: Long = System.currentTimeMillis(),
    val method: String = PaymentMethod.VIREMENT.name,
    val receiptRef: String = "",
    val recordedByRole: String = UserRole.SYNDIC.name,
    val linkedPaymentSyncId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

@Entity(tableName = "extra_assessments")
data class ExtraAssessmentEntity(
    @PrimaryKey val syncId: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String = ExtraCategory.CITERNE_EAU.name,
    val urgency: String = ExtraUrgency.URGENT.name,
    val description: String = "",
    val totalTargetAmount: Double,
    val perResidentAmount: Double,
    val targetScope: String = "TOUS", // "TOUS" or specific building name or "SELECTION"
    val participantIdsCsv: String = "", // Comma-separated resident syncIds (empty = all)
    val expenseRecordedInLedger: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

@Entity(
    tableName = "extra_contributions",
    indices = [
        Index(value = ["assessmentSyncId"]),
        Index(value = ["residentSyncId"])
    ]
)
data class ExtraContributionEntity(
    @PrimaryKey val syncId: String = UUID.randomUUID().toString(),
    val assessmentSyncId: String,
    val residentSyncId: String,
    val amountPaid: Double,
    val paymentDate: Long = System.currentTimeMillis(),
    val method: String = PaymentMethod.ESPECES.name,
    val receiptRef: String,
    val collectedByRole: String = UserRole.SYNDIC.name,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

@Entity(tableName = "reminder_logs")
data class ReminderLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val residentSyncId: String,
    val residentName: String,
    val apartmentNumber: String,
    val amountDue: Double,
    val channel: String, // "NOTIFICATION" or "SMS"
    val message: String,
    val sentAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attachments",
    indices = [
        Index(value = ["ownerType", "ownerSyncId"])
    ]
)
data class AttachmentEntity(
    @PrimaryKey val syncId: String = UUID.randomUUID().toString(),
    val ownerType: String, // "RESIDENT" | "LEDGER"
    val ownerSyncId: String,
    val displayName: String,
    val mimeType: String,
    val localFileName: String,
    val byteSize: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val transport: String,
    val direction: String, // "ENVOI" | "RECEPTION" | "BILATERAL"
    val peerName: String,
    val recordsCount: Int,
    val success: Boolean,
    val summary: String
)
