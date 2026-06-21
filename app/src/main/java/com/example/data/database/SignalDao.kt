package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SignalDao {
    @Query("SELECT * FROM signals ORDER BY targetTimeMillis ASC")
    fun getAllSignalsFlow(): Flow<List<SignalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSignal(signal: SignalEntity): Long

    @Update
    suspend fun updateSignal(signal: SignalEntity)

    @Query("DELETE FROM signals WHERE id = :id")
    suspend fun deleteSignalById(id: Long)

    @Query("DELETE FROM signals")
    suspend fun clearAllSignals()

    @Query("SELECT * FROM signals WHERE id = :id")
    suspend fun getSignalById(id: Long): SignalEntity?

    @Query("SELECT * FROM signals WHERE contractId = :contractId")
    suspend fun getSignalByContractId(contractId: Long): SignalEntity?

    @Query("SELECT * FROM signals WHERE status = 'PENDING'")
    suspend fun getPendingSignals(): List<SignalEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM signals WHERE targetTimeMillis = :timeMillis)")
    suspend fun hasSignalAtTime(timeMillis: Long): Boolean
}
