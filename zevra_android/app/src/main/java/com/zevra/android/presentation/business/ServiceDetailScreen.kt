package com.zevra.android.presentation.business

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.RatingComponent
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.common.ServiceCard
import com.zevra.android.presentation.common.StaffCard
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A07 — Beauty Service Detail Screen
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceDetailScreen(
    businessId: String,
    preselectedServiceIds: List<String>,
    onBackClick: () -> Unit,
    onContinueToStaff: (businessId: String, selectedServiceIds: List<String>) -> Unit,
    viewModel: BusinessDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Dịch vụ", "Nhân viên", "Đánh giá", "Thông tin")

    LaunchedEffect(businessId) {
        viewModel.loadBusiness(businessId, preselectedServiceIds)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            val business = uiState.business
            if (business != null) {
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.selectedServiceIds.isEmpty()) {
                                    stringResource(R.string.beauty_select_at_least_one_service)
                                } else {
                                    stringResource(R.string.beauty_services_selected_info, uiState.selectedServiceIds.size, Formatters.formatDuration(uiState.totalDurationMinutes))
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ZevraColors.SecondaryText
                            )
                            Text(
                                text = Formatters.formatVnd(uiState.totalPriceVnd),
                                style = MaterialTheme.typography.titleLarge,
                                color = ZevraColors.Primary
                            )
                        }
                        PrimaryButton(
                            text = stringResource(R.string.action_continue),
                            enabled = uiState.selectedServiceIds.isNotEmpty(),
                            onClick = {
                                onContinueToStaff(
                                    business.id,
                                    uiState.selectedServiceIds.toList()
                                )
                            },
                            modifier = Modifier.weight(0.95f)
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
                    LoadingState(message = "Đang tải thông tin salon...")
                }
            }
            uiState.errorMessage != null || uiState.business == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        message = uiState.errorMessage ?: "Không thể tải thông tin cơ sở.",
                        onRetry = { viewModel.loadBusiness(businessId, preselectedServiceIds) }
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
                                                val shareAddress = Formatters.formatFullAddress(
                                                    business.address,
                                                    business.ward,
                                                    business.district,
                                                    uiState.businessCityName
                                                )
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Check out ${business.name} on Zevra: $shareAddress"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Venue"))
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

                    // Business Identity Summary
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
                                RatingComponent(
                                    rating = business.rating,
                                    reviewCount = business.reviewCount
                                )
                            }

                            Text(
                                text = business.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = business.tagline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZevraColors.SecondaryText
                            )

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
                                "09:00 – 20:30"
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

                    // 4 Tabs: Services, Staff, Reviews, Information
                    item {
                        TabRow(
                            selectedTabIndex = selectedTabIndex,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = ZevraColors.Primary
                        ) {
                            tabs.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTabIndex == index,
                                    onClick = { selectedTabIndex = index },
                                    text = {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Medium
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }

                    when (selectedTabIndex) {
                        0 -> {
                            val activeServices = business.services.filter { it.isActive }
                            items(activeServices, key = { it.id }) { service ->
                                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                                    ServiceCard(
                                        service = service,
                                        isSelected = uiState.selectedServiceIds.contains(service.id),
                                        onToggleSelect = { viewModel.toggleService(service) }
                                    )
                                }
                            }
                        }
                        1 -> {
                            val availableStaff = business.staff.filter { it.isAvailable }
                            items(availableStaff, key = { it.id }) { member ->
                                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                                    StaffCard(
                                        staff = member,
                                        selected = false,
                                        onClick = { selectedTabIndex = 0 }
                                    )
                                }
                            }
                        }
                        2 -> {
                            if (uiState.reviews.isEmpty()) {
                                item {
                                    EmptyState(
                                        icon = Icons.Rounded.RateReview,
                                        title = "Chưa có đánh giá nào",
                                        subtitle = "Hãy là khách hàng đầu tiên viết đánh giá cho ${business.name}."
                                    )
                                }
                            } else {
                                items(uiState.reviews, key = { it.id }) { review ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = ZevraDimens.HorizontalPadding),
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
                                                    text = review.userName,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                RatingComponent(rating = review.rating)
                                            }
                                            Text(
                                                text = review.comment,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ZevraColors.SecondaryText
                                            )
                                            Text(
                                                text = Formatters.formatDate(review.date),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ZevraColors.SecondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = ZevraDimens.HorizontalPadding),
                                    shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ZevraColors.Divider)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(ZevraDimens.Space16),
                                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                                    ) {
                                        Text("Về ${business.name}", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = business.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ZevraColors.SecondaryText
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = "Phone",
                                                tint = ZevraColors.Primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = when {
                                                    business.isDemo -> "Chưa có thông tin liên hệ (địa điểm demo OpenStreetMap)"
                                                    business.phone.isBlank() -> "Chưa cập nhật số điện thoại"
                                                    else -> business.phone
                                                },
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = "Opening Hours",
                                                tint = ZevraColors.Primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            val sampleHours = business.workingHours.firstOrNull()
                                            Text(
                                                text = if (sampleHours != null) {
                                                    "Daily ${Formatters.formatTime(sampleHours.openTime)} – ${Formatters.formatTime(sampleHours.closeTime)}"
                                                } else "09:00 – 20:30",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        if (business.features.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                business.features.forEach { feature ->
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = ZevraColors.LavenderBackground
                                                    ) {
                                                        Text(
                                                            text = feature,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = ZevraColors.PrimaryDark,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
