package com.bookkeeping.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey val id: Long,
    val ledgerId: Long,
    val type: String,
    val amount: Double,
    val currency: String?,
    val categoryId: Long?,
    val categoryName: String?,
    val date: String,
    val note: String?,
    val version: Int,
    val source: String?,
    val createdAt: String?,
    val cachedAt: Long = System.currentTimeMillis()
)
