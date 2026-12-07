package com.zevra.android.data.remote

import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.data.auth.AuthTokenStore
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val tokenStore: AuthTokenStore,
    private val sessionEvents: AuthSessionEvents
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath
        val isPublicAuthRequest = path.endsWith("/api/v1/auth/login") ||
            path.endsWith("/api/v1/auth/register") ||
            path.endsWith("/api/v1/health")

        val request = if (isPublicAuthRequest) {
            originalRequest
        } else {
            val token = runBlocking { tokenStore.getAccessToken() }
            if (token.isNullOrBlank()) {
                originalRequest
            } else {
                originalRequest.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
        }

        val response = chain.proceed(request)
        if (response.code == 401 && !isPublicAuthRequest) {
            runBlocking { tokenStore.clear() }
            sessionEvents.notifyUnauthorized()
        }
        return response
    }
}
