package com.qrsafepro.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {

    @Query("SELECT * FROM scans ORDER BY scannedAt DESC")
    fun observeAll(): Flow<List<ScanEntity>>

    @Query("SELECT * FROM scans WHERE id = :id")
    fun observeById(id: Long): Flow<ScanEntity?>

    @Query("SELECT * FROM scans WHERE id = :id")
    suspend fun getById(id: Long): ScanEntity?

    /** Liens à revérifier : pas déjà dangereux, scannés après [since]. */
    @Query(
        "SELECT * FROM scans WHERE kind = 'LINK' AND verdict != 'DANGEROUS' " +
            "AND scannedAt >= :since ORDER BY scannedAt DESC"
    )
    suspend fun getRecheckCandidates(since: Long): List<ScanEntity>

    @Insert
    suspend fun insert(scan: ScanEntity): Long

    @Update
    suspend fun update(scan: ScanEntity)

    @Query("DELETE FROM scans WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scans")
    suspend fun deleteAll()

    /** L'utilisateur a vu l'alerte : on retire le bandeau sans toucher au verdict. */
    @Query("UPDATE scans SET becameDangerousAt = NULL WHERE becameDangerousAt IS NOT NULL")
    suspend fun clearAlerts()
}
