package com.kanakkupulla.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FixedDepositDao {
    @Query("SELECT * FROM fixed_deposits WHERE status != 'Closed' ORDER BY bankName COLLATE NOCASE, maturityDate")
    fun observeDeposits(): Flow<List<FixedDeposit>>

    @Insert
    suspend fun insert(deposit: FixedDeposit): Long

    @Update
    suspend fun update(deposit: FixedDeposit)

    @Delete
    suspend fun delete(deposit: FixedDeposit)
}
