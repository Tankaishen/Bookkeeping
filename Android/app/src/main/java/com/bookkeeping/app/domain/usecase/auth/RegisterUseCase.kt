package com.bookkeeping.app.domain.usecase.auth

import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.AuthRepository
import javax.inject.Inject

class RegisterUseCase @Inject constructor(private val authRepository: AuthRepository) {
    suspend operator fun invoke(username: String, email: String, password: String, confirmPassword: String): Result<Unit> {
        if (username.isBlank()) return Result.Error(AppError.ApiError(-1, "用户名不能为空"))
        if (email.isBlank()) return Result.Error(AppError.ApiError(-1, "邮箱不能为空"))
        if (password.length < 6) return Result.Error(AppError.ApiError(-1, "密码至少6位"))
        if (password != confirmPassword) return Result.Error(AppError.ApiError(-1, "两次密码不一致"))
        return authRepository.register(username, email, password)
    }
}
