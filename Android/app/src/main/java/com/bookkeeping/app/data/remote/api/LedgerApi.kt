package com.bookkeeping.app.data.remote.api

import com.bookkeeping.app.data.remote.dto.*
import retrofit2.http.*

interface LedgerApi {
    @GET("api/v1/ledgers")
    suspend fun getLedgers(): ApiResponse<List<LedgerDto>>

    @POST("api/v1/ledgers")
    suspend fun createLedger(@Body request: CreateLedgerRequest): ApiResponse<LedgerDto>

    @GET("api/v1/ledgers/{ledgerId}")
    suspend fun getLedger(@Path("ledgerId") ledgerId: Long): ApiResponse<LedgerDto>

    @PUT("api/v1/ledgers/{ledgerId}")
    suspend fun updateLedger(@Path("ledgerId") ledgerId: Long, @Body request: UpdateLedgerRequest): ApiResponse<LedgerDto>

    @DELETE("api/v1/ledgers/{ledgerId}")
    suspend fun deleteLedger(@Path("ledgerId") ledgerId: Long): ApiResponse<Unit>

    @GET("api/v1/ledgers/{ledgerId}/members")
    suspend fun getMembers(@Path("ledgerId") ledgerId: Long): ApiResponse<List<LedgerMemberDto>>

    @POST("api/v1/ledgers/{ledgerId}/members")
    suspend fun addMember(@Path("ledgerId") ledgerId: Long, @Body request: AddMemberRequest): ApiResponse<Unit>

    @DELETE("api/v1/ledgers/{ledgerId}/members/{userId}")
    suspend fun removeMember(@Path("ledgerId") ledgerId: Long, @Path("userId") userId: Long): ApiResponse<Unit>
}
