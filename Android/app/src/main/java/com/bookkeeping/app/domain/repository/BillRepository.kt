package com.bookkeeping.app.domain.repository

import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.BillPage
import com.bookkeeping.app.domain.model.Result
import java.io.File

interface BillRepository {
    suspend fun getBills(ledgerId: Long, page: Int, pageSize: Int, type: String?, keyword: String?, currency: String?, categoryId: Long?, startDate: String?, endDate: String?): Result<BillPage>
    suspend fun getBill(ledgerId: Long, id: Long): Result<Bill>
    suspend fun createBill(ledgerId: Long, bill: Bill): Result<Bill>
    suspend fun updateBill(ledgerId: Long, id: Long, bill: Bill): Result<Bill>
    suspend fun deleteBill(ledgerId: Long, id: Long): Result<Unit>
    suspend fun batchDeleteBills(ledgerId: Long, ids: List<Long>): Result<Unit>
    suspend fun restoreBill(ledgerId: Long, id: Long): Result<Unit>
    suspend fun getTrash(ledgerId: Long, page: Int, pageSize: Int): Result<BillPage>
    suspend fun emptyTrash(ledgerId: Long): Result<Unit>
    suspend fun uploadAttachment(ledgerId: Long, billId: Long, file: File): Result<Unit>
    suspend fun deleteAttachment(ledgerId: Long, billId: Long, attachId: Long): Result<Unit>
}
