package com.bookkeeping.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bookkeeping.app.data.local.entity.CategoryEntity

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE ledgerId = :ledgerId ORDER BY sortOrder ASC, id ASC")
    suspend fun getCategoriesByLedger(ledgerId: Long): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE ledgerId = :ledgerId")
    suspend fun deleteByLedger(ledgerId: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}
