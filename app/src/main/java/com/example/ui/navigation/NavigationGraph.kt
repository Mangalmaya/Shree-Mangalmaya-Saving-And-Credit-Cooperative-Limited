package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.MainViewModel
import com.example.ui.auth.EmailVerificationScreen
import com.example.ui.auth.ForgotPasswordScreen
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.RegisterScreen
import com.example.ui.customer.CustomerPortalContainer
import com.example.ui.customer.ProductDetailsScreen
import com.example.ui.customer.CheckoutScreen
import com.example.ui.admin.AdminPortalContainer
import com.example.ui.theme.DarkEspresso
import com.example.ui.theme.GoldAmber

@Composable
fun AppNavigation(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val currentUserProfile by viewModel.currentUserProfile.collectAsState()

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
        modifier = modifier
    ) {
        // 1. SPLASH / AUTH GATE SCREEN
        composable(Screen.Splash.route) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkEspresso),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = GoldAmber)
            }

            LaunchedEffect(currentUserProfile) {
                // Determine destination based on logged in state and user role
                val profile = currentUserProfile
                if (profile == null) {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                } else {
                    if (profile.role == "admin") {
                        navController.navigate(Screen.AdminDashboard.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    } else {
                        navController.navigate(Screen.CustomerHome.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    }
                }
            }
        }

        // 2. SIGN IN SCREEN
        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = {
                    // Navigate to splash to recalculate role destination
                    navController.navigate(Screen.Splash.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onNavigateToForgotPassword = {
                    navController.navigate(Screen.ForgotPassword.route)
                }
            )
        }

        // 3. REGISTER SCREEN
        composable(Screen.Register.route) {
            RegisterScreen(
                viewModel = viewModel,
                onRegisterSuccess = {
                    navController.navigate(Screen.Splash.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                }
            )
        }

        // 4. FORGOT PASSWORD SCREEN
        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 5. EMAIL VERIFICATION
        composable(Screen.EmailVerification.route) {
            EmailVerificationScreen(
                viewModel = viewModel,
                onVerified = {
                    navController.navigate(Screen.Splash.route) {
                        popUpTo(Screen.EmailVerification.route) { inclusive = true }
                    }
                },
                onNavigateBack = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.EmailVerification.route) { inclusive = true }
                    }
                }
            )
        }

        // ==========================================
        // CUSTOMER ROUTES
        // ==========================================
        
        // Custom Portal Shell (Home, Wishlist, Cart, Orders, Profile tabs)
        composable(Screen.CustomerHome.route) {
            CustomerPortalContainer(
                viewModel = viewModel,
                onNavigateToProductDetails = { productId ->
                    navController.navigate(Screen.ProductDetails.createRoute(productId))
                },
                onNavigateToCategoryDetails = { catId, catName ->
                    // Inside our container we already support instant tab-level filtering, but if needed we can route
                },
                onNavigateToCheckout = {
                    navController.navigate(Screen.Checkout.route)
                },
                onLogout = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        // Product details page
        composable(
            route = Screen.ProductDetails.route,
            arguments = listOf(navArgument("productId") { type = NavType.StringType })
        ) { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId") ?: ""
            ProductDetailsScreen(
                productId = productId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // Checkout page
        composable(Screen.Checkout.route) {
            CheckoutScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onOrderPlaced = {
                    // Navigate back to Customer Home (Orders Tab)
                    navController.navigate(Screen.CustomerHome.route) {
                        popUpTo(Screen.CustomerHome.route) { inclusive = true }
                    }
                }
            )
        }

        // ==========================================
        // ADMIN ROUTES
        // ==========================================
        
        // Admin Portal Shell (Dashboard, Categories, Products, Orders, Users tabs)
        composable(Screen.AdminDashboard.route) {
            AdminPortalContainer(
                viewModel = viewModel,
                onLogout = {
                    viewModel.logout {
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}
