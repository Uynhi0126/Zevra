package com.zevra.android

import androidx.compose.ui.geometry.Offset
import com.zevra.android.domain.model.User
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.presentation.auth.AuthViewModel
import com.zevra.android.presentation.common.EyeBlinkAnimationMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EyeLogoAuthAnimationTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `blink animation math clamps and interpolates cleanly`() {
        assertEquals(0f, EyeBlinkAnimationMath.clampUnit(-0.4f), 0.0001f)
        assertEquals(1f, EyeBlinkAnimationMath.clampUnit(1.5f), 0.0001f)

        val mid = EyeBlinkAnimationMath.lerpOffset(
            start = Offset(0.10f, 0.30f),
            stop = Offset(0.30f, 0.50f),
            fraction = 0.5f
        )
        assertEquals(0.20f, mid.x, 0.0001f)
        assertEquals(0.40f, mid.y, 0.0001f)

        assertTrue(EyeBlinkAnimationMath.shouldDrawIris(0.0f))
        assertTrue(EyeBlinkAnimationMath.shouldDrawIris(0.85f))
        assertFalse(EyeBlinkAnimationMath.shouldDrawIris(0.98f))
        assertFalse(EyeBlinkAnimationMath.shouldDrawIris(1.0f))
    }

    @Test
    fun `login blink triggers once when ready and never restarts on state updates`() = runTest {
        val viewModel = AuthViewModel(FakeAuthRepository())

        assertFalse(viewModel.uiState.value.hasCompletedLoginBlink)
        assertFalse(viewModel.uiState.value.shouldTriggerLoginBlink)

        // Screen ready triggers blink once
        viewModel.onLoginScreenReady()
        assertTrue(viewModel.uiState.value.shouldTriggerLoginBlink)
        assertFalse(viewModel.uiState.value.hasCompletedLoginBlink)

        // Calling onLoginScreenReady again while active remains idempotent
        viewModel.onLoginScreenReady()
        assertTrue(viewModel.uiState.value.shouldTriggerLoginBlink)

        // Blink finishes -> returns to static idle state
        viewModel.onLoginBlinkFinished()
        assertTrue(viewModel.uiState.value.hasCompletedLoginBlink)
        assertFalse(viewModel.uiState.value.shouldTriggerLoginBlink)

        // Unrelated StateFlow mutations & subsequent ready callbacks must never re-trigger blink
        viewModel.onEmailChange("emma.nguyen@zevra.vn")
        viewModel.onPasswordChange("Password123")
        viewModel.onTogglePasswordVisibility()
        viewModel.clearBanners()
        viewModel.onLoginScreenReady()

        assertTrue(viewModel.uiState.value.hasCompletedLoginBlink)
        assertFalse(viewModel.uiState.value.shouldTriggerLoginBlink)
    }

    @Test
    fun `register blink triggers once when ready and never restarts on state updates`() = runTest {
        val viewModel = AuthViewModel(FakeAuthRepository())

        assertFalse(viewModel.uiState.value.hasCompletedRegisterBlink)
        assertFalse(viewModel.uiState.value.shouldTriggerRegisterBlink)

        viewModel.onRegisterScreenReady()
        assertTrue(viewModel.uiState.value.shouldTriggerRegisterBlink)

        viewModel.onRegisterBlinkFinished()
        assertTrue(viewModel.uiState.value.hasCompletedRegisterBlink)
        assertFalse(viewModel.uiState.value.shouldTriggerRegisterBlink)

        viewModel.onFullNameChange("Minh Anh")
        viewModel.onEmailChange("minhanh@zevra.vn")
        viewModel.onRegisterScreenReady()

        assertTrue(viewModel.uiState.value.hasCompletedRegisterBlink)
        assertFalse(viewModel.uiState.value.shouldTriggerRegisterBlink)
    }

    private class FakeAuthRepository : AuthRepository {
        override val currentUser: Flow<User?> = MutableStateFlow(null)

        override suspend fun login(email: String, password: String): Result<User> =
            Result.failure(UnsupportedOperationException())

        override suspend fun register(
            fullName: String,
            email: String,
            phone: String,
            password: String
        ): Result<User> = Result.failure(UnsupportedOperationException())

        override suspend fun requestPasswordReset(email: String): Result<Unit> = Result.success(Unit)

        override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun logout() = Unit

        override suspend fun updateProfile(
            fullName: String,
            email: String,
            phone: String,
            avatarUrl: String?
        ): Result<User> = Result.failure(UnsupportedOperationException())
    }
}
