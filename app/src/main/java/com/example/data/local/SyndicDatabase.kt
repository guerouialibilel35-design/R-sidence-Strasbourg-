package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ReminderLogEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentType
import com.example.data.model.SyncLogEntity
import com.example.data.model.UserRole
import com.example.util.MonthUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

@Database(
    entities = [
        ResidentEntity::class,
        PaymentEntity::class,
        LedgerEntryEntity::class,
        ReminderLogEntity::class,
        SyncLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SyndicDatabase : RoomDatabase() {
    abstract fun residentDao(): ResidentDao
    abstract fun paymentDao(): PaymentDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun reminderLogDao(): ReminderLogDao
    abstract fun syncLogDao(): SyncLogDao

    companion object {
        @Volatile
        private var INSTANCE: SyndicDatabase? = null

        fun getInstance(context: Context): SyndicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SyndicDatabase::class.java,
                    "syndicpro_offline.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedDataProvider {

    suspend fun seedIfEmpty(db: SyndicDatabase, forceSeed: Boolean = false) = withContext(Dispatchers.IO) {
        if (!forceSeed && db.residentDao().getAllForFullSync().isNotEmpty()) return@withContext

        val now = System.currentTimeMillis()
        val currentMonth = MonthUtils.currentMonthKey()
        val prevMonths = (0..5).map { MonthUtils.offsetMonth(currentMonth, -it) }

        val residents = listOf(
            ResidentEntity(
                syncId = "res-a101", apartmentNumber = "A-101", building = "Bât. A", floor = 1,
                fullName = "Karim Benali", phone = "+33 6 12 45 78 90", email = "k.benali@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 95.0, moveInDate = "2021-03-15",
                notes = "Place de parking n°4 incluse.", updatedAt = now - 86_400_000L * 15,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-a102", apartmentNumber = "A-102", building = "Bât. A", floor = 1,
                fullName = "Claire Moreau", phone = "+33 6 23 89 41 12", email = "claire.moreau@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 85.0, moveInDate = "2020-09-01",
                notes = "Préfère le paiement par virement le 5 du mois.", updatedAt = now - 86_400_000L * 14,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-a201", apartmentNumber = "A-201", building = "Bât. A", floor = 2,
                fullName = "Youssef El Mansouri", phone = "+33 6 44 19 63 28", email = "y.mansouri@email.fr",
                residentType = ResidentType.LOCATAIRE.name, monthlyFee = 90.0, moveInDate = "2023-06-10",
                notes = "Rappel à envoyer en cas de retard supérieur à 10 jours.", updatedAt = now - 86_400_000L * 10,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-a202", apartmentNumber = "A-202", building = "Bât. A", floor = 2,
                fullName = "Sophie Laurent", phone = "+33 6 77 30 55 04", email = "sophie.laurent@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 95.0, moveInDate = "2019-11-20",
                notes = "Membre du conseil syndical.", updatedAt = now - 86_400_000L * 12,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-a301", apartmentNumber = "A-301", building = "Bât. A", floor = 3,
                fullName = "Nadia Haddad", phone = "+33 6 58 92 14 70", email = "nadia.haddad@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 110.0, moveInDate = "2022-02-01",
                notes = "Appartement terrasse 3 pièces.", updatedAt = now - 86_400_000L * 9,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-b101", apartmentNumber = "B-101", building = "Bât. B", floor = 1,
                fullName = "Thomas Girard", phone = "+33 6 91 04 37 62", email = "t.girard@email.fr",
                residentType = ResidentType.LOCATAIRE.name, monthlyFee = 85.0, moveInDate = "2024-04-12",
                notes = "Règlement habituel en espèces auprès du gardien.", updatedAt = now - 86_400_000L * 8,
                originDevice = "GARDIEN", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-b102", apartmentNumber = "B-102", building = "Bât. B", floor = 1,
                fullName = "Amira Toumi", phone = "+33 6 31 66 80 45", email = "amira.toumi@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 85.0, moveInDate = "2021-07-01",
                notes = "Interphone vérifié en septembre.", updatedAt = now - 86_400_000L * 7,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-b201", apartmentNumber = "B-201", building = "Bât. B", floor = 2,
                fullName = "Julien Mercier", phone = "+33 6 82 54 19 33", email = "j.mercier@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 90.0, moveInDate = "2020-01-15",
                notes = "En déplacement fréquent, joignable par SMS.", updatedAt = now - 86_400_000L * 6,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-b202", apartmentNumber = "B-202", building = "Bât. B", floor = 2,
                fullName = "Fatima Zahra Idrissi", phone = "+33 6 65 21 48 09", email = "fz.idrissi@email.fr",
                residentType = ResidentType.PROPRIETAIRE.name, monthlyFee = 95.0, moveInDate = "2022-10-05",
                notes = "Paye toujours d'avance.", updatedAt = now - 86_400_000L * 5,
                originDevice = "SYNDIC", isPendingSync = false
            ),
            ResidentEntity(
                syncId = "res-b301", apartmentNumber = "B-301", building = "Bât. B", floor = 3,
                fullName = "David Lefèvre", phone = "+33 6 19 73 25 81", email = "d.lefevre@email.fr",
                residentType = ResidentType.LOCATAIRE.name, monthlyFee = 110.0, moveInDate = "2023-09-01",
                notes = "Échéancier discuté pour le solde restant.", updatedAt = now - 86_400_000L * 4,
                originDevice = "SYNDIC", isPendingSync = false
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

        // Générer l'historique réaliste sur 6 mois
        residents.forEachIndexed { idx, res ->
            prevMonths.forEachIndexed { mIdx, monthKey ->
                val shouldSkip = when {
                    // Impayés récents réalistes pour illustrer le récapitulatif des impayés
                    res.syncId == "res-a201" && mIdx <= 1 -> true // 2 mois impayés
                    res.syncId == "res-b201" && mIdx <= 2 -> true // 3 mois impayés
                    res.syncId == "res-b101" && mIdx == 0 -> true // 1 mois impayé
                    else -> false
                }
                val isPartial = (res.syncId == "res-b301" && mIdx == 0) ||
                    (res.syncId == "res-a301" && mIdx == 0)

                if (!shouldSkip) {
                    val paidAmount = if (isPartial) {
                        if (res.syncId == "res-b301") 50.0 else 60.0
                    } else {
                        res.monthlyFee
                    }
                    val collector = if (idx % 3 == 0 || res.syncId == "res-b101") UserRole.GARDIEN.name else UserRole.SYNDIC.name
                    val method = when {
                        collector == UserRole.GARDIEN.name -> PaymentMethod.ESPECES.name
                        idx % 2 == 0 -> PaymentMethod.VIREMENT.name
                        else -> PaymentMethod.CHEQUE.name
                    }
                    val pDate = monthDate(monthKey, 3 + (idx % 12))
                    val pId = "pay-${res.syncId}-$monthKey"
                    val receipt = "REC-${monthKey.replace("-", "")}-${res.apartmentNumber.replace("-", "")}"
                    val isPending = mIdx == 0 && (res.syncId == "res-a101" || res.syncId == "res-b202")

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
                            updatedAt = pDate,
                            originDevice = collector,
                            isPendingSync = isPending
                        )
                    )
                    ledgerEntries.add(
                        LedgerEntryEntity(
                            syncId = "led-$pId",
                            type = LedgerType.RECETTE.name,
                            category = LedgerCategory.COTISATION.name,
                            title = "Cotisation ${res.apartmentNumber} · ${res.fullName}",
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

        // Recettes supplémentaires et dépenses d'immeuble sur 4 mois
        val extraEntries = listOf(
            // Mois courant
            LedgerEntryEntity(
                syncId = "exp-cur-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.ELECTRICITE.name,
                title = "Électricité parties communes", description = "Facture éclairage halls & escaliers",
                amount = 148.50, entryDate = monthDate(prevMonths[0], 4), method = PaymentMethod.VIREMENT.name,
                receiptRef = "FAC-ELEC-12", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            ),
            LedgerEntryEntity(
                syncId = "exp-cur-2", type = LedgerType.DEPENSE.name, category = LedgerCategory.NETTOYAGE.name,
                title = "Société PropreNet", description = "Entretien hebdomadaire Bât. A et B",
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
            // M-1
            LedgerEntryEntity(
                syncId = "exp-m1-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.ASCENSEUR.name,
                title = "Maintenance ascenseur", description = "Contrat trimestriel Otis",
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
                syncId = "exp-m1-3", type = LedgerType.DEPENSE.name, category = LedgerCategory.NETTOYAGE.name,
                title = "Société PropreNet", description = "Entretien mensuel",
                amount = 210.00, entryDate = monthDate(prevMonths[1], 7), method = PaymentMethod.VIREMENT.name,
                receiptRef = "FAC-NET-11", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            ),
            // M-2
            LedgerEntryEntity(
                syncId = "exp-m2-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.GARDIENNAGE.name,
                title = "Prime & fournitures loge", description = "Produits entretien et outillage",
                amount = 180.00, entryDate = monthDate(prevMonths[2], 8), method = PaymentMethod.ESPECES.name,
                receiptRef = "FAC-GRD-10", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            ),
            LedgerEntryEntity(
                syncId = "exp-m2-2", type = LedgerType.DEPENSE.name, category = LedgerCategory.ELECTRICITE.name,
                title = "Électricité parties communes", description = "Facture bimestrielle",
                amount = 136.80, entryDate = monthDate(prevMonths[2], 12), method = PaymentMethod.VIREMENT.name,
                receiptRef = "FAC-ELEC-10", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            ),
            LedgerEntryEntity(
                syncId = "inc-m2-1", type = LedgerType.RECETTE.name, category = LedgerCategory.SUBVENTION.name,
                title = "Remboursement assurance dégât", description = "Prise en charge peinture hall A",
                amount = 320.00, entryDate = monthDate(prevMonths[2], 18), method = PaymentMethod.VIREMENT.name,
                receiptRef = "ASS-REM-09", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            ),
            // M-3
            LedgerEntryEntity(
                syncId = "exp-m3-1", type = LedgerType.DEPENSE.name, category = LedgerCategory.ASSURANCE.name,
                title = "Assurance multirisque immeuble", description = "Échéance trimestrielle",
                amount = 340.00, entryDate = monthDate(prevMonths[3], 5), method = PaymentMethod.VIREMENT.name,
                receiptRef = "FAC-ASS-09", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            ),
            LedgerEntryEntity(
                syncId = "exp-m3-2", type = LedgerType.DEPENSE.name, category = LedgerCategory.NETTOYAGE.name,
                title = "Société PropreNet", description = "Entretien mensuel",
                amount = 210.00, entryDate = monthDate(prevMonths[3], 7), method = PaymentMethod.VIREMENT.name,
                receiptRef = "FAC-NET-09", recordedByRole = UserRole.SYNDIC.name, originDevice = "SYNDIC", isPendingSync = false
            )
        )

        db.residentDao().upsertAll(residents)
        db.paymentDao().upsertAll(payments)
        db.ledgerDao().upsertAll(ledgerEntries + extraEntries)

        db.reminderLogDao().insert(
            ReminderLogEntity(
                residentSyncId = "res-b201",
                residentName = "Julien Mercier",
                apartmentNumber = "B-201",
                amountDue = 180.0,
                channel = "NOTIFICATION",
                message = "Rappel envoyé pour 2 mois en attente (180,00 €).",
                sentAt = now - 86_400_000L * 2
            )
        )
        db.syncLogDao().insert(
            SyncLogEntity(
                timestamp = now - 3_600_000L * 6,
                transport = "BLUETOOTH",
                direction = "BILATERAL",
                peerName = "Téléphone Gardien (Loge)",
                recordsCount = 4,
                success = true,
                summary = "2 paiements reçus · 2 écritures envoyées"
            )
        )
    }
}
