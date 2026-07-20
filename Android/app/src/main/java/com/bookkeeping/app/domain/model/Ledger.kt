package com.bookkeeping.app.domain.model

data class Ledger(
    val id: Long,
    val name: String,
    val type: String,
    val ownerId: Long,
    val createdAt: String?
)

data class LedgerMember(
    val id: Long,
    val userId: Long,
    val username: String,
    val role: String,
    val joinedAt: String?
)
