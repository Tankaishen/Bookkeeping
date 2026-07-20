package com.bookkeeping.app.domain.usecase.ledger

import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.LedgerRepository
import javax.inject.Inject

class GetLedgersUseCase @Inject constructor(private val ledgerRepository: LedgerRepository) {
    suspend operator fun invoke(): Result<List<Ledger>> = ledgerRepository.getLedgers()
}
