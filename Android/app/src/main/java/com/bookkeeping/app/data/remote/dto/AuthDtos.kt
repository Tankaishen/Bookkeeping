package com.bookkeeping.app.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LoginRequest(val username: String, val password: String)

@JsonClass(generateAdapter = true)
data class RegisterRequest(val username: String, val email: String, val password: String)

@JsonClass(generateAdapter = true)
data class RefreshRequest(val refresh_token: String)

@JsonClass(generateAdapter = true)
data class TokenResponse(val access_token: String, val refresh_token: String)

@JsonClass(generateAdapter = true)
data class AuthResponse(val user: UserDto, val tokens: TokenResponse)

@JsonClass(generateAdapter = true)
data class UserDto(val id: Long, val username: String, val email: String?, val avatar: String?, val status: String?)

@JsonClass(generateAdapter = true)
data class UpdateProfileRequest(val email: String?, val avatar: String?)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequest(val old_password: String, val new_password: String)
