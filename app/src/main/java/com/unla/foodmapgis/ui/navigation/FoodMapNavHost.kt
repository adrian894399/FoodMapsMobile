package com.unla.foodmapgis.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.unla.foodmapgis.data.model.UserRole
import com.unla.foodmapgis.ui.components.FoodMapBottomBar
import com.unla.foodmapgis.ui.screens.CartScreen
import com.unla.foodmapgis.ui.screens.CourierDashboardScreen
import com.unla.foodmapgis.ui.screens.HomeScreen
import com.unla.foodmapgis.ui.screens.LoginScreen
import com.unla.foodmapgis.ui.screens.MapScreen
import com.unla.foodmapgis.ui.screens.OrderTrackingScreen
import com.unla.foodmapgis.ui.screens.ProfileScreen
import com.unla.foodmapgis.ui.screens.RegisterScreen
import com.unla.foodmapgis.ui.screens.RestaurantDashboardScreen
import com.unla.foodmapgis.ui.screens.RestaurantDetailScreen
import com.unla.foodmapgis.ui.theme.FoodMapColors
import com.unla.foodmapgis.ui.viewmodel.MainViewModel

@Composable
fun FoodMapNavHost(
    viewModel: MainViewModel,
    onRequestLocationPermission: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentUser by viewModel.currentUser.collectAsState()
    val cartItems by viewModel.cartItems.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "login"

    val startDestination = remember(currentUser?.userId) {
        when (currentUser?.roleEnum()) {
            UserRole.PELANGGAN -> "home"
            UserRole.RESTORAN -> "restaurant_dashboard"
            UserRole.KURIR -> "courier_dashboard"
            null -> "login"
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val showBottomBar = currentRoute in setOf("home", "map", "cart", "profile")

    fun routeForRole(role: UserRole): String = when (role) {
        UserRole.PELANGGAN -> "home"
        UserRole.RESTORAN -> "restaurant_dashboard"
        UserRole.KURIR -> "courier_dashboard"
    }

    Scaffold(
        containerColor = FoodMapColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                FoodMapBottomBar(
                    currentRoute = currentRoute,
                    cartCount = cartItems.sumOf { it.quantity },
                    onNavigate = { target ->
                        navController.navigate(target) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable("login") {
                    LoginScreen(
                        viewModel = viewModel,
                        onNavigateToRegister = { navController.navigate("register") },
                        onLoginSuccess = { role ->
                            onRequestLocationPermission()
                            navController.navigate(routeForRole(role)) {
                                popUpTo("login") { inclusive = true }
                            }
                        }
                    )
                }

                composable("register") {
                    RegisterScreen(
                        viewModel = viewModel,
                        onNavigateToLogin = { navController.popBackStack() },
                        onRegisterSuccess = { role ->
                            onRequestLocationPermission()
                            navController.navigate(routeForRole(role)) {
                                popUpTo("login") { inclusive = true }
                            }
                        }
                    )
                }

                composable("home") {
                    HomeScreen(
                        viewModel = viewModel,
                        onRequestGpsPermission = onRequestLocationPermission,
                        onOpenManualLocationPicker = { navController.navigate("map_picker") },
                        onOpenRestaurant = { restId -> navController.navigate("detail/$restId") },
                        onOpenTracking = { orderId -> navController.navigate("tracking/$orderId") }
                    )
                }

                composable("map") {
                    MapScreen(
                        viewModel = viewModel,
                        startInPickerMode = false,
                        onRequestGpsPermission = onRequestLocationPermission,
                        onOpenRestaurant = { restId -> navController.navigate("detail/$restId") }
                    )
                }

                composable("map_picker") {
                    MapScreen(
                        viewModel = viewModel,
                        startInPickerMode = true,
                        onRequestGpsPermission = onRequestLocationPermission,
                        onOpenRestaurant = { restId -> navController.navigate("detail/$restId") },
                        onPickerDone = { navController.popBackStack() }
                    )
                }

                composable(
                    route = "detail/{restaurantId}",
                    arguments = listOf(navArgument("restaurantId") { type = NavType.StringType })
                ) { entry ->
                    val restId = entry.arguments?.getString("restaurantId") ?: ""
                    RestaurantDetailScreen(
                        restaurantId = restId,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenCart = {
                            navController.navigate("cart") {
                                popUpTo("home") { saveState = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable("cart") {
                    CartScreen(
                        viewModel = viewModel,
                        onAddMoreMenu = { restId -> navController.navigate("detail/$restId") },
                        onChangeLocationOnMap = { navController.navigate("map_picker") },
                        onBrowseHome = {
                            navController.navigate("home") {
                                popUpTo("home") { inclusive = true }
                            }
                        },
                        onOrderPlaced = { orderId ->
                            navController.navigate("tracking/$orderId")
                        }
                    )
                }

                composable(
                    route = "tracking/{orderId}",
                    arguments = listOf(navArgument("orderId") { type = NavType.StringType })
                ) { entry ->
                    val orderId = entry.arguments?.getString("orderId") ?: ""
                    OrderTrackingScreen(
                        orderId = orderId,
                        viewModel = viewModel,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate("home")
                            }
                        }
                    )
                }

                composable("profile") {
                    ProfileScreen(
                        viewModel = viewModel,
                        onOpenManualPicker = { navController.navigate("map_picker") },
                        onOpenOrderTracking = { orderId -> navController.navigate("tracking/$orderId") },
                        onSwitchRole = { role ->
                            navController.navigate(routeForRole(role)) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onLogout = {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable("restaurant_dashboard") {
                    RestaurantDashboardScreen(
                        viewModel = viewModel,
                        onSwitchToCustomer = {
                            navController.navigate("home") {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onLogout = {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }

                composable("courier_dashboard") {
                    CourierDashboardScreen(
                        viewModel = viewModel,
                        onSwitchToCustomer = {
                            navController.navigate("home") {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onLogout = {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
        }
    }
}
