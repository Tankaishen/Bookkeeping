package com.bookkeeping.app.domain.repository

import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.Result

interface CategoryRepository {
    suspend fun getCategories(ledgerId: Long, type: String?): Result<List<Category>>
    suspend fun createCategory(ledgerId: Long, name: String, type: String, parentId: Long?, icon: String?, sortOrder: Int?): Result<Category>
    suspend fun updateCategory(ledgerId: Long, id: Long, name: String?, icon: String?, sortOrder: Int?): Result<Category>
    suspend fun deleteCategory(ledgerId: Long, id: Long): Result<Unit>
    suspend fun batchCreate(ledgerId: Long, categories: List<Triple<String, String, Long?>>): Result<Unit>
}
