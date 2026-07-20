package com.bookkeeping.app.domain.usecase.bill

import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import javax.inject.Inject

class DeleteBillUseCase @Inject constructor(private val billRepository: BillRepository) {
    suspend operator fun invoke(ledgerId: Long, id: Long): Result<Unit> = billRepository.deleteBill(ledgerId, id)
}
