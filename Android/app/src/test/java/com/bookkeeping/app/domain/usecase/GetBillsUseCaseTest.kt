package com.bookkeeping.app.domain.usecase

import com.bookkeeping.app.domain.model.BillPage
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import com.bookkeeping.app.domain.usecase.bill.GetBillsUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GetBillsUseCaseTest {

    private lateinit var billRepository: BillRepository
    private lateinit var getBillsUseCase: GetBillsUseCase

    @BeforeEach
    fun setup() {
        billRepository = mockk()
        getBillsUseCase = GetBillsUseCase(billRepository)
    }

    @Test
    fun `getBills delegates to repository with correct params`() = runTest {
        val expected = BillPage(list = emptyList(), total = 0, page = 1, pageSize = 20)
        coEvery { billRepository.getBills(1, 1, 20, "expense", null, null, null, null, null) } returns Result.Success(expected)

        val result = getBillsUseCase(ledgerId = 1, type = "expense")
        assertTrue(result is Result.Success)
        assertEquals(expected, (result as Result.Success).data)
    }

    @Test
    fun `getBills propagates network error`() = runTest {
        coEvery { billRepository.getBills(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            Result.Error(com.bookkeeping.app.domain.model.AppError.NetworkError("无网络"))

        val result = getBillsUseCase(ledgerId = 1)
        assertTrue(result is Result.Error)
    }
}
