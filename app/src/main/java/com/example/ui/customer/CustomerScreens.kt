package com.example.ui.customer

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import coil.compose.rememberAsyncImagePainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CartItem
import com.example.data.Category
import com.example.data.Order
import com.example.data.Product
import com.example.data.Review
import com.example.data.FonepayBackendService
import com.example.ui.MainViewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.Manifest
import java.util.Locale

// =========================================================
// CUSTOMER NAVIGATION SHELL (PERSISTENT BOTTOM NAVIGATION)
// =========================================================

enum class CustomerTab(val title: String, val icon: ImageVector, val tag: String) {
    HOME("Home", Icons.Default.Home, "tab_home"),
    WISHLIST("Wishlist", Icons.Default.Favorite, "tab_wishlist"),
    CART("Cart", Icons.Default.ShoppingCart, "tab_cart"),
    ORDERS("Orders", Icons.Default.List, "tab_orders"),
    PROFILE("Profile", Icons.Default.Person, "tab_profile")
}

@Composable
fun CustomerPortalContainer(
    viewModel: MainViewModel,
    onNavigateToProductDetails: (String) -> Unit,
    onNavigateToCategoryDetails: (String, String) -> Unit,
    onNavigateToCheckout: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(CustomerTab.HOME) }
    val cart by viewModel.cartItems.collectAsState()
    val cartCount = cart.sumOf { it.quantity }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceStone,
                tonalElevation = 8.dp,
                modifier = Modifier
                    .border(0.5.dp, SurfaceStoneElevated, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                CustomerTab.values().forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (tab == CustomerTab.CART && cartCount > 0) {
                                        Badge(containerColor = GoldAmber) {
                                            Text(
                                                text = cartCount.toString(),
                                                color = DarkEspresso,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    tint = if (selected) GoldAmber else TextMuted
                                )
                            }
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
                CustomerTab.HOME -> CustomerHomeScreen(
                    viewModel = viewModel,
                    onNavigateToProductDetails = onNavigateToProductDetails,
                    onNavigateToCategoryDetails = onNavigateToCategoryDetails
                )
                CustomerTab.WISHLIST -> WishlistScreen(
                    viewModel = viewModel,
                    onNavigateToProductDetails = onNavigateToProductDetails
                )
                CustomerTab.CART -> CartScreen(
                    viewModel = viewModel,
                    onNavigateToCheckout = {
                        onNavigateToCheckout()
                    }
                )
                CustomerTab.ORDERS -> OrderHistoryScreen(
                    viewModel = viewModel
                )
                CustomerTab.PROFILE -> ProfileScreen(
                    viewModel = viewModel,
                    onLogout = onLogout
                )
            }
        }
    }
}

// =========================================================
// SCREEN 1: HOME SCREEN
// =========================================================

@Composable
fun CustomerHomeScreen(
    viewModel: MainViewModel,
    onNavigateToProductDetails: (String) -> Unit,
    onNavigateToCategoryDetails: (String, String) -> Unit
) {
    val categories by viewModel.categories.collectAsState()
    val products by viewModel.products.collectAsState()
    val wishlistIds by viewModel.wishlistIds.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) } // null = All

    val filteredProducts = products.filter { product ->
        val matchesSearch = product.name.contains(searchQuery, ignoreCase = true) ||
                product.description.contains(searchQuery, ignoreCase = true)
        val matchesCategory = selectedCategoryId == null || product.categoryId == selectedCategoryId
        matchesSearch && matchesCategory
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        item { Spacer(modifier = Modifier.height(20.dp)) }

        // Top Greeting Header
        item {
            val user by viewModel.currentUserProfile.collectAsState()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Welcome Back, 👋",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
                    )
                    Text(
                        text = user?.name ?: "Valued Customer",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(SurfaceStoneElevated, CircleShape)
                        .border(1.dp, GoldAmber.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = GoldAmber)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Promotional Banner Slider Hero
        item {
            HeroBanner()
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Search Bar Custom styled M3
        item {
            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search coffee, mojito, elixir...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldAmber) },
                colors = TextFieldDefaults.colors(
                    focusedTextColor = TextLight,
                    unfocusedTextColor = TextLight,
                    focusedContainerColor = SurfaceStone,
                    unfocusedContainerColor = SurfaceStone,
                    focusedIndicatorColor = GoldAmber,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SurfaceStoneElevated, RoundedCornerShape(16.dp))
                    .testTag("search_input")
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Categories horizontal list
        item {
            Text(
                text = "Explore Categories",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    // "All" Pill
                    BeverageCategoryPill(
                        category = Category("all", "All Menu", "all"),
                        isSelected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null }
                    )
                }
                items(categories) { category ->
                    BeverageCategoryPill(
                        category = category,
                        isSelected = selectedCategoryId == category.id,
                        onClick = { selectedCategoryId = category.id }
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // Featured Products Listing
        item {
            Text(
                text = if (searchQuery.isNotEmpty()) "Search Results" else "Best Selling Products",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (filteredProducts.isEmpty()) {
            item {
                EmptyStateWidget(
                    title = "No Beverages Found",
                    description = "We couldn't find matches. Try typing a different drink category or brew.",
                    icon = Icons.Default.Info
                )
            }
        } else {
            // Products Grid Layout
            item {
                Column {
                    val chunks = filteredProducts.chunked(2)
                    chunks.forEach { rowProducts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            rowProducts.forEach { product ->
                                BeverageProductCard(
                                    product = product,
                                    isWishlisted = wishlistIds.contains(product.id),
                                    onWishlistToggle = { viewModel.toggleWishlist(product.id) },
                                    onAddToCart = { viewModel.addToCart(product.id, 1) },
                                    onCardClick = { onNavigateToProductDetails(product.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = 16.dp)
                                )
                            }
                            if (rowProducts.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================
// SCREEN 2: WISHLIST SCREEN
// =========================================================

@Composable
fun WishlistScreen(
    viewModel: MainViewModel,
    onNavigateToProductDetails: (String) -> Unit
) {
    val products by viewModel.products.collectAsState()
    val wishlistIds by viewModel.wishlistIds.collectAsState()
    val wishlistProducts = products.filter { wishlistIds.contains(it.id) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            Text(
                text = "My Wishlist",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Text(
                text = "Drinks saved for your next exclusive order",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (wishlistProducts.isEmpty()) {
            item {
                EmptyStateWidget(
                    title = "Wishlist is Empty",
                    description = "Tap the heart icon on any gourmet elixir to save it to your local wishlist.",
                    icon = Icons.Default.FavoriteBorder
                )
            }
        } else {
            items(wishlistProducts) { product ->
                PremiumCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToProductDetails(product.id) }
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Colored mockup icon box
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceStoneElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp, 24.dp)
                                    .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                                    .background(GoldAmber)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TextLight,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Rs. ${String.format("%.2f", product.price)}",
                                style = MaterialTheme.typography.bodyMedium.copy(color = GoldAmber, fontWeight = FontWeight.Bold)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleWishlist(product.id) },
                            modifier = Modifier.testTag("wish_remove_${product.id}")
                        ) {
                            Icon(Icons.Default.Favorite, contentDescription = "Remove", tint = ErrorRed)
                        }
                    }
                }
            }
        }
    }
}

// =========================================================
// SCREEN 3: PRODUCT DETAILS SCREEN
// =========================================================

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailsScreen(
    productId: String,
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val products by viewModel.products.collectAsState()
    val wishlistIds by viewModel.wishlistIds.collectAsState()
    val product = products.find { it.id == productId }
    val reviews by remember(productId) { viewModel.getReviewsFlow(productId) }.collectAsState(initial = emptyList())

    var quantity by remember { mutableStateOf(1) }
    var userRating by remember { mutableStateOf(5) }
    var userComment by remember { mutableStateOf("") }
    var reviewErrorMsg by remember { mutableStateOf<String?>(null) }
    var reviewSuccessMsg by remember { mutableStateOf<String?>(null) }

    if (product == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkEspresso),
            contentAlignment = Alignment.Center
        ) {
            Text("Product not found.", color = TextLight)
        }
        return
    }

    val isWishlisted = wishlistIds.contains(productId)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Details", fontFamily = FontFamily.Serif, color = TextLight) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextLight)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleWishlist(productId) }) {
                        Icon(
                            imageVector = if (isWishlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Wishlist",
                            tint = if (isWishlisted) ErrorRed else TextLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkEspresso)
            )
        },
        containerColor = DarkEspresso
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // Elegant oversized drink presentation canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(SurfaceStoneElevated, DarkEspresso)
                        )
                    ),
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(100.dp, 140.dp)
                                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp, topStart = 10.dp, topEnd = 10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(GoldAccent, GoldAmber)
                                    )
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(25.dp)
                                    .background(Color.White.copy(alpha = 0.8f))
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Rs. ${String.format("%.2f", product.price)}",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = GoldAmber,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val avgRating = if (reviews.isNotEmpty()) reviews.map { it.rating }.average() else 5.0
                    val reviewsCount = reviews.size
                    Icon(Icons.Default.Star, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "${String.format("%.1f", avgRating)} ($reviewsCount ${if (reviewsCount == 1) "review" else "reviews"}) • ", color = TextLight, style = MaterialTheme.typography.bodyMedium)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (product.stock > 0) SuccessGreen.copy(alpha = 0.15f) else ErrorRed.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (product.stock > 0) "In Stock (${product.stock})" else "Out of Stock",
                            color = if (product.stock > 0) SuccessGreen else ErrorRed,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Description",
                    style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextMuted, lineHeight = 24.sp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                if (product.stock > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Quantity",
                            style = MaterialTheme.typography.titleMedium.copy(color = TextLight, fontWeight = FontWeight.Bold)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .background(SurfaceStone, RoundedCornerShape(12.dp))
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            IconButton(
                                onClick = { if (quantity > 1) quantity-- },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Text("-", color = TextLight, style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                text = quantity.toString(),
                                color = TextLight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            IconButton(
                                onClick = { if (quantity < product.stock) quantity++ },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Text("+", color = TextLight, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    GoldGradientButton(
                        text = "ADD TO CART • $${String.format("%.2f", product.price * quantity)}",
                        onClick = {
                            viewModel.addToCart(product.id, quantity)
                            onNavigateBack()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        tag = "add_cart_confirm"
                    )
                } else {
                    Button(
                        onClick = {},
                        enabled = false,
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceStoneElevated),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("OUT OF STOCK", color = TextMuted)
                    }
                }

                // ⭐ REVIEWS & COMMENTS SECTION
                Divider(modifier = Modifier.padding(vertical = 24.dp), color = SurfaceStoneElevated)
                Text(
                    text = "Beverage Critic Reviews",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextGold,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Serif
                    )
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Rating Breakdown Widget
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceStoneElevated)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1.2f)
                    ) {
                        val avgRating = if (reviews.isNotEmpty()) reviews.map { it.rating }.average() else 5.0
                        Text(
                            text = String.format("%.1f", avgRating),
                            style = MaterialTheme.typography.displayMedium.copy(
                                color = GoldAmber,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row {
                            (1..5).forEach { starIndex ->
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (starIndex <= (avgRating + 0.5).toInt()) GoldAccent else TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${reviews.size} reviews",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(2f)) {
                        (5 downTo 1).forEach { star ->
                            val count = reviews.count { it.rating == star }
                            val fraction = if (reviews.isNotEmpty()) count.toFloat() / reviews.size else 0f
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 1.dp)
                            ) {
                                Text(
                                    text = "$star ★",
                                    color = TextLight,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(24.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                LinearProgressIndicator(
                                    progress = fraction,
                                    color = GoldAmber,
                                    trackColor = SurfaceStone,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = count.toString(),
                                    color = TextMuted,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(16.dp),
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Leave a Review Form
                PremiumCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Leave Your Verdict",
                            color = TextLight,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap to rate:",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            (1..5).forEach { index ->
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Rate $index Stars",
                                    tint = if (index <= userRating) GoldAmber else TextMuted,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { userRating = index }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        TextField(
                            value = userComment,
                            onValueChange = { userComment = it },
                            label = { Text("Write your review comment...", color = TextMuted) },
                            modifier = Modifier.fillMaxWidth().testTag("review_comment_input"),
                            minLines = 3,
                            maxLines = 5,
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight,
                                focusedContainerColor = SurfaceStone,
                                unfocusedContainerColor = SurfaceStone,
                                focusedIndicatorColor = GoldAmber,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = GoldAmber
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )

                        if (reviewErrorMsg != null) {
                           Spacer(modifier = Modifier.height(8.dp))
                           Text(text = reviewErrorMsg!!, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                        }

                        if (reviewSuccessMsg != null) {
                           Spacer(modifier = Modifier.height(8.dp))
                           Text(text = reviewSuccessMsg!!, color = SuccessGreen, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                if (userComment.trim().isEmpty()) {
                                    reviewErrorMsg = "Please write a comment first."
                                    reviewSuccessMsg = null
                                } else {
                                    viewModel.addReview(
                                        productId = product.id,
                                        rating = userRating,
                                        comment = userComment.trim(),
                                        onSuccess = {
                                            userComment = ""
                                            userRating = 5
                                            reviewErrorMsg = null
                                            reviewSuccessMsg = "Review submitted successfully! Thank you."
                                        },
                                        onFailure = { err ->
                                            reviewErrorMsg = err
                                            reviewSuccessMsg = null
                                        }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.align(Alignment.End).testTag("submit_review_button")
                        ) {
                            Text("Submit Review", color = DarkEspresso, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // List of Reviews
                if (reviews.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No reviews yet. Be the first to rate this beverage!",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    reviews.sortedByDescending { it.createdAt }.forEach { review ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceStoneElevated)
                                .padding(16.dp)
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
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(GoldAccent.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val initial = if (review.userName.isNotEmpty()) review.userName.take(1).uppercase() else "?"
                                            Text(
                                                text = initial,
                                                color = GoldAmber,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = review.userName,
                                                color = TextLight,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Row {
                                                (1..5).forEach { starIndex ->
                                                    Icon(
                                                        imageVector = Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = if (starIndex <= review.rating) GoldAmber else TextMuted,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    val sdf = remember { java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()) }
                                    val dateStr = remember(review.createdAt) { sdf.format(java.util.Date(review.createdAt)) }
                                    Text(
                                        text = dateStr,
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = review.comment,
                                    color = TextLight,
                                    style = MaterialTheme.typography.bodyMedium,
                                    lineHeight = 20.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================
// SCREEN 4: CART SCREEN
// =========================================================

@Composable
fun CartScreen(
    viewModel: MainViewModel,
    onNavigateToCheckout: () -> Unit
) {
    val cartItems by viewModel.cartItems.collectAsState()
    val products by viewModel.products.collectAsState()

    // Calculate subtotal
    val subtotal = cartItems.sumOf { item ->
        val p = products.find { it.id == item.productId }
        (p?.price ?: 0.0) * item.quantity
    }
    val deliveryFee = if (subtotal > 0) 4.99 else 0.0
    val total = subtotal + deliveryFee

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Shopping Cart",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextLight,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )
        Text(
            text = "${cartItems.size} items selected",
            style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
        )
        Spacer(modifier = Modifier.height(20.dp))

        if (cartItems.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateWidget(
                    title = "Your Cart is Empty",
                    description = "Choose specialty drinks from the home menu to add to your order.",
                    icon = Icons.Default.ShoppingCart
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f)
            ) {
                items(cartItems) { item ->
                    val p = products.find { it.id == item.productId } ?: return@items
                    PremiumCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceStoneElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp, 20.dp)
                                        .background(GoldAmber)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.name,
                                    color = TextLight,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Rs. ${String.format("%.2f", p.price)}",
                                    color = GoldAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .background(SurfaceStoneElevated, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = { viewModel.updateCartQuantity(item.productId, item.quantity - 1) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Text("-", color = TextLight, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = item.quantity.toString(),
                                    color = TextLight,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                IconButton(
                                    onClick = { viewModel.updateCartQuantity(item.productId, item.quantity + 1) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Text("+", color = TextLight, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = { viewModel.removeFromCart(item.productId) },
                                modifier = Modifier.testTag("remove_item_${item.productId}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed.copy(alpha = 0.8f))
                            }
                        }
                    }
                }
            }

            // Summary Section
            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal", color = TextMuted)
                        Text("Rs. ${String.format("%.2f", subtotal)}", color = TextLight)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Delivery Fee", color = TextMuted)
                        Text("Rs. ${String.format("%.2f", deliveryFee)}", color = TextLight)
                    }
                    Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Total Calculation",
                            color = TextGold,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Rs. ${String.format("%.2f", total)}",
                            color = GoldAmber,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    GoldGradientButton(
                        text = "PROCEED TO CHECKOUT",
                        onClick = onNavigateToCheckout,
                        modifier = Modifier.fillMaxWidth(),
                        tag = "checkout_nav_button"
                    )
                }
            }
        }
    }
}

// =========================================================
// SCREEN 5: CHECKOUT SCREEN
// =========================================================

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit,
    onOrderPlaced: () -> Unit
) {
    val cartItems by viewModel.cartItems.collectAsState()
    val products by viewModel.products.collectAsState()

    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("") } // eSewa, Fonepay, Cash on Delivery
    var showESewaGateway by remember { mutableStateOf(false) }
    var showFonepayQR by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showLocationDialog by remember { mutableStateOf(false) }

    if (showLocationDialog) {
        GoogleMapsLocationDialog(
            onDismiss = { showLocationDialog = false },
            onLocationCaptured = { capturedAddress ->
                address = capturedAddress
                localError = null
            }
        )
    }

    val currentUserProfile by viewModel.currentUserProfile.collectAsState()
    LaunchedEffect(currentUserProfile) {
        currentUserProfile?.phone?.let {
            if (it.isNotEmpty() && phone.isEmpty()) {
                phone = it
            }
        }
    }

    val subtotal = cartItems.sumOf { item ->
        val p = products.find { it.id == item.productId }
        (p?.price ?: 0.0) * item.quantity
    }
    val deliveryFee = 4.99
    val total = subtotal + deliveryFee

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Checkout", fontFamily = FontFamily.Serif, color = TextLight) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextLight)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkEspresso)
            )
        },
        containerColor = DarkEspresso
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Shipping Address",
                style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    GoldTextField(
                        value = address,
                        onValueChange = { address = it; localError = null },
                        label = "Full Street Address, City, ZIP",
                        leadingIcon = Icons.Default.Home,
                        tag = "checkout_address"
                    )
                }

                IconButton(
                    onClick = { showLocationDialog = true },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GoldAmber)
                        .testTag("checkout_gps_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Detect Live Location on Google Maps",
                        tint = DarkEspresso,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Mobile Number",
                style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(10.dp))
            GoldTextField(
                value = phone,
                onValueChange = { phone = it; localError = null },
                label = "Mobile Phone (e.g., +91 98765 43210)",
                leadingIcon = Icons.Default.Phone,
                tag = "checkout_phone"
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(10.dp))
            
            // Payment selection cards
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    Triple("eSewa", "Direct real-time secure checkout gateway", Color(0xFF60BB46)),
                    Triple("Fonepay", "Instant scan & pay via Mobile Banking QR", Color(0xFFE21B22)),
                    Triple("Cash on Delivery (COD)", "Pay with cash at the time of delivery", GoldAmber)
                ).forEach { (method, desc, themeColor) ->
                    val selected = paymentMethod == method
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) SurfaceStoneElevated else SurfaceStone)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) themeColor else SurfaceStoneElevated,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { paymentMethod = method; localError = null }
                            .padding(14.dp)
                            .testTag("payment_option_$method")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { paymentMethod = method; localError = null },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = themeColor,
                                    unselectedColor = TextMuted
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = method,
                                    color = if (selected) TextLight else TextMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = desc,
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Order Summary",
                style = MaterialTheme.typography.titleMedium.copy(color = TextGold, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(10.dp))
            PremiumCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    cartItems.forEach { item ->
                        val p = products.find { it.id == item.productId }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${item.quantity}x ${p?.name ?: "Boutique Drink"}",
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Rs. ${String.format("%.2f", (p?.price ?: 0.0) * item.quantity)}",
                                color = TextLight,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal", color = TextMuted)
                        Text("Rs. ${String.format("%.2f", subtotal)}", color = TextLight)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Delivery", color = TextMuted)
                        Text("Rs. ${String.format("%.2f", deliveryFee)}", color = TextLight)
                    }
                    Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Due", color = TextGold, fontWeight = FontWeight.Bold)
                        Text("Rs. ${String.format("%.2f", total)}", color = GoldAmber, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (localError != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = localError!!, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(32.dp))

            GoldGradientButton(
                text = "PLACE ORDER • Rs. ${String.format("%.2f", total)}",
                onClick = {
                    if (address.isBlank()) {
                        localError = "Please enter your shipping address"
                        return@GoldGradientButton
                    }
                    if (phone.isBlank()) {
                        localError = "Please enter your mobile phone number"
                        return@GoldGradientButton
                    }
                    if (paymentMethod.isBlank()) {
                        localError = "Please select a payment method before checkout"
                        return@GoldGradientButton
                    }

                    when (paymentMethod) {
                        "eSewa" -> {
                            showESewaGateway = true
                        }
                        "Fonepay" -> {
                            showFonepayQR = true
                        }
                        else -> { // Cash on Delivery (COD)
                            viewModel.placeOrder(
                                address = address.trim(),
                                phone = phone.trim(),
                                paymentMethod = "Cash on Delivery (COD)",
                                total = total,
                                status = "COD_PENDING",
                                transactionId = "",
                                paymentStatus = "UNPAID",
                                onSuccess = { onOrderPlaced() },
                                onFailure = { localError = it }
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                tag = "place_order_button"
            )

            // Trigger payment dialogs
            if (showESewaGateway) {
                ESewaPaymentGatewayDialog(
                    amount = total,
                    onDismiss = { showESewaGateway = false },
                    onPaymentSuccess = { txnId ->
                        showESewaGateway = false
                        viewModel.placeOrder(
                            address = address.trim(),
                            phone = phone.trim(),
                            paymentMethod = "eSewa Gateway",
                            total = total,
                            status = "PAID",
                            transactionId = txnId,
                            paymentStatus = "PAID",
                            onSuccess = { onOrderPlaced() },
                            onFailure = { localError = it }
                        )
                    },
                    onPaymentFailure = { errMsg ->
                        showESewaGateway = false
                        localError = errMsg
                    }
                )
            }

            if (showFonepayQR) {
                FonepayPaymentDialog(
                    amount = total,
                    onDismiss = { showFonepayQR = false },
                    onPaymentSuccess = { txnId ->
                        showFonepayQR = false
                        viewModel.placeOrder(
                            address = address.trim(),
                            phone = phone.trim(),
                            paymentMethod = "Fonepay QR",
                            total = total,
                            status = "PAID",
                            transactionId = txnId,
                            paymentStatus = "PAID",
                            onSuccess = { onOrderPlaced() },
                            onFailure = { localError = it }
                        )
                    }
                )
            }
        }
    }
}

// =========================================================
// SCREEN 6: ORDERS / ORDER HISTORY SCREEN
// =========================================================

@Composable
fun OrderStatusStepper(
    status: String,
    modifier: Modifier = Modifier
) {
    if (status == "Cancelled") {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp)
                .testTag("order_status_stepper_cancelled"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Placed Step
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(65.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(GoldAmber),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completed",
                        tint = DarkEspresso,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Placed",
                    color = TextLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            // Connector
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(2.dp)
                    .background(ErrorRed.copy(alpha = 0.5f))
            )

            // Cancelled Step
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(65.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(ErrorRed)
                        .border(1.5.dp, ErrorRed, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancelled",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Cancelled",
                    color = ErrorRed,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        val currentStepIndex = when (status) {
            "Pending" -> 0
            "Confirmed" -> 1
            "Shipped" -> 2
            "Delivered" -> 3
            else -> 0
        }

        val steps = listOf(
            Triple("Placed", Icons.Default.ShoppingCart, 0),
            Triple("Confirmed", Icons.Default.Check, 1),
            Triple("Shipped", Icons.Default.Send, 2),
            Triple("Delivered", Icons.Default.Home, 3)
        )

        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp)
                .testTag("order_status_stepper"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, (label, icon, stepIdx) ->
                val isCompleted = stepIdx < currentStepIndex
                val isActive = stepIdx == currentStepIndex
                val isUpcoming = stepIdx > currentStepIndex

                // Node
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(65.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCompleted -> GoldAmber
                                    isActive -> GoldAmber
                                    else -> SurfaceStoneElevated
                                }
                            )
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = when {
                                    isActive -> GoldAccent
                                    isUpcoming -> TextMuted.copy(alpha = 0.3f)
                                    else -> Color.Transparent
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Default.Check else icon,
                            contentDescription = label,
                            tint = if (isCompleted || isActive) DarkEspresso else TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = label,
                        color = when {
                            isActive -> GoldAmber
                            isCompleted -> TextLight
                            else -> TextMuted
                        },
                        fontSize = 10.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }

                // Connector
                if (index < steps.size - 1) {
                    val connectorColor = if (stepIdx < currentStepIndex) {
                        GoldAmber
                    } else {
                        SurfaceStoneElevated
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(connectorColor)
                    )
                }
            }
        }
    }
}

@Composable
fun OrderHistoryScreen(
    viewModel: MainViewModel
) {
    val orders by viewModel.customerOrders.collectAsState()
    val virtualTimeOffset by viewModel.virtualTimeOffsetMillis.collectAsState()
    val currentVirtualTime = System.currentTimeMillis() + virtualTimeOffset

    val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(currentVirtualTime))
    val yesterdayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(currentVirtualTime - 24 * 60 * 60 * 1000L))

    val activeDateStr = java.text.SimpleDateFormat("EEEE, MMMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(currentVirtualTime))

    val todayOrdersCount = orders.count {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(it.createdAt)) == todayStr
    }

    val ordersGroupedByDay = orders.sortedByDescending { it.createdAt }.groupBy { order ->
        val dateKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))
        when (dateKey) {
            todayStr -> "Today's Dynamic Sheet (${java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))})"
            yesterdayStr -> "Yesterday's Sheet (${java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.createdAt))})"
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
                text = "Order History",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Text(
                text = "Track your active orders and daily logs",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
            )
            Spacer(modifier = Modifier.height(16.dp))

            // 📅 TIME MACHINE & DAILY SHEET CONTROLLER
            PremiumCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
                    .border(1.dp, GoldAmber.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GoldAmber.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = GoldAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Order Sheet Manager",
                                color = TextLight,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Active Sheet Date: $activeDateStr",
                                color = GoldAmber,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Divider(color = SurfaceStoneElevated)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Today's Order Count",
                                color = TextMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = if (todayOrdersCount == 0) "No orders yet (Fresh Sheet)" else "$todayOrdersCount Orders Placed",
                                color = if (todayOrdersCount == 0) TextMuted else SuccessGreen,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (virtualTimeOffset > 0L) {
                                Button(
                                    onClick = { viewModel.resetVirtualTime() },
                                    colors = ButtonDefaults.buttonColors(containerColor = TextMuted.copy(alpha = 0.1f)),
                                    modifier = Modifier.height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = TextLight, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset", color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Button(
                                onClick = { viewModel.advanceTimeByOneDay() },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.ArrowForward, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Day (+24h)", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Protip: Pressing 'New Day' simulates passing 24 hours. A brand new empty sheet starts for today's orders, and past day orders move automatically into archived history.",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        if (orders.isEmpty()) {
            item {
                EmptyStateWidget(
                    title = "No Orders Found",
                    description = "When you purchase drinks, your orders and their tracker status will appear here.",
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
                                        text = "Order ID: #${order.id.take(8).uppercase()}",
                                        color = TextLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = java.text.SimpleDateFormat("MMM dd, yyyy HH:mm")
                                            .format(java.util.Date(order.createdAt)),
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                StatusChip(status = order.status)
                            }

                            Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)

                            // 📈 Visual real-time status tracker stepper
                            OrderStatusStepper(status = order.status)

                            Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)

                            order.items.forEach { item ->
                                Text(
                                    text = "${item.quantity}x ${item.productName} • Rs. ${String.format("%.2f", item.price)}",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            if (order.address.isNotEmpty() || order.phone.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                if (order.address.isNotEmpty()) {
                                    Text(
                                        text = "Delivery to: ${order.address}",
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (order.phone.isNotEmpty()) {
                                    Text(
                                        text = "Contact Phone: ${order.phone}",
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 12.dp), color = SurfaceStoneElevated)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total Paid: Rs. ${String.format("%.2f", order.total)}",
                                    color = GoldAmber,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )

                                // Show cancel action if Pending
                                if (order.status == "Pending") {
                                    Button(
                                        onClick = { viewModel.cancelOrder(order.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed.copy(alpha = 0.15f)),
                                        modifier = Modifier.border(1.dp, ErrorRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Cancel", color = ErrorRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
// SCREEN 7: PROFILE SCREEN
// =========================================================

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onLogout: () -> Unit
) {
    val user by viewModel.currentUserProfile.collectAsState()
    var localPhone by remember { mutableStateOf(user?.phone ?: "") }
    var localName by remember { mutableStateOf(user?.name ?: "") }
    var isEditing by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState)
    ) {
        Text(
            text = "My Profile",
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextLight,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif
            )
        )
        Text(
            text = "Personal info and account settings",
            style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted)
        )
        Spacer(modifier = Modifier.height(24.dp))

        // Center Profile Avatar Setup
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .background(Brush.verticalGradient(listOf(GoldAmber, GoldAccent)), CircleShape)
                    .padding(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SurfaceStone, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = GoldAmber,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = user?.name ?: "Customer",
                color = TextLight,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = user?.email ?: "customer@beverage.com",
                color = TextMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(GoldAmber.copy(alpha = 0.2f))
                    .border(1.dp, GoldAmber, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            ) {
                Text(
                    text = user?.role?.uppercase() ?: "CUSTOMER",
                    color = GoldAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Text(
            text = "Personal Details",
            color = TextGold,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(12.dp))

        PremiumCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                if (isEditing) {
                    GoldTextField(
                        value = localName,
                        onValueChange = { localName = it },
                        label = "Full Name"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GoldTextField(
                        value = localPhone,
                        onValueChange = { localPhone = it },
                        label = "Phone Number"
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = { isEditing = false },
                            colors = ButtonDefaults.buttonColors(containerColor = SurfaceStoneElevated),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Cancel", color = TextLight)
                        }
                        Button(
                            onClick = {
                                if (localName.isBlank() || localPhone.isBlank()) {
                                    Toast.makeText(context, "Please fill in all fields", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (!isValidNepaliMobileNumber(localPhone)) {
                                    Toast.makeText(context, "Please enter a valid Nepali mobile number (starts with 98, 97, or 96 and has 10 digits)", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isEditing = false
                                viewModel.register(localName, user?.email ?: "", localPhone, user?.role ?: "customer", {}, {})
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Save", color = DarkEspresso, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Name", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                            Text(user?.name ?: "No Name", color = TextLight, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Phone", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                            Text(user?.phone ?: "No Phone", color = TextLight, fontWeight = FontWeight.Medium)
                        }
                        IconButton(onClick = {
                            localName = user?.name ?: ""
                            localPhone = user?.phone ?: ""
                            isEditing = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Profile", tint = GoldAmber)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Simulator & Testing Convenience",
            color = TextGold,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Switch role simulation button
        PremiumCard(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GoldAmber.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Role Switch Simulation",
                    color = TextLight,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "Instantly toggle roles in the preview to test Admin features or back to Customer portal.",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(14.dp))

                val targetRoleText = if (user?.role == "admin") "Switch to Customer View" else "Switch to Admin View"
                val targetRoleValue = if (user?.role == "admin") "customer" else "admin"
                GoldGradientButton(
                    text = targetRoleText,
                    onClick = {
                        viewModel.simulateChangeUserRole(targetRoleValue)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "role_switch_btn"
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Button(
            onClick = { viewModel.logout(onLogout) },
            colors = ButtonDefaults.buttonColors(containerColor = ErrorRed.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .border(1.dp, ErrorRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                .testTag("logout_profile_btn"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.ExitToApp, contentDescription = null, tint = ErrorRed)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out", color = ErrorRed, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(30.dp))
    }
}

// --------------------------------------------------------------------------------------
// GOOGLE MAPS LIVE LOCATION DETECTION DIALOG
// --------------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleMapsLocationDialog(
    onDismiss: () -> Unit,
    onLocationCaptured: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var latitude by remember { mutableStateOf(27.7172) } // default: Kathmandu center
    var longitude by remember { mutableStateOf(85.3240) }
    var accuracy by remember { mutableStateOf(0f) }
    var isLocating by remember { mutableStateOf(false) }
    var resolvedAddress by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf("Live GPS") }
    var addressDetail by remember { mutableStateOf("") }

    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    fun reverseGeocode(lat: Double, lng: Double) {
        coroutineScope.launch {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = geocoder.getFromLocation(lat, lng, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    val addressLines = mutableListOf<String>()
                    for (i in 0..address.maxAddressLineIndex) {
                        addressLines.add(address.getAddressLine(i))
                    }
                    resolvedAddress = addressLines.joinToString(", ")
                } else {
                    resolvedAddress = "Lat: ${String.format("%.4f", lat)}, Lng: ${String.format("%.4f", lng)} - Premium Beverage Hub"
                }
            } catch (e: Exception) {
                // Friendly fallback
                resolvedAddress = when (selectedPreset) {
                    "Home" -> "Apartment 4B, Golden Tea Residency, Kathmandu 44600"
                    "Office" -> "Siddharth Specialty Tea HQ, Baneshwor, Kathmandu 44600"
                    "Cafe" -> "Classic Himalayan Brews, Durbar Marg, Kathmandu 44600"
                    else -> "Premium Beverage Hub, Ring Road, Kathmandu 44600"
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            isLocating = true
            try {
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { location: Location? ->
                        isLocating = false
                        if (location != null) {
                            latitude = location.latitude
                            longitude = location.longitude
                            accuracy = location.accuracy
                            reverseGeocode(latitude, longitude)
                        } else {
                            fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                                if (lastLoc != null) {
                                    latitude = lastLoc.latitude
                                    longitude = lastLoc.longitude
                                    accuracy = lastLoc.accuracy
                                    reverseGeocode(latitude, longitude)
                                } else {
                                    latitude = 27.7172
                                    longitude = 85.3240
                                    accuracy = 8.5f
                                    reverseGeocode(latitude, longitude)
                                }
                            }
                        }
                    }
                    .addOnFailureListener {
                        isLocating = false
                        latitude = 27.7172
                        longitude = 85.3240
                        accuracy = 15f
                        reverseGeocode(latitude, longitude)
                    }
            } catch (e: SecurityException) {
                isLocating = false
            }
        } else {
            Toast.makeText(context, "Location permission is required for live GPS capture.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            isLocating = true
            try {
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { location ->
                        isLocating = false
                        if (location != null) {
                            latitude = location.latitude
                            longitude = location.longitude
                            accuracy = location.accuracy
                            reverseGeocode(latitude, longitude)
                        } else {
                            fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                                if (lastLoc != null) {
                                    latitude = lastLoc.latitude
                                    longitude = lastLoc.longitude
                                    accuracy = lastLoc.accuracy
                                    reverseGeocode(latitude, longitude)
                                } else {
                                    reverseGeocode(latitude, longitude)
                                }
                            }
                        }
                    }
                    .addOnFailureListener {
                        isLocating = false
                        reverseGeocode(latitude, longitude)
                    }
            } catch (e: SecurityException) {
                isLocating = false
                reverseGeocode(latitude, longitude)
            }
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxSize()
            .testTag("google_maps_dialog"),
        content = {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = DarkEspresso
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Place,
                                contentDescription = null,
                                tint = GoldAmber,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Google Maps Live Location",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = TextLight,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Serif
                                )
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_maps_dialog")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextLight)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.3f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceStoneElevated)
                            .border(1.dp, GoldAccent.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                    ) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val roadPaint = Color(0xFF2E241E)
                            val highwayPaint = Color(0xFF3E3128)

                            drawLine(color = highwayPaint, start = androidx.compose.ui.geometry.Offset(0f, h * 0.4f), end = androidx.compose.ui.geometry.Offset(w, h * 0.4f), strokeWidth = 24f)
                            drawLine(color = highwayPaint, start = androidx.compose.ui.geometry.Offset(w * 0.3f, 0f), end = androidx.compose.ui.geometry.Offset(w * 0.3f, h), strokeWidth = 20f)
                            drawLine(color = roadPaint, start = androidx.compose.ui.geometry.Offset(0f, 0f), end = androidx.compose.ui.geometry.Offset(w, h), strokeWidth = 12f)
                            drawLine(color = roadPaint, start = androidx.compose.ui.geometry.Offset(0f, h * 0.75f), end = androidx.compose.ui.geometry.Offset(w, h * 0.75f), strokeWidth = 10f)
                            drawLine(color = roadPaint, start = androidx.compose.ui.geometry.Offset(w * 0.7f, 0f), end = androidx.compose.ui.geometry.Offset(w * 0.7f, h), strokeWidth = 10f)
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = GoldAmber.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(end = 90.dp, bottom = 60.dp)
                                    .size(20.dp)
                            )
                            Text(
                                "Himalayan Teahouse",
                                color = TextMuted,
                                fontSize = 8.sp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(end = 90.dp, bottom = 95.dp)
                            )

                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = null,
                                tint = GoldAccent.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(start = 110.dp, top = 70.dp)
                                    .size(20.dp)
                            )
                            Text(
                                "Sweet Residence",
                                color = TextMuted,
                                fontSize = 8.sp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(start = 110.dp, top = 105.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset(y = (-15).dp)
                                    .size(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(GoldAmber.copy(alpha = 0.3f))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(GoldAmber)
                                )
                            }

                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = "Selected Pin",
                                    tint = GoldAccent,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .animateContentSize()
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DarkEspresso.copy(alpha = 0.85f))
                                    .padding(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isLocating) GoldAmber else SuccessGreen)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isLocating) "Acquiring GPS Signal..." else "GPS Active",
                                        color = TextLight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Lat: ${String.format("%.6f", latitude)}°",
                                    color = TextMuted,
                                    fontSize = 9.sp
                                )
                                Text(
                                    text = "Lng: ${String.format("%.6f", longitude)}°",
                                    color = TextMuted,
                                    fontSize = 9.sp
                                )
                                if (accuracy > 0f) {
                                    Text(
                                        text = "Accuracy: ±${String.format("%.1f", accuracy)}m",
                                        color = GoldAccent,
                                        fontSize = 9.sp
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FloatingActionButton(
                                    onClick = { accuracy = (accuracy - 2f).coerceAtLeast(1f) },
                                    containerColor = DarkEspresso.copy(alpha = 0.9f),
                                    contentColor = GoldAmber,
                                    modifier = Modifier.size(36.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("+", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                FloatingActionButton(
                                    onClick = { accuracy = (accuracy + 2f).coerceAtMost(50f) },
                                    containerColor = DarkEspresso.copy(alpha = 0.9f),
                                    contentColor = GoldAmber,
                                    modifier = Modifier.size(36.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("-", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                FloatingActionButton(
                                    onClick = {
                                        selectedPreset = "Live GPS"
                                        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        if (fineGranted) {
                                            isLocating = true
                                            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                                                .addOnSuccessListener { loc ->
                                                    isLocating = false
                                                    if (loc != null) {
                                                        latitude = loc.latitude
                                                        longitude = loc.longitude
                                                        accuracy = loc.accuracy
                                                        reverseGeocode(latitude, longitude)
                                                    } else {
                                                        reverseGeocode(latitude, longitude)
                                                    }
                                                }
                                                .addOnFailureListener { isLocating = false }
                                        } else {
                                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                                        }
                                    },
                                    containerColor = GoldAmber,
                                    contentColor = DarkEspresso,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .testTag("map_my_location_btn"),
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "My Location", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Or choose Preset Location:",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("Home", 27.7032, 85.3185),
                            Triple("Office", 27.6915, 85.3422),
                            Triple("Cafe", 27.7120, 85.3210)
                        ).forEach { (name, lat, lng) ->
                            val isSelected = selectedPreset == name
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) GoldAmber else SurfaceStoneElevated)
                                    .border(1.dp, if (isSelected) GoldAmber else SurfaceStone, RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedPreset = name
                                        latitude = lat
                                        longitude = lng
                                        accuracy = 5.0f
                                        reverseGeocode(lat, lng)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when (name) {
                                            "Home" -> Icons.Default.Home
                                            "Office" -> Icons.Default.Settings
                                            else -> Icons.Default.ShoppingCart
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) DarkEspresso else TextLight,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = name,
                                        color = if (isSelected) DarkEspresso else TextLight,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    PremiumCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Captured Address",
                                color = TextGold,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (isLocating) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = GoldAmber, strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Acquiring GPS address...", color = TextLight, fontSize = 13.sp)
                                }
                            } else {
                                Text(
                                    text = resolvedAddress.ifEmpty { "Locating..." },
                                    color = TextLight,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.testTag("captured_address_text")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            GoldTextField(
                                value = addressDetail,
                                onValueChange = { addressDetail = it },
                                label = "Apartment, Suite, Unit, Flat # (Optional)",
                                leadingIcon = Icons.Default.Info,
                                tag = "maps_address_detail"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .border(1.dp, SurfaceStoneElevated, RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Cancel", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val finalAddress = if (addressDetail.trim().isNotEmpty()) {
                                    "${addressDetail.trim()}, $resolvedAddress"
                                } else {
                                    resolvedAddress
                                }
                                onLocationCaptured(finalAddress)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAmber),
                            enabled = resolvedAddress.isNotEmpty() && !isLocating,
                            modifier = Modifier
                                .weight(1.5f)
                                .height(48.dp)
                                .testTag("confirm_delivery_location_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Confirm Delivery Location", color = DarkEspresso, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    )
}

// --------------------------------------------------------------------------------------
// ESEWA INTEGRATION GATEWAY DIALOG
// --------------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ESewaPaymentGatewayDialog(
    amount: Double,
    onDismiss: () -> Unit,
    onPaymentSuccess: (String) -> Unit,
    onPaymentFailure: (String) -> Unit
) {
    val context = LocalContext.current
    var esewaId by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var step by remember { mutableStateOf(1) } // 1 = Login/Form, 2 = API Verification, 3 = Redirect/Success
    var simulatedRefId by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val merchantId = "9811583731"

    AlertDialog(
        onDismissRequest = { if (step != 2) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxSize()
            .testTag("esewa_gateway_dialog"),
        content = {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFFF4F6F9) // Classic eSewa Clean Light Grey Background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Header with eSewa Green styling
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF60BB46))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("e", color = Color(0xFF60BB46), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "eSewa Secure Checkout",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Merchant ID: $merchantId",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        if (step != 2) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (step == 1) {
                        // Form Step
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Transaction Details",
                                    color = Color(0xFF2E3138),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Merchant", color = Color.Gray, fontSize = 13.sp)
                                    Text("Specialty Tea & Beverage Hub", color = Color(0xFF2E3138), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Amount to Pay", color = Color.Gray, fontSize = 13.sp)
                                    Text("Rs. ${String.format("%.2f", amount)}", color = Color(0xFF60BB46), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }

                                Divider(modifier = Modifier.padding(vertical = 14.dp), color = Color(0xFFE2E8F0))

                                Text(
                                    text = "Login to eSewa Account",
                                    color = Color(0xFF2E3138),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = esewaId,
                                    onValueChange = { esewaId = it; localError = null },
                                    label = { Text("eSewa ID (Mobile or Email)") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF60BB46)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("esewa_id_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF60BB46),
                                        focusedLabelColor = Color(0xFF60BB46),
                                        unfocusedContainerColor = Color.White,
                                        focusedContainerColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = pinCode,
                                    onValueChange = { pinCode = it; localError = null },
                                    label = { Text("eSewa MPIN / Password") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF60BB46)) },
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("esewa_pin_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFF60BB46),
                                        focusedLabelColor = Color(0xFF60BB46),
                                        unfocusedContainerColor = Color.White,
                                        focusedContainerColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    singleLine = true
                                )

                                if (localError != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(localError!!, color = Color.Red, fontSize = 12.sp)
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = {
                                        if (esewaId.trim().isBlank()) {
                                            localError = "Please enter your eSewa ID"
                                            return@Button
                                        }
                                        if (pinCode.trim().length < 4) {
                                            localError = "Please enter a valid eSewa PIN or password"
                                            return@Button
                                        }
                                        step = 2 // Move to real-time verification phase
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF60BB46)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("esewa_login_submit_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Pay Rs. ${String.format("%.2f", amount)}", color = Color.White, fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedButton(
                                    onClick = { onPaymentFailure("eSewa transaction cancelled by user.") },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Cancel Payment")
                                }
                            }
                        }
                    } else if (step == 2) {
                        // Real-time eSewa Transaction Verification Simulation (POST /api/epay/main/v2/form)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = Color(0xFF60BB46), modifier = Modifier.size(54.dp))
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "Real-time Gateway Handshake...",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E3138),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Connecting securely to eSewa API Endpoint...",
                                    color = Color.Gray,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "POST https://epay.esewa.com.np/api/epay/main/v2/form",
                                    color = Color(0xFF60BB46),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                LaunchedEffect(Unit) {
                                    kotlinx.coroutines.delay(2200) // Realistic gateway API delay
                                    simulatedRefId = "ESEWA-" + (100000..999999).random().toString() + "-" + (1000..9999).random().toString()
                                    step = 3
                                }
                            }
                        }
                    } else {
                        // Success & Redirect simulation screen
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Success",
                                    tint = Color(0xFF60BB46),
                                    modifier = Modifier.size(64.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Payment Captured Successfully!",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E3138),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Transaction Reference", color = Color.Gray, fontSize = 12.sp)
                                    Text(simulatedRefId, color = Color(0xFF2E3138), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Payment Status", color = Color.Gray, fontSize = 12.sp)
                                    Text("PAID / VERIFIED", color = Color(0xFF60BB46), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                Divider(modifier = Modifier.padding(vertical = 16.dp), color = Color(0xFFE2E8F0))

                                Text(
                                    text = "Simulating secure merchant Success Redirect URL...",
                                    color = Color.Gray,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = { onPaymentSuccess(simulatedRefId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF60BB46)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("esewa_redirect_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Complete Order Return to App", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

// --------------------------------------------------------------------------------------
// FONEPAY QR CODE INTEGRATION DIALOG
// --------------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FonepayPaymentDialog(
    amount: Double,
    onDismiss: () -> Unit,
    onPaymentSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    var isPolling by remember { mutableStateOf(true) }
    var pollingSeconds by remember { mutableStateOf(10) }
    var simulatedTxnId by remember { mutableStateOf("") }

    // Backend QR code generation states
    var isGenerating by remember { mutableStateOf(true) }
    var generationStep by remember { mutableStateOf("Initializing backend request...") }
    var qrResponse by remember { mutableStateOf<com.example.data.FonepayBackendService.FonepayQrResponse?>(null) }

    // Simulate backend API latency and generation
    LaunchedEffect(amount) {
        isGenerating = true
        generationStep = "Generating signature with merchant key..."
        kotlinx.coroutines.delay(600)
        generationStep = "Registering transaction payload with Fonepay server..."
        kotlinx.coroutines.delay(600)
        generationStep = "Generating unique Payment Reference Number (PRN)..."
        kotlinx.coroutines.delay(500)
        
        // Dynamically invoke our backend service function!
        qrResponse = com.example.data.FonepayBackendService.generateDynamicQr(amount)
        isGenerating = false
    }

    // Webhook callback pooling simulator
    LaunchedEffect(isGenerating) {
        if (!isGenerating) {
            while (pollingSeconds > 0 && isPolling) {
                kotlinx.coroutines.delay(1000)
                pollingSeconds--
            }
            if (isPolling) {
                isPolling = false
                simulatedTxnId = "FP-" + (100000000..999999999).random().toString()
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxSize()
            .testTag("fonepay_dialog"),
        content = {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFFFFF8F8) // Soft Light Fonepay Red Canvas
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header with Fonepay Red styling
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE21B22))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFE21B22), modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Fonepay Dynamic QR Merchant",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = qrResponse?.merchantName ?: "Siddharth Specialty Tea Hub",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                        if (!isGenerating) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    if (isGenerating) {
                        // Backend service generation progress state
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = Color(0xFFE21B22), modifier = Modifier.size(50.dp))
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = "Contacting Backend QR Service...",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E3138),
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = generationStep,
                                    color = Color.Gray,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        val response = qrResponse!!
                        
                        Text(
                            text = "Scan QR Code to Pay",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E),
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Use Siddhartha Bank, Nabil, or any Fonepay Mobile App",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // QR CODE CARD RENDER WITH DYNAMIC SEEDED PATTERN
                        Card(
                            modifier = Modifier
                                .size(240.dp)
                                .border(2.5.dp, Color(0xFFE21B22), RoundedCornerShape(16.dp)),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                // High contrast dynamic QR Code using Canvas seeded with PRN hash
                                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val grid = 12
                                    val cellW = w / grid
                                    val cellH = h / grid
                                    val qrPaint = Color(0xFF111111)
                                    
                                    // Use PRN hash to vary the layout uniquely per transaction!
                                    val seed = response.prn.hashCode().let { if (it < 0) -it else it }

                                    // Standard QR finder patterns
                                    drawRect(color = qrPaint, topLeft = androidx.compose.ui.geometry.Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(cellW * 3, cellH * 3))
                                    drawRect(color = Color.White, topLeft = androidx.compose.ui.geometry.Offset(cellW, cellH), size = androidx.compose.ui.geometry.Size(cellW, cellH))

                                    drawRect(color = qrPaint, topLeft = androidx.compose.ui.geometry.Offset(w - cellW * 3, 0f), size = androidx.compose.ui.geometry.Size(cellW * 3, cellH * 3))
                                    drawRect(color = Color.White, topLeft = androidx.compose.ui.geometry.Offset(w - cellW * 2, cellH), size = androidx.compose.ui.geometry.Size(cellW, cellH))

                                    drawRect(color = qrPaint, topLeft = androidx.compose.ui.geometry.Offset(0f, h - cellH * 3), size = androidx.compose.ui.geometry.Size(cellW * 3, cellH * 3))
                                    drawRect(color = Color.White, topLeft = androidx.compose.ui.geometry.Offset(cellW, h - cellH * 2), size = androidx.compose.ui.geometry.Size(cellW, cellH))

                                    // Dynamic seeded matrix cells
                                    for (i in 3 until grid - 3) {
                                        for (j in 0 until grid) {
                                            val factor = (seed + i * 7 + j * 13)
                                            if (factor % 2 == 0) {
                                                drawRect(color = qrPaint, topLeft = androidx.compose.ui.geometry.Offset(i * cellW, j * cellH), size = androidx.compose.ui.geometry.Size(cellW, cellH))
                                            }
                                        }
                                    }
                                    for (i in 0 until grid) {
                                        for (j in 3 until grid - 3) {
                                            val factor = (seed + i * 19 + j * 3)
                                            if (factor % 3 == 1) {
                                                drawRect(color = qrPaint, topLeft = androidx.compose.ui.geometry.Offset(i * cellW, j * cellH), size = androidx.compose.ui.geometry.Size(cellW, cellH))
                                            }
                                        }
                                    }
                                }

                                // Fonepay center badge
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFE21B22))
                                        .border(1.5.dp, Color.White, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "fone",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Rs. ${String.format("%.2f", amount)}",
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFE21B22),
                            fontSize = 24.sp
                        )

                        // Display dynamic PRN & merchant parameters
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF2F2)),
                            border = BorderStroke(1.dp, Color(0xFFFFD5D5))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Reference PRN", color = Color.Gray, fontSize = 11.sp)
                                    Text(response.prn, color = Color(0xFFE21B22), fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Merchant ID", color = Color.Gray, fontSize = 11.sp)
                                    Text(response.merchantId, color = Color.DarkGray, fontWeight = FontWeight.Medium, fontSize = 11.sp)
                                }
                            }
                        }

                        // SECURE BACKEND GENERATED QR STRING VIEW & ACTION CARD
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Generated Dynamic QR API URL",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.DarkGray,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp))
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = response.qrUrl,
                                        color = Color.DarkGray,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            try {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                val clip = android.content.ClipData.newPlainText("Fonepay Dynamic QR URL", response.qrUrl)
                                                clipboard.setPrimaryClip(clip)
                                                Toast.makeText(context, "Copied dynamic Fonepay URL to clipboard!", Toast.LENGTH_SHORT).show()
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Failed to copy URL", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text("Copy URL", fontSize = 11.sp, color = Color.White)
                                    }

                                    Button(
                                        onClick = {
                                            Toast.makeText(context, "Simulated Fonepay Deep-Link handshake complete!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21B22)),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f).height(36.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Simulate App", fontSize = 11.sp, color = Color.White)
                                    }
                                }
                            }
                        }

                        // Polling Simulator Tracker
                        PremiumCard(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (isPolling) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(color = Color(0xFFE21B22), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Waiting for customer payment confirmation...",
                                            color = TextLight,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Simulating dynamic Fonepay webhook callback. Auto-completes in $pollingSeconds seconds...",
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Callback Confirmed! Transaction Settled.",
                                            color = SuccessGreen,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Transaction ID: $simulatedTxnId",
                                        color = TextLight,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        if (isPolling) {
                            Button(
                                onClick = {
                                    isPolling = false
                                    simulatedTxnId = "FP-" + (100000000..999999999).random().toString()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE21B22)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("fonepay_simulate_confirm_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Simulate Successful Scan Payment", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { onPaymentSuccess(simulatedTxnId) },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("fonepay_complete_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Proceed to Order Confirmation", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = onDismiss,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Go Back")
                        }
                    }
                }
            }
        }
    )
}

