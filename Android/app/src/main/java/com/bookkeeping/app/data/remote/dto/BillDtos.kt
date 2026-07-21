package com.bookkeeping.app.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BillDto(val id: Long, val ledger_id: Long, val type: String, val amount: Double, val currency: String?, val category_id: Long?, val category: CategoryDto?, val bill_date: String, val note: String?, val version: Int, val source: String?, val created_at: String?, val attachments: List<AttachmentDto>?, val transfer: TransferDto?)

@JsonClass(generateAdapter = true)
data class AttachmentDto(val id: Long, val file_name: String, val file_url: String, val file_size: Long?, val mime_type: String?)

@JsonClass(generateAdapter = true)
data class TransferDto(val from_account: String?, val to_account: String?, val exchange_rate: Double?)

@JsonClass(generateAdapter = true)
data class CreateBillRequest(val type: String, val amount: Double, val currency: String?, val category_id: Long?, val bill_date: String, val note: String?, val transfer: TransferDto?)

@JsonClass(generateAdapter = true)
data class UpdateBillRequest(val type: String, val amount: Double, val currency: String?, val category_id: Long?, val bill_date: String, val note: String?, val version: Int, val transfer: TransferDto?)

@JsonClass(generateAdapter = true)
data class BillListResponse(val items: List<BillDto>, val total: Long, val page: Int, val page_size: Int)

@JsonClass(generateAdapter = true)
data class BatchDeleteRequest(val ids: List<Long>)
