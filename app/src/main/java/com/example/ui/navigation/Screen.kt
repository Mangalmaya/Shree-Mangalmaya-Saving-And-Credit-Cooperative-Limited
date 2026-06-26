package com.example.ui.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
    object ForgotPassword : Screen("forgot_password")
    object EmailVerification : Screen("email_verification")
    
    // Customer Portal
    object CustomerHome : Screen("customer_home")
    object CategoryDetails : Screen("category_details/{categoryId}/{categoryName}") {
        fun createRoute(categoryId: String, categoryName: String) = "category_details/$categoryId/$categoryName"
    }
    object ProductDetails : Screen("product_details/{productId}") {
        fun createRoute(productId: String) = "product_details/$productId"
    }
    object Cart : Screen("cart")
    object Checkout : Screen("checkout")
    object OrderHistory : Screen("order_history")
    object Profile : Screen("profile")
    
    // Admin Portal
    object AdminDashboard : Screen("admin_dashboard")
    object AdminCategories : Screen("admin_categories")
    object AdminProducts : Screen("admin_products")
    object AdminOrders : Screen("admin_orders")
    object AdminUsers : Screen("admin_users")
}
