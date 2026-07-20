package com.bookkeeping.app.domain.usecase.auth

import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.model.User
import com.bookkeeping.app.domain.repository.AuthRepository
import javax.inject.Inject

class GetCurrentUserUseCase @Inject constructor(private val authRepository: AuthRepository) {
    suspend operator fun invoke(): Result<User> = authRepository.getCurrentUser()
}
