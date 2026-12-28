package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AttachmentEntity
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.ExtraUrgency
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ReminderLogEntity
import com.example.data.model.ResidentColorPalette
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentType
import com.example.data.model.SyncLogEntity
import com.example.data.model.UserRole
import com.example.data.model.occupantName
import com.example.util.MonthUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@Database(
    entities = [
        ResidentEntity::class,
        PaymentEntity::class,
        LedgerEntryEntity::class,
        ExtraAssessmentEntity::class,
        ExtraContributionEntity::class,
        AttachmentEntity::class,
        ReminderLogEntity::class,
        SyncLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class SyndicDatabase : RoomDatabase() {
    abstract fun residentDao(): ResidentDao
    abstract fun paymentDao(): PaymentDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun extraAssessmentDao(): ExtraAssessmentDao
    abstract fun extraContributionDao(): ExtraContributionDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun reminderLogDao(): ReminderLogDao
    abstract fun syncLogDao(): SyncLogDao

    companion object {
        @Volatile
        private var INSTANCE: SyndicDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE residents ADD COLUMN colorTagHex TEXT NOT NULL DEFAULT '#0F5C4D'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS extra_assessments (
                        syncId TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        urgency TEXT NOT NULL,
                        description TEXT NOT NULL,
                        totalTargetAmount REAL NOT NULL,
                        perResidentAmount REAL NOT NULL,
                        targetScope TEXT NOT NULL,
                        participantIdsCsv TEXT NOT NULL,
                        expenseRecordedInLedger INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        originDevice TEXT NOT NULL,
                        isPendingSync INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS extra_contributions (
                        syncId TEXT NOT NULL PRIMARY KEY,
                        assessmentSyncId TEXT NOT NULL,
                        residentSyncId TEXT NOT NULL,
                        amountPaid REAL NOT NULL,
                        paymentDate INTEGER NOT NULL,
                        method TEXT NOT NULL,
                        receiptRef TEXT NOT NULL,
                        collectedByRole TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        originDevice TEXT NOT NULL,
                        isPendingSync INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_extra_contributions_assessmentSyncId ON extra_contributions(assessmentSyncId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_extra_contributions_residentSyncId ON extra_contributions(residentSyncId)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE residents ADD COLUMN tenantName TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS attachments (
                        syncId TEXT NOT NULL PRIMARY KEY,
                        ownerType TEXT NOT NULL,
                        ownerSyncId TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        localFileName TEXT NOT NULL,
                        byteSize INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        isDeleted INTEGER NOT NULL,
                        originDevice TEXT NOT NULL,
                        isPendingSync INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_ownerType_ownerSyncId ON attachments(ownerType, ownerSyncId)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE payments ADD COLUMN payerName TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    UPDATE payments SET payerName = COALESCE(
                        (SELECT CASE WHEN TRIM(tenantName) != '' THEN TRIM(tenantName) ELSE fullName END
                         FROM residents WHERE residents.syncId = payments.residentSyncId),
                        ''
                    ) WHERE payerName = ''
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SyndicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SyndicDatabase::class.java,
                    "syndicpro_offline.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedDataProvider {

    suspend fun seedIfEmpty(db: SyndicDatabase, forceSeed: Boolean = false) = withContext(Dispatchers.IO) {
        val existingResidents = db.residentDao().getAllForFullSync()
        if (forceSeed || existingResidents.isEmpty()) {
            val now = System.currentTimeMillis()
            val currentMonth = MonthUtils.currentMonthKey()
            val currentYear = MonthUtils.parseMonthKey(currentMonth).first
            val yearMonths = (1..12).map { m -> String.format(java.util.Locale.US, "%04d-%02d", currentYear, m) }
            val currentMonthNum = MonthUtils.parseMonthKey(currentMonth).second

            val residents = listOf(
                ResidentEntity(
                    syncId = "res-a101", apartmentNumber = "A-101", building = "Bloc A", floor = 1,
                    fullName = "Karim Benali", phone = "+33 6 12 45 78 90", email = "k.benali@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 95.0, moveInDate = "2021-03-15",
                    notes = "Place de parking n°4 incluse.", colorTagHex = ResidentColorPalette.byIndex(0),
                    updatedAt = now - 86_400_000L * 15, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-a102", apartmentNumber = "A-102", building = "Bloc A", floor = 1,
                    fullName = "Claire Moreau", phone = "+33 6 23 89 41 12", email = "claire.moreau@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 85.0, moveInDate = "2020-09-01",
                    notes = "Préfère le paiement par virement le 5 du mois.", colorTagHex = ResidentColorPalette.byIndex(1),
                    updatedAt = now - 86_400_000L * 14, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-a201", apartmentNumber = "A-201", building = "Bloc A", floor = 2,
                    fullName = "Youssef El Mansouri", phone = "+33 6 44 19 63 28", email = "y.mansouri@email.fr",
                    residentType = ResidentType.LOCATAIRE.name, monthlyFee = 90.0, moveInDate = "2023-06-10",
                    notes = "Rappel à envoyer en cas de retard supérieur à 10 jours.", colorTagHex = ResidentColorPalette.byIndex(6),
                    updatedAt = now - 86_400_000L * 10, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-a202", apartmentNumber = "A-202", building = "Bloc A", floor = 2,
                    fullName = "Sophie Laurent", phone = "+33 6 77 30 55 04", email = "sophie.laurent@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 95.0, moveInDate = "2019-11-20",
                    notes = "Membre du conseil syndical.", colorTagHex = ResidentColorPalette.byIndex(3),
                    updatedAt = now - 86_400_000L * 12, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-a301", apartmentNumber = "A-301", building = "Bloc A", floor = 3,
                    fullName = "Nadia Haddad", phone = "+33 6 58 92 14 70", email = "nadia.haddad@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 110.0, moveInDate = "2022-02-01",
                    notes = "Appartement terrasse 3 pièces.", colorTagHex = ResidentColorPalette.byIndex(4),
                    updatedAt = now - 86_400_000L * 9, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-b101", apartmentNumber = "B-101", building = "Bloc B", floor = 1,
                    fullName = "Thomas Girard", phone = "+33 6 91 04 37 62", email = "t.girard@email.fr",
                    residentType = ResidentType.LOCATAIRE.name, monthlyFee = 85.0, moveInDate = "2024-04-12",
                    notes = "Règlement habituel en espèces auprès du gardien.", colorTagHex = ResidentColorPalette.byIndex(2),
                    updatedAt = now - 86_400_000L * 8, originDevice = "GARDIEN", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-b102", apartmentNumber = "B-102", building = "Bloc B", floor = 1,
                    fullName = "Amira Toumi", phone = "+33 6 31 66 80 45", email = "amira.toumi@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 85.0, moveInDate = "2021-07-01",
                    notes = "Interphone vérifié en septembre.", colorTagHex = ResidentColorPalette.byIndex(5),
                    updatedAt = now - 86_400_000L * 7, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-b201", apartmentNumber = "B-201", building = "Bloc B", floor = 2,
                    fullName = "Julien Mercier", phone = "+33 6 82 54 19 33", email = "j.mercier@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 90.0, moveInDate = "2020-01-15",
                    notes = "En déplacement fréquent, joignable par SMS.", colorTagHex = ResidentColorPalette.byIndex(7),
                    updatedAt = now - 86_400_000L * 6, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-b202", apartmentNumber = "B-202", building = "Bloc B", floor = 2,
                    fullName = "Fatima Zahra Idrissi", phone = "+33 6 65 21 48 09", email = "fz.idrissi@email.fr",
                    residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 95.0, moveInDate = "2022-10-05",
                    notes = "Paye toujours d'avance.", colorTagHex = ResidentColorPalette.byIndex(8),
                    updatedAt = now - 86_400_000L * 5, originDevice = "SYNDIC", isPendingSync = false
                ),
                ResidentEntity(
                    syncId = "res-b301", apartmentNumber = "B-301", building = "Bloc B", floor = 3,
                    fullName = "David Lefèvre", phone = "+33 6 19 73 25 81", email = "d.lefevre@email.fr",
                    residentType = ResidentType.LOCATAIRE.name, monthlyFee = 110.0, moveInDate = "2023-09-01",
                    notes = "Échéancier discuté pour le solde restant.", colorTagHex = ResidentColorPalette.byIndex(9),
                    updatedAt = now - 86_400_000L * 4, originDevice = "SYNDIC", isPendingSync = false
                )
            )

            val payments = mutableListOf<PaymentEntity>()
            val ledgerEntries = mutableListOf<LedgerEntryEntity>()

            fun monthDate(monthKey: String, day: Int): Long {
                val (y, m) = MonthUtils.parseMonthKey(monthKey)
                return Calendar.getInstance().apply {
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m - 1)
                    set(Calendar.DAY_OF_MONTH, day.coerceAtMost(28))
                    set(Calendar.HOUR_OF_DAY, 10)
                    set(Calendar.MINUTE, 30)
                    set(Calendar.SECOND, 0)
                }.timeInMillis
            }

            // Historique complet sur l'année pour la barre de progression annuelle
            residents.forEachIndexed { idx, res ->
                yearMonths.forEachIndexed { mIdx, monthKey ->
                    val monthNum = mIdx + 1
                    val monthsAgo = currentMonthNum - monthNum
                    if (monthsAgo < 0) return@forEachIndexed

                    val shouldSkip = when {
                        res.syncId == "res-a201" && monthsAgo <= 1 -> true
                        res.syncId == "res-b201" && monthsAgo <= 2 -> true
                        res.syncId == "res-b101" && monthsAgo == 0 -> true
                        else -> false
                    }
                    val isPartial = (res.syncId == "res-b301" && monthsAgo == 0) ||
                        (res.syncId == "res-a301" && monthsAgo == 0)

                    if (!shouldSkip) {
                        val paidAmount = if (isPartial) {
                            if (res.syncId == "res-b301") 50.0 else 60.0
                        } else res.monthlyFee

                        val collector = if (idx % 3 == 0 || res.syncId == "res-b101") UserRole.GARDIEN.name else UserRole.SYNDIC.name
                        val method = when {
                            collector == UserRole.GARDIEN.name -> PaymentMethod.ESPECES.name
                            idx % 2 == 0 -> PaymentMethod.VIREMENT.name
                            else -> PaymentMethod.CHEQUE.name
                        }
                        val pDate = monthDate(monthKey, 3 + (idx % 12))
                        val pId = "pay-${res.syncId}-$monthKey"
                        val receipt = "REC-${monthKey.replace("-", "")}-${res.apartmentNumber.replace("-", "")}"
                        val isPending = monthsAgo == 0 && (res.syncId == "res-a101" || res.syncId == "res-b202")

                        payments.add(
                            PaymentEntity(
                                syncId = pId,
                                residentSyncId = res.syncId,
                                periodMonth = monthKey,
                                amountPaid = paidAmount,
                                expectedAmount = res.monthlyFee,
                                paymentDate = pDate,
                                method = method,
                                receiptRef = receipt,
                                collectedByRole = collector,
                                notes = if (isPartial) "Acompte versé, solde attendu." else "",
                                payerName = res.occupantName(),
                                updatedAt = pDate,
                                originDevice = collector,
                                isPendingSync = isPending
                            )
                        )
                        if (monthsAgo <= 5) {
                            ledgerEntries.add(
                                LedgerEntryEntity(
                                    syncId = "led-$pId",
                                    type = LedgerType.RECETTE.name,
                                    category = LedgerCategory.COTISATION.name,
                                    title = "Cotisation ${res.apartmentNumber} · ${res.occupantName()}",
                                    description = "Mensualité ${MonthUtils.formatMonthLabel(monthKey)}",
                                    amount = paidAmount,
                                    entryDate = pDate,
                                    method = method,
                                    receiptRef = receipt,
                                    recordedByRole = collector,
                                    linkedPaymentSyncId = pId,
                                    updatedAt = pDate,
                                    originDevice = collector,
                                    isPendingSync = isPending
                                )
                            )
                        }
                    }
                }
            }

            val prevMonths = (0..3).map { MonthUtils.offsetMonth(currentMonth, -it) }
            val extraEntries = listOf(
                LedgerEntryEntity(
                    syncId = "exp-cur-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.ELECTRICITE.name,
                    title = "Électricité parties communes", description = "Facture éclairage halls & escaliers",
                    amount = 148.50, entryDate = monthDate(prevMonths[0], 4), method = PaymentMethod.VIREMENT.name,
                    receiptRef = "FAC-ELEC-12", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                ),
                LedgerEntryEntity(
                    syncId = "exp-cur-2", type = LedgerType.DEPENSE.name, category = LedgerCategory.NETTOYAGE.name,
                    title = "Société PropreNet", description = "Entretien hebdomadaire Bloc A et B",
                    amount = 210.00, entryDate = monthDate(prevMonths[0], 7), method = PaymentMethod.VIREMENT.name,
                    receiptRef = "FAC-NET-12", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                ),
                LedgerEntryEntity(
                    syncId = "exp-cur-3", type = LedgerType.DEPENSE.name, category = LedgerCategory.TRAVAUX.name,
                    title = "Réparation serrure porte hall B", description = "Intervention serrurier urgence",
                    amount = 92.00, entryDate = monthDate(prevMonths[0], 11), method = PaymentMethod.ESPECES.name,
                    receiptRef = "TIC-SER-04", recordedByRole = UserRole.GARDIEN.name, originDevice = "GARDIEN", isPendingSync = true
                ),
                LedgerEntryEntity(
                    syncId = "inc-cur-1", type = LedgerType.RECETTE.name, category = LedgerCategory.PARKING.name,
                    title = "Location parking visiteur n°9", description = "Loyer mensuel place extérieure",
                    amount = 75.00, entryDate = monthDate(prevMonths[0], 5), method = PaymentMethod.VIREMENT.name,
                    receiptRef = "PK-2026-12", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                ),
                LedgerEntryEntity(
                    syncId = "exp-m1-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.ASCENSEUR.name,
                    title = "Maintenance ascenseur", description = "Contrat trimestriel",
                    amount = 265.00, entryDate = monthDate(prevMonths[1], 10), method = PaymentMethod.VIREMENT.name,
                    receiptRef = "FAC-ASC-11", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                ),
                LedgerEntryEntity(
                    syncId = "exp-m1-2", type = LedgerType.DEPENSE.name, category = LedgerCategory.EAU.name,
                    title = "Facture eau générale", description = "Arrosage jardin & locaux communs",
                    amount = 114.20, entryDate = monthDate(prevMonths[1], 14), method = PaymentMethod.VIREMENT.name,
                    receiptRef = "FAC-EAU-11", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                ),
                LedgerEntryEntity(
                    syncId = "exp-m2-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.GARDIENNAGE.name,
                    title = "Prime & fournitures loge", description = "Produits entretien et outillage",
                    amount = 180.00, entryDate = monthDate(prevMonths[2], 8), method = PaymentMethod.ESPECES.name,
                    receiptRef = "FAC-GRD-10", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                ),
                LedgerEntryEntity(
                    syncId = "exp-m3-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.ASSURANCE.name,
                    title = "Assurance multirisque immeuble", description = "Échéance trimestrielle",
                    amount = 340.00, entryDate = monthDate(prevMonths[3], 5), method = PaymentMethod.VIREMENT.name,
                    receiptRef = "FAC-ASS-09", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
                )
            )

            db.residentDao().upsertAll(residents)
            db.paymentDao().upsertAll(payments)
            db.ledgerDao().upsertAll(ledgerEntries + extraEntries)
            db.reminderLogDao().insert(
                ReminderLogEntity(
                    residentSyncId = "res-b201", residentName = "Julien Mercier",
                    apartmentNumber = "B-201", amountDue = 180.0, channel = "NOTIFICATION",
                    message = "Rappel envoyé pour 2 mois en attente.", sentAt = now - 86_400_000L * 2
                )
            )
            db.syncLogDao().insert(
                SyncLogEntity(
                    timestamp = now - 3_600_000L * 6, transport = "BLUETOOTH", direction = "BILATERAL",
                    peerName = "Téléphone Gardien (Loge)", recordsCount = 4, success = true,
                    summary = "2 paiements reçus · 2 écritures envoyées"
                )
            )
        }

        // Toujours initialiser les 2 exemples de cotisations hors mensualités si la table est vide (ex: après migration 1->2)
        if (forceSeed || db.extraAssessmentDao().getAllForFullSync().isEmpty()) {
            val now = System.currentTimeMillis()
            val allRes = db.residentDao().getAllForFullSync().filter { !it.isDeleted }
            if (allRes.isNotEmpty()) {
                val waterId = "ext-water-2026"
                val pumpId = "ext-pump-2026"
                val blocARes = allRes.filter { it.building.contains("A", ignoreCase = true) }.ifEmpty { allRes }

                db.extraAssessmentDao().upsertAll(
                    listOf(
                        ExtraAssessmentEntity(
                            syncId = waterId,
                            title = "Citerne d'eau · Réserve urgence",
                            category = ExtraCategory.CITERNE_EAU.name,
                            urgency = ExtraUrgency.URGENT.name,
                            description = "Livraison urgente de deux citernes d'eau potable suite à une coupure réseau.",
                            totalTargetAmount = 35.0 * allRes.size,
                            perResidentAmount = 35.0,
                            targetScope = "TOUS",
                            participantIdsCsv = "",
                            expenseRecordedInLedger = false,
                            createdAt = now - 86_400_000L * 3,
                            updatedAt = now - 86_400_000L * 3,
                            originDevice = "SYNDIC",
                            isPendingSync = false
                        ),
                        ExtraAssessmentEntity(
                            syncId = pumpId,
                            title = "Réparation pompe surpresseur",
                            category = ExtraCategory.REPARATION.name,
                            urgency = ExtraUrgency.PLANIFIE.name,
                            description = "Remplacement du joint mécanique et contrôle du tableau électrique Bloc A.",
                            totalTargetAmount = 60.0 * blocARes.size,
                            perResidentAmount = 60.0,
                            targetScope = blocARes.first().building,
                            participantIdsCsv = blocARes.joinToString(",") { it.syncId },
                            expenseRecordedInLedger = true,
                            createdAt = now - 86_400_000L * 9,
                            updatedAt = now - 86_400_000L * 9,
                            originDevice = "SYNDIC",
                            isPendingSync = false
                        )
                    )
                )

                val sampleContribs = mutableListOf<ExtraContributionEntity>()
                allRes.take((allRes.size * 0.6).toInt().coerceAtLeast(1)).forEachIndexed { idx, r ->
                    sampleContribs.add(
                        ExtraContributionEntity(
                            syncId = "extc-w-${r.syncId}",
                            assessmentSyncId = waterId,
                            residentSyncId = r.syncId,
                            amountPaid = if (idx == 2) 20.0 else 35.0,
                            paymentDate = now - 86_400_000L * (2 - (idx % 2)),
                            method = if (idx % 2 == 0) PaymentMethod.ESPECES.name else PaymentMethod.VIREMENT.name,
                            receiptRef = "EXT-EAU-${r.apartmentNumber.replace("-", "")}",
                            collectedByRole = if (idx % 2 == 0) UserRole.GARDIEN.name else UserRole.SYNDIC.name,
                            notes = if (idx == 2) "Acompte versé" else "",
                            updatedAt = now - 86_400_000L * 1,
                            originDevice = "SYNDIC",
                            isPendingSync = false
                        )
                    )
                }
                blocARes.take((blocARes.size * 0.6).toInt().coerceAtLeast(1)).forEachIndexed { idx, r ->
                    sampleContribs.add(
                        ExtraContributionEntity(
                            syncId = "extc-p-${r.syncId}",
                            assessmentSyncId = pumpId,
                            residentSyncId = r.syncId,
                            amountPaid = 60.0,
                            paymentDate = now - 86_400_000L * 5,
                            method = PaymentMethod.VIREMENT.name,
                            receiptRef = "EXT-PMP-${r.apartmentNumber.replace("-", "")}",
                            collectedByRole = UserRole.SYNDIC.name,
                            notes = "",
                            updatedAt = now - 86_400_000L * 5,
                            originDevice = "SYNDIC",
                            isPendingSync = false
                        )
                    )
                }
                db.extraContributionDao().upsertAll(sampleContribs)
            }
        }
    }
}
