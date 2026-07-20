package com.bookkeeping.app.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiResponse<T>(
    val code: Int,
    val message: String,
    val data: T?
)

class ApiException(val code: Int, override val message: String) : Exception(message)
