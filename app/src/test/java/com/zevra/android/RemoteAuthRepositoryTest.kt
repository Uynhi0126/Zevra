package com.zevra.android

import com.google.gson.Gson
import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.data.auth.AuthTokenStore
import com.zevra.android.data.auth.SessionPreferences
import com.zevra.android.data.remote.AuthUserDto
import com.zevra.android.data.remote.LoginResponseDto
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.repository.RemoteAuthRepository
import com.zevra.android.domain.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.lang.reflect.Proxy

class RemoteAuthRepositoryTest {

    @Test
    fun `login saves token and loads customer profile from auth me`() = runTest {
        val tokenStore = FakeTokenStore()
        val repository = repository(
            tokenStore = tokenStore,
            handlers = mapOf(
                "login" to { loginResponse(role = "CUSTOMER") },
                "getAuthMe" to { authUser(role = "CUSTOMER") }
            )
        )

        val result = repository.login(" Nhi@Example.com ", "Password123")

        assertTrue(result.isSuccess)
        assertEquals("jwt-token", tokenStore.token)
        assertEquals(3600L, tokenStore.expiresInSeconds)
        assertEquals(UserRole.CUSTOMER, result.getOrThrow().role)
        assertEquals(result.getOrThrow(), repository.currentUser.first())
    }

    @Test
    fun `login rejects non customer and clears token`() = runTest {
        val tokenStore = FakeTokenStore()
        val repository = repository(
            tokenStore = tokenStore,
            handlers = mapOf(
                "login" to { loginResponse(role = "PROVIDER") },
                "getAuthMe" to { authUser(role = "PROVIDER") }
            )
        )

        val result = repository.login("provider@example.com", "Password123")

        assertTrue(result.isFailure)
        assertNull(tokenStore.token)
        assertNull(repository.currentUser.first())
    }

    @Test
    fun `register automatically signs in`() = runTest {
        val tokenStore = FakeTokenStore()
        var loginCalled = false
        val repository = repository(
            tokenStore = tokenStore,
            handlers = mapOf(
                "register" to { authUser(role = "CUSTOMER") },
                "login" to {
                    loginCalled = true
                    loginResponse(role = "CUSTOMER")
                },
                "getAuthMe" to { authUser(role = "CUSTOMER") }
            )
        )

        val result = repository.register(
            fullName = "Nhi",
            email = "nhi@example.com",
            phone = "0900000000",
            password = "Password123"
        )

        assertTrue(result.isSuccess)
        assertTrue(loginCalled)
        assertEquals("jwt-token", tokenStore.token)
    }

    @Test
    fun `restore session clears token after unauthorized response`() = runTest {
        val tokenStore = FakeTokenStore(initialToken = "expired-token")
        val unauthorized = HttpException(
            Response.error<Any>(
                401,
                "{}".toResponseBody("application/json".toMediaType())
            )
        )
        val repository = repository(
            tokenStore = tokenStore,
            handlers = mapOf("getAuthMe" to { throw unauthorized })
        )

        val result = repository.restoreSession()

        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow())
        assertNull(tokenStore.token)
    }

    @Test
    fun `logout clears token and current user`() = runTest {
        val tokenStore = FakeTokenStore()
        val repository = repository(
            tokenStore = tokenStore,
            handlers = mapOf(
                "login" to { loginResponse(role = "CUSTOMER") },
                "getAuthMe" to { authUser(role = "CUSTOMER") }
            )
        )
        repository.login("nhi@example.com", "Password123")

        repository.logout()

        assertNull(tokenStore.token)
        assertNull(repository.currentUser.first())
    }

    @Test
    fun `login maps server error envelope to invalid credentials message`() = runTest {
        val unauthorized = HttpException(
            Response.error<Any>(
                401,
                """{"success":false,"error":{"code":"INVALID_CREDENTIALS","message":"Email or password is incorrect."}}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )
        val repository = repository(
            tokenStore = FakeTokenStore(),
            handlers = mapOf("login" to { throw unauthorized })
        )

        val result = repository.login("nhi@example.com", "WrongPassword123")

        assertTrue(result.isFailure)
        assertEquals("Email hoặc mật khẩu không chính xác.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `register maps validation field error from server envelope`() = runTest {
        val validation = HttpException(
            Response.error<Any>(
                400,
                """{"success":false,"error":{"code":"VALIDATION_ERROR","message":"Request validation failed.","fieldErrors":{"password":"Password must be at least 8 characters."}}}"""
                    .toResponseBody("application/json".toMediaType())
            )
        )
        val repository = repository(
            tokenStore = FakeTokenStore(),
            handlers = mapOf("register" to { throw validation })
        )

        val result = repository.register(
            fullName = "Nhi",
            email = "nhi@example.com",
            phone = "0900000000",
            password = "short"
        )

        assertTrue(result.isFailure)
        assertEquals(
            "Password must be at least 8 characters.",
            result.exceptionOrNull()?.message
        )
    }

    private fun repository(
        tokenStore: FakeTokenStore,
        handlers: Map<String, () -> Any?>
    ): RemoteAuthRepository {
        val api = Proxy.newProxyInstance(
            ZevraApiService::class.java.classLoader,
            arrayOf(ZevraApiService::class.java)
        ) { _, method, _ ->
            val handler = handlers[method.name]
                ?: throw UnsupportedOperationException("Unexpected API call: ${method.name}")
            handler()
        } as ZevraApiService

        return RemoteAuthRepository(
            apiService = api,
            tokenStore = tokenStore,
            preferencesDataStore = FakeSessionPreferences(),
            sessionEvents = AuthSessionEvents(),
            gson = Gson()
        )
    }

    private fun authUser(role: String) = AuthUserDto(
        id = "42",
        email = "nhi@example.com",
        fullName = "Nhi",
        phoneNumber = "0900000000",
        avatarUrl = null,
        role = role,
        status = "ACTIVE"
    )

    private fun loginResponse(role: String) = LoginResponseDto(
        user = authUser(role),
        accessToken = "jwt-token",
        tokenType = "Bearer",
        expiresInSeconds = 3600
    )

    private class FakeTokenStore(initialToken: String? = null) : AuthTokenStore {
        var token: String? = initialToken
        var expiresInSeconds: Long? = null

        override suspend fun getAccessToken(): String? = token

        override suspend fun saveAccessToken(token: String, expiresInSeconds: Long) {
            this.token = token
            this.expiresInSeconds = expiresInSeconds
        }

        override suspend fun clear() {
            token = null
            expiresInSeconds = null
        }
    }

    private class FakeSessionPreferences : SessionPreferences {
        override val preferredCityId: Flow<Int> = MutableStateFlow(1)
        var loggedInUserId: String? = null

        override suspend fun setLoggedInUserId(userId: String?) {
            loggedInUserId = userId
        }
    }
}
