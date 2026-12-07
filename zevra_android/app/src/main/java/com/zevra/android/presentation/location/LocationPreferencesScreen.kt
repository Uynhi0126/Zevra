package com.zevra.android.presentation.location

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.domain.model.City
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.SearchBar
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens

/**
 * A16 — Location Preferences Screen (City selection via cityId, separate from GPS coordinates)
 */
@Composable
fun LocationPreferencesScreen(
    onBackClick: () -> Unit,
    onLocationSaved: () -> Unit,
    viewModel: LocationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.location_title),
                subtitle = stringResource(R.string.location_subtitle),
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
                        text = stringResource(R.string.location_confirm_btn),
                        isLoading = uiState.isSaving,
                        onClick = { viewModel.savePreferredCity(onLocationSaved) }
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
                LoadingState(message = "Đang tải danh sách thành phố...")
            }
            return@Scaffold
        }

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
            // Current Selected City Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ZevraDimens.CardRadius),
                    color = ZevraColors.LavenderBackground,
                    border = BorderStroke(1.dp, ZevraColors.Primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(ZevraDimens.Space16),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(ZevraColors.Primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Thành phố đang chọn",
                                tint = ZevraColors.WhiteSurface
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.location_current_title),
                                style = MaterialTheme.typography.labelSmall,
                                color = ZevraColors.PrimaryDark
                            )
                            Text(
                                text = uiState.currentPreferredCity?.name ?: "Chọn một thành phố",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZevraColors.MainText
                            )
                            Text(
                                text = stringResource(R.string.location_current_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZevraColors.SecondaryText
                            )
                        }
                    }
                }
            }

            // City Search
            item {
                SearchBar(
                    query = uiState.searchQuery,
                    onQueryChange = viewModel::onSearchQueryChange,
                    placeholder = stringResource(R.string.location_search_placeholder)
                )
            }

            item {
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
                        text = stringResource(R.string.location_info_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZevraColors.SecondaryText
                    )
                }
            }

            if (uiState.filteredCities.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.LocationCity,
                        title = "Không tìm thấy thành phố phù hợp",
                        subtitle = "Thử tìm theo tên hoặc mã thành phố khác, hoặc xóa từ khóa tìm kiếm.",
                        actionLabel = if (uiState.searchQuery.isNotBlank()) "Xóa tìm kiếm" else null,
                        onActionClick = if (uiState.searchQuery.isNotBlank()) {
                            { viewModel.onSearchQueryChange("") }
                        } else null
                    )
                }
            } else {
                items(uiState.filteredCities, key = { it.id }) { city ->
                    CitySelectionCard(
                        city = city,
                        selected = city.id == uiState.selectedCityId,
                        onClick = { viewModel.selectAndSaveCity(city.id, onLocationSaved) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CitySelectionCard(
    city: City,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = if (selected) ZevraColors.LavenderBackground.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) ZevraColors.Primary else ZevraColors.Divider
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ZevraDimens.Space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = city.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ZevraColors.LavenderBackground
                    ) {
                        Text(
                            text = city.code,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ZevraColors.PrimaryDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (city.id == 1) {
                        stringResource(R.string.location_active_full)
                    } else if (city.isActive) {
                        stringResource(R.string.location_active_expansion)
                    } else {
                        stringResource(R.string.location_coming_soon)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (city.id == 1) ZevraColors.Success else ZevraColors.SecondaryText
                )
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) ZevraColors.Primary else ZevraColors.LavenderBackground
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected city",
                        tint = ZevraColors.WhiteSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
