package com.bookkeeping.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.bookkeeping.app.data.local.dao.BillDao
import com.bookkeeping.app.data.local.dao.CategoryDao
import com.bookkeeping.app.data.local.entity.BillEntity
import com.bookkeeping.app.data.local.entity.CategoryEntity

@Database(entities = [BillEntity::class, CategoryEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun billDao(): BillDao
    abstract fun categoryDao(): CategoryDao
}
