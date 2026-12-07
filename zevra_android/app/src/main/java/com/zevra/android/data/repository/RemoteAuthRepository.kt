package com.zevra.android.data.repository

import com.google.gson.Gson
import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.data.auth.AuthTokenStore
import com.zevra.android.data.auth.SessionPreferences
import com.zevra.android.data.remote.ApiErrorResponseDto
import com.zevra.android.data.remote.AuthUserDto
import com.zevra.android.data.remote.LoginRequest
import com.zevra.android.data.remote.RegisterRequest
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.domain.model.User
import com.zevra.android.domain.model.UserRole
import com.zevra.android.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteAuthRepository @Inject constructor(
    private val apiService: ZevraApiService,
    private val tokenStore: AuthTokenStore,
    private val preferencesDataStore: SessionPreferences,
    private val sessionEvents: AuthSessionEvents,
    private val gson: Gson
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUser: Flow<User?> = _currentUser

    init {
        scope.launch {
            sessionEvents.unauthorized.collect {
                _currentUser.value = null
                preferencesDataStore.setLoggedInUserId(null)
            }
        }
    }

    override suspend fun restoreSession(): Result<User?> {
        val token = tokenStore.getAccessToken() ?: run {
            _currentUser.value = null
            return Result.success(null)
        }

        return try {
            val user = apiService.getAuthMe().toDomainUser()
            validateCustomer(user)
            _currentUser.value = user
            preferencesDataStore.setLoggedInUserId(user.id)
            Result.success(user)
        } catch (error: Exception) {
            if (error is HttpException && error.code() == 401) {
                clearSession()
                Result.success(null)
            } else {
                // Keep the encrypted token for a later retry when the failure
                // may be transient (for example, the local server is offline).
                _currentUser.value = null
                Result.failure(mapError(error, "Unable to restore your session."))
            }
        }
    }

    override suspend fun login(email: String, password: String): Result<User> {
        return try {
            val response = apiService.login(
                LoginRequest(
                    email = email.trim().lowercase(),
                    password = password
                )
            )
            if (!response.tokenType.equals("Bearer", ignoreCase = true)) {
                return Result.failure(
                    IllegalStateException("The server returned an unsupported token type.")
                )
            }

            tokenStore.saveAccessToken(response.accessToken, response.expiresInSeconds)
            val user = try {
                apiService.getAuthMe().toDomainUser()
            } catch (error: Exception) {
                tokenStore.clear()
                throw error
            }
            validateCustomer(user)
            _currentUser.value = user
            preferencesDataStore.setLoggedInUserId(user.id)
            Result.success(user)
        } catch (error: Exception) {
            Result.failure(mapError(error, "Unable to sign in. Please try again."))
        }
    }

    override suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<User> {
        return try {
            apiService.register(
                RegisterRequest(
                    email = email.trim().lowercase(),
                    password = password,
                    fullName = fullName.trim(),
                    phoneNumber = phone.trim().takeIf { it.isNotEmpty() }
                )
            )
            // The register endpoint intentionally returns no token, so Phase
            // 02D signs the new Customer in immediately for a seamless flow.
            login(email, password).fold(
                onSuccess = { Result.success(it) },
                onFailure = {
                    Result.failure(
                        IllegalStateException(
                            "Your account was created, but automatic sign-in failed. Please sign in."
                        )
                    )
                }
            )
        } catch (error: Exception) {
            Result.failure(mapError(error, "Registration failed. Please try again."))
        }
    }

    override suspend fun requestPasswordReset(email: String): Result<Unit> {
        return Result.failure(
            UnsupportedOperationException(
                "Password reset is not available yet. Please contact Zevra support."
            )
        )
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): Result<Unit> {
        return Result.failure(
            UnsupportedOperationException(
                "Changing your password in the app is not available yet."
            )
        )
    }

    override suspend fun logout() {
        clearSession()
    }

    override suspend fun updateProfile(
        fullName: String,
        email: String,
        phone: String,
        avatarUrl: String?
    ): Result<User> {
        return Result.failure(
            UnsupportedOperationException(
                "Profile updates are not available yet."
            )
        )
    }

    private suspend fun clearSession() {
        tokenStore.clear()
        preferencesDataStore.setLoggedInUserId(null)
        _currentUser.value = null
    }

    private suspend fun AuthUserDto.toDomainUser(): User {
        val parsedRole = runCatching { UserRole.valueOf(role.uppercase()) }
            .getOrElse { throw IllegalStateException("The server returned an unknown account role.") }
        return User(
            id = id,
            fullName = fullName,
            email = email,
            phone = phoneNumber.orEmpty(),
            avatarUrl = avatarUrl.orEmpty(),
            preferredCityId = preferencesDataStore.preferredCityId.first(),
            role = parsedRole,
            isActive = status == null || status.equals("ACTIVE", ignoreCase = true),
            isLocked = status.equals("LOCKED", ignoreCase = true)
        )
    }

    private suspend fun validateCustomer(user: User) {
        if (user.isLocked || !user.isActive) {
            clearSession()
            throw IllegalStateException("Tài khoản của bạn đã bị khóa hoặc vô hiệu hóa.")
        }
        if (user.role != UserRole.CUSTOMER) {
            clearSession()
            throw IllegalStateException(
                "Ứng dụng di động này dành riêng cho tài khoản Khách hàng. Đối tác/Nhân viên vui lòng sử dụng cổng web Zevra."
            )
        }
    }

    private fun mapError(error: Exception, fallback: String): Exception {
        return when (error) {
            is HttpException -> {
                val apiError = runCatching {
                    error.response()?.errorBody()?.string()?.let {
                        gson.fromJson(it, ApiErrorResponseDto::class.java)?.error
                    }
                }.getOrNull()
                val message = when (apiError?.code) {
                    "INVALID_CREDENTIALS" -> "Email hoặc mật khẩu không chính xác."
                    "EMAIL_ALREADY_EXISTS" -> "Email này đã được đăng ký tài khoản."
                    "VALIDATION_ERROR" -> apiError.fieldErrors?.values?.firstOrNull()
                        ?: "Thông tin nhập vào chưa hợp lệ. Vui lòng kiểm tra lại."
                    "ACCESS_DENIED" -> "Bạn không có quyền thực hiện thao tác này."
                    else -> fallback
                }
                IllegalStateException(message)
            }
            is IOException -> IllegalStateException(
                "Không thể kết nối đến máy chủ Zevra. Vui lòng kiểm tra mạng và thử lại."
            )
            else -> error
        }
    }
}
