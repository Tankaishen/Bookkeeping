package com.bookkeeping.app.data.remote.api

import com.bookkeeping.app.data.remote.dto.*
import retrofit2.http.*

interface CategoryApi {
    @GET("api/v1/ledgers/{ledgerId}/categories")
    suspend fun getCategories(@Path("ledgerId") ledgerId: Long, @Query("type") type: String?): ApiResponse<List<CategoryDto>>

    @POST("api/v1/ledgers/{ledgerId}/categories")
    suspend fun createCategory(@Path("ledgerId") ledgerId: Long, @Body request: CreateCategoryRequest): ApiResponse<CategoryDto>

    @POST("api/v1/ledgers/{ledgerId}/categories/batch")
    suspend fun batchCreateCategories(@Path("ledgerId") ledgerId: Long, @Body request: BatchCreateCategoryRequest): ApiResponse<Any?>

    @PUT("api/v1/ledgers/{ledgerId}/categories/{id}")
    suspend fun updateCategory(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long, @Body request: UpdateCategoryRequest): ApiResponse<CategoryDto>

    @DELETE("api/v1/ledgers/{ledgerId}/categories/{id}")
    suspend fun deleteCategory(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<Any?>
}
