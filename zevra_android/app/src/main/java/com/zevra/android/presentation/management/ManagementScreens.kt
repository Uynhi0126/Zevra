package com.zevra.android.presentation.management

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DomainType
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.ConfirmationDialog
import com.zevra.android.presentation.common.CustomTextField
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.FilterChip
import com.zevra.android.presentation.common.PrimaryButton
import com.zevra.android.presentation.common.SecondaryButton
import com.zevra.android.presentation.common.StatusBadge
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * Provider Dashboard — Multi-city Business Management & Create/Edit Form
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProviderDashboardScreen(
    onBackClick: () -> Unit,
    viewModel: ManagementViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingBusiness by remember { mutableStateOf<Business?>(null) }
    var showFormSheet by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AppTopBar(
                title = stringResource(R.string.mgmt_provider_title),
                subtitle = stringResource(R.string.mgmt_venues_managed, uiState.providerBusinesses.size),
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
                        text = stringResource(R.string.mgmt_add_business),
                        onClick = {
                            editingBusiness = null
                            showFormSheet = true
                        }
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
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
        ) {
            // City Filter Bar
            item {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text(
                        text = stringResource(R.string.mgmt_filter_city),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = ZevraDimens.HorizontalPadding),
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        item {
                            FilterChip(
                                label = stringResource(R.string.mgmt_all_cities_count, uiState.allBusinesses.size),
                                selected = uiState.providerCityFilterId == null,
                                onClick = { viewModel.setProviderCityFilter(null) }
                            )
                        }
                        items(uiState.cities, key = { it.id }) { city ->
                            val count = uiState.businessCountByCityId[city.id] ?: 0
                            FilterChip(
                                label = "${city.name} ($count)",
                                selected = uiState.providerCityFilterId == city.id,
                                onClick = { viewModel.setProviderCityFilter(city.id) }
                            )
                        }
                    }
                }
            }

            if (uiState.providerBusinesses.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.Storefront,
                        title = "Chưa có cơ sở ở thành phố này",
                        subtitle = "Đăng ký cơ sở mới hoặc đổi bộ lọc thành phố để xem các chi nhánh khác.",
                        actionLabel = "Thêm cơ sở",
                        onActionClick = {
                            editingBusiness = null
                            showFormSheet = true
                        }
                    )
                }
            } else {
                items(uiState.providerBusinesses, key = { it.id }) { business ->
                    ProviderBusinessCard(
                        business = business,
                        cityName = uiState.cityNameFor(business.cityId),
                        onEditClick = {
                            editingBusiness = business
                            showFormSheet = true
                        },
                        modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)
                    )
                }
            }
        }
    }

    if (showFormSheet) {
        val target = editingBusiness
        var name by remember(target) { mutableStateOf(target?.name ?: "") }
        var tagline by remember(target) { mutableStateOf(target?.tagline ?: "") }
        var domainType by remember(target) { mutableStateOf(target?.domainType ?: DomainType.BEAUTY_WELLNESS) }
        val domainCategories = uiState.categories.filter { it.domainType == domainType }
        var selectedCategoryId by remember(target, domainType) {
            mutableStateOf(
                target?.categoryId?.takeIf { id -> domainCategories.any { it.id == id } }
                    ?: domainCategories.firstOrNull()?.id
                    ?: ""
            )
        }
        var selectedCityId by remember(target) {
            mutableIntStateOf(target?.cityId ?: uiState.cities.firstOrNull { it.isActive }?.id ?: 1)
        }
        var address by remember(target) { mutableStateOf(target?.address ?: "") }
        var district by remember(target) { mutableStateOf(target?.district ?: "") }
        var ward by remember(target) { mutableStateOf(target?.ward ?: "") }
        var phone by remember(target) { mutableStateOf(target?.phone ?: "") }
        var latitude by remember(target) { mutableStateOf(target?.latitude?.toString() ?: "") }
        var longitude by remember(target) { mutableStateOf(target?.longitude?.toString() ?: "") }
        var description by remember(target) { mutableStateOf(target?.description ?: "") }
        var validationError by remember { mutableStateOf<String?>(null) }

        ModalBottomSheet(
            onDismissRequest = { showFormSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ZevraDimens.HorizontalPadding, vertical = ZevraDimens.Space12),
                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
            ) {
                Text(
                    text = if (target == null) stringResource(R.string.mgmt_register_business) else stringResource(R.string.mgmt_edit_business),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (validationError != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(ZevraDimens.CardRadius),
                        color = ZevraColors.Error.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, ZevraColors.Error.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = ZevraColors.Error,
                            modifier = Modifier.padding(ZevraDimens.Space12)
                        )
                    }
                }

                // City Selection
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text("Thành phố *", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        uiState.cities.forEach { city ->
                            FilterChip(
                                label = city.name,
                                selected = selectedCityId == city.id,
                                onClick = { selectedCityId = city.id }
                            )
                        }
                    }
                }

                // Domain & Category
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text("Loại hình kinh doanh", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        DomainType.entries.forEach { domain ->
                            FilterChip(
                                label = domain.label,
                                selected = domainType == domain,
                                onClick = {
                                    domainType = domain
                                    selectedCategoryId = uiState.categories.firstOrNull { it.domainType == domain }?.id.orEmpty()
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)) {
                    Text("Danh mục", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        domainCategories.forEach { cat ->
                            FilterChip(
                                label = cat.name,
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id }
                            )
                        }
                    }
                }

                CustomTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = stringResource(R.string.mgmt_business_name) + " *",
                    placeholder = "VD: Maison De La Belle Spa"
                )
                CustomTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = "Khẩu hiệu / Mô tả ngắn",
                    placeholder = "VD: Viện chăm sóc da & thư giãn cao cấp"
                )
                CustomTextField(
                    value = address,
                    onValueChange = { address = it; validationError = null },
                    label = stringResource(R.string.mgmt_street_address) + " *",
                    placeholder = "VD: 42 Lê Lợi"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                ) {
                    CustomTextField(
                        value = ward,
                        onValueChange = { ward = it },
                        label = "Phường/Xã",
                        placeholder = "VD: Bến Nghé",
                        modifier = Modifier.weight(1f)
                    )
                    CustomTextField(
                        value = district,
                        onValueChange = { district = it; validationError = null },
                        label = "Quận/Huyện *",
                        placeholder = "VD: Quận 1",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                ) {
                    CustomTextField(
                        value = latitude,
                        onValueChange = { latitude = it },
                        label = "Latitude (Optional)",
                        placeholder = "10.7769",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    CustomTextField(
                        value = longitude,
                        onValueChange = { longitude = it },
                        label = "Longitude (Optional)",
                        placeholder = "106.7032",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                CustomTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "Phone Number",
                    placeholder = "+84 28 3822 1190",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
                CustomTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    placeholder = "Describe services, ambiance, and specialties...",
                    singleLine = false
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ZevraDimens.Space8, bottom = ZevraDimens.Space24),
                    horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    SecondaryButton(
                        text = "Cancel",
                        onClick = { showFormSheet = false },
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = if (target == null) "Create" else "Save",
                        onClick = {
                            val chosenCategory = uiState.categories.firstOrNull { it.id == selectedCategoryId }
                                ?: domainCategories.firstOrNull()
                            when {
                                name.isBlank() -> validationError = "Business name is required."
                                address.isBlank() -> validationError = "Street address is required."
                                district.isBlank() -> validationError = "District is required."
                                chosenCategory == null -> validationError = "Please select a category."
                                else -> {
                                    viewModel.saveBusiness(
                                        existing = target,
                                        name = name,
                                        tagline = tagline,
                                        domainType = domainType,
                                        category = chosenCategory,
                                        cityId = selectedCityId,
                                        address = address,
                                        district = district,
                                        ward = ward,
                                        phone = phone,
                                        description = description,
                                        latitudeInput = latitude,
                                        longitudeInput = longitude
                                    )
                                    showFormSheet = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderBusinessCard(
    business: Business,
    cityName: String,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider),
        shadowElevation = 1.dp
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
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ZevraColors.LavenderBackground
                ) {
                    Text(
                        text = cityName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ZevraColors.PrimaryDark,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = business.categoryName,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZevraColors.SecondaryText
                )
            }
            Text(
                text = business.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = ZevraColors.Primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = Formatters.formatFullAddress(
                        address = business.address,
                        ward = business.ward,
                        district = business.district,
                        cityName = cityName
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZevraColors.SecondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = ZevraColors.Divider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "★ ${business.rating} (${business.reviewCount} reviews)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZevraColors.MainText
                )
                TextButton(onClick = onEditClick) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit Business",
                        tint = ZevraColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Edit Location & Info", color = ZevraColors.Primary)
                }
            }
        }
    }
}

/**
 * Admin Dashboard — City Management, Business Distribution & Multi-City Bookings
 */
@Composable
fun AdminDashboardScreen(
    onBackClick: () -> Unit,
    viewModel: ManagementViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingCancelBooking by remember { mutableStateOf<Booking?>(null) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AppTopBar(
                title = "Admin Dashboard",
                subtitle = "Multi-city operations",
                onBackClick = onBackClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = ZevraColors.Primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Cities & Businesses") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Bookings (${uiState.allBookings.size})") }
                )
            }

            // Shared City Filter Row
            LazyRow(
                contentPadding = PaddingValues(
                    horizontal = ZevraDimens.HorizontalPadding,
                    vertical = ZevraDimens.Space12
                ),
                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
            ) {
                item {
                    FilterChip(
                        label = "All Cities",
                        selected = uiState.adminCityFilterId == null,
                        onClick = { viewModel.setAdminCityFilter(null) }
                    )
                }
                items(uiState.cities, key = { "admin_city_${it.id}" }) { city ->
                    FilterChip(
                        label = city.name,
                        selected = uiState.adminCityFilterId == city.id,
                        onClick = { viewModel.setAdminCityFilter(city.id) }
                    )
                }
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = ZevraDimens.HorizontalPadding,
                        vertical = ZevraDimens.Space8
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    item {
                        Text(
                            text = "City Management & Business Distribution",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    items(uiState.cities, key = { "city_mgmt_${it.id}" }) { city ->
                        val count = uiState.businessCountByCityId[city.id] ?: 0
                        AdminCityRowCard(
                            city = city,
                            businessCount = count,
                            onToggleActive = { viewModel.toggleCityActive(city) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(ZevraDimens.Space4))
                        Text(
                            text = "Businesses (${uiState.adminFilteredBusinesses.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (uiState.adminFilteredBusinesses.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.LocationCity,
                                title = "No businesses in selected city",
                                subtitle = "Activate this city or select All Cities to inspect listings."
                            )
                        }
                    } else {
                        items(uiState.adminFilteredBusinesses, key = { "admin_biz_${it.id}" }) { business ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(ZevraDimens.CardRadius),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ZevraColors.Divider)
                            ) {
                                Column(
                                    modifier = Modifier.padding(ZevraDimens.Space16),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = business.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ZevraColors.LavenderBackground
                                        ) {
                                            Text(
                                                text = uiState.cityNameFor(business.cityId),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ZevraColors.PrimaryDark,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${business.categoryName} • ${
                                            Formatters.formatFullAddress(
                                                address = business.address,
                                                ward = business.ward,
                                                district = business.district,
                                                cityName = uiState.cityNameFor(business.cityId)
                                            )
                                        }",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZevraColors.SecondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = ZevraDimens.HorizontalPadding,
                        vertical = ZevraDimens.Space8
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    if (uiState.adminFilteredBookings.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.LocationCity,
                                title = "No bookings for filter",
                                subtitle = "Switch to All Cities to view bookings across the platform."
                            )
                        }
                    } else {
                        items(uiState.adminFilteredBookings, key = { "admin_bk_${it.id}" }) { booking ->
                            AdminBookingCard(
                                booking = booking,
                                onCancelAsAdmin = { pendingCancelBooking = booking }
                            )
                        }
                    }
                }
            }
        }
    }

    if (pendingCancelBooking != null) {
        val target = pendingCancelBooking!!
        ConfirmationDialog(
            title = "Cancel Booking as Admin?",
            message = "Cancel ${target.bookingCode} at ${target.businessName} (${target.businessCityName})?",
            confirmLabel = "Cancel Booking",
            dismissLabel = "Keep",
            isDestructive = true,
            onConfirm = {
                viewModel.cancelBookingAsAdmin(target.id)
                pendingCancelBooking = null
            },
            onDismiss = { pendingCancelBooking = null }
        )
    }
}

@Composable
private fun AdminCityRowCard(
    city: City,
    businessCount: Int,
    onToggleActive: () -> Unit
) {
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
                        color = if (city.isActive) {
                            ZevraColors.Success.copy(alpha = 0.14f)
                        } else {
                            ZevraColors.Divider
                        }
                    ) {
                        Text(
                            text = if (city.isActive) "Active" else "Inactive",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (city.isActive) ZevraColors.Success else ZevraColors.SecondaryText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${city.code} • $businessCount registered venue(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZevraColors.SecondaryText
                )
            }
            Switch(
                checked = city.isActive,
                onCheckedChange = { onToggleActive() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ZevraColors.WhiteSurface,
                    checkedTrackColor = ZevraColors.Primary
                )
            )
        }
    }
}

@Composable
private fun AdminBookingCard(
    booking: Booking,
    onCancelAsAdmin: () -> Unit
) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = booking.bookingCode,
                        style = MaterialTheme.typography.titleSmall,
                        color = ZevraColors.PrimaryDark
                    )
                    if (booking.businessCityName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ZevraColors.LavenderBackground
                        ) {
                            Text(
                                text = booking.businessCityName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = ZevraColors.PrimaryDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                StatusBadge(status = booking.status)
            }
            Text(
                text = booking.businessName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = Formatters.formatFullAddress(
                    address = booking.businessAddress,
                    ward = booking.businessWard,
                    district = booking.businessDistrict,
                    cityName = booking.businessCityName
                ),
                style = MaterialTheme.typography.bodySmall,
                color = ZevraColors.SecondaryText
            )
            Text(
                text = "${Formatters.formatShortDate(booking.date)} • ${Formatters.formatTime(booking.startTime)} – ${Formatters.formatTime(booking.endTime)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (booking.status == BookingStatus.CONFIRMED) {
                SecondaryButton(
                    text = "Cancel Booking (Admin)",
                    isDestructive = true,
                    onClick = onCancelAsAdmin
                )
            }
        }
    }
}
