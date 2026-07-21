package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.local.dao.BillDao
import com.bookkeeping.app.data.mapper.toDomain
import com.bookkeeping.app.data.mapper.toEntity
import com.bookkeeping.app.data.remote.api.BillApi
import com.bookkeeping.app.data.remote.dto.*
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.BillPage
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import javax.inject.Inject

class BillRepositoryImpl @Inject constructor(
    private val billApi: BillApi,
    private val billDao: BillDao
) : BillRepository {

    override suspend fun getBills(ledgerId: Long, page: Int, pageSize: Int, type: String?, keyword: String?, currency: String?, categoryId: Long?, startDate: String?, endDate: String?): Result<BillPage> {
        val remoteResult = safeApiCall {
            val r = billApi.getBills(ledgerId, page, pageSize, type, keyword, currency, categoryId, startDate, endDate)
            if (r.code == 0 && r.data != null) r.data else throw ApiException(r.code, r.message)
        }
        return when (remoteResult) {
            is Result.Success -> {
                val dto = remoteResult.data
                if (page == 1) { billDao.deleteByLedger(ledgerId); billDao.insertAll(dto.items.map { it.toEntity(ledgerId) }) }
                Result.Success(BillPage(dto.items.map { it.toDomain() }, dto.total, dto.page, dto.page_size))
            }
            is Result.Error -> {
                if (page == 1) {
                    val cached = billDao.getBillsByLedger(ledgerId)
                    if (cached.isNotEmpty()) Result.Success(BillPage(cached.map { it.toDomain() }, cached.size.toLong(), 1, cached.size))
                    else remoteResult
                } else remoteResult
            }
            is Result.Loading -> remoteResult
        }
    }

    override suspend fun getBill(ledgerId: Long, id: Long): Result<Bill> = safeApiCall {
        val r = billApi.getBill(ledgerId, id)
        if (r.code == 0 && r.data != null) r.data.toDomain() else throw ApiException(r.code, r.message)
    }

    override suspend fun createBill(ledgerId: Long, bill: Bill): Result<Bill> = safeApiCall {
        val req = CreateBillRequest(bill.type, bill.amount, bill.currency, bill.categoryId, bill.date, bill.note, bill.transfer?.let { TransferDto(it.fromAccount, it.toAccount, it.exchangeRate) })
        val r = billApi.createBill(ledgerId, req)
        if (r.code == 0 && r.data != null) r.data.toDomain() else throw ApiException(r.code, r.message)
    }

    override suspend fun updateBill(ledgerId: Long, id: Long, bill: Bill): Result<Bill> = safeApiCall {
        val req = UpdateBillRequest(bill.type, bill.amount, bill.currency, bill.categoryId, bill.date, bill.note, bill.version, bill.transfer?.let { TransferDto(it.fromAccount, it.toAccount, it.exchangeRate) })
        val r = billApi.updateBill(ledgerId, id, req)
        if (r.code == 0 && r.data != null) r.data.toDomain() else throw ApiException(r.code, r.message)
    }

    override suspend fun deleteBill(ledgerId: Long, id: Long): Result<Unit> = safeApiCall {
        val r = billApi.deleteBill(ledgerId, id); if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun batchDeleteBills(ledgerId: Long, ids: List<Long>): Result<Unit> = safeApiCall {
        val r = billApi.batchDeleteBills(ledgerId, BatchDeleteRequest(ids)); if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun restoreBill(ledgerId: Long, id: Long): Result<Unit> = safeApiCall {
        val r = billApi.restoreBill(ledgerId, id); if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun getTrash(ledgerId: Long, page: Int, pageSize: Int): Result<BillPage> = safeApiCall {
        val r = billApi.getTrash(ledgerId, page, pageSize)
        if (r.code == 0 && r.data != null) BillPage(r.data.items.map { it.toDomain() }, r.data.total, r.data.page, r.data.page_size)
        else throw ApiException(r.code, r.message)
    }

    override suspend fun emptyTrash(ledgerId: Long): Result<Unit> = safeApiCall {
        val r = billApi.emptyTrash(ledgerId); if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun uploadAttachment(ledgerId: Long, billId: Long, file: File): Result<Unit> = safeApiCall {
        val body = file.asRequestBody(file.name.substringAfterLast('.').toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", file.name, body)
        val r = billApi.uploadAttachment(ledgerId, billId, part); if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun deleteAttachment(ledgerId: Long, billId: Long, attachId: Long): Result<Unit> = safeApiCall {
        val r = billApi.deleteAttachment(ledgerId, billId, attachId); if (r.code != 0) throw ApiException(r.code, r.message)
    }
}
