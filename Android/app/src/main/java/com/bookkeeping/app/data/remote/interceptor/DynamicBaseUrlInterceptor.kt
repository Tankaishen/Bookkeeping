package com.bookkeeping.app.data.remote.interceptor

import com.bookkeeping.app.util.TokenManager
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class DynamicBaseUrlInterceptor @Inject constructor(
    private val tokenManager: TokenManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val baseUrl = tokenManager.serverUrl.let { if (it.endsWith("/")) it else "$it/" }
        val newUrl = baseUrl.toHttpUrl().newBuilder()
            .addPathSegments(original.url.encodedPath.removePrefix("/"))
            .encodedQuery(original.url.encodedQuery)
            .build()
        return chain.proceed(original.newBuilder().url(newUrl).build())
    }
}
