package com.bookkeeping.app.domain.usecase.bill

import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import javax.inject.Inject

class BatchDeleteBillsUseCase @Inject constructor(private val billRepository: BillRepository) {
    suspend operator fun invoke(ledgerId: Long, ids: List<Long>): Result<Unit> = billRepository.batchDeleteBills(ledgerId, ids)
}
