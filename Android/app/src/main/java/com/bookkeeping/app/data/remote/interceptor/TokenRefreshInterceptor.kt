package com.bookkeeping.app.data.remote.interceptor

import com.bookkeeping.app.data.remote.dto.ApiResponse
import com.bookkeeping.app.data.remote.dto.RefreshRequest
import com.bookkeeping.app.data.remote.dto.TokenResponse
import com.bookkeeping.app.util.AuthEventManager
import com.bookkeeping.app.util.TokenManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import javax.inject.Inject

class TokenRefreshInterceptor @Inject constructor(
    private val tokenManager: TokenManager,
    private val moshi: Moshi
) : Interceptor {

    private val mutex = Mutex()

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code != 401) return response

        val refreshToken = tokenManager.refreshToken ?: return response

        var refreshSucceeded = false
        runBlocking {
            mutex.withLock {
                val currentToken = tokenManager.accessToken
                val requestToken = chain.request().header("Authorization")?.removePrefix("Bearer ")
                if (currentToken != requestToken) {
                    // A concurrent request already refreshed the token; treat as success
                    // so we retry below with the fresh token.
                    refreshSucceeded = true
                    return@runBlocking
                }
                refreshSucceeded = refreshTokens(chain, refreshToken)
                if (!refreshSucceeded) {
                    tokenManager.clearTokens()
                    // Notify the UI layer to redirect to the login screen.
                    AuthEventManager.emitLogout()
                }
            }
        }

        val newToken = tokenManager.accessToken
        if (!refreshSucceeded || newToken == null) {
            // Refresh failed: hand the original 401 response back to the caller
            // WITHOUT closing it, so Retrofit can read the error body normally.
            // Closing it here and then returning it caused an IOException
            // ("closed") downstream.
            return response
        }

        // Refresh succeeded: discard the stale 401 response and retry the
        // original request with the fresh access token.
        response.close()
        val newRequest = chain.request().newBuilder()
            .header("Authorization", "Bearer $newToken")
            .build()
        return chain.proceed(newRequest)
    }

    private fun refreshTokens(chain: Interceptor.Chain, refreshToken: String): Boolean {
        val jsonAdapter = moshi.adapter(RefreshRequest::class.java)
        val body = jsonAdapter.toJson(RefreshRequest(refreshToken))
            .toRequestBody("application/json".toMediaType())

        val refreshRequest = Request.Builder()
            .url(chain.request().url.newBuilder().encodedPath("/api/v1/auth/refresh").build())
            .post(body)
            .build()

        return try {
            val refreshResponse = chain.proceed(refreshRequest)
            if (refreshResponse.isSuccessful) {
                val type = Types.newParameterizedType(ApiResponse::class.java, TokenResponse::class.java)
                val adapter = moshi.adapter<ApiResponse<TokenResponse>>(type)
                val apiResponse = adapter.fromJson(refreshResponse.body?.source()?.readUtf8() ?: "")
                if (apiResponse?.code == 0 && apiResponse.data != null) {
                    tokenManager.accessToken = apiResponse.data.access_token
                    tokenManager.refreshToken = apiResponse.data.refresh_token
                    true
                } else false
            } else {
                refreshResponse.close()
                false
            }
        } catch (e: Exception) {
            false
        }
    }
}
