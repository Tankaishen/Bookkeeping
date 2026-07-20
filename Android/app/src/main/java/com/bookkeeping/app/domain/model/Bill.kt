package com.bookkeeping.app.domain.model

data class Bill(
    val id: Long, val ledgerId: Long, val type: String, val amount: Double,
    val currency: String?, val categoryId: Long?, val categoryName: String?,
    val date: String, val note: String?, val version: Int, val source: String?,
    val createdAt: String?, val attachments: List<BillAttachment> = emptyList(),
    val transfer: TransferInfo? = null
)

data class BillAttachment(val id: Long, val fileName: String, val fileUrl: String, val fileSize: Long?, val mimeType: String?)

data class TransferInfo(val fromAccount: String?, val toAccount: String?, val exchangeRate: Double?)

data class BillPage(val list: List<Bill>, val total: Long, val page: Int, val pageSize: Int)
