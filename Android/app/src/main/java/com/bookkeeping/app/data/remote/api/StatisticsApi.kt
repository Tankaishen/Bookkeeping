package com.bookkeeping.app.data.remote.api

import com.bookkeeping.app.data.remote.dto.*
import retrofit2.http.*

interface StatisticsApi {
    @GET("api/v1/ledgers/{ledgerId}/statistics/summary")
    suspend fun getSummary(@Path("ledgerId") ledgerId: Long, @Query("start") start: String?, @Query("end") end: String?, @Query("type") type: String?, @Query("currency") currency: String?): ApiResponse<SummaryDto>

    @GET("api/v1/ledgers/{ledgerId}/statistics/by-category")
    suspend fun getByCategory(@Path("ledgerId") ledgerId: Long, @Query("start") start: String?, @Query("end") end: String?, @Query("type") type: String?, @Query("currency") currency: String?, @Query("level") level: Int?): ApiResponse<List<CategoryStatDto>>

    @GET("api/v1/ledgers/{ledgerId}/statistics/trend")
    suspend fun getTrend(@Path("ledgerId") ledgerId: Long, @Query("start") start: String?, @Query("end") end: String?, @Query("granularity") granularity: String?): ApiResponse<List<TrendPointDto>>

    @GET("api/v1/ledgers/{ledgerId}/statistics/compare")
    suspend fun getCompare(@Path("ledgerId") ledgerId: Long, @Query("start") start: String?, @Query("end") end: String?): ApiResponse<List<CompareDto>>

    @GET("api/v1/ledgers/{ledgerId}/statistics/top")
    suspend fun getTop(@Path("ledgerId") ledgerId: Long, @Query("start") start: String?, @Query("end") end: String?, @Query("type") type: String?, @Query("limit") limit: Int?, @Query("level") level: Int?): ApiResponse<List<TopCategoryDto>>
}
