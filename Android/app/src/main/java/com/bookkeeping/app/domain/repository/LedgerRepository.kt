package com.bookkeeping.app.domain.repository

import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.domain.model.LedgerMember
import com.bookkeeping.app.domain.model.Result

interface LedgerRepository {
    suspend fun getLedgers(): Result<List<Ledger>>
    suspend fun createLedger(name: String, type: String): Result<Ledger>
    suspend fun updateLedger(ledgerId: Long, name: String): Result<Ledger>
    suspend fun deleteLedger(ledgerId: Long): Result<Unit>
    suspend fun getMembers(ledgerId: Long): Result<List<LedgerMember>>
    suspend fun addMember(ledgerId: Long, userId: Long, role: String): Result<Unit>
    suspend fun removeMember(ledgerId: Long, userId: Long): Result<Unit>
}
