package com.bookkeeping.app.data.mapper

import com.bookkeeping.app.data.local.entity.BillEntity
import com.bookkeeping.app.data.remote.dto.BillDto
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.BillAttachment
import com.bookkeeping.app.domain.model.TransferInfo

fun BillDto.toEntity(ledgerId: Long): BillEntity = BillEntity(
    id = id, ledgerId = ledgerId, type = type, amount = amount,
    currency = currency, categoryId = category_id, categoryName = category?.name,
    date = bill_date.take(10), note = note, version = version, source = source, createdAt = created_at
)

fun BillEntity.toDomain(): Bill = Bill(
    id = id, ledgerId = ledgerId, type = type, amount = amount,
    currency = currency, categoryId = categoryId, categoryName = categoryName,
    date = date, note = note, version = version, source = source,
    createdAt = createdAt, attachments = emptyList(), transfer = null
)

fun BillDto.toDomain(): Bill = Bill(
    id = id, ledgerId = ledger_id, type = type, amount = amount,
    currency = currency, categoryId = category_id, categoryName = category?.name,
    date = bill_date.take(10), note = note, version = version, source = source, createdAt = created_at,
    attachments = attachments?.map { BillAttachment(it.id, it.file_name, it.file_url, it.file_size, it.mime_type) } ?: emptyList(),
    transfer = transfer?.let { TransferInfo(it.from_account, it.to_account, it.exchange_rate) }
)
