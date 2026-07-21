package com.bookkeeping.app.domain.repository

import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.model.User

interface AuthRepository {
    suspend fun login(username: String, password: String): Result<Unit>
    suspend fun register(username: String, email: String, password: String): Result<Unit>
    suspend fun getCurrentUser(): Result<User>
    suspend fun updateProfile(email: String?, avatar: String?): Result<User>
    suspend fun changePassword(oldPassword: String, newPassword: String): Result<Unit>
    suspend fun getOAuthUrl(provider: String): Result<Map<String, String>>
    fun isLoggedIn(): Boolean
    fun logout()
}
