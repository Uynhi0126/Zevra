package com.zevra.android.presentation.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.EyeLogoAnimationMode
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.ZevraLogo
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens

/**
 * A01 — Splash Screen
 */
@Composable
fun SplashScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.splashDestination) {
        when (uiState.splashDestination) {
            SplashDestination.LOGIN -> onNavigateToLogin()
            SplashDestination.HOME -> onNavigateToHome()
            SplashDestination.PENDING -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ZevraColors.LavenderBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(ZevraDimens.HorizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
        ) {
            ZevraLogo(
                iconSize = 84.dp,
                showWordmark = false,
                animationMode = EyeLogoAnimationMode.SPLASH_GLOW
            )

            Text(
                text = "Zevra",
                style = MaterialTheme.typography.displaySmall,
                color = ZevraColors.MainText
            )

            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.titleMedium,
                color = ZevraColors.Primary
            )

            Spacer(modifier = Modifier.height(ZevraDimens.Space24))

            CircularProgressIndicator(
                modifier = Modifier.size(30.dp),
                color = ZevraColors.Primary,
                strokeWidth = 3.dp
            )
        }
    }
}

/**
 * A02 — Login Screen
 */
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showForgotDialog by remember { mutableStateOf(false) }
    var forgotEmail by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        viewModel.onLoginScreenReady()
    }

    val eyeAnimationMode = if (uiState.shouldTriggerLoginBlink && !uiState.hasCompletedLoginBlink) {
        EyeLogoAnimationMode.SINGLE_BLINK
    } else {
        EyeLogoAnimationMode.IDLE
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZevraColors.LavenderBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ZevraDimens.HorizontalPadding, vertical = ZevraDimens.Space24),
        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space20)
    ) {
        AuthBrandHeader(
            animationMode = eyeAnimationMode,
            onBlinkFinished = viewModel::onLoginBlinkFinished
        )

        Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space4)) {
            Text(
                text = stringResource(R.string.auth_welcome_back),
                style = MaterialTheme.typography.headlineMedium,
                color = ZevraColors.MainText
            )
            Text(
                text = stringResource(R.string.auth_login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = ZevraColors.SecondaryText
            )
        }

        if (uiState.errorBanner != null) {
            StatusMessageBanner(
                message = uiState.errorBanner!!,
                isError = true
            )
        }

        if (uiState.infoBanner != null) {
            StatusMessageBanner(
                message = uiState.infoBanner!!,
                isError = false
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            color = ZevraColors.WhiteSurface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(ZevraDimens.Space20),
                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
            ) {
                CustomTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChange,
                    label = stringResource(R.string.auth_email_label),
                    placeholder = stringResource(R.string.auth_email_placeholder),
                    leadingIcon = Icons.Rounded.Email,
                    errorMessage = uiState.emailError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )

                CustomTextField(
                    value = uiState.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = stringResource(R.string.auth_password_label),
                    placeholder = stringResource(R.string.auth_password_placeholder),
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                    passwordVisible = uiState.passwordVisible,
                    onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
                    errorMessage = uiState.passwordError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            forgotEmail = uiState.email
                            showForgotDialog = true
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.auth_forgot_password),
                            style = MaterialTheme.typography.labelLarge,
                            color = ZevraColors.Primary
                        )
                    }
                }

                PrimaryButton(
                    text = stringResource(R.string.auth_sign_in_button),
                    onClick = { viewModel.login(onLoginSuccess) },
                    isLoading = uiState.isLoading
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.auth_new_to_zevra),
                style = MaterialTheme.typography.bodyMedium,
                color = ZevraColors.SecondaryText
            )
            TextButton(onClick = onNavigateToRegister) {
                Text(
                    text = stringResource(R.string.auth_create_account),
                    style = MaterialTheme.typography.labelLarge,
                    color = ZevraColors.Primary
                )
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            containerColor = ZevraColors.WhiteSurface,
            title = {
                Text(
                    text = stringResource(R.string.auth_reset_password_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ZevraColors.MainText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                    Text(
                        text = stringResource(R.string.auth_reset_password_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZevraColors.SecondaryText
                    )
                    CustomTextField(
                        value = forgotEmail,
                        onValueChange = { forgotEmail = it },
                        label = stringResource(R.string.auth_email_label),
                        placeholder = stringResource(R.string.auth_email_placeholder),
                        leadingIcon = Icons.Rounded.Email
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.sendPasswordReset(forgotEmail)
                        showForgotDialog = false
                    }
                ) {
                    Text(stringResource(R.string.auth_send_link), color = ZevraColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = ZevraColors.SecondaryText)
                }
            }
        )
    }
}

/**
 * A03 — Register Screen
 */
@Composable
fun RegisterScreen(
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        withFrameNanos { }
        viewModel.onRegisterScreenReady()
    }

    val eyeAnimationMode = if (uiState.shouldTriggerRegisterBlink && !uiState.hasCompletedRegisterBlink) {
        EyeLogoAnimationMode.SINGLE_BLINK
    } else {
        EyeLogoAnimationMode.IDLE
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZevraColors.LavenderBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ZevraDimens.HorizontalPadding, vertical = ZevraDimens.Space24),
        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
    ) {
        AuthBrandHeader(
            animationMode = eyeAnimationMode,
            onBlinkFinished = viewModel::onRegisterBlinkFinished
        )

        Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space4)) {
            Text(
                text = stringResource(R.string.auth_register_title),
                style = MaterialTheme.typography.headlineMedium,
                color = ZevraColors.MainText
            )
            Text(
                text = stringResource(R.string.auth_register_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = ZevraColors.SecondaryText
            )
        }

        if (uiState.errorBanner != null) {
            StatusMessageBanner(
                message = uiState.errorBanner!!,
                isError = true
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            color = ZevraColors.WhiteSurface,
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier.padding(ZevraDimens.Space20),
                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
            ) {
                CustomTextField(
                    value = uiState.fullName,
                    onValueChange = viewModel::onFullNameChange,
                    label = stringResource(R.string.auth_full_name_label),
                    placeholder = stringResource(R.string.auth_full_name_placeholder),
                    leadingIcon = Icons.Rounded.Person,
                    errorMessage = uiState.fullNameError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )

                CustomTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChange,
                    label = stringResource(R.string.auth_email_label),
                    placeholder = stringResource(R.string.auth_email_placeholder),
                    leadingIcon = Icons.Rounded.Email,
                    errorMessage = uiState.emailError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )
                )

                CustomTextField(
                    value = uiState.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = stringResource(R.string.auth_phone_label),
                    placeholder = stringResource(R.string.auth_phone_placeholder),
                    leadingIcon = Icons.Rounded.Phone,
                    errorMessage = uiState.phoneError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    )
                )

                CustomTextField(
                    value = uiState.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = stringResource(R.string.auth_password_label),
                    placeholder = "Tối thiểu 8 ký tự",
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                    passwordVisible = uiState.passwordVisible,
                    onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
                    errorMessage = uiState.passwordError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    )
                )

                CustomTextField(
                    value = uiState.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = stringResource(R.string.auth_confirm_password_label),
                    placeholder = stringResource(R.string.auth_confirm_password_placeholder),
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                    passwordVisible = uiState.confirmPasswordVisible,
                    onTogglePasswordVisibility = viewModel::onToggleConfirmPasswordVisibility,
                    errorMessage = uiState.confirmPasswordError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = uiState.acceptedTerms,
                        onCheckedChange = viewModel::onTermsToggle,
                        colors = CheckboxDefaults.colors(checkedColor = ZevraColors.Primary)
                    )
                    Text(
                        text = stringResource(R.string.auth_terms_agreement),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZevraColors.SecondaryText
                    )
                }

                if (uiState.termsError != null) {
                    Text(
                        text = uiState.termsError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZevraColors.Error
                    )
                }

                Spacer(modifier = Modifier.height(ZevraDimens.Space4))

                PrimaryButton(
                    text = stringResource(R.string.auth_create_account),
                    onClick = { viewModel.register(onRegisterSuccess) },
                    isLoading = uiState.isLoading
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.auth_already_have_account),
                style = MaterialTheme.typography.bodyMedium,
                color = ZevraColors.SecondaryText
            )
            TextButton(onClick = onNavigateToLogin) {
                Text(
                    text = stringResource(R.string.auth_sign_in_button),
                    style = MaterialTheme.typography.labelLarge,
                    color = ZevraColors.Primary
                )
            }
        }
    }
}

@Composable
private fun AuthBrandHeader(
    animationMode: EyeLogoAnimationMode,
    onBlinkFinished: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
    ) {
        ZevraLogo(
            iconSize = 84.dp,
            showWordmark = false,
            animationMode = animationMode,
            onBlinkFinished = onBlinkFinished
        )

        Spacer(modifier = Modifier.height(ZevraDimens.Space4))

        Text(
            text = "Zevra",
            style = MaterialTheme.typography.displaySmall,
            color = ZevraColors.MainText,
            textAlign = TextAlign.Center
        )

        Text(
            text = "See more. Do more",
            style = MaterialTheme.typography.titleMedium,
            color = ZevraColors.Primary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StatusMessageBanner(
    message: String,
    isError: Boolean
) {
    val bg = if (isError) ZevraColors.Error.copy(alpha = 0.1f) else ZevraColors.Success.copy(alpha = 0.1f)
    val fg = if (isError) ZevraColors.Error else ZevraColors.Success
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(ZevraDimens.Space12)
        )
    }
}
