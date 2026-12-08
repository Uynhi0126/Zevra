package com.zevra.android.presentation.bookings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zevra.android.domain.model.DomainType
import com.zevra.android.presentation.common.BookingSummaryCard
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A11 — Booking Confirmation Screen (Beauty & Dining, no payment/deposit)
 */
@Composable
fun BookingConfirmationScreen(
    bookingId: String,
    onViewMyBookings: () -> Unit,
    onBackToHome: () -> Unit,
    viewModel: BookingConfirmationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scaleAnim = remember { Animatable(0.4f) }
    var showDemoQr by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler {
        onBackToHome()
    }

    LaunchedEffect(bookingId) {
        viewModel.loadBooking(bookingId)
    }

    LaunchedEffect(uiState.booking?.id) {
        if (uiState.booking != null) {
            scaleAnim.snapTo(0.4f)
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (uiState.booking != null) {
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
                        PrimaryButton(
                            text = stringResource(R.string.confirmation_view_my_bookings),
                            onClick = onViewMyBookings
                        )
                        SecondaryButton(
                            text = stringResource(R.string.confirmation_back_to_home),
                            onClick = onBackToHome
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingState(message = "Đang hoàn tất lịch hẹn của bạn...")
                }
            }
            uiState.booking == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        message = uiState.errorMessage ?: "Không tìm thấy lịch hẹn.",
                        onRetry = { viewModel.loadBooking(bookingId) }
                    )
                }
            }
            else -> {
                val booking = uiState.booking!!
                val isBeauty = booking.domainType == DomainType.BEAUTY_WELLNESS

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(
                        horizontal = ZevraDimens.HorizontalPadding,
                        vertical = ZevraDimens.Space24
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
                ) {
                    // Success Header & Animation
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .scale(scaleAnim.value)
                                    .clip(CircleShape)
                                    .background(ZevraColors.Success.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(if (isBeauty) R.string.confirmation_beauty_title else R.string.confirmation_dining_title),
                                    tint = ZevraColors.Success,
                                    modifier = Modifier.size(56.dp)
                                )
                            }

                            Text(
                                text = if (isBeauty) stringResource(R.string.confirmation_beauty_title) else stringResource(R.string.confirmation_dining_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = if (isBeauty) {
                                    stringResource(R.string.confirmation_beauty_desc)
                                } else {
                                    stringResource(R.string.confirmation_dining_desc)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZevraColors.SecondaryText,
                                textAlign = TextAlign.Center
                            )

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ZevraColors.LavenderBackground,
                                border = BorderStroke(1.dp, ZevraColors.Primary.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ConfirmationNumber,
                                        contentDescription = "Mã đặt lịch",
                                        tint = ZevraColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.confirmation_booking_id, booking.bookingCode),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ZevraColors.PrimaryDark
                                    )
                                }
                            }
                        }
                    }

                    // Business Card
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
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
                                        .size(64.dp)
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

                    // Staff Card for Beauty Bookings
                    if (isBeauty && booking.staffName != null) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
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
                                        model = booking.staffAvatarUrl,
                                        contentDescription = booking.staffName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(ZevraColors.LavenderBackground)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.confirmation_assigned_specialist),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ZevraColors.SecondaryText
                                        )
                                        Text(
                                            text = booking.staffName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!booking.staffRole.isNullOrBlank()) {
                                            Text(
                                                text = booking.staffRole,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ZevraColors.Primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Full Summary (strictly no payment or deposit UI)
                    item {
                        val rows = buildList {
                            add("Mã đặt lịch" to booking.bookingCode)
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
                                add("Nhân viên" to (booking.staffName ?: "Đã xếp"))
                                add("Dịch vụ" to booking.services.joinToString(", ") { it.serviceName })
                                add("Thời lượng" to Formatters.formatDuration(booking.totalDurationMinutes))
                            } else {
                                add("Số khách" to "${booking.guestCount ?: 2} khách")
                                add("Khu vực" to (booking.diningAreaType?.label ?: booking.diningAreaName ?: "Trong nhà"))
                            }
                            if (!booking.specialRequests.isNullOrBlank()) {
                                add("Ghi chú đặc biệt" to booking.specialRequests)
                            }
                        }

                        BookingSummaryCard(
                            title = stringResource(R.string.beauty_booking_summary_title),
                            rows = rows,
                            highlightTotal = if (isBeauty && booking.totalPriceVnd > 0L) {
                                "Tạm tính dịch vụ" to Formatters.formatVnd(booking.totalPriceVnd)
                            } else {
                                null
                            }
                        )
                    }

                    // Optional non-blocking QR Placeholder (DEMO ONLY, BR-PAY-004..006)
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(ZevraDimens.CardRadius),
                            color = ZevraColors.LavenderBackground.copy(alpha = 0.55f),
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QrCode2,
                                            contentDescription = "Mã QR đặt cọc",
                                            tint = ZevraColors.Primary
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(R.string.confirmation_deposit_qr_demo),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(R.string.confirmation_no_payment_required),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ZevraColors.SecondaryText
                                            )
                                        }
                                    }
                                    TextButton(onClick = { showDemoQr = !showDemoQr }) {
                                        Text(
                                            text = if (showDemoQr) stringResource(R.string.action_hide) else stringResource(R.string.action_show),
                                            color = ZevraColors.Primary
                                        )
                                    }
                                }
                                if (showDemoQr) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = ZevraColors.WhiteSurface,
                                        border = BorderStroke(1.dp, ZevraColors.Divider)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(ZevraDimens.Space16),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.QrCode2,
                                                contentDescription = "Mã QR đặt cọc",
                                                tint = ZevraColors.MainText,
                                                modifier = Modifier.size(88.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.confirmation_deposit_qr_demo),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = ZevraColors.PrimaryDark
                                            )
                                            Text(
                                                text = "Không yêu cầu thanh toán. Mã QR này chỉ dùng để minh họa giao diện, không phải hệ thống điểm danh hay thanh toán thật.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ZevraColors.SecondaryText,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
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
}
