package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.AppSettingsJson
import com.example.data.model.AttachmentEntity
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.ResidentEntity
import com.example.data.repository.SyncDeltaSnapshot
import com.example.util.AccountingReportExporter
import com.example.util.AttachmentStorage
import com.example.util.GeneratedReport
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class CloudBackupStats(
    val recordsUploaded: Int,
    val attachmentsUploaded: Int,
    val skippedLargeAttachments: Int,
    val backupTimestamp: Long
)

data class CloudRestorePayload(
    val snapshot: SyncDeltaSnapshot,
    val attachmentsBase64: Map<String, String>,
    val residenceName: String?,
    val residenceAddress: String?,
    val defaultMonthlyFee: Double?,
    val currencySymbol: String?,
    val customCategoriesJson: String? = null,
    val savedLedgerTitlesJson: String? = null,
    val savedExtraTitlesJson: String? = null
)

class CloudBackupRepository(
    private val context: Context,
    private val injectedDb: FirebaseFirestore? = null
) {
    private fun requireDb(): FirebaseFirestore {
        injectedDb?.let { return it }
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
            val initialized = runCatching { FirebaseApp.initializeApp(context.applicationContext) }.getOrNull()
            if (initialized == null) {
                throw IllegalStateException("Firebase n'est pas configuré dans cet APK (ajoutez app/google-services.json).")
            }
        }
        val dbId = runCatching {
            val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
            if (resId != 0) context.getString(resId) else ""
        }.getOrDefault("")
        return if (dbId.isNotBlank()) {
            FirebaseFirestore.getInstance(dbId)
        } else {
            throw IllegalStateException("Identifiant de base Firestore manquant (firebase_applet_config.xml).")
        }
    }

    private fun currentUserIdOrNull(): String? {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) return null
        return runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    }

    private fun requireUserId(): String {
        return currentUserIdOrNull()
            ?: throw IllegalStateException("Connectez-vous avec Google pour sauvegarder en ligne.")
    }

    private fun safeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(120).ifBlank { "item_${System.currentTimeMillis()}" }
    }

    private suspend fun upsertPreservingCreatedAt(
        docRef: DocumentReference,
        basePayload: Map<String, Any>,
        opPath: String
    ) {
        val existingSnap = docRef.get().await()
        if (existingSnap.exists()) {
            val updateMap = basePayload.toMutableMap().apply {
                remove("userId")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updateMap).await()
        } else {
            val createMap = basePayload.toMutableMap().apply {
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(createMap).await()
        }
    }

    suspend fun uploadFullBackup(
        snapshot: SyncDeltaSnapshot,
        settings: AppSettings
    ): Result<CloudBackupStats> {
        var currentPath = "users/${currentUserIdOrNull() ?: "unauthenticated"}"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)

            var uploaded = 0
            var attUploaded = 0
            var skippedLarge = 0

            for (r in snapshot.residents) {
                val docId = safeDocId(r.syncId)
                val ref = userDoc.collection("residents").document(docId)
                currentPath = ref.path
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "apartmentNumber" to r.apartmentNumber.take(40).ifBlank { "A-00" },
                    "building" to r.building.take(80),
                    "floor" to r.floor.coerceIn(-20, 200),
                    "fullName" to r.fullName.take(140).ifBlank { "Voisin" },
                    "tenantName" to r.tenantName.take(140),
                    "phone" to r.phone.take(60),
                    "email" to r.email.take(160),
                    "residentType" to r.residentType.take(40),
                    "monthlyFee" to r.monthlyFee.coerceIn(0.0, 10_000_000.0),
                    "moveInDate" to r.moveInDate.take(40),
                    "notes" to r.notes.take(2000),
                    "colorTagHex" to r.colorTagHex.take(16),
                    "deleted" to r.isDeleted,
                    "originDevice" to r.originDevice.take(40),
                    "localUpdatedAt" to r.updatedAt
                )
                upsertPreservingCreatedAt(ref, payload, currentPath)
                uploaded++
            }

            for (p in snapshot.payments) {
                val docId = safeDocId(p.syncId)
                val ref = userDoc.collection("payments").document(docId)
                currentPath = ref.path
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "residentSyncId" to p.residentSyncId.take(128).ifBlank { "unknown" },
                    "periodMonth" to p.periodMonth.take(16).ifBlank { "2026-01" },
                    "amountPaid" to p.amountPaid.coerceIn(0.0, 10_000_000.0),
                    "expectedAmount" to p.expectedAmount.coerceIn(0.0, 10_000_000.0),
                    "paymentDate" to p.paymentDate,
                    "method" to p.method.take(40),
                    "receiptRef" to p.receiptRef.take(80),
                    "collectedByRole" to p.collectedByRole.take(40),
                    "notes" to p.notes.take(1000),
                    "payerName" to p.payerName.take(160),
                    "deleted" to p.isDeleted,
                    "originDevice" to p.originDevice.take(40),
                    "localUpdatedAt" to p.updatedAt
                )
                upsertPreservingCreatedAt(ref, payload, currentPath)
                uploaded++
            }

            for (l in snapshot.ledgerEntries) {
                val docId = safeDocId(l.syncId)
                val ref = userDoc.collection("ledger_entries").document(docId)
                currentPath = ref.path
                val base = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "type" to (if (l.type == "RECETTE") "RECETTE" else "DEPENSE"),
                    "category" to l.category.take(60).ifBlank { "AUTRE_DEPENSE" },
                    "title" to l.title.take(200).ifBlank { "Écriture" },
                    "description" to l.description.take(2000),
                    "amount" to l.amount.coerceIn(0.0, 100_000_000.0),
                    "entryDate" to l.entryDate,
                    "method" to l.method.take(40),
                    "receiptRef" to l.receiptRef.take(120),
                    "recordedByRole" to l.recordedByRole.take(40),
                    "deleted" to l.isDeleted,
                    "originDevice" to l.originDevice.take(40),
                    "localUpdatedAt" to l.updatedAt
                )
                l.linkedPaymentSyncId?.takeIf { it.isNotBlank() }?.let {
                    base["linkedPaymentSyncId"] = it.take(128)
                }
                upsertPreservingCreatedAt(ref, base, currentPath)
                uploaded++
            }

            for (ea in snapshot.extraAssessments) {
                val docId = safeDocId(ea.syncId)
                val ref = userDoc.collection("extra_assessments").document(docId)
                currentPath = ref.path
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "title" to ea.title.take(200).ifBlank { "Collecte" },
                    "category" to ea.category.take(60).ifBlank { "URGENCE" },
                    "urgency" to ea.urgency.take(40).ifBlank { "URGENT" },
                    "description" to ea.description.take(2000),
                    "totalTargetAmount" to ea.totalTargetAmount.coerceIn(0.0, 100_000_000.0),
                    "perResidentAmount" to ea.perResidentAmount.coerceIn(0.0, 10_000_000.0),
                    "targetScope" to ea.targetScope.take(120),
                    "participantIdsCsv" to ea.participantIdsCsv.take(8000),
                    "expenseRecordedInLedger" to ea.expenseRecordedInLedger,
                    "localCreatedAt" to ea.createdAt,
                    "deleted" to ea.isDeleted,
                    "originDevice" to ea.originDevice.take(40),
                    "localUpdatedAt" to ea.updatedAt
                )
                upsertPreservingCreatedAt(ref, payload, currentPath)
                uploaded++
            }

            for (ec in snapshot.extraContributions) {
                val docId = safeDocId(ec.syncId)
                val ref = userDoc.collection("extra_contributions").document(docId)
                currentPath = ref.path
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "assessmentSyncId" to ec.assessmentSyncId.take(128).ifBlank { "unknown" },
                    "residentSyncId" to ec.residentSyncId.take(128).ifBlank { "unknown" },
                    "amountPaid" to ec.amountPaid.coerceIn(0.0, 10_000_000.0),
                    "paymentDate" to ec.paymentDate,
                    "method" to ec.method.take(40),
                    "receiptRef" to ec.receiptRef.take(80),
                    "collectedByRole" to ec.collectedByRole.take(40),
                    "notes" to ec.notes.take(1000),
                    "deleted" to ec.isDeleted,
                    "originDevice" to ec.originDevice.take(40),
                    "localUpdatedAt" to ec.updatedAt
                )
                upsertPreservingCreatedAt(ref, payload, currentPath)
                uploaded++
            }

            for (att in snapshot.attachments) {
                val docId = safeDocId(att.syncId)
                val ref = userDoc.collection("attachments").document(docId)
                currentPath = ref.path
                val base64 = if (!att.isDeleted) {
                    AttachmentStorage.readBase64ForSync(context, att.localFileName)
                } else null
                if (!att.isDeleted && base64 == null) {
                    skippedLarge++
                }
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "ownerType" to (if (att.ownerType == "LEDGER") "LEDGER" else "RESIDENT"),
                    "ownerSyncId" to att.ownerSyncId.take(128).ifBlank { "unknown" },
                    "displayName" to att.displayName.take(200).ifBlank { "piece" },
                    "mimeType" to att.mimeType.take(120).ifBlank { "application/octet-stream" },
                    "localFileName" to att.localFileName.take(160).ifBlank { "$docId.bin" },
                    "byteSize" to att.byteSize.coerceIn(0L, 2_000_000L),
                    "deleted" to att.isDeleted,
                    "originDevice" to att.originDevice.take(40),
                    "localCreatedAt" to att.createdAt,
                    "localUpdatedAt" to att.updatedAt
                )
                if (base64 != null && base64.length <= 700_000) {
                    payload["contentBase64"] = base64
                }
                upsertPreservingCreatedAt(ref, payload, currentPath)
                attUploaded++
            }

            currentPath = userDoc.path
            val meta = mapOf<String, Any>(
                "userId" to uid,
                "residenceName" to settings.residenceName.take(120).ifBlank { "Residence Strasbourg" },
                "residenceAddress" to settings.residenceAddress.take(240),
                "defaultMonthlyFee" to settings.defaultMonthlyFee.coerceIn(0.0, 10_000_000.0),
                "currencySymbol" to settings.currencySymbol.take(16),
                "deviceLabel" to settings.deviceLabel.take(120),
                "recordsCount" to uploaded,
                "attachmentsCount" to attUploaded,
                "customCategoriesJson" to AppSettingsJson.encodeCustomCategoriesBounded(settings.customCategories),
                "savedLedgerTitlesJson" to AppSettingsJson.encodeStringListBounded(settings.savedLedgerTitles),
                "savedExtraTitlesJson" to AppSettingsJson.encodeStringListBounded(settings.savedExtraTitles)
            )
            upsertPreservingCreatedAt(userDoc, meta, currentPath)

            Result.success(
                CloudBackupStats(
                    recordsUploaded = uploaded,
                    attachmentsUploaded = attUploaded,
                    skippedLargeAttachments = skippedLarge,
                    backupTimestamp = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    /**
     * Enregistre un rapport comptable en ligne dans la collection `attachments` existante
     * (ownerType = "LEDGER", ownerSyncId = "accounting-report") sans nécessiter de nouvelles règles Firestore.
     * Retourne `true` si le fichier complet a été stocké en base64, `false` si seules les métadonnées ont été enregistrées (> 512 Ko).
     */
    suspend fun uploadReportToCloud(report: GeneratedReport): Result<Boolean> {
        var currentPath = "users/${currentUserIdOrNull() ?: "unauthenticated"}/attachments"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val docId = safeDocId("rpt_${report.fileName}")
            val ref = db.collection("users").document(uid).collection("attachments").document(docId)
            currentPath = ref.path
            val base64 = AccountingReportExporter.readBase64ForCloud(report.file)
            val includeContent = base64 != null && base64.length <= 700_000
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "ownerType" to "LEDGER",
                "ownerSyncId" to "accounting-report",
                "displayName" to report.fileName.take(200).ifBlank { "rapport" },
                "mimeType" to report.mimeType.take(120).ifBlank { "application/octet-stream" },
                "localFileName" to report.fileName.take(160).ifBlank { "$docId.bin" },
                "byteSize" to report.byteSize.coerceIn(0L, 2_000_000L),
                "deleted" to false,
                "originDevice" to "SYNDIC",
                "localCreatedAt" to report.createdAt,
                "localUpdatedAt" to System.currentTimeMillis()
            )
            if (includeContent) {
                payload["contentBase64"] = base64!!
            }
            upsertPreservingCreatedAt(ref, payload, currentPath)
            Result.success(includeContent)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun downloadFullBackup(): Result<CloudRestorePayload> {
        var currentPath = "users/${currentUserIdOrNull() ?: "unauthenticated"}"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)

            currentPath = userDoc.path
            val metaSnap = userDoc.get().await()

            currentPath = "${userDoc.path}/residents"
            val residentsSnap = userDoc.collection("residents").get().await()
            val residents = residentsSnap.documents.mapNotNull { d ->
                val data = d.data ?: return@mapNotNull null
                ResidentEntity(
                    syncId = d.id,
                    apartmentNumber = data["apartmentNumber"] as? String ?: return@mapNotNull null,
                    building = data["building"] as? String ?: "Bloc A",
                    floor = (data["floor"] as? Number)?.toInt() ?: 0,
                    fullName = data["fullName"] as? String ?: return@mapNotNull null,
                    tenantName = data["tenantName"] as? String ?: "",
                    phone = data["phone"] as? String ?: "",
                    email = data["email"] as? String ?: "",
                    residentType = data["residentType"] as? String ?: "PROPRIETAIRE",
                    monthlyFee = (data["monthlyFee"] as? Number)?.toDouble() ?: 0.0,
                    moveInDate = data["moveInDate"] as? String ?: "2026-01-01",
                    notes = data["notes"] as? String ?: "",
                    colorTagHex = data["colorTagHex"] as? String ?: "#0F5C4D",
                    updatedAt = (data["localUpdatedAt"] as? Number)?.toLong() ?: 0L,
                    isDeleted = data["deleted"] as? Boolean ?: false,
                    originDevice = data["originDevice"] as? String ?: "SYNDIC",
                    isPendingSync = false
                )
            }

            currentPath = "${userDoc.path}/payments"
            val paymentsSnap = userDoc.collection("payments").get().await()
            val payments = paymentsSnap.documents.mapNotNull { d ->
                val data = d.data ?: return@mapNotNull null
                PaymentEntity(
                    syncId = d.id,
                    residentSyncId = data["residentSyncId"] as? String ?: return@mapNotNull null,
                    periodMonth = data["periodMonth"] as? String ?: return@mapNotNull null,
                    amountPaid = (data["amountPaid"] as? Number)?.toDouble() ?: 0.0,
                    expectedAmount = (data["expectedAmount"] as? Number)?.toDouble() ?: 0.0,
                    paymentDate = (data["paymentDate"] as? Number)?.toLong() ?: 0L,
                    method = data["method"] as? String ?: "ESPECES",
                    receiptRef = data["receiptRef"] as? String ?: "",
                    collectedByRole = data["collectedByRole"] as? String ?: "SYNDIC",
                    notes = data["notes"] as? String ?: "",
                    payerName = data["payerName"] as? String ?: "",
                    updatedAt = (data["localUpdatedAt"] as? Number)?.toLong() ?: 0L,
                    isDeleted = data["deleted"] as? Boolean ?: false,
                    originDevice = data["originDevice"] as? String ?: "SYNDIC",
                    isPendingSync = false
                )
            }

            currentPath = "${userDoc.path}/ledger_entries"
            val ledgerSnap = userDoc.collection("ledger_entries").get().await()
            val ledgerEntries = ledgerSnap.documents.mapNotNull { d ->
                val data = d.data ?: return@mapNotNull null
                LedgerEntryEntity(
                    syncId = d.id,
                    type = data["type"] as? String ?: "DEPENSE",
                    category = data["category"] as? String ?: "TRAVAUX",
                    title = data["title"] as? String ?: return@mapNotNull null,
                    description = data["description"] as? String ?: "",
                    amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                    entryDate = (data["entryDate"] as? Number)?.toLong() ?: 0L,
                    method = data["method"] as? String ?: "ESPECES",
                    receiptRef = data["receiptRef"] as? String ?: "",
                    recordedByRole = data["recordedByRole"] as? String ?: "SYNDIC",
                    linkedPaymentSyncId = data["linkedPaymentSyncId"] as? String,
                    updatedAt = (data["localUpdatedAt"] as? Number)?.toLong() ?: 0L,
                    isDeleted = data["deleted"] as? Boolean ?: false,
                    originDevice = data["originDevice"] as? String ?: "SYNDIC",
                    isPendingSync = false
                )
            }

            currentPath = "${userDoc.path}/extra_assessments"
            val extraSnap = userDoc.collection("extra_assessments").get().await()
            val extraAssessments = extraSnap.documents.mapNotNull { d ->
                val data = d.data ?: return@mapNotNull null
                ExtraAssessmentEntity(
                    syncId = d.id,
                    title = data["title"] as? String ?: return@mapNotNull null,
                    category = data["category"] as? String ?: "CITERNE_EAU",
                    urgency = data["urgency"] as? String ?: "URGENT",
                    description = data["description"] as? String ?: "",
                    totalTargetAmount = (data["totalTargetAmount"] as? Number)?.toDouble() ?: 0.0,
                    perResidentAmount = (data["perResidentAmount"] as? Number)?.toDouble() ?: 0.0,
                    targetScope = data["targetScope"] as? String ?: "TOUS",
                    participantIdsCsv = data["participantIdsCsv"] as? String ?: "",
                    expenseRecordedInLedger = data["expenseRecordedInLedger"] as? Boolean ?: false,
                    createdAt = (data["localCreatedAt"] as? Number)?.toLong() ?: 0L,
                    updatedAt = (data["localUpdatedAt"] as? Number)?.toLong() ?: 0L,
                    isDeleted = data["deleted"] as? Boolean ?: false,
                    originDevice = data["originDevice"] as? String ?: "SYNDIC",
                    isPendingSync = false
                )
            }

            currentPath = "${userDoc.path}/extra_contributions"
            val extraContribSnap = userDoc.collection("extra_contributions").get().await()
            val extraContributions = extraContribSnap.documents.mapNotNull { d ->
                val data = d.data ?: return@mapNotNull null
                ExtraContributionEntity(
                    syncId = d.id,
                    assessmentSyncId = data["assessmentSyncId"] as? String ?: return@mapNotNull null,
                    residentSyncId = data["residentSyncId"] as? String ?: return@mapNotNull null,
                    amountPaid = (data["amountPaid"] as? Number)?.toDouble() ?: 0.0,
                    paymentDate = (data["paymentDate"] as? Number)?.toLong() ?: 0L,
                    method = data["method"] as? String ?: "ESPECES",
                    receiptRef = data["receiptRef"] as? String ?: "",
                    collectedByRole = data["collectedByRole"] as? String ?: "SYNDIC",
                    notes = data["notes"] as? String ?: "",
                    updatedAt = (data["localUpdatedAt"] as? Number)?.toLong() ?: 0L,
                    isDeleted = data["deleted"] as? Boolean ?: false,
                    originDevice = data["originDevice"] as? String ?: "SYNDIC",
                    isPendingSync = false
                )
            }

            currentPath = "${userDoc.path}/attachments"
            val attSnap = userDoc.collection("attachments").get().await()
            val attachments = mutableListOf<AttachmentEntity>()
            val base64Map = mutableMapOf<String, String>()
            for (d in attSnap.documents) {
                val data = d.data ?: continue
                val entity = AttachmentEntity(
                    syncId = d.id,
                    ownerType = data["ownerType"] as? String ?: "RESIDENT",
                    ownerSyncId = data["ownerSyncId"] as? String ?: continue,
                    displayName = data["displayName"] as? String ?: "piece",
                    mimeType = data["mimeType"] as? String ?: "application/octet-stream",
                    localFileName = data["localFileName"] as? String ?: "${d.id}.bin",
                    byteSize = (data["byteSize"] as? Number)?.toLong() ?: 0L,
                    createdAt = (data["localCreatedAt"] as? Number)?.toLong() ?: 0L,
                    updatedAt = (data["localUpdatedAt"] as? Number)?.toLong() ?: 0L,
                    isDeleted = data["deleted"] as? Boolean ?: false,
                    originDevice = data["originDevice"] as? String ?: "SYNDIC",
                    isPendingSync = false
                )
                attachments.add(entity)
                (data["contentBase64"] as? String)?.takeIf { it.isNotBlank() }?.let {
                    base64Map[entity.syncId] = it
                }
            }

            Result.success(
                CloudRestorePayload(
                    snapshot = SyncDeltaSnapshot(
                        residents = residents,
                        payments = payments,
                        ledgerEntries = ledgerEntries,
                        extraAssessments = extraAssessments,
                        extraContributions = extraContributions,
                        attachments = attachments
                    ),
                    attachmentsBase64 = base64Map,
                    residenceName = metaSnap.getString("residenceName"),
                    residenceAddress = metaSnap.getString("residenceAddress"),
                    defaultMonthlyFee = metaSnap.getDouble("defaultMonthlyFee"),
                    currencySymbol = metaSnap.getString("currencySymbol"),
                    customCategoriesJson = metaSnap.getString("customCategoriesJson"),
                    savedLedgerTitlesJson = metaSnap.getString("savedLedgerTitlesJson"),
                    savedExtraTitlesJson = metaSnap.getString("savedExtraTitlesJson")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }
}
