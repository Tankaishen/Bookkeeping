package com.bookkeeping.app.domain.usecase.bill

import com.bookkeeping.app.domain.model.BillPage
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import javax.inject.Inject

class GetBillsUseCase @Inject constructor(private val billRepository: BillRepository) {
    suspend operator fun invoke(ledgerId: Long, page: Int = 1, pageSize: Int = 20, type: String? = null, keyword: String? = null, currency: String? = null, categoryId: Long? = null, startDate: String? = null, endDate: String? = null): Result<BillPage> {
        return billRepository.getBills(ledgerId, page, pageSize, type, keyword, currency, categoryId, startDate, endDate)
    }
}
