package com.zevra.android.presentation.diningbooking

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zevra.android.presentation.common.BookingSummaryCard
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.DateSelector
import com.zevra.android.presentation.common.DiningAreaSelector
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.GuestSelector
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.RatingComponent
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.common.TimeSlotSelector
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A10 — Restaurant Detail & Table Reservation Screen
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RestaurantDetailScreen(
    businessId: String,
    onBackClick: () -> Unit,
    onReservationConfirmed: (bookingId: String) -> Unit,
    viewModel: DiningBookingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var previewMenuImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(businessId) {
        viewModel.loadRestaurant(businessId)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (uiState.business != null) {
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
                            text = stringResource(R.string.dining_find_table),
                            enabled = uiState.selectedArea != null && uiState.selectedTime != null && !uiState.isSubmitting,
                            isLoading = uiState.isSubmitting,
                            onClick = { viewModel.confirmReservation(onReservationConfirmed) }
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
                    LoadingState(message = stringResource(R.string.dining_loading_room))
                }
            }
            uiState.business == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        message = uiState.errorMessage ?: "Không thể tải thông tin nhà hàng.",
                        onRetry = { viewModel.loadRestaurant(businessId) }
                    )
                }
            }
            else -> {
                val business = uiState.business!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(bottom = ZevraDimens.Space24),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
                ) {
                    // Cover Header
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = business.coverImageUrl,
                                contentDescription = business.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(248.dp)
                                    .background(ZevraColors.LavenderBackground)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = ZevraDimens.Space16, vertical = ZevraDimens.Space12),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = onBackClick,
                                    modifier = Modifier
                                        .size(ZevraDimens.MinTouchTarget)
                                        .clip(CircleShape)
                                        .background(ZevraColors.WhiteSurface.copy(alpha = 0.92f))
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = ZevraColors.MainText
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                                    IconButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                val shareAddr = Formatters.formatFullAddress(
                                                    business.address,
                                                    business.ward,
                                                    business.district,
                                                    uiState.businessCityName
                                                )
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Reserve a table at ${business.name} on Zevra: $shareAddr"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Restaurant"))
                                        },
                                        modifier = Modifier
                                            .size(ZevraDimens.MinTouchTarget)
                                            .clip(CircleShape)
                                            .background(ZevraColors.WhiteSurface.copy(alpha = 0.92f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Share",
                                            tint = ZevraColors.MainText
                                        )
                                    }
                                    IconButton(
                                        onClick = viewModel::toggleFavorite,
                                        modifier = Modifier
                                            .size(ZevraDimens.MinTouchTarget)
                                            .clip(CircleShape)
                                            .background(ZevraColors.WhiteSurface.copy(alpha = 0.92f))
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (uiState.isFavorite) ZevraColors.Error else ZevraColors.MainText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Identity & Cuisines
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ZevraColors.LavenderBackground
                                ) {
                                    Text(
                                        text = business.categoryName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ZevraColors.PrimaryDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                RatingComponent(rating = business.rating, reviewCount = business.reviewCount)
                            }
                            Text(
                                text = business.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = business.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZevraColors.SecondaryText
                            )
                            if (business.cuisines.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    business.cuisines.forEach { cuisine ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, ZevraColors.Divider)
                                        ) {
                                            Text(
                                                text = cuisine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ZevraColors.MainText,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            val fullAddress = Formatters.formatFullAddress(
                                address = business.address,
                                ward = business.ward,
                                district = business.district,
                                cityName = uiState.businessCityName
                            )
                            val areaHierarchy = listOf(business.ward, business.district, uiState.businessCityName)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                            val sampleHours = business.workingHours.firstOrNull()
                            val hoursText = if (sampleHours != null) {
                                stringResource(
                                    R.string.detail_open_daily,
                                    Formatters.formatTime(sampleHours.openTime),
                                    Formatters.formatTime(sampleHours.closeTime)
                                )
                            } else {
                                "10:00 – 22:00"
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                color = ZevraColors.LavenderBackground.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, ZevraColors.Divider)
                            ) {
                                Column(
                                    modifier = Modifier.padding(ZevraDimens.Space12),
                                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = "Address",
                                            tint = ZevraColors.Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = fullAddress,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (areaHierarchy.isNotBlank()) {
                                                Text(
                                                    text = areaHierarchy,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ZevraColors.SecondaryText
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = "Opening Hours",
                                            tint = ZevraColors.Primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        val distanceLabel = uiState.distanceKm?.let { " • ${String.format("%.1f", it)} km away" }.orEmpty()
                                        Text(
                                            text = "$hoursText$distanceLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ZevraColors.SecondaryText
                                        )
                                    }

                                    SecondaryButton(
                                        text = stringResource(R.string.dining_view_directions),
                                        onClick = {
                                            val geoUri = Uri.parse(
                                                "geo:${business.latitude},${business.longitude}?q=${Uri.encode(fullAddress)}"
                                            )
                                            val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                            runCatching { context.startActivity(mapIntent) }
                                        }
                                    )
                                }
                            }
                        }
                    }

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

                    // Image-Only Menu Preview (Spec v1.1 BR-FD-016..017: visual preview only, no dish items/prices/ordering)
                    if (business.menuPreviewImages.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = ZevraDimens.HorizontalPadding),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhotoLibrary,
                                            contentDescription = null,
                                            tint = ZevraColors.Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.dining_menu_preview),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.dining_reference_photos_only),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZevraColors.SecondaryText
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = ZevraDimens.HorizontalPadding),
                                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                                ) {
                                    itemsIndexed(business.menuPreviewImages) { idx, imageUrl ->
                                        Surface(
                                            modifier = Modifier
                                                .width(156.dp)
                                                .height(112.dp)
                                                .clip(RoundedCornerShape(ZevraDimens.CardRadius))
                                                .clickable(role = Role.Image) { previewMenuImageUrl = imageUrl },
                                            shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                            color = ZevraColors.LavenderBackground,
                                            border = BorderStroke(1.dp, ZevraColors.Divider)
                                        ) {
                                            AsyncImage(
                                                model = imageUrl,
                                                contentDescription = "${business.name} menu photo ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Guest Count
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            Text(stringResource(R.string.dining_party_size), style = MaterialTheme.typography.titleMedium)
                            GuestSelector(
                                guestCount = uiState.guestCount,
                                maxGuests = uiState.maxGuestsAllowed,
                                onGuestCountChange = viewModel::updateGuestCount
                            )
                        }
                    }

                    // Dining Area
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            Text(stringResource(R.string.dining_select_area), style = MaterialTheme.typography.titleMedium)
                            DiningAreaSelector(
                                areas = business.diningAreas,
                                selectedAreaId = uiState.selectedArea?.id,
                                guestCount = uiState.guestCount,
                                onAreaSelected = viewModel::selectDiningArea
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = ZevraColors.SecondaryText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.dining_table_assignment_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZevraColors.SecondaryText
                                )
                            }
                        }
                    }

                    // Date Selector
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                            Text(
                                text = stringResource(R.string.dining_select_date_title),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)
                            )
                            DateSelector(
                                dates = uiState.bookingDates,
                                selectedDate = uiState.selectedDate,
                                onDateSelected = viewModel::selectDate
                            )
                        }
                    }

                    // Time Slots
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            Text(stringResource(R.string.dining_seating_times), style = MaterialTheme.typography.titleMedium)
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

                    // Special Requests
                    item {
                        Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                            CustomTextField(
                                value = uiState.specialRequests,
                                onValueChange = viewModel::onSpecialRequestsChange,
                                label = stringResource(R.string.dining_dietary_notes_label),
                                placeholder = stringResource(R.string.dining_dietary_notes_placeholder)
                            )
                        }
                    }

                    // Summary (No payment or deposit)
                    item {
                        val fullAddress = Formatters.formatFullAddress(
                            address = business.address,
                            ward = business.ward,
                            district = business.district,
                            cityName = uiState.businessCityName
                        )
                        Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                            BookingSummaryCard(
                                title = stringResource(R.string.dining_summary_title),
                                rows = listOf(
                                    "Nhà hàng" to business.name,
                                    "Địa chỉ" to fullAddress,
                                    "Số khách" to "${uiState.guestCount} khách",
                                    "Khu vực" to (uiState.selectedArea?.let { "${it.type.label} (${it.name})" } ?: "—"),
                                    "Ngày" to Formatters.formatDate(uiState.selectedDate),
                                    "Giờ" to (uiState.selectedTime?.let { Formatters.formatTime(it) } ?: "Chọn khung giờ"),
                                    "Đặt cọc" to "Không cần đặt cọc"
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (previewMenuImageUrl != null) {
        Dialog(onDismissRequest = { previewMenuImageUrl = null }) {
            Surface(
                shape = RoundedCornerShape(ZevraDimens.LargeCardRadius),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(ZevraDimens.Space12)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Menu Preview",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = { previewMenuImageUrl = null }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close preview",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    AsyncImage(
                        model = previewMenuImageUrl,
                        contentDescription = "Full menu preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
                            .background(ZevraColors.LavenderBackground)
                    )
                }
            }
        }
    }
}
