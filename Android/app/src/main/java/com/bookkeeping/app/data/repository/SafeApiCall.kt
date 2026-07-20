package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.remote.dto.ApiException
import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Result

internal suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> {
    return try {
        Result.Success(block())
    } catch (e: ApiException) {
        if (e.code == 401) Result.Error(AppError.AuthError)
        else Result.Error(AppError.ApiError(e.code, e.message))
    } catch (e: retrofit2.HttpException) {
        when (e.code()) {
            401 -> Result.Error(AppError.AuthError)
            409 -> Result.Error(AppError.ConflictError(e.message()))
            else -> Result.Error(AppError.ApiError(e.code(), e.message()))
        }
    } catch (e: java.io.IOException) {
        Result.Error(AppError.NetworkError("网络连接失败，请检查网络"))
    } catch (e: Exception) {
        Result.Error(AppError.NetworkError(e.message ?: "未知错误"))
    }
}
