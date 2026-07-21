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
        var serverUrl = tokenManager.serverUrl.trim()
        if (!serverUrl.startsWith("http://") && !serverUrl.startsWith("https://")) {
            serverUrl = "http://$serverUrl"
        }
        if (!serverUrl.endsWith("/")) serverUrl += "/"

        val newUrl = try {
            serverUrl.toHttpUrl().newBuilder()
                .addPathSegments(original.url.encodedPath.removePrefix("/"))
                .encodedQuery(original.url.encodedQuery)
                .build()
        } catch (e: IllegalArgumentException) {
            return chain.proceed(original)
        }
        return chain.proceed(original.newBuilder().url(newUrl).build())
    }
}
