package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.local.dao.BillDao
import com.bookkeeping.app.data.local.entity.BillEntity
import com.bookkeeping.app.data.remote.api.BillApi
import com.bookkeeping.app.data.remote.dto.ApiResponse
import com.bookkeeping.app.data.remote.dto.BillDto
import com.bookkeeping.app.data.remote.dto.BatchDeleteRequest
import com.bookkeeping.app.data.remote.dto.BillListResponse
import com.bookkeeping.app.data.remote.dto.CategoryDto
import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Result
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class BillRepositoryImplTest {

    private lateinit var billApi: BillApi
    private lateinit var billDao: BillDao
    private lateinit var repository: BillRepositoryImpl

    @BeforeEach
    fun setup() {
        billApi = mockk()
        billDao = mockk()
        repository = BillRepositoryImpl(billApi, billDao)
    }

    @Test
    fun `getBills success caches to room`() = runTest {
        val category = CategoryDto(1, "餐饮", "expense", null, null, null, null)
        val dto = BillDto(1, 1, "expense", 50.0, "CNY", 1, category, "2026-07-20", null, 1, "manual", null, null, null)
        val response = ApiResponse(0, "success", BillListResponse(listOf(dto), 1, 1, 20))

        coEvery { billApi.getBills(1, 1, 20, null, null, null, null, null, null) } returns response
        coEvery { billDao.deleteByLedger(1) } returns Unit
        coEvery { billDao.insertAll(any()) } returns Unit

        val result = repository.getBills(1, 1, 20, null, null, null, null, null, null)
        assertTrue(result is Result.Success)
        assertEquals(1, (result as Result.Success).data.list.size)
    }

    @Test
    fun `getBills network error falls back to cache`() = runTest {
        coEvery { billApi.getBills(any(), any(), any(), any(), any(), any(), any(), any(), any()) } throws java.io.IOException("timeout")
        val cachedEntity = BillEntity(1, 1, "expense", 50.0, "CNY", 1, "餐饮", "2026-07-20", null, 1, "manual", null)
        coEvery { billDao.getBillsByLedger(1, 200) } returns listOf(cachedEntity)

        val result = repository.getBills(1, 1, 20, null, null, null, null, null, null)
        assertTrue(result is Result.Success)
        assertEquals(1, (result as Result.Success).data.list.size)
    }

    @Test
    fun `getBills network error with empty cache returns error`() = runTest {
        coEvery { billApi.getBills(any(), any(), any(), any(), any(), any(), any(), any(), any()) } throws java.io.IOException("timeout")
        coEvery { billDao.getBillsByLedger(1, 200) } returns emptyList()

        val result = repository.getBills(1, 1, 20, null, null, null, null, null, null)
        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.NetworkError)
    }

    @Test
    fun `batchDeleteBills success`() = runTest {
        coEvery { billApi.batchDeleteBills(1, BatchDeleteRequest(listOf(1, 2))) } returns ApiResponse(0, "success", null)

        val result = repository.batchDeleteBills(1, listOf(1, 2))
        assertTrue(result is Result.Success)
    }

    @Test
    fun `batchDeleteBills api error returns error`() = runTest {
        coEvery { billApi.batchDeleteBills(1, any()) } returns ApiResponse(1, "fail", null)

        val result = repository.batchDeleteBills(1, listOf(1, 2))
        assertTrue(result is Result.Error)
    }
}
