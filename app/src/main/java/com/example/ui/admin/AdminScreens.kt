package com.example.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.rememberAsyncImagePainter
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import java.util.UUID
import com.example.data.FirebaseManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Category
import com.example.data.Order
import com.example.data.Product
import com.example.data.UserProfile
import com.example.ui.MainViewModel
import com.example.ui.components.*
import com.example.ui.theme.*

// =========================================================
// ADMIN PORTAL NAV SHELL
// =========================================================

enum class AdminTab(val title: String, val icon: ImageVector, val tag: String) {
    DASHBOARD("Dashboard", Icons.Default.Home, "admin_tab_dash"),
    CATEGORIES("Categories", Icons.Default.Menu, "admin_tab_cats"),
    PRODUCTS("Products", Icons.Default.ShoppingCart, "admin_tab_prods"),
    ORDERS("Orders", Icons.Default.List, "admin_tab_orders"),
    USERS("Users", Icons.Default.Person, "admin_tab_users")
}

@Composable
fun AdminPortalContainer(
    viewModel: MainViewModel,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(AdminTab.DASHBOARD) }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceStone,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .border(0.5.dp, SurfaceStoneElevated, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                AdminTab.values().forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = if (selected) GoldAmber else TextMuted
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                color = if (selected) GoldAmber else TextMuted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = SurfaceStoneElevated
                        ),
                        modifier = Modifier.testTag(tab.tag)
                    )
                }
            }
        },
        containerColor = DarkEspresso
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (activeTab) {
                AdminTab.DASHBOARD -> AdminDashboardScreen(viewModel = viewModel, onLogout = onLogout)
                AdminTab.CATEGORIES -> AdminCategoriesScreen(viewModel = viewModel)
                AdminTab.PRODUCTS -> AdminProductsScreen(viewModel = viewModel)
                AdminTab.ORDERS -> AdminOrdersScreen(viewModel = viewModel)
                AdminTab.USERS -> AdminUsersScreen(viewModel = viewModel)
            }
        }
    }
}

// =========================================================
// SCREEN 1: ADMIN DASHBOARD SCREEN
// =========================================================

@Composable
fun AdminDashboardScreen(
    viewModel: MainViewModel,
    onLogout: () -> Unit
) {
    val users by viewModel.adminAllUsers.collectAsState()
    val orders by viewModel.adminAllOrders.collectAsState()
    val products by viewModel.products.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val virtualTimeOffset by viewModel.virtualTimeOffsetMillis.collectAsState()
    val currentVirtualTime = System.currentTimeMillis() + virtualTimeOffset

    // 📅 Calculate continuous last 7 days of daily sales volume based on current virtual time
    val last7DaysData = remember(orders, virtualTimeOffset) {
        (0..6).reversed().map { dayOffset ->
            val dayTime = currentVirtualTime - (dayOffset * 24 * 60 * 60 * 1000L)
            val dayStartStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(dayTime))
            val labelStr = java.text.SimpleDateFormat("MMM dd", java.util.Locale.getDefault()).format(java.util.Date(dayTime))
            
            val dayOrders = orders.filter { order ->
                val orderDayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))
                orderDayStr == dayStartStr && order.status != "Cancelled"
            }
            
            val revenue = dayOrders.sumOf { it.total }
            val count = dayOrders.size
            
            DailySalesData(
                dateStr = labelStr,
                revenue = revenue,
                orderCount = count,
                timestamp = dayTime
            )
        }
    }

    // 🏆 Calculate top performing beverage categories based on products & categories
    val categoryPerformanceList = remember(orders, products, categories) {
        val nonCancelledOrders = orders.filter { it.status != "Cancelled" }
        val statsMap = mutableMapOf<String, Pair<Int, Double>>() // categoryId -> (units, revenue)
        
        nonCancelledOrders.forEach { order ->
            order.items.forEach { item ->
                val product = products.find { it.id == item.productId }
                val categoryId = product?.categoryId ?: "unknown"
                val currentStats = statsMap[categoryId] ?: Pair(0, 0.0)
                statsMap[categoryId] = Pair(
                    currentStats.first + item.quantity,
                    currentStats.second + (item.quantity * item.price)
                )
            }
        }
        
        categories.map { category ->
            val stats = statsMap[category.id] ?: Pair(0, 0.0)
            CategoryPerformance(
                categoryId = category.id,
                categoryName = category.name,
                unitsSold = stats.first,
                totalRevenue = stats.second
            )
        }.sortedByDescending { it.unitsSold }
    }

    val totalUnitsSold = remember(categoryPerformanceList) {
        categoryPerformanceList.sumOf { it.unitsSold }
    }

    // Calculate Admin stats
    val totalRevenue = orders.filter { it.status == "Delivered" || it.status == "Confirmed" || it.status == "Shipped" }.sumOf { it.total }
    val totalUsers = users.size
    val totalOrders = orders.size
    val totalProducts = products.size
    val totalCategories = categories.size

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Gourmet Admin",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
                )
                Text(
                    text = "Control Center",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = TextLight,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                )
            }
            IconButton(
                onClick = onLogout,
                modifier = Modifier
                    .background(SurfaceStone, CircleShape)
                    .testTag("admin_logout_btn")
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = "Exit Portal", tint = ErrorRed)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Total Revenue Card Oversized Gold Amber
        PremiumCard(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GoldAmber, RoundedCornerShape(20.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(SurfaceStone, SurfaceStoneElevated)
                        )
                    )
                    .padding(24.dp)
            ) {
                Column {
                    Text(
                        text = "TOTAL EST. REVENUE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = GoldAmber,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Rs. ${String.format("%.2f", totalRevenue)}",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = TextLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Serif
                        )
                    )
                    Text(
                        text = "Calculated from completed and active orders",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 2x2 grid for other metrics
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatCard(
                    title = "Total Users",
                    value = totalUsers.toString(),
                    icon = Icons.Default.Person,
                    color = InfoBlue,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Total Orders",
                    value = totalOrders.toString(),
                    icon = Icons.Default.List,
                    color = PendingOrange,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatCard(
                    title = "Total Products",
                    value = totalProducts.toString(),
                    icon = Icons.Default.ShoppingCart,
                    color = GoldAmber,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Categories",
                    value = totalCategories.toString(),
                    icon = Icons.Default.Menu,
                    color = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 📊 RECHARTS ANALYTICS VISUALIZER
        Text(
            text = "Recharts Performance Dashboard",
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextGold,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )
        Spacer(modifier = Modifier.height(10.dp))

        DailySalesVolumeChart(salesData = last7DaysData)

        Spacer(modifier = Modifier.height(16.dp))

        TopCategoriesChart(categoryPerformance = categoryPerformanceList, totalUnitsSold = totalUnitsSold)

        Spacer(modifier = Modifier.height(24.dp))

        // 🔔 ORDER NOTIFICATIONS PANEL
        Text(
            text = "Order Notifications Center",
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextGold,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )
        Spacer(modifier = Modifier.height(10.dp))

        val pendingCount = orders.count { it.status == "Pending" }
        PremiumCard(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (pendingCount > 0) GoldAmber.copy(alpha = 0.5f) else SurfaceStoneElevated,
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = if (pendingCount > 0) GoldAmber else TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Active Dispatch Alerts",
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    if (pendingCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(GoldAmber)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$pendingCount Action Required",
                                color = DarkEspresso,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Text(
                            text = "All caught up",
                            color = SuccessGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (orders.isEmpty()) {
                    Text(
                        text = "No notifications available. When customers place orders, real-time alerts will appear here.",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    // Display up to 4 most recent order notification alerts
                    orders.sortedByDescending { it.createdAt }.take(4).forEach { order ->
                        val alertColor = when (order.status) {
                            "Pending" -> PendingOrange
                            "Confirmed" -> InfoBlue
                            "Shipped" -> GoldAccent
                            "Delivered" -> SuccessGreen
                            else -> ErrorRed
                        }

                        val alertMsg = when (order.status) {
                            "Pending" -> "Needs Immediate Review & Confirmation!"
                            "Confirmed" -> "Confirmed! Prepare to ship beverage."
                            "Shipped" -> "Dispatched to logistics."
                            "Delivered" -> "Delivered and settled successfully!"
                            else -> "Cancelled by customer or operator."
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceStoneElevated)
                                .border(1.dp, alertColor.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(alertColor)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Order #${order.id.take(8).uppercase()}",
                                            color = TextLight,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Text(
                                        text = order.status.uppercase(),
                                        color = alertColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = alertMsg,
                                    color = TextLight,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                if (order.phone.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Phone,
                                            contentDescription = "Phone icon",
                                            tint = GoldAmber,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Phone: ${order.phone}",
                                            color = TextMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Home,
                                        contentDescription = "Address icon",
                                        tint = TextMuted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Address: ${order.address}",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Quick confirm / status action directly on the notification alert
                                if (order.status == "Pending") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Button(
                                            onClick = { viewModel.updateOrderStatus(order.id, "Confirmed") },
                                            colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("Quick Confirm", color = DarkEspresso, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Quick Role-switch Simulation for testing ease
        PremiumCard(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GoldAmber.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Role Switch Simulation",
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Instantly toggle roles in the preview to test Customer features.",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))
                GoldGradientButton(
                    text = "Switch to Customer View",
                    onClick = { viewModel.simulateChangeUserRole("customer") },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "admin_role_switch_btn"
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    PremiumCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = value, style = MaterialTheme.typography.headlineSmall.copy(color = TextLight, fontWeight = FontWeight.Bold))
            Text(text = title, style = MaterialTheme.typography.bodySmall.copy(color = TextMuted))
        }
    }
}

// =========================================================
// SCREEN 2: CATEGORY MANAGEMENT SCREEN
// =========================================================

@Composable
fun AdminCategoriesScreen(
    viewModel: MainViewModel
) {
    val categories by viewModel.categories.collectAsState()

    var showForm by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }
    var catName by remember { mutableStateOf("") }
    var catImage by remember { mutableStateOf("coffee") }

    var isUploadingImage by remember { mutableStateOf(false) }
    var uploadStatusMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            if (FirebaseManager.isAvailable) {
                val storage = FirebaseManager.storage
                if (storage != null) {
                    isUploadingImage = true
                    uploadStatusMessage = "Uploading image to Firebase Storage..."
                    val imageRef = storage.reference.child("category_images/${UUID.randomUUID()}.jpg")
                    imageRef.putFile(uri)
                        .addOnSuccessListener {
                            imageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                                catImage = downloadUri.toString()
                                isUploadingImage = false
                                uploadStatusMessage = "Uploaded category image successfully!"
                            }.addOnFailureListener { e ->
                                isUploadingImage = false
                                uploadStatusMessage = "Failed to get download URL: ${e.localizedMessage}"
                            }
                        }
                        .addOnFailureListener { e ->
                            isUploadingImage = false
                            uploadStatusMessage = "Upload failed: ${e.localizedMessage}"
                        }
                } else {
                    catImage = uri.toString()
                    uploadStatusMessage = "Storage service unavailable. Associated local image."
                }
            } else {
                catImage = uri.toString()
                uploadStatusMessage = "Offline simulation: Associated local image successfully."
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Category Manager",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif
                        )
                    )
                    Text(
                        text = "Manage boutique menus and drink types",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
                    )
                }
                IconButton(
                    onClick = {
                        editId = null
                        catName = ""
                        catImage = "coffee"
                        isUploadingImage = false
                        uploadStatusMessage = null
                        showForm = !showForm
                    },
                    modifier = Modifier
                        .background(GoldAmber, RoundedCornerShape(12.dp))
                        .size(40.dp)
                        .testTag("add_cat_toggle")
                ) {
                    Icon(
                        if (showForm) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Add Category",
                        tint = DarkEspresso
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Add/Edit Category Form block
        if (showForm) {
            item {
                PremiumCard(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = if (editId == null) "New Category" else "Edit Category",
                            style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        GoldTextField(
                            value = catName,
                            onValueChange = { catName = it },
                            label = "Category Name",
                            tag = "cat_name_field"
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Category Image Option Pickers (simulated choice)
                        Text("Category Theme Icon (Preset Option)", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("coffee", "cocktail", "sparkling", "soda").forEach { type ->
                                val selected = catImage == type
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) GoldAmber else SurfaceStoneElevated)
                                        .clickable { catImage = type }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(type.uppercase(), color = if (selected) DarkEspresso else TextLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        GoldTextField(
                            value = catImage,
                            onValueChange = { catImage = it },
                            label = "Category Image URL or Preset",
                            tag = "cat_image_field"
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { imagePickerLauncher.launch("image/*") },
                                colors = ButtonDefaults.buttonColors(containerColor = SurfaceStoneElevated),
                                border = BorderStroke(1.dp, GoldAmber.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Upload Image",
                                    tint = GoldAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Upload Custom Category Image", color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isUploadingImage) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(color = GoldAmber, modifier = Modifier.fillMaxWidth())
                        }

                        if (uploadStatusMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uploadStatusMessage!!,
                                color = if (uploadStatusMessage!!.contains("successfully")) SuccessGreen else GoldAmber,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        GoldGradientButton(
                            text = "SAVE CATEGORY",
                            onClick = {
                                if (catName.isBlank()) return@GoldGradientButton
                                if (editId == null) {
                                    viewModel.addCategory(catName.trim(), catImage)
                                } else {
                                    viewModel.editCategory(editId!!, catName.trim(), catImage)
                                }
                                showForm = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "cat_save_btn"
                        )
                    }
                }
            }
        }

        // List categories
        items(categories) { category ->
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(SurfaceStoneElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (category.image.startsWith("http") || category.image.contains("/") || category.image.startsWith("content://")) {
                            Image(
                                painter = rememberAsyncImagePainter(category.image),
                                contentDescription = category.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val emoji = when (category.image) {
                                "coffee" -> "☕"
                                "cocktail" -> "🍹"
                                "sparkling" -> "🫧"
                                "soda" -> "🥤"
                                "black_tea" -> "☕"
                                "milk_tea" -> "🧋"
                                "green_tea" -> "🍵"
                                "all" -> "𫖖"
                                else -> "🧋"
                            }
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.name,
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Image tag: ${category.image}",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(
                        onClick = {
                            editId = category.id
                            catName = category.name
                            catImage = category.image
                            showForm = true
                        },
                        modifier = Modifier.testTag("edit_cat_${category.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = GoldAmber)
                    }
                    IconButton(
                        onClick = { viewModel.deleteCategory(category.id) },
                        modifier = Modifier.testTag("delete_cat_${category.id}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed)
                    }
                }
            }
        }
    }
}

// =========================================================
// SCREEN 3: PRODUCT MANAGEMENT SCREEN
// =========================================================

@Composable
fun AdminProductsScreen(
    viewModel: MainViewModel
) {
    val products by viewModel.products.collectAsState()
    val categories by viewModel.categories.collectAsState()

    var showForm by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }
    
    var prodName by remember { mutableStateOf("") }
    var prodDesc by remember { mutableStateOf("") }
    var prodPrice by remember { mutableStateOf("") }
    var prodStock by remember { mutableStateOf("") }
    var prodCatId by remember { mutableStateOf("") }

    // Dynamic Image upload and association states
    var prodImageUrl by remember { mutableStateOf("default") }
    var isUploadingImage by remember { mutableStateOf(false) }
    var uploadStatusMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    // Launcher for selecting an image from the gallery
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            if (FirebaseManager.isAvailable) {
                val storage = FirebaseManager.storage
                if (storage != null) {
                    isUploadingImage = true
                    uploadStatusMessage = "Uploading image to Firebase Storage..."
                    val imageRef = storage.reference.child("product_images/${UUID.randomUUID()}.jpg")
                    imageRef.putFile(uri)
                        .addOnSuccessListener {
                            imageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                                prodImageUrl = downloadUri.toString()
                                isUploadingImage = false
                                uploadStatusMessage = "Uploaded to Firebase Storage successfully!"
                            }.addOnFailureListener { e ->
                                isUploadingImage = false
                                uploadStatusMessage = "Failed to get download URL: ${e.localizedMessage}"
                            }
                        }
                        .addOnFailureListener { e ->
                            isUploadingImage = false
                            uploadStatusMessage = "Upload failed: ${e.localizedMessage}"
                        }
                } else {
                    prodImageUrl = uri.toString()
                    uploadStatusMessage = "Storage service unavailable. Associated local image."
                }
            } else {
                prodImageUrl = uri.toString()
                uploadStatusMessage = "Offline simulation: Associated local image successfully."
            }
        }
    }

    // Price Setup Calculator states for form
    var usePriceCalculator by remember { mutableStateOf(false) }
    var costPriceInput by remember { mutableStateOf("") }
    var profitMarginInput by remember { mutableStateOf("40") } // default 40% margin

    // Form Field Errors
    var nameError by remember { mutableStateOf<String?>(null) }
    var priceError by remember { mutableStateOf<String?>(null) }
    var stockError by remember { mutableStateOf<String?>(null) }

    // Quick edit dialog states
    var showQuickEditDialog by remember { mutableStateOf(false) }
    var quickProduct by remember { mutableStateOf<Product?>(null) }
    var quickPrice by remember { mutableStateOf("") }
    var quickStock by remember { mutableStateOf("") }
    var quickUseCalc by remember { mutableStateOf(false) }
    var quickCostPrice by remember { mutableStateOf("") }
    var quickMargin by remember { mutableStateOf("40") }

    // Auto-update selling price from calculator in the main form
    LaunchedEffect(usePriceCalculator, costPriceInput, profitMarginInput) {
        if (usePriceCalculator) {
            val cost = costPriceInput.toDoubleOrNull()
            val margin = profitMarginInput.toDoubleOrNull() ?: 0.0
            if (cost != null) {
                val calculated = cost * (1 + margin / 100.0)
                prodPrice = String.format("%.2f", calculated)
                priceError = null
            }
        }
    }

    // Auto-update selling price in the quick edit dialog
    LaunchedEffect(quickUseCalc, quickCostPrice, quickMargin) {
        if (quickUseCalc) {
            val cost = quickCostPrice.toDoubleOrNull()
            val margin = quickMargin.toDoubleOrNull() ?: 0.0
            if (cost != null) {
                val calculated = cost * (1 + margin / 100.0)
                quickPrice = String.format("%.2f", calculated)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Product Inventory",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif
                        )
                    )
                    Text(
                        text = "Manage formulas, prices, and stock limits",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
                    )
                }
                IconButton(
                    onClick = {
                        editId = null
                        prodName = ""
                        prodDesc = ""
                        prodPrice = ""
                        prodStock = ""
                        prodCatId = categories.firstOrNull()?.id ?: ""
                        prodImageUrl = "default"
                        isUploadingImage = false
                        uploadStatusMessage = null
                        nameError = null
                        priceError = null
                        stockError = null
                        usePriceCalculator = false
                        costPriceInput = ""
                        profitMarginInput = "40"
                        showForm = !showForm
                    },
                    modifier = Modifier
                        .background(GoldAmber, RoundedCornerShape(12.dp))
                        .size(40.dp)
                        .testTag("add_prod_toggle")
                ) {
                    Icon(
                        if (showForm) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Add Product",
                        tint = DarkEspresso
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Add/Edit Product Form
        if (showForm) {
            item {
                PremiumCard(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = if (editId == null) "New Beverage Recipe" else "Edit Beverage Recipe",
                            style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        // 🖼️ HIGH-RESOLUTION PRODUCT IMAGE ASSOCIATION
                        Text(
                            text = "Product Image",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceStoneElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isUploadingImage) GoldAmber else SurfaceStone,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    if (!isUploadingImage) {
                                        imagePickerLauncher.launch("image/*")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isUploadingImage) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = GoldAmber, modifier = Modifier.size(28.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Uploading to Firebase Storage...",
                                        color = TextGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else if (prodImageUrl != "default" && prodImageUrl.isNotEmpty()) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        painter = rememberAsyncImagePainter(prodImageUrl),
                                        contentDescription = "Selected product image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // Overlay to change image
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.4f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Change Image", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    // Delete/Clear button
                                    IconButton(
                                        onClick = { prodImageUrl = "default" },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                            .size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Clear image", tint = ErrorRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add Product Image",
                                        tint = GoldAmber,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Tap to associate high-res image",
                                        color = TextLight,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (FirebaseManager.isAvailable) 
                                            "Uploads to Firebase Storage automatically" 
                                            else "High-fidelity offline image association",
                                        color = TextMuted,
                                        fontSize = 10.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }

                        if (uploadStatusMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uploadStatusMessage!!,
                                color = if (uploadStatusMessage!!.contains("successfully")) SuccessGreen else GoldAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Drink Name Field
                        GoldTextField(
                            value = prodName,
                            onValueChange = { 
                                prodName = it
                                nameError = if (it.isBlank()) "Drink Name is required" else null
                            },
                            label = "Drink Name",
                            tag = "prod_name_field"
                        )
                        if (nameError != null) {
                            Text(nameError!!, color = ErrorRed, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        // Description Field
                        GoldTextField(
                            value = prodDesc,
                            onValueChange = { prodDesc = it },
                            label = "Description",
                            tag = "prod_desc_field"
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Price and Stock
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                GoldTextField(
                                    value = prodPrice,
                                    onValueChange = { 
                                        prodPrice = it
                                        priceError = if (it.toDoubleOrNull() == null) "Must be numeric" else null
                                    },
                                    label = "Price (Rs.)",
                                    tag = "prod_price_field"
                                )
                                if (priceError != null) {
                                    Text(priceError!!, color = ErrorRed, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                GoldTextField(
                                    value = prodStock,
                                    onValueChange = { 
                                        prodStock = it
                                        stockError = if (it.toIntOrNull() == null) "Must be integer" else null
                                    },
                                    label = "Stock Qty",
                                    tag = "prod_stock_field"
                                )
                                if (stockError != null) {
                                    Text(stockError!!, color = ErrorRed, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, top = 2.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 🧮 DYNAMIC PRICE SETUP CALCULATOR SUB-PANEL
                        PremiumCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, if (usePriceCalculator) GoldAmber else SurfaceStoneElevated, RoundedCornerShape(14.dp)),
                            borderWidth = 0
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(SurfaceStoneElevated)
                                    .padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { usePriceCalculator = !usePriceCalculator }
                                        .padding(bottom = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "Price Setup Tool",
                                        tint = if (usePriceCalculator) GoldAmber else TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Smart Pricing & Margin Tool",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = if (usePriceCalculator) TextGold else TextLight,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = usePriceCalculator,
                                        onCheckedChange = { usePriceCalculator = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = SurfaceStone,
                                            checkedTrackColor = GoldAmber
                                        ),
                                        modifier = Modifier.scale(0.8f)
                                    )
                                }

                                if (usePriceCalculator) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Calculate selling price automatically based on raw cost and desired margin.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        GoldTextField(
                                            value = costPriceInput,
                                            onValueChange = { costPriceInput = it },
                                            label = "Cost Price (Rs.)",
                                            modifier = Modifier.weight(1.1f),
                                            tag = "cost_price_calc"
                                        )
                                        GoldTextField(
                                            value = profitMarginInput,
                                            onValueChange = { profitMarginInput = it },
                                            label = "Margin %",
                                            modifier = Modifier.weight(0.9f),
                                            tag = "margin_pct_calc"
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Quick margins selector
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        listOf("20", "30", "40", "50", "75", "100").forEach { marginVal ->
                                            val isSelected = profitMarginInput == marginVal
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isSelected) GoldAmber else SurfaceStone)
                                                    .border(1.dp, if (isSelected) GoldAmber else SurfaceStoneElevated, RoundedCornerShape(8.dp))
                                                    .clickable { profitMarginInput = marginVal }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = "$marginVal%",
                                                    color = if (isSelected) DarkEspresso else TextMuted,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Margin breakdown
                                    val costNum = costPriceInput.toDoubleOrNull() ?: 0.0
                                    val marginNum = profitMarginInput.toDoubleOrNull() ?: 0.0
                                    val calculatedSelling = costNum * (1 + marginNum / 100.0)
                                    val calculatedProfit = calculatedSelling - costNum

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SurfaceStone, RoundedCornerShape(10.dp))
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Calculated Price", style = MaterialTheme.typography.bodySmall.copy(color = TextMuted))
                                            Text("Rs. ${String.format("%.2f", calculatedSelling)}", style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold))
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Expected Profit / Unit", style = MaterialTheme.typography.bodySmall.copy(color = TextMuted))
                                            Text(
                                                text = "Rs. ${String.format("%.2f", calculatedProfit)}",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    color = if (calculatedProfit >= 0) SuccessGreen else ErrorRed,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Category Dropdown
                        Text("Category Assignment", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            categories.forEach { cat ->
                                val selected = prodCatId == cat.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) GoldAmber else SurfaceStoneElevated)
                                        .clickable { prodCatId = cat.id }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(cat.name, color = if (selected) DarkEspresso else TextLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        GoldGradientButton(
                            text = if (editId == null) "SAVE NEW DRINK & PRICE" else "UPDATE DRINK & PRICE",
                            onClick = {
                                var hasError = false
                                if (prodName.isBlank()) {
                                    nameError = "Drink Name is required"
                                    hasError = true
                                }
                                val priceVal = prodPrice.toDoubleOrNull()
                                if (priceVal == null) {
                                    priceError = "Must be a valid price"
                                    hasError = true
                                }
                                val stockVal = prodStock.toIntOrNull()
                                if (stockVal == null) {
                                    stockError = "Must be a valid stock"
                                    hasError = true
                                }

                                if (hasError) return@GoldGradientButton

                                val catId = if (prodCatId.isEmpty()) (categories.firstOrNull()?.id ?: "") else prodCatId

                                if (editId == null) {
                                    viewModel.addProduct(prodName.trim(), prodDesc.trim(), priceVal!!, stockVal!!, catId, prodImageUrl)
                                } else {
                                    viewModel.editProduct(editId!!, prodName.trim(), prodDesc.trim(), priceVal!!, stockVal!!, catId, prodImageUrl)
                                }
                                showForm = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            tag = "prod_save_btn"
                        )
                    }
                }
            }
        }

        // List products
        items(products) { product ->
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceStoneElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (product.imageUrl.startsWith("http") || product.imageUrl.contains("/") || product.imageUrl.startsWith("content://")) {
                            Image(
                                painter = rememberAsyncImagePainter(product.imageUrl),
                                contentDescription = product.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val emoji = when {
                                product.name.contains("milk tea", ignoreCase = true) -> "🧋"
                                product.name.contains("green tea", ignoreCase = true) -> "🍵"
                                product.name.contains("black tea", ignoreCase = true) -> "☕"
                                product.name.contains("orange", ignoreCase = true) -> "🍊"
                                product.name.contains("strawberry", ignoreCase = true) -> "🍓"
                                product.name.contains("berry", ignoreCase = true) || product.name.contains("blue", ignoreCase = true) -> "🫐"
                                product.name.contains("coffee", ignoreCase = true) || product.name.contains("espresso", ignoreCase = true) -> "☕"
                                product.name.contains("mojito", ignoreCase = true) || product.name.contains("mint", ignoreCase = true) -> "🍹"
                                product.name.contains("tea", ignoreCase = true) -> "🍵"
                                else -> "🫖"
                            }
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                quickProduct = product
                                quickPrice = product.price.toString()
                                quickStock = product.stock.toString()
                                quickUseCalc = false
                                quickCostPrice = ""
                                quickMargin = "40"
                                showQuickEditDialog = true
                            }
                    ) {
                        Text(
                            text = product.name,
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Rs. ${String.format("%.2f", product.price)} • ",
                                color = GoldAmber,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "Stock: ${product.stock}",
                                color = if (product.stock > 5) TextMuted else ErrorRed,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Quick price settings
                        IconButton(
                            onClick = {
                                quickProduct = product
                                quickPrice = product.price.toString()
                                quickStock = product.stock.toString()
                                quickUseCalc = false
                                quickCostPrice = ""
                                quickMargin = "40"
                                showQuickEditDialog = true
                            },
                            modifier = Modifier.testTag("quick_price_setup_${product.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info, 
                                contentDescription = "Quick Price Setup", 
                                tint = TextGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                editId = product.id
                                prodName = product.name
                                prodDesc = product.description
                                prodPrice = product.price.toString()
                                prodStock = product.stock.toString()
                                prodCatId = product.categoryId
                                prodImageUrl = product.imageUrl
                                isUploadingImage = false
                                uploadStatusMessage = null
                                nameError = null
                                priceError = null
                                stockError = null
                                usePriceCalculator = false
                                showForm = true
                            },
                            modifier = Modifier.testTag("edit_prod_${product.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Recipe", tint = GoldAmber)
                        }
                        IconButton(
                            onClick = { viewModel.deleteProduct(product.id) },
                            modifier = Modifier.testTag("delete_prod_${product.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed)
                        }
                    }
                }
            }
        }
    }

    // Quick Price & Stock Dialog
    if (showQuickEditDialog && quickProduct != null) {
        val prod = quickProduct!!
        AlertDialog(
            onDismissRequest = { showQuickEditDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = GoldAmber, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Price & Stock Setup",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = prod.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = TextLight)
                    )
                    Text(
                        text = "Rapidly setup the market value and physical inventory levels.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    GoldTextField(
                        value = quickPrice,
                        onValueChange = { quickPrice = it },
                        label = "New Selling Price (Rs.)",
                        tag = "quick_price_field"
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    GoldTextField(
                        value = quickStock,
                        onValueChange = { quickStock = it },
                        label = "New Stock Qty",
                        tag = "quick_stock_field"
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { quickUseCalc = !quickUseCalc }
                            .background(SurfaceStoneElevated, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = if (quickUseCalc) GoldAmber else TextMuted, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Calculate via Margin Formula",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = if (quickUseCalc) TextGold else TextLight),
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = quickUseCalc,
                            onCheckedChange = { quickUseCalc = it },
                            colors = CheckboxDefaults.colors(checkedColor = GoldAmber)
                        )
                    }

                    if (quickUseCalc) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceStoneElevated, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GoldTextField(
                                    value = quickCostPrice,
                                    onValueChange = { quickCostPrice = it },
                                    label = "Cost (Rs.)",
                                    modifier = Modifier.weight(1f)
                                )
                                GoldTextField(
                                    value = quickMargin,
                                    onValueChange = { quickMargin = it },
                                    label = "Margin %",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val c = quickCostPrice.toDoubleOrNull() ?: 0.0
                            val m = quickMargin.toDoubleOrNull() ?: 0.0
                            val sp = c * (1 + m / 100.0)
                            Text(
                                text = "Expected Profit: Rs. ${String.format("%.2f", sp - c)}",
                                color = if (sp - c >= 0) SuccessGreen else ErrorRed,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val finalPrice = quickPrice.toDoubleOrNull()
                        val finalStock = quickStock.toIntOrNull()
                        if (finalPrice != null && finalStock != null) {
                            viewModel.editProduct(
                                id = prod.id,
                                name = prod.name,
                                description = prod.description,
                                price = finalPrice,
                                stock = finalStock,
                                categoryId = prod.categoryId,
                                imageUrl = prod.imageUrl
                            )
                            showQuickEditDialog = false
                        }
                    }
                ) {
                    Text("APPLY SETUP", color = TextGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickEditDialog = false }) {
                    Text("CANCEL", color = TextMuted)
                }
            },
            containerColor = SurfaceStone,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

// =========================================================
// SCREEN 4: ORDER MANAGEMENT SCREEN (ADMIN)
// =========================================================

@Composable
fun AdminOrdersScreen(
    viewModel: MainViewModel
) {
    val orders by viewModel.adminAllOrders.collectAsState()
    val virtualTimeOffset by viewModel.virtualTimeOffsetMillis.collectAsState()
    val currentVirtualTime = System.currentTimeMillis() + virtualTimeOffset

    val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(currentVirtualTime))
    val yesterdayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(currentVirtualTime - 24 * 60 * 60 * 1000L))

    val ordersGroupedByDay = orders.sortedByDescending { it.createdAt }.groupBy { order ->
        val dateKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))
        when (dateKey) {
            todayStr -> "Today's Active Sheet (${java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))})"
            yesterdayStr -> "Yesterday's Archived Sheet (${java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))})"
            else -> java.text.SimpleDateFormat("EEEE, MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Text(
                text = "Order Management",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Text(
                text = "Track, confirm, ship, or complete customer daily orders",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (orders.isEmpty()) {
            item {
                EmptyStateWidget(
                    title = "No Customer Orders",
                    description = "When customers buy drinks, they will appear in this management queue.",
                    icon = Icons.Default.List
                )
            }
        } else {
            ordersGroupedByDay.forEach { (dayLabel, dayOrders) ->
                item {
                    Text(
                        text = dayLabel,
                        color = GoldAmber,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }

                items(dayOrders) { order ->
                    var expandedStatus by remember { mutableStateOf(false) }

                    PremiumCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Order: #${order.id.take(8).uppercase()}",
                                        color = TextLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm").format(java.util.Date(order.createdAt)),
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                StatusChip(status = order.status)
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Deliver To: ${order.address}", color = TextLight, style = MaterialTheme.typography.bodySmall)
                            if (order.phone.isNotEmpty()) {
                                Text(text = "Contact Mobile: ${order.phone}", color = TextLight, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            Text(text = "Payment: ${order.paymentMethod}", color = TextMuted, style = MaterialTheme.typography.bodySmall)

                            Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)

                            order.items.forEach { item ->
                                Text(
                                    text = "${item.quantity}x ${item.productName} • Rs. ${String.format("%.2f", item.price)}",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total: Rs. ${String.format("%.2f", order.total)}",
                                    color = GoldAmber,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )

                                // Status modification buttons
                                Row {
                                    Button(
                                        onClick = { expandedStatus = !expandedStatus },
                                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceStoneElevated),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("update_status_${order.id}")
                                    ) {
                                        Text("Change Status", color = GoldAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            AnimatedVisibility(visible = expandedStatus) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Select New Status", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("Pending", "Confirmed", "Shipped", "Delivered", "Cancelled").forEach { status ->
                                        val isCurrent = order.status == status
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (isCurrent) GoldAmber else SurfaceStoneElevated)
                                                .clickable {
                                                    viewModel.updateOrderStatus(order.id, status)
                                                    expandedStatus = false
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = status,
                                                color = if (isCurrent) DarkEspresso else TextLight,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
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

// =========================================================
// SCREEN 5: USER MANAGEMENT SCREEN (ADMIN)
// =========================================================

@Composable
fun AdminUsersScreen(
    viewModel: MainViewModel
) {
    val users by viewModel.adminAllUsers.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Text(
                text = "User Base",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Text(
                text = "View user details and toggle account active status",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        items(users) { u ->
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(SurfaceStoneElevated, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = GoldAmber)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = u.name,
                            color = TextLight,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${u.email} • ${u.phone}",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (u.role == "admin") GoldAmber.copy(alpha = 0.2f) else TextMuted.copy(alpha = 0.1f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(u.role.uppercase(), color = if (u.role == "admin") GoldAmber else TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Account Active Switch
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (u.active) "ACTIVE" else "DEACTIVATED",
                            color = if (u.active) SuccessGreen else ErrorRed,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Switch(
                            checked = u.active,
                            onCheckedChange = { viewModel.toggleUserActive(u.id, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = GoldAmber,
                                checkedTrackColor = SurfaceStoneElevated,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = SurfaceStone
                            ),
                            modifier = Modifier.scale(0.8f).testTag("toggle_active_${u.id}")
                        )
                    }
                }
            }
        }
    }
}

data class DailySalesData(
    val dateStr: String,
    val revenue: Double,
    val orderCount: Int,
    val timestamp: Long
)

data class CategoryPerformance(
    val categoryId: String,
    val categoryName: String,
    val unitsSold: Int,
    val totalRevenue: Double
)

@Composable
fun DailySalesVolumeChart(
    salesData: List<DailySalesData>,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val maxRevenue = salesData.maxOfOrNull { it.revenue } ?: 0.0
    val maxRevenueSafe = if (maxRevenue == 0.0) 1.0 else maxRevenue

    PremiumCard(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SurfaceStoneElevated, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Daily Sales Volume",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif
                        )
                    )
                    Text(
                        text = "Recharts Real-time Sales Monitor",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(GoldAmber)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Revenue (Rs.)",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                contentAlignment = Alignment.Center
            ) {
                if (selectedIndex != null && selectedIndex!! < salesData.size) {
                    val data = salesData[selectedIndex!!]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceStoneElevated)
                            .border(1.dp, GoldAmber.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = data.dateStr,
                                color = GoldAmber,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "${data.orderCount} active orders",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "Rs. ${String.format("%.2f", data.revenue)}",
                            color = TextLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    Text(
                        text = "Tap any bar to inspect daily sales details",
                        color = TextMuted,
                        fontSize = 11.sp,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(4) {
                        Divider(
                            color = SurfaceStoneElevated.copy(alpha = 0.4f),
                            thickness = 0.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    salesData.forEachIndexed { index, data ->
                        val barHeightFactor = (data.revenue / maxRevenueSafe).toFloat()
                        val isSelected = selectedIndex == index

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    selectedIndex = if (isSelected) null else index
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight(0.85f)
                                    .width(28.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(SurfaceStoneElevated.copy(alpha = 0.3f))
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(barHeightFactor.coerceAtLeast(0.02f))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    if (isSelected) GoldAmber else GoldAmber.copy(alpha = 0.9f),
                                                    if (isSelected) GoldAmber.copy(alpha = 0.5f) else GoldAmber.copy(alpha = 0.3f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = if (isSelected) 1.dp else 0.dp,
                                            color = if (isSelected) Color.White else Color.Transparent,
                                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = data.dateStr,
                                color = if (isSelected) GoldAmber else TextMuted,
                                fontSize = 9.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopCategoriesChart(
    categoryPerformance: List<CategoryPerformance>,
    totalUnitsSold: Int,
    modifier: Modifier = Modifier
) {
    PremiumCard(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SurfaceStoneElevated, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Category Performance Share",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Text(
                text = "Distribution of beverage quantities sold",
                color = TextMuted,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (totalUnitsSold == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No beverage sales recorded yet to distribute.",
                        color = TextMuted,
                        fontSize = 12.sp,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                val maxUnits = categoryPerformance.maxOfOrNull { it.unitsSold } ?: 1
                val maxUnitsSafe = if (maxUnits == 0) 1 else maxUnits

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    categoryPerformance.take(4).forEachIndexed { index, perf ->
                        val percentageOfTotal = (perf.unitsSold.toFloat() / totalUnitsSold.toFloat() * 100).toInt()
                        val barWidthFactor = perf.unitsSold.toFloat() / maxUnitsSafe.toFloat()
                        
                        val barColor = when (index) {
                            0 -> GoldAmber
                            1 -> InfoBlue
                            2 -> SuccessGreen
                            else -> PendingOrange
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = perf.categoryName,
                                        color = TextLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${perf.unitsSold} units sold",
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "Rs. ${String.format("%.2f", perf.totalRevenue)}",
                                        color = GoldAmber,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(SurfaceStoneElevated)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(barWidthFactor)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(barColor, barColor.copy(alpha = 0.5f))
                                                )
                                            )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "$percentageOfTotal%",
                                    color = TextLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(32.dp),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
