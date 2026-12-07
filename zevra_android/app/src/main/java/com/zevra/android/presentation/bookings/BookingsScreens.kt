package com.zevra.android.presentation.bookings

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.usecase.CancellationEligibility
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.BookingCard
import com.zevra.android.presentation.common.BookingSummaryCard
import com.zevra.android.presentation.common.BottomNavTab
import com.zevra.android.presentation.common.BottomNavigationBar
import com.zevra.android.presentation.common.ConfirmationDialog
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.common.StatusBadge
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A12 — My Bookings Screen (Upcoming, History, Cancelled; no rescheduling)
 */
@Composable
fun MyBookingsScreen(
    onOpenBookingDetails: (bookingId: String) -> Unit,
    onExploreClick: () -> Unit,
    onBottomTabSelected: (BottomNavTab) -> Unit,
    viewModel: BookingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var bookingPendingCancel by remember { mutableStateOf<Booking?>(null) }
    var ineligibleReasonDialog by remember { mutableStateOf<String?>(null) }

    val tabs = listOf(
        BookingStatus.CONFIRMED to stringResource(R.string.bookings_tab_upcoming, uiState.upcomingBookings.size),
        BookingStatus.COMPLETED to stringResource(R.string.bookings_tab_history, uiState.historyBookings.size),
        BookingStatus.CANCELLED to stringResource(R.string.bookings_tab_cancelled, uiState.cancelledBookings.size)
    )
    val selectedTabIndex = tabs.indexOfFirst { it.first == uiState.selectedTab }.coerceAtLeast(0)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.bookings_title),
                subtitle = stringResource(R.string.bookings_subtitle),
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Làm mới",
                            tint = ZevraColors.Primary
                        )
                    }
                }
            )
        },
        bottomBar = {
            BottomNavigationBar(
                selectedTab = BottomNavTab.BOOKINGS,
                onTabSelected = onBottomTabSelected
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = ZevraColors.Primary
            ) {
                tabs.forEachIndexed { index, (status, label) ->
                    Tab(
                        selected = index == selectedTabIndex,
                        onClick = { viewModel.selectTab(status) },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (index == selectedTabIndex) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            if (uiState.feedbackMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = ZevraDimens.HorizontalPadding,
                            vertical = ZevraDimens.Space8
                        ),
                    shape = RoundedCornerShape(ZevraDimens.CardRadius),
                    color = ZevraColors.Success.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ZevraColors.Success.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = uiState.feedbackMessage!!,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ZevraColors.Success,
                        modifier = Modifier.padding(ZevraDimens.Space12)
                    )
                }
            }

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingState(message = "Đang tải danh sách lịch hẹn...")
                    }
                }
                uiState.errorMessage != null && uiState.allBookings.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorState(
                            message = uiState.errorMessage ?: "Không thể tải danh sách lịch hẹn.",
                            onRetry = viewModel::retry
                        )
                    }
                }
                uiState.visibleBookings.isEmpty() -> {
                    val (icon, title, subtitle) = when (uiState.selectedTab) {
                        BookingStatus.CONFIRMED -> Triple(
                            Icons.Rounded.CalendarMonth,
                            stringResource(R.string.bookings_empty_upcoming_title),
                            stringResource(R.string.bookings_empty_upcoming_desc)
                        )
                        BookingStatus.COMPLETED -> Triple(
                            Icons.Rounded.History,
                            stringResource(R.string.bookings_empty_history_title),
                            stringResource(R.string.bookings_empty_history_desc)
                        )
                        BookingStatus.CANCELLED -> Triple(
                            Icons.Rounded.EventBusy,
                            stringResource(R.string.bookings_empty_cancelled_title),
                            stringResource(R.string.bookings_empty_cancelled_desc)
                        )
                    }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            icon = icon,
                            title = title,
                            subtitle = subtitle,
                            actionLabel = if (uiState.selectedTab == BookingStatus.CONFIRMED) stringResource(R.string.action_explore) else null,
                            onActionClick = if (uiState.selectedTab == BookingStatus.CONFIRMED) onExploreClick else null
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = ZevraDimens.HorizontalPadding,
                            vertical = ZevraDimens.Space16
                        ),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                    ) {
                        items(uiState.visibleBookings, key = { it.id }) { booking ->
                            BookingCard(
                                booking = booking,
                                onViewDetails = { onOpenBookingDetails(booking.id) },
                                onCancelClick = if (booking.status == BookingStatus.CONFIRMED) {
                                    {
                                        when (val eligibility = viewModel.checkCancellationEligibility(booking)) {
                                            CancellationEligibility.Eligible -> bookingPendingCancel = booking
                                            is CancellationEligibility.Ineligible -> ineligibleReasonDialog = eligibility.reason
                                        }
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (bookingPendingCancel != null) {
        val target = bookingPendingCancel!!
        ConfirmationDialog(
            title = stringResource(R.string.bookings_cancel_dialog_title),
            message = stringResource(
                R.string.bookings_cancel_dialog_msg,
                target.businessName,
                Formatters.formatShortDate(target.date),
                Formatters.formatTime(target.startTime)
            ),
            confirmLabel = stringResource(R.string.bookings_cancel_confirm),
            dismissLabel = stringResource(R.string.bookings_keep_booking),
            isDestructive = true,
            onConfirm = {
                viewModel.cancelBooking(target.id)
                bookingPendingCancel = null
            },
            onDismiss = { bookingPendingCancel = null }
        )
    }

    if (ineligibleReasonDialog != null) {
        AlertDialog(
            onDismissRequest = { ineligibleReasonDialog = null },
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.bookings_cancel_unavailable_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = ineligibleReasonDialog!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZevraColors.SecondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = { ineligibleReasonDialog = null }) {
                    Text(stringResource(R.string.bookings_understood), color = ZevraColors.Primary)
                }
            }
        )
    }
}

/**
 * A13 — Booking Details Screen (2-hour cancellation rule, no rescheduling)
 */
@Composable
fun BookingDetailsScreen(
    bookingId: String,
    onBackClick: () -> Unit,
    onOpenBusiness: (businessId: String, domainType: DomainType) -> Unit,
    viewModel: BookingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCancelConfirmDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var reviewRating by remember { mutableDoubleStateOf(5.0) }
    var reviewComment by remember { mutableStateOf("") }

    LaunchedEffect(bookingId) {
        viewModel.loadBookingDetails(bookingId)
    }

    val booking = uiState.selectedBooking
    val eligibility = uiState.cancellationEligibility

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.bookings_details_title),
                subtitle = booking?.bookingCode,
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            if (booking != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                horizontal = ZevraDimens.HorizontalPadding,
                                vertical = ZevraDimens.Space12
                            ),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        when (booking.status) {
                            BookingStatus.CONFIRMED -> {
                                val canCancel = eligibility is CancellationEligibility.Eligible
                                SecondaryButton(
                                    text = if (canCancel) stringResource(R.string.bookings_cancel_confirm) else stringResource(R.string.bookings_policy_closed),
                                    enabled = canCancel && !uiState.isActionInProgress,
                                    isDestructive = true,
                                    onClick = { showCancelConfirmDialog = true }
                                )
                            }
                            BookingStatus.COMPLETED -> {
                                val alreadyReviewed = uiState.reviewedBookingIds.contains(booking.id)
                                PrimaryButton(
                                    text = if (alreadyReviewed) stringResource(R.string.bookings_review_submitted) else stringResource(R.string.bookings_write_review),
                                    enabled = !alreadyReviewed && !uiState.isActionInProgress,
                                    onClick = { showReviewDialog = true }
                                )
                            }
                            BookingStatus.CANCELLED -> {
                                PrimaryButton(
                                    text = stringResource(R.string.bookings_book_again, booking.businessName),
                                    onClick = { onOpenBusiness(booking.businessId, booking.domainType) }
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            booking == null && (uiState.detailErrorMessage != null || uiState.errorMessage != null) -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        message = uiState.detailErrorMessage ?: uiState.errorMessage!!,
                        onRetry = { viewModel.loadBookingDetails(bookingId) }
                    )
                }
            }
            booking == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingState(message = stringResource(R.string.bookings_loading_details))
                }
            }
            else -> {
                val isBeauty = booking.domainType == DomainType.BEAUTY_WELLNESS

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
                            Surface(
                                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                color = ZevraColors.Success.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ZevraColors.Success.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = uiState.feedbackMessage!!,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ZevraColors.Success,
                                    modifier = Modifier.padding(ZevraDimens.Space12)
                                )
                            }
                        }
                    }

                    if (uiState.errorMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                color = ZevraColors.Error.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, ZevraColors.Error.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = uiState.errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = ZevraColors.Error,
                                    modifier = Modifier.padding(ZevraDimens.Space12)
                                )
                            }
                        }
                    }

                    // Status & Booking Code Header
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(ZevraDimens.CardRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ZevraColors.Divider)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(ZevraDimens.Space16),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(ZevraColors.LavenderBackground),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ConfirmationNumber,
                                            contentDescription = stringResource(R.string.cd_booking_code),
                                            tint = ZevraColors.Primary
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(R.string.bookings_booking_id_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZevraColors.SecondaryText
                                        )
                                        Text(
                                            text = booking.bookingCode,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                StatusBadge(status = booking.status)
                            }
                        }
                    }

                    // Cancellation Details (ONLY shown for CANCELLED bookings)
                    if (booking.status == BookingStatus.CANCELLED) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                color = ZevraColors.Error.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, ZevraColors.Error.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(ZevraDimens.Space16),
                                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                                ) {
                                    Text(
                                        text = stringResource(R.string.bookings_cancel_info_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ZevraColors.Error
                                    )
                                    when {
                                        uiState.isHistoryLoading -> {
                                            Text(
                                                text = stringResource(R.string.bookings_cancel_history_loading),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ZevraColors.SecondaryText
                                            )
                                        }
                                        uiState.historyErrorMessage != null -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.bookings_cancel_history_error),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ZevraColors.Error,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { viewModel.retryCancellationHistory(booking.id) }
                                                ) {
                                                    Text(text = stringResource(R.string.action_retry))
                                                }
                                            }
                                        }
                                        else -> {
                                            val event = uiState.cancellationEvent
                                            val reasonText = event?.reason?.takeIf { it.isNotBlank() }
                                                ?: stringResource(R.string.bookings_cancel_reason_empty)
                                            val actorLabel = when (event?.actorRole?.uppercase()) {
                                                "CUSTOMER" -> stringResource(R.string.role_customer)
                                                "PROVIDER" -> stringResource(R.string.role_provider)
                                                "ADMIN" -> stringResource(R.string.role_admin)
                                                "STAFF" -> stringResource(R.string.role_staff)
                                                else -> null
                                            }
                                            Text(
                                                text = "${stringResource(R.string.bookings_cancel_reason_label)}: $reasonText",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (actorLabel != null) {
                                                Text(
                                                    text = "${stringResource(R.string.bookings_cancel_by_label)}: $actorLabel",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ZevraColors.SecondaryText
                                                )
                                            }
                                            if (event != null) {
                                                val cancelledTime = "${Formatters.formatTime(event.createdAt.toLocalTime())} · ${Formatters.formatShortDate(event.createdAt.toLocalDate())}"
                                                Text(
                                                    text = "${stringResource(R.string.bookings_cancel_time_label)}: $cancelledTime",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ZevraColors.SecondaryText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Business Card
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ZevraDimens.CardRadius))
                                .clickable { onOpenBusiness(booking.businessId, booking.domainType) },
                            shape = RoundedCornerShape(ZevraDimens.CardRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ZevraColors.Divider)
                        ) {
                            Row(
                                modifier = Modifier.padding(ZevraDimens.Space16),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                            ) {
                                AsyncImage(
                                    model = booking.businessImageUrl,
                                    contentDescription = booking.businessName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ZevraColors.LavenderBackground)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = booking.businessCategory,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZevraColors.Primary
                                    )
                                    Text(
                                        text = booking.businessName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val fullLocation = Formatters.formatFullAddress(
                                        address = booking.businessAddress,
                                        ward = booking.businessWard,
                                        district = booking.businessDistrict,
                                        cityName = booking.businessCityName
                                    )
                                    Text(
                                        text = fullLocation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZevraColors.SecondaryText
                                    )
                                }
                            }
                        }
                    }

                    // Beauty Services Breakdown OR Dining Info
                    if (isBeauty) {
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
                                        text = stringResource(R.string.bookings_selected_services),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    HorizontalDivider(color = ZevraColors.Divider)
                                    booking.services.forEach { svc ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = svc.serviceName,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = Formatters.formatDuration(svc.durationMinutes),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ZevraColors.SecondaryText
                                                )
                                            }
                                            Text(
                                                text = Formatters.formatVnd(svc.priceVnd),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ZevraColors.Primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Schedule & Details Summary
                    item {
                        val rows = buildList {
                            add(
                                "Địa chỉ" to Formatters.formatFullAddress(
                                    address = booking.businessAddress,
                                    ward = booking.businessWard,
                                    district = booking.businessDistrict,
                                    cityName = booking.businessCityName
                                )
                            )
                            add("Ngày" to Formatters.formatDate(booking.date))
                            add("Giờ" to "${Formatters.formatTime(booking.startTime)} – ${Formatters.formatTime(booking.endTime)}")
                            if (isBeauty) {
                                add("Nhân viên" to (booking.staffName ?: "Đã xếp nhân viên"))
                                if (!booking.staffRole.isNullOrBlank()) {
                                    add("Vai trò" to booking.staffRole)
                                }
                                add("Tổng thời lượng" to Formatters.formatDuration(booking.totalDurationMinutes))
                            } else {
                                add("Số khách" to "${booking.guestCount ?: 2} khách")
                                add("Khu vực" to (booking.diningAreaType?.label ?: booking.diningAreaName ?: "Trong nhà"))
                                add("Xếp bàn" to "Nhân viên sẽ xếp bàn khi đến nơi")
                            }
                            if (!booking.specialRequests.isNullOrBlank()) {
                                add("Ghi chú" to booking.specialRequests)
                            }
                        }
                        BookingSummaryCard(
                            title = if (isBeauty) "Thông tin lịch hẹn" else "Thông tin đặt bàn",
                            rows = rows,
                            highlightTotal = if (isBeauty && booking.totalPriceVnd > 0L) {
                                "Tạm tính dịch vụ" to Formatters.formatVnd(booking.totalPriceVnd)
                            } else {
                                null
                            }
                        )
                    }

                    // Cancellation Policy Section (Explicit 2-hour rule + explanation when ineligible)
                    item {
                        val isIneligibleConfirmed = booking.status == BookingStatus.CONFIRMED &&
                            eligibility is CancellationEligibility.Eligible
                        val containerColor = if (isIneligibleConfirmed) {
                            ZevraColors.Warning.copy(alpha = 0.12f)
                        } else {
                            ZevraColors.LavenderBackground.copy(alpha = 0.7f)
                        }
                        val borderColor = if (isIneligibleConfirmed) {
                            ZevraColors.Warning.copy(alpha = 0.45f)
                        } else {
                            ZevraColors.Divider
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(ZevraDimens.CardRadius),
                            color = containerColor,
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(ZevraDimens.Space16),
                                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = stringResource(R.string.bookings_policy_title),
                                        tint = if (isIneligibleConfirmed) ZevraColors.Warning else ZevraColors.Primary
                                    )
                                    Text(
                                        text = stringResource(R.string.bookings_policy_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.bookings_policy_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZevraColors.SecondaryText
                                )
                                if (booking.status == BookingStatus.CONFIRMED && eligibility is CancellationEligibility.Ineligible) {
                                    Text(
                                        text = eligibility.reason,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(ZevraDimens.Space8))
                    }
                }
            }
        }
    }

    if (showCancelConfirmDialog && booking != null) {
        ConfirmationDialog(
            title = stringResource(R.string.bookings_cancel_dialog_title),
            message = "Hủy lịch ${booking.bookingCode} tại ${booking.businessName} sẽ không thể hoàn tác và chưa hỗ trợ đổi giờ hẹn.",
            confirmLabel = stringResource(R.string.bookings_cancel_confirm),
            dismissLabel = stringResource(R.string.bookings_keep_booking),
            isDestructive = true,
            onConfirm = {
                viewModel.cancelBooking(booking.id)
                showCancelConfirmDialog = false
            },
            onDismiss = { showCancelConfirmDialog = false }
        )
    }

    if (showReviewDialog && booking != null) {
        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.bookings_review_dialog_title, booking.businessName),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                    Text(
                        text = stringResource(R.string.bookings_review_dialog_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZevraColors.SecondaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..5).forEach { star ->
                            IconButton(
                                onClick = { reviewRating = star.toDouble() },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (star <= reviewRating.toInt()) {
                                        Icons.Rounded.Star
                                    } else {
                                        Icons.Rounded.StarOutline
                                    },
                                    contentDescription = "$star sao",
                                    tint = ZevraColors.Warning,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    CustomTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        label = stringResource(R.string.bookings_review_comment_label),
                        placeholder = stringResource(R.string.bookings_review_comment_placeholder),
                        singleLine = false
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.submitReviewForBooking(booking, reviewRating, reviewComment)
                        showReviewDialog = false
                        reviewComment = ""
                    }
                ) {
                    Text(stringResource(R.string.action_submit), color = ZevraColors.Primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReviewDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = ZevraColors.SecondaryText)
                }
            }
        )
    }
}
