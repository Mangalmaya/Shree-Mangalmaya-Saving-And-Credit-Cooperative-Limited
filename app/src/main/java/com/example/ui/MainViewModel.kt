package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BeverageApplication
import com.example.data.CartItem
import com.example.data.Category
import com.example.data.FirebaseManager
import com.example.data.Order
import com.example.data.Product
import com.example.data.Review
import com.example.data.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BeverageApplication).repository

    // UI Loading & Error States
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMsg = MutableStateFlow<String?>(null)
    val errorMsg: StateFlow<String?> = _errorMsg.asStateFlow()

    // 1. AUTHENTICATION & USERS
    val currentUserProfile: StateFlow<UserProfile?> = repository.currentUser
        .stateIn(viewModelScope, SharingStarted.Lazily, null)

    private val _adminAllUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val adminAllUsers: StateFlow<List<UserProfile>> = _adminAllUsers.asStateFlow()

    // 2. CATEGORIES & PRODUCTS
    val categories: StateFlow<List<Category>> = repository.getCategories()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val products: StateFlow<List<Product>> = repository.getProducts()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // 3. CART & WISHLIST
    val cartItems: StateFlow<List<CartItem>> = repository.getCart()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val wishlistIds: StateFlow<Set<String>> = repository.getWishlist()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

    // 4. ORDERS (Customer & Admin)
    val customerOrders: StateFlow<List<Order>> = repository.getOrders()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val adminAllOrders: StateFlow<List<Order>> = repository.getAllOrdersAdmin()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // 5. VIRTUAL TIME SIMULATOR (for daily order history logs)
    private val _virtualTimeOffsetMillis = MutableStateFlow(0L)
    val virtualTimeOffsetMillis: StateFlow<Long> = _virtualTimeOffsetMillis.asStateFlow()

    fun advanceTimeByOneDay() {
        _virtualTimeOffsetMillis.value += 24 * 60 * 60 * 1000L
    }

    fun resetVirtualTime() {
        _virtualTimeOffsetMillis.value = 0L
    }

    fun getCurrentVirtualTimeMillis(): Long {
        return System.currentTimeMillis() + _virtualTimeOffsetMillis.value
    }

    init {
        // Fetch Admin resources automatically if current user is admin
        viewModelScope.launch {
            currentUserProfile.collect { profile ->
                if (profile?.role == "admin") {
                    refreshAdminUsers()
                }
            }
        }
    }

    fun clearError() {
        _errorMsg.value = null
    }

    // ==========================================
    // AUTHENTICATION OPERATIONS
    // ==========================================

    fun login(emailOrPhone: String, password: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMsg.value = null
            val result = repository.login(emailOrPhone, password)
            _isLoading.value = false
            result.onSuccess {
                onSuccess()
            }
            result.onFailure {
                val err = it.message ?: "Authentication failed."
                _errorMsg.value = err
                onFailure(err)
            }
        }
    }

    fun register(name: String, email: String, phone: String, role: String, onSuccess: () -> Unit, onFailure: (String) -> Unit, password: String = "", verifyEmail: Boolean = false) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMsg.value = null
            val result = repository.register(name, email, phone, role, password, verifyEmail)
            _isLoading.value = false
            result.onSuccess {
                onSuccess()
            }
            result.onFailure {
                val err = it.message ?: "Registration failed."
                _errorMsg.value = err
                onFailure(err)
            }
        }
    }

    fun forgotPassword(email: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMsg.value = null
            val result = repository.forgotPassword(email)
            _isLoading.value = false
            result.onSuccess {
                onSuccess()
            }
            result.onFailure {
                val err = it.message ?: "Failed to send password reset."
                _errorMsg.value = err
                onFailure(err)
            }
        }
    }

    fun verifyEmailLocally(email: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.verifyEmailLocally(email)
            onComplete()
        }
    }

    fun logout(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            onComplete()
        }
    }

    fun sendEmailVerification(onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.sendEmailVerification()
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to send email verification.") }
        }
    }

    // ==========================================
    // CATEGORY MANAGEMENT (ADMIN)
    // ==========================================

    fun addCategory(name: String, image: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.addCategory(name, image)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to add category.") }
        }
    }

    fun editCategory(id: String, name: String, image: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.editCategory(id, name, image)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to edit category.") }
        }
    }

    fun deleteCategory(id: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.deleteCategory(id)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to delete category.") }
        }
    }

    // ==========================================
    // PRODUCT MANAGEMENT (ADMIN)
    // ==========================================

    fun addProduct(name: String, description: String, price: Double, stock: Int, categoryId: String, imageUrl: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.addProduct(name, description, price, stock, categoryId, imageUrl)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to add product.") }
        }
    }

    fun editProduct(id: String, name: String, description: String, price: Double, stock: Int, categoryId: String, imageUrl: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.editProduct(id, name, description, price, stock, categoryId, imageUrl)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to edit product.") }
        }
    }

    fun deleteProduct(id: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.deleteProduct(id)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to delete product.") }
        }
    }

    fun updateStock(productId: String, change: Int) {
        viewModelScope.launch {
            repository.updateStock(productId, change)
        }
    }

    // ⭐ REVIEW & RATING OPERATIONS
    fun getReviewsFlow(productId: String): kotlinx.coroutines.flow.Flow<List<Review>> {
        return repository.getReviews(productId)
    }

    fun addReview(productId: String, rating: Int, comment: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        val user = currentUserProfile.value
        val userId = user?.id ?: "guest_user"
        val userName = user?.name ?: "Guest Drinker"
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.addReview(productId, userId, userName, rating, comment)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to submit review.") }
        }
    }

    // ==========================================
    // CART & WISHLIST ACTIONS (CUSTOMER)
    // ==========================================

    fun addToCart(productId: String, quantity: Int = 1) {
        viewModelScope.launch {
            repository.addToCart(productId, quantity)
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch {
            repository.removeFromCart(productId)
        }
    }

    fun updateCartQuantity(productId: String, quantity: Int) {
        viewModelScope.launch {
            repository.updateCartQuantity(productId, quantity)
        }
    }

    fun toggleWishlist(productId: String) {
        viewModelScope.launch {
            repository.toggleWishlist(productId)
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            repository.clearCart()
        }
    }

    // ==========================================
    // ORDERING & ORDERS (CUSTOMER & ADMIN)
    // ==========================================

    fun placeOrder(
        address: String,
        phone: String,
        paymentMethod: String,
        total: Double,
        onSuccess: (Order) -> Unit,
        onFailure: (String) -> Unit,
        status: String = "Pending",
        transactionId: String = "",
        paymentStatus: String = "UNPAID"
    ) {
        val user = currentUserProfile.value
        if (user == null) {
            onFailure("You must be logged in to place an order.")
            return
        }
        val currentCart = cartItems.value
        if (currentCart.isEmpty()) {
            onFailure("Your cart is empty.")
            return
        }
        val currentProducts = products.value

        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.placeOrder(
                userId = user.id,
                items = currentCart,
                products = currentProducts,
                address = address,
                phone = phone,
                paymentMethod = paymentMethod,
                total = total,
                status = status,
                transactionId = transactionId,
                paymentStatus = paymentStatus,
                createdAt = getCurrentVirtualTimeMillis()
            )
            _isLoading.value = false
            result.onSuccess {
                onSuccess(it)
            }
            result.onFailure {
                onFailure(it.message ?: "Failed to place your order.")
            }
        }
    }

    fun updateOrderStatus(orderId: String, status: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.updateOrderStatus(orderId, status)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to update order status.") }
        }
    }

    fun cancelOrder(orderId: String, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.cancelOrder(orderId)
            _isLoading.value = false
            result.onSuccess { onSuccess() }
            result.onFailure { onFailure(it.message ?: "Failed to cancel order.") }
        }
    }

    // ==========================================
    // USER MANAGEMENT & OTHER ADMIN ACTIONS
    // ==========================================

    fun refreshAdminUsers() {
        viewModelScope.launch {
            val result = repository.getUsers()
            result.onSuccess {
                _adminAllUsers.value = it
            }
        }
    }

    fun toggleUserActive(userId: String, active: Boolean, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.setUserActiveState(userId, active)
            _isLoading.value = false
            result.onSuccess {
                refreshAdminUsers()
                onSuccess()
            }
            result.onFailure {
                onFailure(it.message ?: "Failed to change user status.")
            }
        }
    }

    // Helper: Simple user role toggler for instant demo convenience in the preview!
    fun simulateChangeUserRole(newRole: String) {
        val current = currentUserProfile.value ?: return
        viewModelScope.launch {
            val updated = current.copy(role = newRole)
            if (FirebaseManager.isAvailable) {
                FirebaseManager.firestore!!.collection("users").document(current.id).update("role", newRole)
            }
            repository.register(updated.name, updated.email, updated.phone, updated.role) // Overwrite locally
        }
    }
}
