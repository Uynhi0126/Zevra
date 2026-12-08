package com.zevra.android.presentation.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import com.zevra.android.data.auth.AuthSessionEvents
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.DomainType
import com.zevra.android.presentation.auth.LoginScreen
import com.zevra.android.presentation.auth.RegisterScreen
import com.zevra.android.presentation.auth.SplashScreen
import com.zevra.android.presentation.beautybooking.BeautyBookingViewModel
import com.zevra.android.presentation.beautybooking.SelectDateTimeScreen
import com.zevra.android.presentation.beautybooking.SelectStaffScreen
import com.zevra.android.presentation.bookings.BookingConfirmationScreen
import com.zevra.android.presentation.bookings.BookingDetailsScreen
import com.zevra.android.presentation.bookings.MyBookingsScreen
import com.zevra.android.presentation.business.ServiceDetailScreen
import com.zevra.android.presentation.common.BottomNavTab
import com.zevra.android.presentation.diningbooking.RestaurantDetailScreen
import com.zevra.android.presentation.favorites.FavoritesScreen
import com.zevra.android.presentation.home.HomeScreen
import com.zevra.android.presentation.location.LocationPreferencesScreen
import com.zevra.android.presentation.profile.EditProfileScreen
import com.zevra.android.presentation.profile.ProfileScreen
import com.zevra.android.presentation.search.SearchScreen
import com.zevra.android.presentation.settings.HelpSupportScreen
import com.zevra.android.presentation.settings.ReviewsScreen
import com.zevra.android.presentation.settings.SettingsScreen

object ZevraRoutes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val FAVORITES = "favorites"
    const val BOOKINGS = "bookings"
    const val PROFILE = "profile"

    const val SEARCH = "search?domain={domain}&categoryId={categoryId}"
    const val SERVICE_DETAIL = "service_detail/{businessId}?serviceIds={serviceIds}"
    const val SELECT_STAFF = "select_staff/{businessId}?serviceIds={serviceIds}"
    const val SELECT_DATETIME = "select_datetime/{staffId}"
    const val RESTAURANT_DETAIL = "restaurant_detail/{businessId}"
    const val BOOKING_CONFIRMATION = "booking_confirmation/{bookingId}"
    const val BOOKING_DETAILS = "booking_details/{bookingId}"

    const val EDIT_PROFILE = "edit_profile"
    const val LOCATION_PREFERENCES = "location_preferences"
    const val SETTINGS = "settings"
    const val REVIEWS = "reviews"
    const val HELP_SUPPORT = "help_support"

    fun search(domainType: DomainType?, categoryId: String?): String {
        val domainArg = domainType?.name ?: ""
        val catArg = Uri.encode(categoryId ?: "")
        return "search?domain=$domainArg&categoryId=$catArg"
    }

    fun serviceDetail(businessId: String, preselectedServiceIds: List<String> = emptyList()): String {
        val encodedIds = Uri.encode(preselectedServiceIds.joinToString(","))
        return "service_detail/$businessId?serviceIds=$encodedIds"
    }

    fun selectStaff(businessId: String, selectedServiceIds: List<String>): String {
        val encodedIds = Uri.encode(selectedServiceIds.joinToString(","))
        return "select_staff/$businessId?serviceIds=$encodedIds"
    }

    fun selectDateTime(staffId: String): String = "select_datetime/$staffId"

    fun restaurantDetail(businessId: String): String = "restaurant_detail/$businessId"

    fun bookingConfirmation(bookingId: String): String = "booking_confirmation/$bookingId"

    fun bookingDetails(bookingId: String): String = "booking_details/$bookingId"
}

@Composable
fun ZevraNavGraph(authSessionEvents: AuthSessionEvents? = null) {
    val navController = rememberNavController()

    LaunchedEffect(authSessionEvents) {
        authSessionEvents?.unauthorized?.collect {
            navController.navigate(ZevraRoutes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val navigateToBottomTab: (BottomNavTab) -> Unit = { tab ->
        val route = when (tab) {
            BottomNavTab.HOME -> ZevraRoutes.HOME
            BottomNavTab.FAVORITES -> ZevraRoutes.FAVORITES
            BottomNavTab.BOOKINGS -> ZevraRoutes.BOOKINGS
            BottomNavTab.PROFILE -> ZevraRoutes.PROFILE
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openBusinessDetail: (Business, List<String>) -> Unit = { business, preselected ->
        if (business.domainType == DomainType.BEAUTY_WELLNESS) {
            navController.navigate(ZevraRoutes.serviceDetail(business.id, preselected)) {
                launchSingleTop = true
            }
        } else {
            navController.navigate(ZevraRoutes.restaurantDetail(business.id)) {
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = ZevraRoutes.SPLASH
    ) {
        // A01 — Splash
        composable(ZevraRoutes.SPLASH) {
            SplashScreen(
                onNavigateToLogin = {
                    navController.navigate(ZevraRoutes.LOGIN) {
                        popUpTo(ZevraRoutes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(ZevraRoutes.HOME) {
                        popUpTo(ZevraRoutes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        // A02 — Login
        composable(ZevraRoutes.LOGIN) {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate(ZevraRoutes.HOME) {
                        popUpTo(ZevraRoutes.LOGIN) { inclusive = true }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(ZevraRoutes.REGISTER) {
                        launchSingleTop = true
                    }
                }
            )
        }

        // A03 — Register
        composable(ZevraRoutes.REGISTER) {
            RegisterScreen(
                onRegisterSuccess = {
                    navController.navigate(ZevraRoutes.LOGIN) {
                        popUpTo(ZevraRoutes.REGISTER) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                }
            )
        }

        // A04 — Home
        composable(ZevraRoutes.HOME) {
            HomeScreen(
                onOpenSearch = { domain, categoryId ->
                    navController.navigate(ZevraRoutes.search(domain, categoryId)) {
                        launchSingleTop = true
                    }
                },
                onOpenLocationPreferences = {
                    navController.navigate(ZevraRoutes.LOCATION_PREFERENCES) {
                        launchSingleTop = true
                    }
                },
                onOpenBusiness = { business ->
                    openBusinessDetail(business, emptyList())
                },
                onBottomTabSelected = navigateToBottomTab
            )
        }

        // A05 & A06 — Search & Filter
        composable(
            route = ZevraRoutes.SEARCH,
            arguments = listOf(
                navArgument("domain") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("categoryId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val domainArg = backStackEntry.arguments?.getString("domain").orEmpty()
            val domainType = domainArg.takeIf { it.isNotBlank() }?.let { DomainType.valueOf(it) }
            val categoryId = backStackEntry.arguments?.getString("categoryId").orEmpty().takeIf { it.isNotBlank() }

            SearchScreen(
                initialDomainType = domainType,
                initialCategoryId = categoryId,
                onBackClick = { navController.popBackStack() },
                onOpenCitySelection = {
                    navController.navigate(ZevraRoutes.LOCATION_PREFERENCES) {
                        launchSingleTop = true
                    }
                },
                onOpenBusiness = openBusinessDetail
            )
        }

        // A07 — Beauty Service Detail
        composable(
            route = ZevraRoutes.SERVICE_DETAIL,
            arguments = listOf(
                navArgument("businessId") { type = NavType.StringType },
                navArgument("serviceIds") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val businessId = backStackEntry.arguments?.getString("businessId").orEmpty()
            val rawServiceIds = backStackEntry.arguments?.getString("serviceIds").orEmpty()
            val preselectedIds = rawServiceIds.split(",").filter { it.isNotBlank() }

            ServiceDetailScreen(
                businessId = businessId,
                preselectedServiceIds = preselectedIds,
                onBackClick = { navController.popBackStack() },
                onContinueToStaff = { bizId, selectedIds ->
                    navController.navigate(ZevraRoutes.selectStaff(bizId, selectedIds)) {
                        launchSingleTop = true
                    }
                }
            )
        }

        // A08 — Select Staff
        composable(
            route = ZevraRoutes.SELECT_STAFF,
            arguments = listOf(
                navArgument("businessId") { type = NavType.StringType },
                navArgument("serviceIds") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val businessId = backStackEntry.arguments?.getString("businessId").orEmpty()
            val rawServiceIds = backStackEntry.arguments?.getString("serviceIds").orEmpty()
            val selectedIds = rawServiceIds.split(",").filter { it.isNotBlank() }
            val bookingViewModel: BeautyBookingViewModel = hiltViewModel(backStackEntry)

            SelectStaffScreen(
                businessId = businessId,
                selectedServiceIds = selectedIds,
                onBackClick = { navController.popBackStack() },
                onNextToDateTime = { staffId ->
                    navController.navigate(ZevraRoutes.selectDateTime(staffId)) {
                        launchSingleTop = true
                    }
                },
                viewModel = bookingViewModel
            )
        }

        // A09 — Select Date & Time (shares BeautyBookingViewModel with SelectStaff backStackEntry)
        composable(
            route = ZevraRoutes.SELECT_DATETIME,
            arguments = listOf(
                navArgument("staffId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val staffId = backStackEntry.arguments?.getString("staffId").orEmpty()
            val staffBackStackEntry = remember(backStackEntry) {
                navController.getBackStackEntry(ZevraRoutes.SELECT_STAFF)
            }
            val bookingViewModel: BeautyBookingViewModel = hiltViewModel(staffBackStackEntry)

            SelectDateTimeScreen(
                staffId = staffId,
                onBackClick = { navController.popBackStack() },
                onBookingConfirmed = { bookingId ->
                    navController.navigate(ZevraRoutes.bookingConfirmation(bookingId)) {
                        popUpTo(ZevraRoutes.HOME) { inclusive = false }
                    }
                },
                viewModel = bookingViewModel
            )
        }

        // A10 — Restaurant Detail & Table Reservation
        composable(
            route = ZevraRoutes.RESTAURANT_DETAIL,
            arguments = listOf(
                navArgument("businessId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val businessId = backStackEntry.arguments?.getString("businessId").orEmpty()

            RestaurantDetailScreen(
                businessId = businessId,
                onBackClick = { navController.popBackStack() },
                onReservationConfirmed = { bookingId ->
                    navController.navigate(ZevraRoutes.bookingConfirmation(bookingId)) {
                        popUpTo(ZevraRoutes.HOME) { inclusive = false }
                    }
                }
            )
        }

        // A11 — Booking Confirmation
        composable(
            route = ZevraRoutes.BOOKING_CONFIRMATION,
            arguments = listOf(
                navArgument("bookingId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val bookingId = backStackEntry.arguments?.getString("bookingId").orEmpty()

            BookingConfirmationScreen(
                bookingId = bookingId,
                onViewMyBookings = {
                    navController.navigate(ZevraRoutes.BOOKINGS) {
                        popUpTo(ZevraRoutes.HOME) {
                            inclusive = false
                            saveState = false
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                },
                onBackToHome = {
                    navController.navigate(ZevraRoutes.HOME) {
                        popUpTo(ZevraRoutes.HOME) {
                            inclusive = true
                            saveState = false
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        // A12 — My Bookings
        composable(ZevraRoutes.BOOKINGS) {
            MyBookingsScreen(
                onOpenBookingDetails = { bookingId ->
                    navController.navigate(ZevraRoutes.bookingDetails(bookingId)) {
                        launchSingleTop = true
                    }
                },
                onExploreClick = { navigateToBottomTab(BottomNavTab.HOME) },
                onBottomTabSelected = navigateToBottomTab
            )
        }

        // A13 — Booking Details
        composable(
            route = ZevraRoutes.BOOKING_DETAILS,
            arguments = listOf(
                navArgument("bookingId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val bookingId = backStackEntry.arguments?.getString("bookingId").orEmpty()

            BookingDetailsScreen(
                bookingId = bookingId,
                onBackClick = { navController.popBackStack() },
                onOpenBusiness = { businessId, domainType ->
                    if (domainType == DomainType.BEAUTY_WELLNESS) {
                        navController.navigate(ZevraRoutes.serviceDetail(businessId)) {
                            launchSingleTop = true
                        }
                    } else {
                        navController.navigate(ZevraRoutes.restaurantDetail(businessId)) {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        // A17 — Favorites
        composable(ZevraRoutes.FAVORITES) {
            FavoritesScreen(
                onOpenBusiness = { business ->
                    openBusinessDetail(business, emptyList())
                },
                onExploreClick = { navigateToBottomTab(BottomNavTab.HOME) },
                onBottomTabSelected = navigateToBottomTab
            )
        }

        // A14 — Profile
        composable(ZevraRoutes.PROFILE) {
            ProfileScreen(
                onOpenMyBookings = { navigateToBottomTab(BottomNavTab.BOOKINGS) },
                onOpenFavorites = { navigateToBottomTab(BottomNavTab.FAVORITES) },
                onOpenReviews = {
                    navController.navigate(ZevraRoutes.REVIEWS) { launchSingleTop = true }
                },
                onOpenEditProfile = {
                    navController.navigate(ZevraRoutes.EDIT_PROFILE) { launchSingleTop = true }
                },
                onOpenLocationPreferences = {
                    navController.navigate(ZevraRoutes.LOCATION_PREFERENCES) { launchSingleTop = true }
                },
                onOpenSettings = {
                    navController.navigate(ZevraRoutes.SETTINGS) { launchSingleTop = true }
                },
                onOpenHelpSupport = {
                    navController.navigate(ZevraRoutes.HELP_SUPPORT) { launchSingleTop = true }
                },
                onLoggedOut = {
                    navController.navigate(ZevraRoutes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBottomTabSelected = navigateToBottomTab
            )
        }

        // A15 — Edit Profile
        composable(ZevraRoutes.EDIT_PROFILE) {
            EditProfileScreen(
                onBackClick = { navController.popBackStack() },
                onProfileSaved = { navController.popBackStack() }
            )
        }

        // A16 — City Selection
        composable(ZevraRoutes.LOCATION_PREFERENCES) {
            LocationPreferencesScreen(
                onBackClick = { navController.popBackStack() },
                onLocationSaved = { navController.popBackStack() }
            )
        }

        // A18 — Settings
        composable(ZevraRoutes.SETTINGS) {
            SettingsScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        // A19 — Reviews
        composable(ZevraRoutes.REVIEWS) {
            ReviewsScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        // A20 — Help & Support
        composable(ZevraRoutes.HELP_SUPPORT) {
            HelpSupportScreen(
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
