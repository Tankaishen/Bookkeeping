package com.bookkeeping.app.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LedgerDto(val id: Long, val name: String, val type: String, val owner_id: Long, val created_at: String?)

@JsonClass(generateAdapter = true)
data class CreateLedgerRequest(val name: String, val type: String)

@JsonClass(generateAdapter = true)
data class UpdateLedgerRequest(val name: String)

@JsonClass(generateAdapter = true)
data class LedgerMemberDto(val id: Long, val user_id: Long, val username: String?, val role: String, val joined_at: String?)

@JsonClass(generateAdapter = true)
data class AddMemberRequest(val user_id: Long, val role: String)
