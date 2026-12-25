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
    val phone: String = "",
    val email: String = "",
    val residentType: String = ResidentType.PROPRIETAIRE.name,
    val monthlyFee: Double = 85.0,
    val moveInDate: String = "2024-01-01",
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val originDevice: String = "SYNDIC",
    val isPendingSync: Boolean = true
)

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
