package com.zevra.android.data.remote

import com.zevra.android.data.secure.SessionStore
import okhttp3.Interceptor
import okhttp3.Response
import java.net.URI

class BearerTokenInterceptor(
    private val sessionStore: SessionStore,
    trustedBaseUrl: String
) : Interceptor {
    private val trustedUri = URI(trustedBaseUrl)

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        val isTrusted =
            url.scheme == trustedUri.scheme &&
                url.host.equals(trustedUri.host, ignoreCase = true) &&
                (trustedUri.port < 0 || url.port == trustedUri.port)
        val isAuthPublic =
            url.encodedPath.endsWith("/api/v1/auth/login") ||
                url.encodedPath.endsWith("/api/v1/auth/register")

        if (!isTrusted || isAuthPublic || request.header("Authorization") != null) {
            return chain.proceed(request)
        }
        val token = sessionStore.getAccessToken()
        if (token.isNullOrBlank()) return chain.proceed(request)
        return chain.proceed(
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        )
    }
}
