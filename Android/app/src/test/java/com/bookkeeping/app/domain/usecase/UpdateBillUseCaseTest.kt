package com.bookkeeping.app.domain.usecase

import com.bookkeeping.app.domain.model.*
import com.bookkeeping.app.domain.repository.BillRepository
import com.bookkeeping.app.domain.usecase.bill.UpdateBillUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class UpdateBillUseCaseTest {

    private lateinit var billRepository: BillRepository
    private lateinit var updateBillUseCase: UpdateBillUseCase

    private val testBill = Bill(
        id = 1, ledgerId = 1, type = "expense", amount = 100.0,
        currency = "CNY", categoryId = 1, categoryName = "餐饮",
        date = "2026-07-20", note = null, version = 1,
        source = "manual", createdAt = null
    )

    @BeforeEach
    fun setup() {
        billRepository = mockk()
        updateBillUseCase = UpdateBillUseCase(billRepository)
    }

    @Test
    fun `update with zero amount returns error`() = runTest {
        val result = updateBillUseCase(1, 1, testBill.copy(amount = 0.0))
        assertTrue(result is Result.Error)
    }

    @Test
    fun `update with negative amount returns error`() = runTest {
        val result = updateBillUseCase(1, 1, testBill.copy(amount = -5.0))
        assertTrue(result is Result.Error)
    }

    @Test
    fun `update success returns Success`() = runTest {
        coEvery { billRepository.updateBill(1, 1, any()) } returns Result.Success(testBill)
        val result = updateBillUseCase(1, 1, testBill)
        assertTrue(result is Result.Success)
    }

    @Test
    fun `update conflict returns ConflictError`() = runTest {
        coEvery { billRepository.updateBill(1, 1, any()) } returns
            Result.Error(AppError.ConflictError("版本冲突"))
        val result = updateBillUseCase(1, 1, testBill)
        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is AppError.ConflictError)
    }
}
