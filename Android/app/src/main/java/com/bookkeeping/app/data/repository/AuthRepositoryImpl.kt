package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.remote.api.AuthApi
import com.bookkeeping.app.data.remote.dto.*
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.model.User
import com.bookkeeping.app.domain.repository.AuthRepository
import com.bookkeeping.app.util.TokenManager
import javax.inject.Inject

class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val tokenManager: TokenManager
) : AuthRepository {

    override suspend fun login(username: String, password: String): Result<Unit> = safeApiCall {
        val response = authApi.login(LoginRequest(username, password))
        if (response.code == 0 && response.data != null) {
            tokenManager.accessToken = response.data.tokens.access_token
            tokenManager.refreshToken = response.data.tokens.refresh_token
        } else throw ApiException(response.code, response.message)
    }

    override suspend fun register(username: String, email: String, password: String): Result<Unit> = safeApiCall {
        val response = authApi.register(RegisterRequest(username, email, password))
        if (response.code == 0 && response.data != null) {
            tokenManager.accessToken = response.data.tokens.access_token
            tokenManager.refreshToken = response.data.tokens.refresh_token
        } else throw ApiException(response.code, response.message)
    }

    override suspend fun getCurrentUser(): Result<User> = safeApiCall {
        val response = authApi.getCurrentUser()
        if (response.code == 0 && response.data != null) {
            response.data.let { User(it.id, it.username, it.email, it.avatar, it.status) }
        } else throw ApiException(response.code, response.message)
    }

    override suspend fun updateProfile(email: String?, avatar: String?): Result<User> = safeApiCall {
        val response = authApi.updateProfile(UpdateProfileRequest(email, avatar))
        if (response.code == 0 && response.data != null) {
            response.data.let { User(it.id, it.username, it.email, it.avatar, it.status) }
        } else throw ApiException(response.code, response.message)
    }

    override suspend fun changePassword(oldPassword: String, newPassword: String): Result<Unit> = safeApiCall {
        val response = authApi.changePassword(ChangePasswordRequest(oldPassword, newPassword))
        if (response.code != 0) throw ApiException(response.code, response.message)
    }

    override suspend fun getOAuthUrl(provider: String): Result<Map<String, String>> = safeApiCall {
        val response = authApi.getOAuthUrl(provider)
        if (response.code == 0 && response.data != null) response.data
        else throw ApiException(response.code, response.message)
    }

    override fun isLoggedIn(): Boolean = tokenManager.isLoggedIn()
    override fun logout() = tokenManager.clearTokens()
}
