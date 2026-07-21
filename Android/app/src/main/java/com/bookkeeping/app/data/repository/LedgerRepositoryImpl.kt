package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.remote.api.LedgerApi
import com.bookkeeping.app.data.remote.dto.*
import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.domain.model.LedgerMember
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.LedgerRepository
import javax.inject.Inject

class LedgerRepositoryImpl @Inject constructor(private val ledgerApi: LedgerApi) : LedgerRepository {

    override suspend fun getLedgers(): Result<List<Ledger>> = safeApiCall {
        val r = ledgerApi.getLedgers()
        if (r.code == 0 && r.data != null) r.data.map { Ledger(it.id, it.name, it.type, it.owner_id, it.created_at) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun createLedger(name: String, type: String): Result<Ledger> = safeApiCall {
        val r = ledgerApi.createLedger(CreateLedgerRequest(name, type))
        if (r.code == 0 && r.data != null) r.data.let { Ledger(it.id, it.name, it.type, it.owner_id, it.created_at) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun updateLedger(ledgerId: Long, name: String): Result<Ledger> = safeApiCall {
        val r = ledgerApi.updateLedger(ledgerId, UpdateLedgerRequest(name))
        if (r.code == 0 && r.data != null) r.data.let { Ledger(it.id, it.name, it.type, it.owner_id, it.created_at) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun deleteLedger(ledgerId: Long): Result<Unit> = safeApiCall {
        val r = ledgerApi.deleteLedger(ledgerId)
        if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun getMembers(ledgerId: Long): Result<List<LedgerMember>> = safeApiCall {
        val r = ledgerApi.getMembers(ledgerId)
        if (r.code == 0 && r.data != null) r.data.map { LedgerMember(it.id, it.user_id, it.username ?: "用户 ${it.user_id}", it.role, it.joined_at) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun addMember(ledgerId: Long, userId: Long, role: String): Result<Unit> = safeApiCall {
        val r = ledgerApi.addMember(ledgerId, AddMemberRequest(userId, role))
        if (r.code != 0) throw ApiException(r.code, r.message)
    }

    override suspend fun removeMember(ledgerId: Long, userId: Long): Result<Unit> = safeApiCall {
        val r = ledgerApi.removeMember(ledgerId, userId)
        if (r.code != 0) throw ApiException(r.code, r.message)
    }
}
