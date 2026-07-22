package com.bookkeeping.app.data.remote.api

import com.bookkeeping.app.data.remote.dto.*
import okhttp3.MultipartBody
import retrofit2.http.*

interface BillApi {
    @GET("api/v1/ledgers/{ledgerId}/bills")
    suspend fun getBills(@Path("ledgerId") ledgerId: Long, @Query("page") page: Int, @Query("page_size") pageSize: Int, @Query("type") type: String?, @Query("keyword") keyword: String?, @Query("currency") currency: String?, @Query("category_id") categoryId: Long?, @Query("start_date") startDate: String?, @Query("end_date") endDate: String?): ApiResponse<BillListResponse>

    @POST("api/v1/ledgers/{ledgerId}/bills")
    suspend fun createBill(@Path("ledgerId") ledgerId: Long, @Body request: CreateBillRequest): ApiResponse<BillDto>

    @GET("api/v1/ledgers/{ledgerId}/bills/{id}")
    suspend fun getBill(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<BillDto>

    @PUT("api/v1/ledgers/{ledgerId}/bills/{id}")
    suspend fun updateBill(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long, @Body request: UpdateBillRequest): ApiResponse<BillDto>

    @DELETE("api/v1/ledgers/{ledgerId}/bills/{id}")
    suspend fun deleteBill(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<Any?>

    @HTTP(method = "DELETE", path = "api/v1/ledgers/{ledgerId}/bills/batch", hasBody = true)
    suspend fun batchDeleteBills(@Path("ledgerId") ledgerId: Long, @Body request: BatchDeleteRequest): ApiResponse<Any?>

    @POST("api/v1/ledgers/{ledgerId}/bills/{id}/restore")
    suspend fun restoreBill(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<Any?>

    @GET("api/v1/ledgers/{ledgerId}/bills/trash")
    suspend fun getTrash(@Path("ledgerId") ledgerId: Long, @Query("page") page: Int, @Query("page_size") pageSize: Int): ApiResponse<BillListResponse>

    @DELETE("api/v1/ledgers/{ledgerId}/bills/trash")
    suspend fun emptyTrash(@Path("ledgerId") ledgerId: Long): ApiResponse<Any?>

    @Multipart
    @POST("api/v1/ledgers/{ledgerId}/bills/{id}/attachments")
    suspend fun uploadAttachment(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long, @Part file: MultipartBody.Part): ApiResponse<AttachmentDto>

    @DELETE("api/v1/ledgers/{ledgerId}/bills/{id}/attachments/{attachId}")
    suspend fun deleteAttachment(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long, @Path("attachId") attachId: Long): ApiResponse<Any?>
}
