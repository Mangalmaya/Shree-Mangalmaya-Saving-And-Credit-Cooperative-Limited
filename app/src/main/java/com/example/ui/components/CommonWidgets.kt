package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.LocalIndication
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.Category
import com.example.data.Product
import com.example.ui.theme.*

@Composable
fun GoldGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String = ""
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1.0f,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "button_scale"
    )

    val gradient = Brush.horizontalGradient(
        colors = if (enabled) listOf(GoldAmber, GoldAccent) else listOf(SurfaceStoneElevated, SurfaceStone)
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(gradient)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                color = if (enabled) DarkEspresso else TextMuted,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoldTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    tag: String = ""
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = TextMuted) },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = GoldAmber) } },
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedTextColor = TextLight,
            unfocusedTextColor = TextLight,
            focusedContainerColor = SurfaceStone,
            unfocusedContainerColor = SurfaceStone,
            focusedIndicatorColor = GoldAmber,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = GoldAmber
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SurfaceStoneElevated, RoundedCornerShape(14.dp))
            .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier)
    )
}

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    borderWidth: Int = 1,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.border(borderWidth.dp, SurfaceStoneElevated, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceStone),
        content = content
    )
}

@Composable
fun HeroBanner(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF10B981), Color(0xFFA3E635))
                )
            )
            .padding(20.dp)
    ) {
        // Visual decoration circle
        Box(
            modifier = Modifier
                .size(100.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 24.dp, y = 24.dp)
                .background(Color.White.copy(alpha = 0.15f), CircleShape)
        )
        
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "FRESH SUMMER ARRIVALS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Gourmet Elixirs & Teas",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Get 20% off all fruit juices",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = Color(0xFFD1FAE5),
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
fun BeverageCategoryPill(
    category: Category,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (isSelected) Color(0xFFECFCCB) else SurfaceStone
    val textColor = if (isSelected) Color(0xFF4D7C0F) else TextLight
    val borderColor = if (isSelected) Color(0xFFD9F99D) else SurfaceStoneElevated

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (category.image.startsWith("http") || category.image.contains("/") || category.image.startsWith("content://")) {
                Image(
                    painter = rememberAsyncImagePainter(category.image),
                    contentDescription = category.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else {
                val emoji = when (category.image) {
                    "coffee" -> "☕"
                    "cocktail" -> "🍹"
                    "sparkling" -> "🫧"
                    "soda" -> "🥤"
                    "black_tea" -> "☕"
                    "milk_tea" -> "🧋"
                    "green_tea" -> "🍵"
                    "all" -> "🫖"
                    else -> "🧋"
                }
                Text(text = "$emoji  ", fontSize = 14.sp)
            }
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
fun BeverageProductCard(
    product: Product,
    isWishlisted: Boolean,
    onWishlistToggle: () -> Unit,
    onAddToCart: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emoji = when {
        product.name.contains("milk tea", ignoreCase = true) -> "🧋"
        product.name.contains("green tea", ignoreCase = true) -> "🍵"
        product.name.contains("black tea", ignoreCase = true) -> "☕"
        product.name.contains("orange", ignoreCase = true) -> "🍊"
        product.name.contains("strawberry", ignoreCase = true) -> "🍓"
        product.name.contains("berry", ignoreCase = true) || product.name.contains("blue", ignoreCase = true) -> "🫐"
        product.name.contains("coffee", ignoreCase = true) || product.name.contains("espresso", ignoreCase = true) || product.name.contains("latte", ignoreCase = true) -> "☕"
        product.name.contains("mojito", ignoreCase = true) || product.name.contains("mint", ignoreCase = true) -> "🍹"
        product.name.contains("tea", ignoreCase = true) || product.name.contains("matcha", ignoreCase = true) -> "🍵"
        product.categoryId == "cat_black" -> "☕"
        product.categoryId == "cat_milk" -> "🧋"
        product.categoryId == "cat_green" -> "🍵"
        else -> "🫖"
    }

    PremiumCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(SurfaceStoneElevated)
        ) {
            // Light grey container with a large fun emoji matching the fruit/drink style or high-res image
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceStoneElevated),
                contentAlignment = Alignment.Center
            ) {
                if (product.imageUrl.startsWith("http") || product.imageUrl.contains("/") || product.imageUrl.startsWith("content://")) {
                    androidx.compose.foundation.Image(
                        painter = rememberAsyncImagePainter(product.imageUrl),
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(text = emoji, fontSize = 48.sp)
                }
            }

            // Wishlist star action button - White background with 80% opacity matching Tailwind bg-white/80
            IconButton(
                onClick = onWishlistToggle,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(Color.White.copy(alpha = 0.8f), CircleShape)
                    .size(36.dp)
                    .testTag("wishlist_btn_${product.id}")
            ) {
                Icon(
                    imageVector = if (isWishlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Wishlist Toggle",
                    tint = if (isWishlisted) ErrorRed else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Stock badge if low
            if (product.stock <= 5) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(ErrorRed, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (product.stock == 0) "OUT OF STOCK" else "LOW STOCK",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 8.sp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextLight
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "4.8 • Stock ${product.stock}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rs. ${String.format("%.2f", product.price)}",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextGold // emerald-700
                    )
                )
                IconButton(
                    onClick = onAddToCart,
                    enabled = product.stock > 0,
                    modifier = Modifier
                        .background(if (product.stock > 0) GoldAmber else SurfaceStoneElevated, RoundedCornerShape(10.dp))
                        .size(32.dp)
                        .testTag("add_to_cart_${product.id}")
                ) {
                    Text(
                        "+",
                        color = if (product.stock > 0) Color.White else TextMuted,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun StatusChip(status: String) {
    val color = when (status) {
        "Pending" -> PendingOrange
        "Confirmed" -> InfoBlue
        "Shipped" -> GoldAmber
        "Delivered" -> SuccessGreen
        "Cancelled" -> ErrorRed
        else -> TextMuted
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.15f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
fun EmptyStateWidget(
    title: String,
    description: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(SurfaceStoneElevated, CircleShape)
                .border(1.dp, SurfaceStone, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon ?: Icons.Default.Star,
                contentDescription = null,
                tint = GoldAmber,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextLight,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium.copy(color = TextMuted),
            textAlign = TextAlign.Center
        )
    }
}

fun isValidNepaliMobileNumber(phone: String): Boolean {
    // Remove all whitespace, hyphens, and parentheses
    val cleaned = phone.replace(Regex("[\\s\\-\\(\\)]"), "")
    // Matches optional +977 or 977, followed by exactly a 10-digit number starting with 98, 97, or 96
    val regex = Regex("^(\\+?977)?[9][678]\\d{8}$")
    return cleaned.matches(regex)
}
