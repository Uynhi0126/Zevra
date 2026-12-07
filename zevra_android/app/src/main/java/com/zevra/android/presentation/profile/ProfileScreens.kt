package com.zevra.android.presentation.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.BottomNavTab
import com.zevra.android.presentation.common.BottomNavigationBar
import com.zevra.android.presentation.common.ConfirmationDialog
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens

/**
 * A14 — Customer Profile Screen
 */
@Composable
fun ProfileScreen(
    onOpenMyBookings: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenReviews: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenLocationPreferences: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelpSupport: () -> Unit,
    onLoggedOut: () -> Unit,
    onBottomTabSelected: (BottomNavTab) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showLogoutDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomNavigationBar(
                selectedTab = BottomNavTab.PROFILE,
                onTabSelected = onBottomTabSelected
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = ZevraDimens.Space24),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
        ) {
            // Gradient Header Profile Card
            item {
                val user = uiState.user
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(ZevraColors.Primary, ZevraColors.PrimaryDark)
                            )
                        )
                        .statusBarsPadding()
                        .padding(
                            horizontal = ZevraDimens.HorizontalPadding,
                            vertical = ZevraDimens.Space24
                        )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
                        ) {
                            AsyncImage(
                                model = user?.avatarUrl,
                                contentDescription = user?.fullName ?: "Customer avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ZevraColors.WhiteSurface, CircleShape)
                                    .background(ZevraColors.LavenderBackground)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = user?.fullName ?: "Guest Customer",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = ZevraColors.WhiteSurface
                                )
                                Text(
                                    text = user?.email ?: "Sign in to sync bookings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZevraColors.WhiteSurface.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(ZevraDimens.CardRadius),
                            color = ZevraColors.WhiteSurface.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = ZevraDimens.Space12),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileStat(count = uiState.bookingCount, label = stringResource(R.string.profile_stat_bookings))
                                ProfileStat(count = uiState.favoriteCount, label = stringResource(R.string.profile_stat_favorites))
                                ProfileStat(count = uiState.reviewCount, label = stringResource(R.string.profile_stat_reviews))
                            }
                        }
                    }
                }
            }

            // Activity Menu Group
            item {
                Column(
                    modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                ) {
                    Text(
                        text = stringResource(R.string.profile_activity_group),
                        style = MaterialTheme.typography.labelLarge,
                        color = ZevraColors.SecondaryText
                    )
                    Surface(
                        shape = RoundedCornerShape(ZevraDimens.CardRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ZevraColors.Divider)
                    ) {
                        Column {
                            ProfileMenuRow(
                                icon = Icons.Rounded.Bookmark,
                                title = stringResource(R.string.bookings_title),
                                subtitle = "Lịch hẹn sắp tới & lịch sử",
                                onClick = onOpenMyBookings
                            )
                            HorizontalDivider(color = ZevraColors.Divider)
                            ProfileMenuRow(
                                icon = Icons.Rounded.Favorite,
                                title = stringResource(R.string.favorites_title),
                                subtitle = "Salon làm đẹp & nhà hàng đã lưu",
                                onClick = onOpenFavorites
                            )
                            HorizontalDivider(color = ZevraColors.Divider)
                            ProfileMenuRow(
                                icon = Icons.Rounded.RateReview,
                                title = stringResource(R.string.reviews_screen_title),
                                subtitle = "Đánh giá & nhận xét đã gửi",
                                onClick = onOpenReviews
                            )
                        }
                    }
                }
            }

            // Search Preferences Group
            item {
                Column(
                    modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                ) {
                    Text(
                        text = stringResource(R.string.profile_search_pref_group),
                        style = MaterialTheme.typography.labelLarge,
                        color = ZevraColors.SecondaryText
                    )
                    Surface(
                        shape = RoundedCornerShape(ZevraDimens.CardRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ZevraColors.Divider)
                    ) {
                        Column {
                            ProfileMenuRow(
                                icon = Icons.Rounded.LocationOn,
                                title = stringResource(R.string.location_title),
                                subtitle = uiState.preferredCity?.name ?: "Chọn thành phố khám phá",
                                trailingLabel = stringResource(R.string.home_change_city),
                                onClick = onOpenLocationPreferences
                            )
                            HorizontalDivider(color = ZevraColors.Divider)
                            ProfileMenuRow(
                                icon = Icons.Rounded.Notifications,
                                title = stringResource(R.string.settings_notifications_group),
                                subtitle = "Nhắc nhở lịch hẹn & thông báo",
                                onClick = onOpenSettings
                            )
                        }
                    }
                }
            }

            // Account & Preferences Menu Group
            item {
                Column(
                    modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                ) {
                    Text(
                        text = stringResource(R.string.profile_account_group),
                        style = MaterialTheme.typography.labelLarge,
                        color = ZevraColors.SecondaryText
                    )
                    Surface(
                        shape = RoundedCornerShape(ZevraDimens.CardRadius),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ZevraColors.Divider)
                    ) {
                        Column {
                            ProfileMenuRow(
                                icon = Icons.Rounded.Edit,
                                title = stringResource(R.string.profile_edit_title),
                                subtitle = "Tên, email, số điện thoại & ảnh đại diện",
                                onClick = onOpenEditProfile
                            )
                            HorizontalDivider(color = ZevraColors.Divider)
                            ProfileMenuRow(
                                icon = Icons.Rounded.Settings,
                                title = stringResource(R.string.settings_title),
                                subtitle = "Ngôn ngữ, giao diện & bảo mật",
                                onClick = onOpenSettings
                            )
                            HorizontalDivider(color = ZevraColors.Divider)
                            ProfileMenuRow(
                                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                title = stringResource(R.string.help_title),
                                subtitle = "Câu hỏi thường gặp & hỗ trợ",
                                onClick = onOpenHelpSupport
                            )
                        }
                    }
                }
            }

            // Logout
            item {
                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                    SecondaryButton(
                        text = stringResource(R.string.profile_logout),
                        isDestructive = true,
                        onClick = { showLogoutDialog = true }
                    )
                }
            }
        }
    }

    if (showLogoutDialog) {
        ConfirmationDialog(
            title = stringResource(R.string.profile_logout_title),
            message = stringResource(R.string.profile_logout_msg),
            confirmLabel = stringResource(R.string.profile_logout),
            dismissLabel = stringResource(R.string.profile_stay_signed_in),
            isDestructive = true,
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout(onLoggedOut)
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

@Composable
private fun ProfileStat(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = ZevraColors.WhiteSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ZevraColors.WhiteSurface.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingLabel: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZevraDimens.Space16, vertical = ZevraDimens.Space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ZevraColors.LavenderBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = ZevraColors.Primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZevraColors.SecondaryText
            )
        }
        if (!trailingLabel.isNullOrBlank()) {
            Text(
                text = trailingLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = ZevraColors.Primary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = ZevraColors.SecondaryText
        )
    }
}

/**
 * A15 — Edit Profile Screen
 */
@Composable
fun EditProfileScreen(
    onBackClick: () -> Unit,
    onProfileSaved: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val presetAvatars = remember {
        listOf(
            "https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=300&q=80",
            "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
            "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
            "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80"
        )
    }

    LaunchedEffect(Unit) {
        viewModel.prepareEditForm()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.profile_edit_title),
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = ZevraDimens.HorizontalPadding,
                            vertical = ZevraDimens.Space12
                        ),
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    SecondaryButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onBackClick,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = stringResource(R.string.action_save),
                        isLoading = uiState.isSaving,
                        onClick = { viewModel.saveProfile(onProfileSaved) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(ZevraDimens.HorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
            ) {
                AsyncImage(
                    model = uiState.avatarUrlInput,
                    contentDescription = "Ảnh đại diện đã chọn",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .border(2.dp, ZevraColors.Primary, CircleShape)
                        .background(ZevraColors.LavenderBackground)
                )
                Text(
                    text = "Chọn ảnh đại diện",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZevraColors.SecondaryText
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                    items(presetAvatars) { url ->
                        val selected = url == uiState.avatarUrlInput
                        AsyncImage(
                            model = url,
                            contentDescription = "Tùy chọn ảnh đại diện",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) ZevraColors.Primary else ZevraColors.Divider,
                                    shape = CircleShape
                                )
                                .clickable { viewModel.onAvatarSelected(url) }
                        )
                    }
                }
            }

            if (uiState.saveError != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ZevraDimens.CardRadius),
                    color = ZevraColors.Error.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, ZevraColors.Error.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = uiState.saveError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZevraColors.Error,
                        modifier = Modifier.padding(ZevraDimens.Space12)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ZevraColors.Divider)
            ) {
                Column(
                    modifier = Modifier.padding(ZevraDimens.Space20),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
                ) {
                    CustomTextField(
                        value = uiState.fullNameInput,
                        onValueChange = viewModel::onFullNameChange,
                        label = stringResource(R.string.auth_full_name_label),
                        placeholder = stringResource(R.string.auth_full_name_placeholder),
                        leadingIcon = Icons.Rounded.Person,
                        errorMessage = uiState.fullNameError,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    CustomTextField(
                        value = uiState.emailInput,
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
                        value = uiState.phoneInput,
                        onValueChange = viewModel::onPhoneChange,
                        label = stringResource(R.string.auth_phone_label),
                        placeholder = stringResource(R.string.auth_phone_placeholder),
                        leadingIcon = Icons.Rounded.Phone,
                        errorMessage = uiState.phoneError,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(ZevraDimens.Space12))
        }
    }
}
