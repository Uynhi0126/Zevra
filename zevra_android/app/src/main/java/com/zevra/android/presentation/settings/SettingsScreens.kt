package com.zevra.android.presentation.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.domain.model.FaqItem
import com.zevra.android.domain.model.Review
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.FilterChip
import com.zevra.android.presentation.common.RatingComponent
import com.zevra.android.presentation.common.SearchBar
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A18 — Settings Screen
 */
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_subtitle),
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = ZevraDimens.HorizontalPadding,
                vertical = ZevraDimens.Space16
            ),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
        ) {
            if (uiState.feedbackMessage != null) {
                item {
                    StatusBanner(message = uiState.feedbackMessage!!, isError = false)
                }
            }
            if (uiState.errorMessage != null) {
                item {
                    StatusBanner(message = uiState.errorMessage!!, isError = true)
                }
            }

            // Notifications
            item {
                SettingsGroupCard(title = stringResource(R.string.settings_notifications_group)) {
                    SettingsToggleRow(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.settings_push_notifications),
                        subtitle = stringResource(R.string.settings_push_notifications_desc),
                        checked = uiState.settings.notificationsEnabled,
                        onCheckedChange = viewModel::toggleNotifications
                    )
                    HorizontalDivider(color = ZevraColors.Divider)
                    SettingsToggleRow(
                        icon = Icons.Rounded.CalendarMonth,
                        title = stringResource(R.string.settings_booking_reminders),
                        subtitle = stringResource(R.string.settings_booking_reminders_desc),
                        checked = uiState.settings.bookingRemindersEnabled,
                        onCheckedChange = viewModel::toggleBookingReminders
                    )
                }
            }

            // Language & Theme
            item {
                SettingsGroupCard(title = stringResource(R.string.settings_language_theme_group)) {
                    Column(
                        modifier = Modifier.padding(ZevraDimens.Space16),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = stringResource(R.string.settings_preferred_language),
                                tint = ZevraColors.Primary
                            )
                            Text(
                                text = stringResource(R.string.settings_preferred_language),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                            listOf("Tiếng Việt", "English").forEach { lang ->
                                FilterChip(
                                    label = lang,
                                    selected = uiState.settings.language == lang,
                                    onClick = { viewModel.setLanguage(lang) }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = ZevraColors.Divider)
                    SettingsToggleRow(
                        icon = Icons.Rounded.DarkMode,
                        title = stringResource(R.string.settings_dark_theme),
                        subtitle = stringResource(R.string.settings_dark_theme_desc),
                        checked = uiState.settings.darkThemeEnabled,
                        onCheckedChange = viewModel::toggleDarkTheme
                    )
                }
            }

            // Privacy & Security
            item {
                SettingsGroupCard(title = stringResource(R.string.settings_privacy_group)) {
                    SettingsToggleRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = stringResource(R.string.settings_share_analytics),
                        subtitle = stringResource(R.string.settings_share_analytics_desc),
                        checked = uiState.settings.shareAnalyticsEnabled,
                        onCheckedChange = viewModel::toggleShareAnalytics
                    )
                    HorizontalDivider(color = ZevraColors.Divider)
                    SettingsActionRow(
                        icon = Icons.Rounded.LockReset,
                        title = stringResource(R.string.settings_change_password),
                        subtitle = stringResource(R.string.settings_change_password_desc),
                        onClick = {
                            viewModel.clearMessages()
                            showChangePasswordDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_change_password),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                    CustomTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it },
                        label = stringResource(R.string.settings_current_password),
                        placeholder = "Nhập mật khẩu hiện tại",
                        isPassword = true
                    )
                    CustomTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = stringResource(R.string.settings_new_password),
                        placeholder = "Tối thiểu 8 ký tự",
                        isPassword = true
                    )
                    CustomTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = stringResource(R.string.settings_confirm_new_password),
                        placeholder = "Nhập lại mật khẩu mới",
                        isPassword = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.changePassword(currentPassword, newPassword, confirmPassword) {
                            showChangePasswordDialog = false
                            currentPassword = ""
                            newPassword = ""
                            confirmPassword = ""
                        }
                    }
                ) {
                    Text("Cập nhật", color = ZevraColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = ZevraColors.SecondaryText)
                }
            }
        )
    }
}

/**
 * A19 — Customer Reviews Screen (read-only history; reviews are submitted exclusively per COMPLETED booking in Booking Details)
 */
@Composable
fun ReviewsScreen(
    onBackClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.reviews_screen_title),
                subtitle = "${uiState.userReviews.size} đánh giá đã gửi",
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.userReviews.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = Icons.Rounded.RateReview,
                        title = stringResource(R.string.reviews_empty_title),
                        subtitle = stringResource(R.string.reviews_empty_desc)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = ZevraDimens.HorizontalPadding,
                        vertical = ZevraDimens.Space16
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    items(uiState.userReviews, key = { it.id }) { review ->
                        ReviewCard(review = review)
                    }
                }
            }
        }
    }
}

/**
 * A20 — Help & Support Screen
 */
@Composable
fun HelpSupportScreen(
    onBackClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var expandedFaqId by remember { mutableStateOf<String?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var issueTopic by remember { mutableStateOf("Hỗ trợ đặt lịch") }
    var issueDescription by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.help_title),
                subtitle = stringResource(R.string.help_subtitle),
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = ZevraDimens.HorizontalPadding,
                vertical = ZevraDimens.Space16
            ),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
        ) {
            if (uiState.feedbackMessage != null) {
                item {
                    StatusBanner(message = uiState.feedbackMessage!!, isError = false)
                }
            }
            if (uiState.errorMessage != null) {
                item {
                    StatusBanner(message = uiState.errorMessage!!, isError = true)
                }
            }

            // Support Categories
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    SupportTopicCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Hỗ trợ đặt lịch",
                        subtitle = "Hủy lịch & chọn khung giờ",
                        onClick = {
                            issueTopic = "Hỗ trợ đặt lịch"
                            showReportDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SupportTopicCard(
                        icon = Icons.Rounded.Person,
                        title = "Hỗ trợ tài khoản",
                        subtitle = "Hồ sơ & đăng nhập",
                        onClick = {
                            issueTopic = "Hỗ trợ tài khoản"
                            showReportDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search FAQs
            item {
                SearchBar(
                    query = uiState.faqSearchQuery,
                    onQueryChange = viewModel::onFaqSearchChange,
                    placeholder = "Tìm kiếm câu hỏi thường gặp..."
                )
            }

            item {
                Text(
                    text = stringResource(R.string.help_faq_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(uiState.filteredFaqItems, key = { it.id }) { faq ->
                FaqExpandableCard(
                    faq = faq,
                    expanded = expandedFaqId == faq.id,
                    onToggle = {
                        expandedFaqId = if (expandedFaqId == faq.id) null else faq.id
                    }
                )
            }

            // Contact Information Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ZevraDimens.CardRadius),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ZevraColors.Divider)
                ) {
                    Column(
                        modifier = Modifier.padding(ZevraDimens.Space16),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                    ) {
                        Text(
                            text = stringResource(R.string.help_contact_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Email, contentDescription = null, tint = ZevraColors.Primary)
                            Text("support@zevra.vn", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.PhoneInTalk, contentDescription = null, tint = ZevraColors.Primary)
                            Text("1900 6868 (08:00 – 22:00 hằng ngày)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                SecondaryButton(
                    text = stringResource(R.string.help_report_issue),
                    onClick = {
                        issueTopic = "Báo cáo sự cố ứng dụng"
                        showReportDialog = true
                    }
                )
                Spacer(modifier = Modifier.height(ZevraDimens.Space8))
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = ZevraColors.Primary)
                    Text(
                        text = issueTopic,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            text = {
                CustomTextField(
                    value = issueDescription,
                    onValueChange = { issueDescription = it },
                    label = "Chúng tôi có thể giúp gì cho bạn?",
                    placeholder = "Mô tả mã đặt lịch hoặc chi tiết sự cố...",
                    singleLine = false
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.submitSupportIssue(issueTopic, issueDescription)
                        showReportDialog = false
                        issueDescription = ""
                    }
                ) {
                    Text("Gửi báo cáo", color = ZevraColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = ZevraColors.SecondaryText)
                }
            }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = ZevraColors.SecondaryText
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ZevraDimens.CardRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ZevraColors.Divider)
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZevraDimens.Space16, vertical = ZevraDimens.Space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
    ) {
        Icon(icon, contentDescription = title, tint = ZevraColors.Primary)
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ZevraColors.WhiteSurface,
                checkedTrackColor = ZevraColors.Primary
            )
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val accent = if (isDestructive) ZevraColors.Error else ZevraColors.Primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZevraDimens.Space16, vertical = ZevraDimens.Space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
    ) {
        Icon(icon, contentDescription = title, tint = accent)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) ZevraColors.Error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZevraColors.SecondaryText
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = ZevraColors.SecondaryText
        )
    }
}

@Composable
private fun ReviewCard(review: Review) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider)
    ) {
        Column(
            modifier = Modifier.padding(ZevraDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = review.businessName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                RatingComponent(rating = review.rating)
            }
            Text(
                text = review.comment,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = Formatters.formatDate(review.date),
                style = MaterialTheme.typography.labelSmall,
                color = ZevraColors.SecondaryText
            )
        }
    }
}

@Composable
private fun SupportTopicCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider)
    ) {
        Column(
            modifier = Modifier.padding(ZevraDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ZevraColors.LavenderBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = ZevraColors.Primary)
            }
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ZevraColors.SecondaryText)
        }
    }
}

@Composable
private fun FaqExpandableCard(
    faq: FaqItem,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Button, onClick = onToggle),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider)
    ) {
        Column(modifier = Modifier.padding(ZevraDimens.Space16)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = faq.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = ZevraColors.Primary
                    )
                    Text(
                        text = faq.question,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = ZevraColors.SecondaryText
                )
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = faq.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZevraColors.SecondaryText,
                    modifier = Modifier.padding(top = ZevraDimens.Space8)
                )
            }
        }
    }
}

@Composable
private fun StatusBanner(message: String, isError: Boolean) {
    val accent = if (isError) ZevraColors.Error else ZevraColors.Success
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(ZevraDimens.Space12)
        )
    }
}
