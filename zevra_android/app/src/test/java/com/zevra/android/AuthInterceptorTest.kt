package com.zevra.android

import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.data.auth.AuthTokenStore
import com.zevra.android.data.remote.AuthInterceptor
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class AuthInterceptorTest {

    @Test
    fun `adds bearer token to protected request`() {
        val tokenStore = FakeTokenStore("jwt-token")
        val interceptor = AuthInterceptor(tokenStore, AuthSessionEvents())
        val chain = FakeChain(
            request = Request.Builder().url("http://localhost/api/v1/auth/me").build(),
            responseCode = 200
        )

        interceptor.intercept(chain).use { response ->
            assertEquals(200, response.code)
        }

        assertEquals("Bearer jwt-token", chain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `does not add bearer token to login request`() {
        val tokenStore = FakeTokenStore("old-token")
        val interceptor = AuthInterceptor(tokenStore, AuthSessionEvents())
        val chain = FakeChain(
            request = Request.Builder().url("http://localhost/api/v1/auth/login").build(),
            responseCode = 200
        )

        interceptor.intercept(chain).use { response ->
            assertEquals(200, response.code)
        }

        assertNull(chain.proceededRequest?.header("Authorization"))
    }

    @Test
    fun `clears token and emits event after protected request returns 401`() = runBlocking {
        val tokenStore = FakeTokenStore("expired-token")
        val events = AuthSessionEvents()
        val interceptor = AuthInterceptor(tokenStore, events)
        val chain = FakeChain(
            request = Request.Builder().url("http://localhost/api/v1/auth/me").build(),
            responseCode = 401
        )

        val unauthorizedEvent = async { events.unauthorized.first() }

        interceptor.intercept(chain).use { response ->
            assertEquals(401, response.code)
        }

        assertNull(tokenStore.token)
        withTimeout(1_000) { unauthorizedEvent.await() }
    }

    private class FakeChain(
        private val request: Request,
        private val responseCode: Int
    ) : Interceptor.Chain {
        var proceededRequest: Request? = null

        override fun request(): Request = request

        override fun proceed(request: Request): Response {
            proceededRequest = request
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message(if (responseCode == 401) "Unauthorized" else "OK")
                .body("{}".toResponseBody())
                .build()
        }

        override fun connection(): Connection? = null

        override fun call(): Call = throw UnsupportedOperationException("Not used in test")

        override fun connectTimeoutMillis(): Int = 10_000

        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this

        override fun readTimeoutMillis(): Int = 10_000

        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this

        override fun writeTimeoutMillis(): Int = 10_000

        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }

    private class FakeTokenStore(initialToken: String?) : AuthTokenStore {
        var token: String? = initialToken

        override suspend fun getAccessToken(): String? = token

        override suspend fun saveAccessToken(token: String, expiresInSeconds: Long) {
            this.token = token
        }

        override suspend fun clear() {
            token = null
        }
    }
}
