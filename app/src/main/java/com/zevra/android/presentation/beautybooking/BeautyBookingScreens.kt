package com.zevra.android.presentation.beautybooking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.domain.model.StaffTier
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.BookingSummaryCard
import com.zevra.android.presentation.common.CalendarComponent
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.DateSelector
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.FilterChip
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.StaffCard
import com.zevra.android.presentation.common.TimeSlotSelector
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A08 — Select Staff Screen
 */
@Composable
fun SelectStaffScreen(
    businessId: String,
    selectedServiceIds: List<String>,
    onBackClick: () -> Unit,
    onNextToDateTime: (staffId: String) -> Unit,
    viewModel: BeautyBookingViewModel
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle().value

    LaunchedEffect(businessId, selectedServiceIds) {
        viewModel.initialize(businessId, selectedServiceIds)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.beauty_select_specialist_title),
                subtitle = uiState.business?.name,
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = ZevraDimens.HorizontalPadding,
                            vertical = ZevraDimens.Space12
                        )
                ) {
                    PrimaryButton(
                        text = stringResource(R.string.beauty_btn_next_datetime),
                        enabled = uiState.selectedStaff != null,
                        onClick = {
                            val staffId = uiState.selectedStaff?.id ?: return@PrimaryButton
                            viewModel.loadScheduleForSelectedStaff(staffId)
                            onNextToDateTime(staffId)
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingState(message = stringResource(R.string.beauty_loading_specialists))
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(vertical = ZevraDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                ) {
                    Text(
                        text = stringResource(R.string.beauty_qualified_staff_desc, uiState.selectedServices.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZevraColors.SecondaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                        FilterChip(
                            label = stringResource(R.string.beauty_tier_all),
                            selected = uiState.tierFilter == null,
                            onClick = { viewModel.selectTierFilter(null) }
                        )
                        FilterChip(
                            label = stringResource(R.string.beauty_tier_senior),
                            selected = uiState.tierFilter == StaffTier.SENIOR,
                            onClick = { viewModel.selectTierFilter(StaffTier.SENIOR) }
                        )
                        FilterChip(
                            label = stringResource(R.string.beauty_tier_junior),
                            selected = uiState.tierFilter == StaffTier.JUNIOR,
                            onClick = { viewModel.selectTierFilter(StaffTier.JUNIOR) }
                        )
                    }
                }
            }

            if (uiState.filteredStaff.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.PersonOff,
                        title = stringResource(R.string.beauty_empty_staff_title),
                        subtitle = stringResource(R.string.beauty_empty_staff_subtitle)
                    )
                }
            } else {
                items(uiState.filteredStaff, key = { it.id }) { staff ->
                    Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                        StaffCard(
                            staff = staff,
                            selected = uiState.selectedStaff?.id == staff.id,
                            onClick = { viewModel.selectStaff(staff) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * A09 — Select Date & Time Screen
 */
@Composable
fun SelectDateTimeScreen(
    staffId: String,
    onBackClick: () -> Unit,
    onBookingConfirmed: (bookingId: String) -> Unit,
    viewModel: BeautyBookingViewModel
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle().value

    LaunchedEffect(staffId) {
        viewModel.loadScheduleForSelectedStaff(staffId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.beauty_select_datetime_title),
                subtitle = uiState.selectedStaff?.let { stringResource(R.string.beauty_with_staff, it.name) },
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = ZevraDimens.HorizontalPadding,
                            vertical = ZevraDimens.Space12
                        )
                ) {
                    PrimaryButton(
                        text = stringResource(R.string.beauty_btn_confirm_booking),
                        enabled = uiState.selectedTime != null && !uiState.isSubmitting,
                        isLoading = uiState.isSubmitting,
                        onClick = { viewModel.confirmBooking(onBookingConfirmed) }
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(vertical = ZevraDimens.Space16),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
        ) {
            if (uiState.errorMessage != null) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZevraDimens.HorizontalPadding),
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

            item {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.beauty_quick_date_picker),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)
                    )
                    DateSelector(
                        dates = uiState.bookingDates.take(14),
                        selectedDate = uiState.selectedDate,
                        unavailableDates = uiState.unavailableDates,
                        onDateSelected = viewModel::selectDate
                    )
                }
            }

            item {
                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                    CalendarComponent(
                        dates = uiState.bookingDates,
                        selectedDate = uiState.selectedDate,
                        unavailableDates = uiState.unavailableDates,
                        onDateSelected = viewModel::selectDate
                    )
                }
            }

            item {
                Column(
                    modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    Text(
                        text = stringResource(R.string.beauty_time_slots_title, Formatters.formatDuration(uiState.totalDurationMinutes)),
                        style = MaterialTheme.typography.titleMedium
                    )
                    when {
                        uiState.isSlotsLoading -> {
                            LoadingState(message = "Đang tải khung giờ trống...")
                        }
                        uiState.slotsErrorMessage != null -> {
                            ErrorState(
                                message = uiState.slotsErrorMessage!!,
                                onRetry = viewModel::retrySlots
                            )
                        }
                        else -> {
                            TimeSlotSelector(
                                slots = uiState.timeSlots,
                                selectedTime = uiState.selectedTime,
                                onTimeSelected = viewModel::selectTime
                            )
                        }
                    }
                }
            }

            item {
                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                    CustomTextField(
                        value = uiState.specialRequests,
                        onValueChange = viewModel::onSpecialRequestsChange,
                        label = stringResource(R.string.beauty_special_requests_label),
                        placeholder = stringResource(R.string.beauty_special_requests_placeholder)
                    )
                }
            }

            item {
                val timeLabel = uiState.selectedTime?.let { start ->
                    val end = start.plusMinutes(uiState.totalDurationMinutes.toLong())
                    "${Formatters.formatTime(start)} – ${Formatters.formatTime(end)}"
                } ?: "Chọn khung giờ"

                val fullAddress = uiState.business?.let { biz ->
                    Formatters.formatFullAddress(
                        address = biz.address,
                        ward = biz.ward,
                        district = biz.district,
                        cityName = uiState.businessCityName
                    )
                }.orEmpty()

                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                    BookingSummaryCard(
                        title = stringResource(R.string.beauty_booking_summary_title),
                        rows = buildList {
                            add("Cơ sở" to (uiState.business?.name ?: ""))
                            if (fullAddress.isNotBlank()) {
                                add("Địa chỉ" to fullAddress)
                            }
                            add("Dịch vụ" to uiState.selectedServices.joinToString(", ") { it.name })
                            add("Nhân viên" to (uiState.selectedStaff?.name ?: ""))
                            add("Ngày" to Formatters.formatDate(uiState.selectedDate))
                            add("Giờ" to timeLabel)
                            add("Tổng thời lượng" to Formatters.formatDuration(uiState.totalDurationMinutes))
                        },
                        highlightTotal = stringResource(R.string.beauty_summary_total) to Formatters.formatVnd(uiState.totalPriceVnd)
                    )
                }
            }
        }
    }
}
