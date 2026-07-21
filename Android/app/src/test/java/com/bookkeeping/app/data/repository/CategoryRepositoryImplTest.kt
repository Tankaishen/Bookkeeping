package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.local.dao.CategoryDao
import com.bookkeeping.app.data.remote.api.CategoryApi
import com.bookkeeping.app.data.remote.dto.ApiResponse
import com.bookkeeping.app.data.remote.dto.CategoryDto
import com.bookkeeping.app.data.remote.dto.CreateCategoryRequest
import com.bookkeeping.app.domain.model.Result
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CategoryRepositoryImplTest {

    private lateinit var categoryApi: CategoryApi
    private lateinit var categoryDao: CategoryDao
    private lateinit var repository: CategoryRepositoryImpl

    @BeforeEach
    fun setup() {
        categoryApi = mockk()
        categoryDao = mockk()
        repository = CategoryRepositoryImpl(categoryApi, categoryDao)
    }

    @Test
    fun `createCategory passes icon parent and sort_order`() = runTest {
        val captured = slot<CreateCategoryRequest>()
        val responseDto = CategoryDto(10, "零食", "expense", 1, "snack", 5, null)
        coEvery { categoryApi.createCategory(1, capture(captured)) } returns ApiResponse(0, "success", responseDto)

        val result = repository.createCategory(1, "零食", "expense", 1, "snack", 5)

        assertTrue(result is Result.Success)
        assertEquals("零食", captured.captured.name)
        assertEquals("expense", captured.captured.type)
        assertEquals(1L, captured.captured.parent_id)
        assertEquals("snack", captured.captured.icon)
        assertEquals(5, captured.captured.sort_order)
    }
}
