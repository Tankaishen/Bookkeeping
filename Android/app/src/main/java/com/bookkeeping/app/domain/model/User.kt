package com.bookkeeping.app.domain.model

data class User(
    val id: Long,
    val username: String,
    val email: String?,
    val avatar: String?,
    val status: String?
)
