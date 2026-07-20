package com.bookkeeping.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: Long,
    val ledgerId: Long,
    val name: String,
    val type: String,
    val parentId: Long?,
    val icon: String?,
    val sortOrder: Int?,
    val cachedAt: Long = System.currentTimeMillis()
)
