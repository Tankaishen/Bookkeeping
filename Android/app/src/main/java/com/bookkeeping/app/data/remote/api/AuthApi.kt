package com.bookkeeping.app.data.remote.api

import com.bookkeeping.app.data.remote.dto.*
import retrofit2.http.*

interface AuthApi {
    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<TokenResponse>

    @POST("api/v1/auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiResponse<TokenResponse>

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): ApiResponse<TokenResponse>

    @GET("api/v1/auth/me")
    suspend fun getCurrentUser(): ApiResponse<UserDto>

    @PUT("api/v1/auth/me")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): ApiResponse<UserDto>

    @PUT("api/v1/auth/me/password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): ApiResponse<Unit>

    @GET("api/v1/auth/oauth/{provider}")
    suspend fun getOAuthUrl(@Path("provider") provider: String): ApiResponse<Map<String, String>>
}
