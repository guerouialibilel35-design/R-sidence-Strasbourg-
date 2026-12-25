package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.ReminderLogEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.SyncLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ResidentDao {
    @Query("SELECT * FROM residents WHERE isDeleted = 0 ORDER BY building ASC, floor ASC, apartmentNumber ASC")
    fun observeActiveResidents(): Flow<List<ResidentEntity>>

    @Query("SELECT * FROM residents WHERE syncId = :syncId LIMIT 1")
    suspend fun getById(syncId: String): ResidentEntity?

    @Query("SELECT * FROM residents WHERE isPendingSync = 1")
    suspend fun getPending(): List<ResidentEntity>

    @Query("SELECT * FROM residents")
    suspend fun getAllForFullSync(): List<ResidentEntity>

    @Query("SELECT COUNT(*) FROM residents WHERE isPendingSync = 1")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ResidentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ResidentEntity>)

    @Query("UPDATE residents SET isPendingSync = 0 WHERE syncId IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM residents")
    suspend fun clearAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE isDeleted = 0 ORDER BY paymentDate DESC")
    fun observeActivePayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE residentSyncId = :residentId AND isDeleted = 0 ORDER BY periodMonth DESC, paymentDate DESC")
    fun observePaymentsForResident(residentId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE syncId = :syncId LIMIT 1")
    suspend fun getById(syncId: String): PaymentEntity?

    @Query("SELECT * FROM payments WHERE isPendingSync = 1")
    suspend fun getPending(): List<PaymentEntity>

    @Query("SELECT * FROM payments")
    suspend fun getAllForFullSync(): List<PaymentEntity>

    @Query("SELECT COUNT(*) FROM payments WHERE isPendingSync = 1")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PaymentEntity>)

    @Query("UPDATE payments SET isPendingSync = 0 WHERE syncId IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM payments")
    suspend fun clearAll()
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_entries WHERE isDeleted = 0 ORDER BY entryDate DESC")
    fun observeActiveEntries(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE syncId = :syncId LIMIT 1")
    suspend fun getById(syncId: String): LedgerEntryEntity?

    @Query("SELECT * FROM ledger_entries WHERE linkedPaymentSyncId = :paymentId LIMIT 1")
    suspend fun getByLinkedPaymentId(paymentId: String): LedgerEntryEntity?

    @Query("SELECT * FROM ledger_entries WHERE isPendingSync = 1")
    suspend fun getPending(): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries")
    suspend fun getAllForFullSync(): List<LedgerEntryEntity>

    @Query("SELECT COUNT(*) FROM ledger_entries WHERE isPendingSync = 1")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<LedgerEntryEntity>)

    @Query("UPDATE ledger_entries SET isPendingSync = 0 WHERE syncId IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM ledger_entries")
    suspend fun clearAll()
}

@Dao
interface ReminderLogDao {
    @Query("SELECT * FROM reminder_logs ORDER BY sentAt DESC LIMIT 100")
    fun observeLogs(): Flow<List<ReminderLogEntity>>

    @Insert
    suspend fun insert(log: ReminderLogEntity)

    @Query("DELETE FROM reminder_logs")
    suspend fun clearAll()
}

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeLogs(): Flow<List<SyncLogEntity>>

    @Insert
    suspend fun insert(log: SyncLogEntity)

    @Query("DELETE FROM sync_logs")
    suspend fun clearAll()
}
