package com.bookkeeping.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bookkeeping.app.data.local.entity.BillEntity

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE ledgerId = :ledgerId ORDER BY date DESC, id DESC LIMIT :limit")
    suspend fun getBillsByLedger(ledgerId: Long, limit: Int = 200): List<BillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bills: List<BillEntity>)

    @Query("DELETE FROM bills WHERE ledgerId = :ledgerId")
    suspend fun deleteByLedger(ledgerId: Long)

    @Query("DELETE FROM bills")
    suspend fun deleteAll()
}
