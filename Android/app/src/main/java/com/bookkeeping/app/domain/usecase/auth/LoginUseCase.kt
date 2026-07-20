package com.bookkeeping.app.domain.usecase.auth

import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.AuthRepository
import javax.inject.Inject

class LoginUseCase @Inject constructor(private val authRepository: AuthRepository) {
    suspend operator fun invoke(username: String, password: String): Result<Unit> {
        if (username.isBlank()) return Result.Error(AppError.ApiError(-1, "用户名不能为空"))
        if (password.isBlank()) return Result.Error(AppError.ApiError(-1, "密码不能为空"))
        return authRepository.login(username, password)
    }
}
