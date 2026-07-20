package com.bookkeeping.app.domain.usecase.bill

import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import javax.inject.Inject

class UpdateBillUseCase @Inject constructor(private val billRepository: BillRepository) {
    suspend operator fun invoke(ledgerId: Long, id: Long, bill: Bill): Result<Bill> {
        if (bill.amount <= 0) return Result.Error(AppError.ApiError(-1, "金额必须大于0"))
        return billRepository.updateBill(ledgerId, id, bill)
    }
}
