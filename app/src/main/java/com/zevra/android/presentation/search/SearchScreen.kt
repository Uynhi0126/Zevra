package com.zevra.android.presentation.search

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.SearchFilter
import com.zevra.android.domain.model.SortOption
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.BusinessCard
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.FilterChip
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.SearchBar
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.common.ServiceCard
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens

/**
 * A05 — Search Services + A06 — Filter Sheet
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initialDomainType: DomainType?,
    initialCategoryId: String?,
    onBackClick: () -> Unit,
    onOpenCitySelection: () -> Unit,
    onOpenBusiness: (Business, List<String>) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(initialDomainType, initialCategoryId) {
        if (initialDomainType != null || initialCategoryId != null) {
            viewModel.applyInitialFilter(initialDomainType, initialCategoryId)
        }
    }

    val totalSelectedServices = uiState.selectedServiceIdsByBusiness.values.sumOf { it.size }
    val activeSelectedEntry = uiState.selectedServiceIdsByBusiness.entries.firstOrNull()

    val activeFilterChips = buildList<Pair<String, () -> Unit>> {
        uiState.filter.district?.let { district ->
            add("Quận/Huyện: $district" to viewModel::clearDistrictFilter)
        }
        uiState.filter.ward?.let { ward ->
            add("Phường/Xã: $ward" to viewModel::clearWardFilter)
        }
        uiState.filter.domainType?.let { domain ->
            add(domain.label to viewModel::clearDomainFilter)
        }
        uiState.filter.categoryId?.let { catId ->
            val catName = uiState.categories.firstOrNull { it.id == catId }?.name ?: catId
            add(catName to viewModel::clearCategoryFilter)
        }
        uiState.filter.priceTier?.let { price ->
            add("Mức giá: $price" to viewModel::clearPriceFilter)
        }
        if (uiState.filter.minRating > 0.0) {
            add("Đánh giá ${uiState.filter.minRating}+" to viewModel::clearRatingFilter)
        }
        uiState.filter.maxDistanceKm?.let { km ->
            add("≤ ${km.toInt()} km" to viewModel::clearDistanceFilter)
        }
        if (uiState.filter.sortOption != SortOption.RECOMMENDED) {
            add("Sắp xếp: ${uiState.filter.sortOption.label}" to viewModel::resetSortOption)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.search_title),
                subtitle = stringResource(R.string.search_subtitle, uiState.selectedCity.name),
                onBackClick = onBackClick,
                actions = {
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier
                            .size(ZevraDimens.MinTouchTarget)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.search_filters_button),
                            tint = ZevraColors.Primary
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (activeSelectedEntry != null) {
                val targetBusiness = uiState.businessResults
                    .firstOrNull { it.business.id == activeSelectedEntry.key }
                    ?.business
                if (targetBusiness != null) {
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
                                    text = stringResource(R.string.search_selected_services_count, totalSelectedServices),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = targetBusiness.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZevraColors.SecondaryText
                                )
                            }
                            PrimaryButton(
                                text = stringResource(R.string.action_continue),
                                onClick = {
                                    onOpenBusiness(targetBusiness, activeSelectedEntry.value.toList())
                                },
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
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
            // Search Input, City Switcher, Quick Domain & Active Filters
            item {
                Column(
                    modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    SearchBar(
                        query = uiState.query,
                        onQueryChange = viewModel::onQueryChange,
                        placeholder = stringResource(R.string.search_input_placeholder)
                    )

                    // Current Search City Switcher + Filter Sheet Trigger
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        com.zevra.android.presentation.common.CitySelector(
                            cityName = uiState.selectedCity.name,
                            onClick = onOpenCitySelection
                        )
                        Surface(
                            onClick = { showFilterSheet = true },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ZevraColors.Divider)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.search_filters_button),
                                    tint = ZevraColors.Primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (activeFilterChips.isEmpty()) "Bộ lọc" else "Bộ lọc (${activeFilterChips.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ZevraColors.MainText
                                )
                            }
                        }
                    }

                    // Domain quick filter chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        FilterChip(
                            label = stringResource(R.string.search_filter_all),
                            selected = uiState.filter.domainType == null,
                            onClick = { viewModel.onDomainFilterSelect(null) }
                        )
                        FilterChip(
                            label = stringResource(R.string.search_filter_beauty),
                            selected = uiState.filter.domainType == DomainType.BEAUTY_WELLNESS,
                            onClick = { viewModel.onDomainFilterSelect(DomainType.BEAUTY_WELLNESS) }
                        )
                        FilterChip(
                            label = stringResource(R.string.search_filter_food_drink),
                            selected = uiState.filter.domainType == DomainType.FOOD_DRINK,
                            onClick = { viewModel.onDomainFilterSelect(DomainType.FOOD_DRINK) }
                        )
                    }

                    // Active Removable Filter Chips
                    if (activeFilterChips.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            activeFilterChips.forEach { (label, onRemove) ->
                                com.zevra.android.presentation.common.RemovableFilterChip(
                                    label = label,
                                    onRemove = onRemove
                                )
                            }
                        }
                    }

                    // Search Suggestions
                    if (uiState.query.isBlank()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                            items(uiState.suggestions) { suggestion ->
                                Surface(
                                    onClick = { viewModel.onQueryChange(suggestion) },
                                    shape = RoundedCornerShape(50),
                                    color = ZevraColors.LavenderBackground,
                                    border = BorderStroke(1.dp, ZevraColors.Primary.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ZevraColors.PrimaryDark,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    item {
                        com.zevra.android.presentation.common.LoadingState(message = "Đang tìm kiếm cơ sở...")
                    }
                }
                uiState.errorMessage != null && uiState.businessResults.isEmpty() -> {
                    item {
                        com.zevra.android.presentation.common.ErrorState(
                            message = uiState.errorMessage ?: "Không thể tải kết quả tìm kiếm.",
                            onRetry = viewModel::retry
                        )
                    }
                }
                uiState.businessResults.isEmpty() && uiState.serviceResults.isEmpty() -> {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = stringResource(R.string.search_empty_title),
                            subtitle = stringResource(R.string.search_empty_subtitle, uiState.selectedCity.name),
                            actionLabel = stringResource(R.string.search_reset_filters),
                            onActionClick = {
                                viewModel.onQueryChange("")
                                viewModel.resetFilter()
                            }
                        )
                    }
                }
                else -> {
                // Service Results
                if (uiState.serviceResults.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.search_services_count, uiState.serviceResults.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)
                        )
                    }
                    items(uiState.serviceResults, key = { "svc_${it.service.id}" }) { item ->
                        val selectedIds = uiState.selectedServiceIdsByBusiness[item.business.id].orEmpty()
                        Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                            ServiceCard(
                                service = item.service,
                                businessName = item.business.name,
                                isSelected = selectedIds.contains(item.service.id),
                                onToggleSelect = {
                                    viewModel.toggleServiceSelection(item.business.id, item.service.id)
                                }
                            )
                        }
                    }
                }

                // Business Results
                if (uiState.businessResults.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.search_businesses_count, uiState.businessResults.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)
                        )
                    }
                    items(uiState.businessResults, key = { "biz_${it.business.id}" }) { result ->
                        Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                            BusinessCard(
                                business = result.business,
                                isFavorite = uiState.favoriteIds.contains(result.business.id),
                                onToggleFavorite = { viewModel.toggleFavorite(result.business.id) },
                                onClick = {
                                    val preselected = uiState.selectedServiceIdsByBusiness[result.business.id].orEmpty().toList()
                                    onOpenBusiness(result.business, preselected)
                                },
                                distanceKm = result.distanceKm,
                                cityName = uiState.selectedCity.name
                            )
                        }
                    }
                }
                }
            }
        }
    }

    // A06 — Filter Modal Sheet (City, District, Ward, Category, Price, Rating, Distance, Sort)
    if (showFilterSheet) {
        var draftFilter by remember(uiState.filter) { mutableStateOf(uiState.filter) }
        val coordsAvailable = uiState.simulatedUserLat != null && uiState.simulatedUserLng != null
        val wardsForDraft = if (draftFilter.district != null) {
            uiState.wardsByDistrict[draftFilter.district].orEmpty()
        } else {
            uiState.availableWards
        }

        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ZevraDimens.HorizontalPadding, vertical = ZevraDimens.Space12),
                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
            ) {
                Text(
                    text = stringResource(R.string.filter_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // City Filter Picker
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(stringResource(R.string.filter_city), style = MaterialTheme.typography.titleSmall)
                    com.zevra.android.presentation.common.LocationSelectorBar(
                        cityName = uiState.selectedCity.name,
                        onClick = {
                            showFilterSheet = false
                            onOpenCitySelection()
                        }
                    )
                }

                // District Filter
                if (uiState.availableDistricts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                        Text(stringResource(R.string.filter_district), style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            FilterChip(
                                label = stringResource(R.string.filter_all_districts),
                                selected = draftFilter.district == null,
                                onClick = { draftFilter = draftFilter.copy(district = null, ward = null) }
                            )
                            uiState.availableDistricts.forEach { district ->
                                FilterChip(
                                    label = district,
                                    selected = draftFilter.district == district,
                                    onClick = {
                                        val nextWards = uiState.wardsByDistrict[district].orEmpty()
                                        val keepWard = if (draftFilter.ward != null && nextWards.contains(draftFilter.ward)) {
                                            draftFilter.ward
                                        } else {
                                            null
                                        }
                                        draftFilter = draftFilter.copy(district = district, ward = keepWard)
                                    }
                                )
                            }
                        }
                    }
                }

                // Ward Filter (only shown when ward data is available)
                if (wardsForDraft.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                        Text(stringResource(R.string.filter_ward), style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            FilterChip(
                                label = stringResource(R.string.filter_all_wards),
                                selected = draftFilter.ward == null,
                                onClick = { draftFilter = draftFilter.copy(ward = null) }
                            )
                            wardsForDraft.forEach { ward ->
                                FilterChip(
                                    label = ward,
                                    selected = draftFilter.ward == ward,
                                    onClick = { draftFilter = draftFilter.copy(ward = ward) }
                                )
                            }
                        }
                    }
                }

                // Business Type
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(stringResource(R.string.filter_business_type), style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        FilterChip(
                            label = stringResource(R.string.filter_all_types),
                            selected = draftFilter.domainType == null,
                            onClick = { draftFilter = draftFilter.copy(domainType = null, categoryId = null) }
                        )
                        DomainType.entries.forEach { domain ->
                            FilterChip(
                                label = domain.label,
                                selected = draftFilter.domainType == domain,
                                onClick = { draftFilter = draftFilter.copy(domainType = domain, categoryId = null) }
                            )
                        }
                    }
                }

                // Category
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(stringResource(R.string.filter_category), style = MaterialTheme.typography.titleSmall)
                    val filteredCategories = uiState.categories.filter {
                        draftFilter.domainType == null || it.domainType == draftFilter.domainType
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        FilterChip(
                            label = stringResource(R.string.filter_all_categories),
                            selected = draftFilter.categoryId == null,
                            onClick = { draftFilter = draftFilter.copy(categoryId = null) }
                        )
                        filteredCategories.forEach { cat ->
                            FilterChip(
                                label = cat.name,
                                selected = draftFilter.categoryId == cat.id,
                                onClick = { draftFilter = draftFilter.copy(categoryId = cat.id) }
                            )
                        }
                    }
                }

                // Price Range
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(stringResource(R.string.filter_price_range), style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        FilterChip(
                            label = stringResource(R.string.filter_price_any),
                            selected = draftFilter.priceTier == null,
                            onClick = { draftFilter = draftFilter.copy(priceTier = null) }
                        )
                        listOf("₫₫", "₫₫₫", "₫₫₫₫").forEach { tier ->
                            FilterChip(
                                label = tier,
                                selected = draftFilter.priceTier == tier,
                                onClick = { draftFilter = draftFilter.copy(priceTier = tier) }
                            )
                        }
                    }
                }

                // Minimum Rating
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(stringResource(R.string.filter_min_rating), style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        listOf(0.0 to stringResource(R.string.filter_rating_all), 4.5 to "4.5+", 4.8 to "4.8+", 4.9 to "4.9+").forEach { (rating, label) ->
                            FilterChip(
                                label = label,
                                selected = draftFilter.minRating == rating,
                                onClick = { draftFilter = draftFilter.copy(minRating = rating) }
                            )
                        }
                    }
                }

                // Distance (only shown when location coordinates are available)
                Surface(
                    shape = RoundedCornerShape(ZevraDimens.CardRadius),
                    color = ZevraColors.LavenderBackground.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, ZevraColors.Divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(ZevraDimens.Space12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.filter_coords_available),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.filter_coords_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZevraColors.SecondaryText
                            )
                        }
                        Switch(
                            checked = coordsAvailable,
                            onCheckedChange = viewModel::toggleCoordinatesAvailability,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ZevraColors.WhiteSurface,
                                checkedTrackColor = ZevraColors.Primary
                            )
                        )
                    }
                }

                if (coordsAvailable) {
                    Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                        Text(stringResource(R.string.filter_max_distance), style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                        ) {
                            listOf(null to stringResource(R.string.filter_distance_any), 2.0 to "≤ 2 km", 5.0 to "≤ 5 km", 10.0 to "≤ 10 km").forEach { (km, label) ->
                                FilterChip(
                                    label = label,
                                    selected = draftFilter.maxDistanceKm == km,
                                    onClick = { draftFilter = draftFilter.copy(maxDistanceKm = km) }
                                )
                            }
                        }
                    }
                }

                // Sorting
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(stringResource(R.string.filter_sort_by), style = MaterialTheme.typography.titleSmall)
                    val availableSorts = if (coordsAvailable) {
                        SortOption.entries
                    } else {
                        SortOption.entries.filter { it != SortOption.NEAREST }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        availableSorts.forEach { sort ->
                            FilterChip(
                                label = sort.label,
                                selected = draftFilter.sortOption == sort,
                                onClick = { draftFilter = draftFilter.copy(sortOption = sort) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ZevraDimens.Space8, bottom = ZevraDimens.Space20),
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    SecondaryButton(
                        text = stringResource(R.string.action_reset),
                        onClick = {
                            draftFilter = SearchFilter()
                            viewModel.resetFilter()
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = stringResource(R.string.action_apply),
                        onClick = {
                            viewModel.applyFilter(draftFilter)
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
