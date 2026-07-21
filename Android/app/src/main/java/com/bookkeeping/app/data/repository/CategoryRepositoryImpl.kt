package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.local.dao.CategoryDao
import com.bookkeeping.app.data.local.entity.CategoryEntity
import com.bookkeeping.app.data.mapper.toDomain
import com.bookkeeping.app.data.mapper.toEntity
import com.bookkeeping.app.data.mapper.toTree
import com.bookkeeping.app.data.remote.api.CategoryApi
import com.bookkeeping.app.data.remote.dto.*
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.CategoryRepository
import javax.inject.Inject

class CategoryRepositoryImpl @Inject constructor(
    private val categoryApi: CategoryApi,
    private val categoryDao: CategoryDao
) : CategoryRepository {

    override suspend fun getCategories(ledgerId: Long, type: String?): Result<List<Category>> {
        val remoteResult = safeApiCall {
            val r = categoryApi.getCategories(ledgerId, type)
            if (r.code == 0 && r.data != null) r.data else throw ApiException(r.code, r.message)
        }
        return when (remoteResult) {
            is Result.Success -> {
                val dtos = remoteResult.data
                categoryDao.deleteByLedger(ledgerId)
                categoryDao.insertAll(dtos.flatMap { flatten(it, ledgerId) })
                Result.Success(dtos.map { it.toDomain() })
            }
            is Result.Error -> {
                val cached = categoryDao.getCategoriesByLedger(ledgerId)
                if (cached.isNotEmpty()) {
                    val tree = cached.toTree()
                    Result.Success(if (type != null) tree.filter { it.type == type } else tree)
                } else remoteResult
            }
            is Result.Loading -> remoteResult
        }
    }

    override suspend fun createCategory(ledgerId: Long, name: String, type: String, parentId: Long?, icon: String?, sortOrder: Int?): Result<Category> = safeApiCall {
        val r = categoryApi.createCategory(ledgerId, CreateCategoryRequest(name, type, parentId, icon, sortOrder))
        if (r.code == 0 && r.data != null) r.data.toDomain() else throw ApiException(r.code, r.message)
    }

    override suspend fun updateCategory(ledgerId: Long, id: Long, name: String?, icon: String?, sortOrder: Int?): Result<Category> = safeApiCall {
        val r = categoryApi.updateCategory(ledgerId, id, UpdateCategoryRequest(name, icon, sortOrder))
        if (r.code == 0 && r.data != null) r.data.toDomain() else throw ApiException(r.code, r.message)
    }

    override suspend fun deleteCategory(ledgerId: Long, id: Long): Result<Unit> = safeApiCall {
        val r = categoryApi.deleteCategory(ledgerId, id)
        if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun batchCreate(ledgerId: Long, categories: List<Triple<String, String, Long?>>): Result<Unit> = safeApiCall {
        val r = categoryApi.batchCreateCategories(ledgerId, BatchCreateCategoryRequest(categories.map { CreateCategoryRequest(it.first, it.second, it.third, null, null) }))
        if (r.code != 0) throw ApiException(r.code, r.message)
    }

    private fun flatten(dto: CategoryDto, ledgerId: Long): List<CategoryEntity> {
        val result = mutableListOf(dto.toEntity(ledgerId))
        dto.children?.forEach { result.addAll(flatten(it, ledgerId)) }
        return result
    }
}
