package com.zevra.android.presentation.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.domain.model.Business
import com.zevra.android.presentation.common.AppTopBar
import com.zevra.android.presentation.common.BottomNavTab
import com.zevra.android.presentation.common.BottomNavigationBar
import com.zevra.android.presentation.common.BusinessCard
import com.zevra.android.presentation.common.EmptyState
import com.zevra.android.presentation.common.ErrorState
import com.zevra.android.presentation.common.LoadingState
import androidx.compose.ui.res.stringResource
import com.zevra.android.R
import com.zevra.android.presentation.theme.ZevraDimens

/**
 * A17 — Favorites Screen
 */
@Composable
fun FavoritesScreen(
    onOpenBusiness: (Business) -> Unit,
    onExploreClick: () -> Unit,
    onBottomTabSelected: (BottomNavTab) -> Unit,
    viewModel: FavoritesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.favorites_title),
                subtitle = stringResource(R.string.favorites_subtitle, uiState.favoriteBusinesses.size, uiState.preferredCityName)
            )
        },
        bottomBar = {
            BottomNavigationBar(
                selectedTab = BottomNavTab.FAVORITES,
                onTabSelected = onBottomTabSelected
            )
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
                    LoadingState(message = "Đang tải danh sách yêu thích...")
                }
            }
            uiState.errorMessage != null && uiState.favoriteBusinesses.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        message = uiState.errorMessage ?: "Không thể tải danh sách yêu thích.",
                        onRetry = viewModel::retry
                    )
                }
            }
            uiState.favoriteBusinesses.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = stringResource(R.string.favorites_empty_title),
                        subtitle = stringResource(R.string.favorites_empty_desc),
                        actionLabel = stringResource(R.string.action_explore),
                        onActionClick = onExploreClick
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = ZevraDimens.HorizontalPadding,
                        vertical = ZevraDimens.Space16
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZevraDimens.Space12)
                ) {
                    items(uiState.favoriteBusinesses, key = { it.business.id }) { item ->
                        BusinessCard(
                            business = item.business,
                            isFavorite = true,
                            onToggleFavorite = { viewModel.removeFavorite(item.business.id) },
                            onClick = { onOpenBusiness(item.business) },
                            distanceKm = item.distanceKm,
                            cityName = uiState.preferredCityName
                        )
                    }
                }
            }
        }
    }
}
