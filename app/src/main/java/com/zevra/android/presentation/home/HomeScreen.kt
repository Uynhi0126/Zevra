package com.zevra.android.presentation.home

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Service
import com.zevra.android.presentation.common.BottomNavTab
import com.zevra.android.presentation.common.BottomNavigationBar
import com.zevra.android.presentation.common.BusinessCard
import com.zevra.android.presentation.common.CategoryCard
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.LoadingState
import com.zevra.android.presentation.common.LocationSelectorBar
import com.zevra.android.presentation.common.PriceComponent
import com.zevra.android.presentation.common.PromotionalBanner
import com.zevra.android.presentation.common.SearchBar
import com.zevra.android.presentation.common.ZevraLogo
import com.zevra.android.presentation.theme.ZevraColors
import com.zevra.android.presentation.theme.ZevraDimens
import com.zevra.android.utils.Formatters

/**
 * A04 — Home Screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: (domainType: DomainType?, categoryId: String?) -> Unit,
    onOpenLocationPreferences: () -> Unit,
    onOpenBusiness: (Business) -> Unit,
    onBottomTabSelected: (BottomNavTab) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showNotificationsSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastObservedCityId by rememberSaveable { mutableStateOf<Int?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(uiState.isLoading, uiState.selectedCity.id) {
        if (!uiState.isLoading) {
            val previousId = lastObservedCityId
            if (previousId != null && previousId != uiState.selectedCity.id) {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.home_showing_services_in, uiState.selectedCity.name)
                )
            }
            lastObservedCityId = uiState.selectedCity.id
        }
    }

    LaunchedEffect(uiState.actionMessage) {
        uiState.actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            BottomNavigationBar(
                selectedTab = BottomNavTab.HOME,
                onTabSelected = onBottomTabSelected
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingState(message = stringResource(R.string.home_loading_venues))
            }
            return@Scaffold
        }

        if (uiState.errorMessage != null && uiState.allBusinesses.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                ErrorState(
                    message = uiState.errorMessage ?: "Không thể kết nối đến máy chủ.",
                    onRetry = viewModel::retry
                )
            }
            return@Scaffold
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = ZevraDimens.Space24),
            verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space20)
        ) {
            // Header with Logo, City Selector, Notification Icon
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(
                                horizontal = ZevraDimens.HorizontalPadding,
                                vertical = ZevraDimens.Space16
                            ),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space16)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ZevraLogo(
                                iconSize = 38.dp,
                                showWordmark = true,
                                showTagline = false
                            )

                            Box {
                                IconButton(
                                    onClick = {
                                        showNotificationsSheet = true
                                        viewModel.markNotificationsRead()
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(ZevraColors.LavenderBackground)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = stringResource(R.string.home_notifications_title),
                                        tint = ZevraColors.Primary
                                    )
                                }
                                if (uiState.unreadNotificationCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(ZevraColors.Error)
                                    )
                                }
                            }
                        }

                        // YOUR LOCATION selector directly above discovery prompt & SearchBar
                        LocationSelectorBar(
                            cityName = uiState.selectedCity.name,
                            onClick = onOpenLocationPreferences
                        )

                        // Greeting & Discovery Prompt
                        val firstName = uiState.user?.fullName?.substringBefore(" ")
                            ?: stringResource(R.string.home_greeting_guest).removePrefix("Xin chào, ").removePrefix("Hello, ")
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.home_hello_user, firstName),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.home_discovery_prompt, uiState.selectedCity.name),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZevraColors.SecondaryText
                            )
                        }

                        // Search Bar
                        SearchBar(
                            query = "",
                            onQueryChange = {},
                            placeholder = stringResource(R.string.home_search_placeholder),
                            readOnly = true,
                            onClick = { onOpenSearch(null, null) }
                        )
                    }
                }
            }

            // Promotional Banner
            item {
                Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                    PromotionalBanner(
                        title = stringResource(R.string.home_promo_title),
                        subtitle = stringResource(R.string.home_promo_subtitle),
                        ctaLabel = stringResource(R.string.home_promo_cta),
                        badgeLabel = stringResource(R.string.home_promo_badge, uiState.selectedCity.name.uppercase()),
                        onCtaClick = { onOpenSearch(null, null) }
                    )
                }
            }

            // Beauty Category Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                    SectionHeader(
                        title = stringResource(R.string.home_section_beauty),
                        actionLabel = stringResource(R.string.home_view_all),
                        onActionClick = { onOpenSearch(DomainType.BEAUTY_WELLNESS, null) }
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        uiState.beautyCategories.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                            ) {
                                pair.forEach { category ->
                                    CategoryCard(
                                        title = category.name,
                                        subtitle = stringResource(R.string.home_browse),
                                        icon = categoryIcon(category.id),
                                        onClick = { onOpenSearch(DomainType.BEAUTY_WELLNESS, category.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Food & Drink Category Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                    SectionHeader(
                        title = stringResource(R.string.home_section_food_drink),
                        actionLabel = stringResource(R.string.home_view_all),
                        onActionClick = { onOpenSearch(DomainType.FOOD_DRINK, null) }
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                    ) {
                        uiState.diningCategories.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space8)
                            ) {
                                pair.forEach { category ->
                                    CategoryCard(
                                        title = category.name,
                                        subtitle = "Đặt bàn",
                                        icon = categoryIcon(category.id),
                                        onClick = { onOpenSearch(DomainType.FOOD_DRINK, category.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // City empty guard if selected city has no active venues
            if (uiState.popularBusinesses.isEmpty() && uiState.recommendedBusinesses.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.LocationCity,
                        title = stringResource(R.string.home_no_venues_title, uiState.selectedCity.name),
                        subtitle = stringResource(R.string.home_no_venues_subtitle, uiState.selectedCity.name),
                        actionLabel = stringResource(R.string.home_change_city),
                        onActionClick = onOpenLocationPreferences
                    )
                }
            } else {
                // Popular Services
                if (uiState.popularServices.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)) {
                            SectionHeader(
                                title = stringResource(R.string.home_section_popular_services),
                                actionLabel = stringResource(R.string.home_browse),
                                onActionClick = { onOpenSearch(DomainType.BEAUTY_WELLNESS, null) }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = ZevraDimens.HorizontalPadding),
                                horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                            ) {
                                items(uiState.popularServices, key = { it.second.id }) { (business, service) ->
                                    PopularServiceMiniCard(
                                        business = business,
                                        service = service,
                                        onClick = { onOpenBusiness(business) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Popular Businesses
                if (uiState.popularBusinesses.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_section_popular_businesses),
                            actionLabel = stringResource(R.string.home_see_all),
                            onActionClick = { onOpenSearch(null, null) }
                        )
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ZevraDimens.HorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                        ) {
                            items(uiState.popularBusinesses, key = { it.id }) { business ->
                                BusinessCard(
                                    business = business,
                                    isFavorite = uiState.favoriteIds.contains(business.id),
                                    onToggleFavorite = { viewModel.toggleFavorite(business.id) },
                                    onClick = { onOpenBusiness(business) },
                                    cityName = uiState.selectedCity.name,
                                    modifier = Modifier.width(292.dp)
                                )
                            }
                        }
                    }
                }

                // Recommended Businesses
                if (uiState.recommendedBusinesses.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_section_recommended),
                            actionLabel = stringResource(R.string.home_filter),
                            onActionClick = { onOpenSearch(null, null) }
                        )
                    }
                    items(uiState.recommendedBusinesses, key = { "rec_${it.id}" }) { business ->
                        Box(modifier = Modifier.padding(horizontal = ZevraDimens.HorizontalPadding)) {
                            BusinessCard(
                                business = business,
                                isFavorite = uiState.favoriteIds.contains(business.id),
                                onToggleFavorite = { viewModel.toggleFavorite(business.id) },
                                onClick = { onOpenBusiness(business) },
                                cityName = uiState.selectedCity.name
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZevraDimens.HorizontalPadding, vertical = ZevraDimens.Space12),
                verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
            ) {
                Text(
                    text = stringResource(R.string.home_notifications_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                uiState.notifications.forEach { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(ZevraDimens.CardRadius),
                        color = ZevraColors.LavenderBackground.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, ZevraColors.Divider)
                    ) {
                        Column(
                            modifier = Modifier.padding(ZevraDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = item.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ZevraColors.SecondaryText
                                )
                            }
                            Text(
                                text = item.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZevraColors.SecondaryText
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(ZevraDimens.Space16))
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ZevraDimens.HorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onActionClick) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ZevraColors.Primary
            )
        }
    }
}

@Composable
private fun PopularServiceMiniCard(
    business: Business,
    service: Service,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(228.dp)
            .clip(RoundedCornerShape(ZevraDimens.CardRadius))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(ZevraDimens.CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ZevraColors.Divider),
        shadowElevation = 2.dp
    ) {
        Column {
            AsyncImage(
                model = service.imageUrl,
                contentDescription = service.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(ZevraColors.LavenderBackground)
            )
            Column(
                modifier = Modifier.padding(ZevraDimens.Space12),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = business.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZevraColors.Primary,
                    maxLines = 1
                )
                Text(
                    text = service.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = ZevraColors.SecondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = Formatters.formatDuration(service.durationMinutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = ZevraColors.SecondaryText
                        )
                    }
                    PriceComponent(priceVnd = service.priceVnd)
                }
            }
        }
    }
}

private fun categoryIcon(categoryId: String): ImageVector {
    return when (categoryId) {
        "cat_hair_salon" -> Icons.Rounded.ContentCut
        "cat_nail" -> Icons.Rounded.Brush
        "cat_spa_skincare" -> Icons.Rounded.Spa
        "cat_makeup" -> Icons.Rounded.FaceRetouchingNatural
        "cat_restaurant" -> Icons.Rounded.Restaurant
        "cat_cafe" -> Icons.Rounded.Coffee
        "cat_beverage_tea" -> Icons.Rounded.LocalCafe
        "cat_dessert_bakery" -> Icons.Rounded.Cake
        else -> Icons.Rounded.Restaurant
    }
}
