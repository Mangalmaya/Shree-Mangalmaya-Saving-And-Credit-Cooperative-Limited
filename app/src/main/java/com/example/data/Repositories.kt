package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

// ==========================================
// 1. REPOSITORY INTERFACES
// ==========================================

interface AuthRepository {
    val currentUser: Flow<UserProfile?>
    fun getCurrentUserSync(): UserProfile?
    suspend fun login(emailOrPhone: String, password: String): Result<UserProfile>
    suspend fun register(name: String, email: String, phone: String, role: String = "customer", password: String = "", verifyEmail: Boolean = false): Result<UserProfile>
    suspend fun forgotPassword(email: String): Result<Unit>
    suspend fun logout()
    suspend fun isEmailVerified(): Boolean
    suspend fun sendEmailVerification(): Result<Unit>
    suspend fun verifyEmailLocally(email: String): Result<Unit>
    suspend fun getUsers(): Result<List<UserProfile>>
    suspend fun setUserActiveState(userId: String, active: Boolean): Result<Unit>
}

interface BeverageRepository {
    fun getCategories(): Flow<List<Category>>
    suspend fun addCategory(name: String, image: String): Result<Category>
    suspend fun editCategory(id: String, name: String, image: String): Result<Category>
    suspend fun deleteCategory(id: String): Result<Unit>

    fun getProducts(): Flow<List<Product>>
    suspend fun addProduct(name: String, description: String, price: Double, stock: Int, categoryId: String, imageUrl: String): Result<Product>
    suspend fun editProduct(id: String, name: String, description: String, price: Double, stock: Int, categoryId: String, imageUrl: String): Result<Product>
    suspend fun deleteProduct(id: String): Result<Unit>
    suspend fun updateStock(productId: String, quantityChange: Int): Result<Unit>

    // ⭐ REVIEWS & RATINGS SYSTEM
    fun getReviews(productId: String): Flow<List<Review>>
    suspend fun addReview(productId: String, userId: String, userName: String, rating: Int, comment: String): Result<Review>
}

interface CartAndWishlistRepository {
    fun getCart(): Flow<List<CartItem>>
    suspend fun addToCart(productId: String, quantity: Int = 1): Result<Unit>
    suspend fun removeFromCart(productId: String): Result<Unit>
    suspend fun updateCartQuantity(productId: String, quantity: Int): Result<Unit>
    suspend fun clearCart(): Result<Unit>

    fun getWishlist(): Flow<Set<String>>
    suspend fun toggleWishlist(productId: String): Result<Unit>
}

interface OrderRepository {
    fun getOrders(): Flow<List<Order>>
    fun getAllOrdersAdmin(): Flow<List<Order>>
    suspend fun placeOrder(
        userId: String,
        items: List<CartItem>,
        products: List<Product>,
        address: String,
        phone: String,
        paymentMethod: String,
        total: Double,
        status: String = "Pending",
        transactionId: String = "",
        paymentStatus: String = "UNPAID",
        createdAt: Long = System.currentTimeMillis()
    ): Result<Order>
    suspend fun updateOrderStatus(orderId: String, status: String): Result<Unit>
    suspend fun cancelOrder(orderId: String): Result<Unit>
}

// ==========================================
// 2. DUAL-MODE UNIFIED REPOSITORY IMPLEMENTATION
// ==========================================

class AppRepository : AuthRepository, BeverageRepository, CartAndWishlistRepository, OrderRepository {

    private val TAG = "AppRepository"

    // Local simulated in-memory databases (fallbacks)
    private val _localUsers = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    private val _localPasswords = mutableMapOf<String, String>()
    private val _localCategories = MutableStateFlow<List<Category>>(emptyList())
    private val _localProducts = MutableStateFlow<List<Product>>(emptyList())
    private val _localOrders = MutableStateFlow<List<Order>>(emptyList())
    private val _localWishlist = MutableStateFlow<Set<String>>(emptySet())
    private val _localCart = MutableStateFlow<List<CartItem>>(emptyList())
    private val _localReviews = MutableStateFlow<Map<String, List<Review>>>(emptyMap())

    private val _currentUserState = MutableStateFlow<UserProfile?>(null)
    override val currentUser: Flow<UserProfile?> = _currentUserState.asStateFlow()

    init {
        // Pre-populate simulated databases
        setupMockData()
    }

    private fun setupMockData() {
        // Pre-populated local passwords for quick testing
        _localPasswords["admin@beverage.com"] = "admin"
        _localPasswords["customer@beverage.com"] = "customer"

        // Pre-populated standard roles
        val adminUser = UserProfile(
            id = "admin_default",
            name = "Gourmet Admin",
            email = "admin@beverage.com",
            phone = "1234567890",
            role = "admin",
            active = true,
            emailVerified = true
        )
        val customerUser = UserProfile(
            id = "customer_default",
            name = "John Doe",
            email = "customer@beverage.com",
            phone = "0987654321",
            role = "customer",
            active = true,
            emailVerified = true
        )
        _localUsers.value = mapOf(
            adminUser.id to adminUser,
            customerUser.id to customerUser
        )

        // Pre-populated premium tea categories
        val cats = listOf(
            Category("cat_black", "Black Tea", "black_tea"),
            Category("cat_milk", "Milk Tea", "milk_tea"),
            Category("cat_green", "Green Tea", "green_tea")
        )
        _localCategories.value = cats

        // Pre-populated boutique premium teas
        val prods = listOf(
            Product(
                id = "prod_black",
                name = "Black Tea",
                description = "Classic traditional Nepali black tea brewed to perfection, offering a bold and authentic flavor.",
                price = 20.0,
                stock = 100,
                categoryId = "cat_black",
                imageUrl = "black_tea"
            ),
            Product(
                id = "prod_milk",
                name = "Milk Tea",
                description = "Creamy and rich milk tea prepared with fresh milk, tea leaves, and aromatic mountain spices.",
                price = 50.0,
                stock = 100,
                categoryId = "cat_milk",
                imageUrl = "milk_tea"
            ),
            Product(
                id = "prod_green",
                name = "Green Tea",
                description = "Freshly brewed green tea from organic leaves grown in the gardens of Ilam, packed with antioxidants.",
                price = 30.0,
                stock = 100,
                categoryId = "cat_green",
                imageUrl = "green_tea"
            )
        )
        _localProducts.value = prods

        val defaultReviews = mapOf(
            "prod_black" to listOf(
                Review(id = "rev_1", productId = "prod_black", userId = "user_1", userName = "Siddharth", rating = 5, comment = "Perfect bold flavor! Takes me straight to the hills of Ilam. Highly recommended.", createdAt = System.currentTimeMillis() - 86400000),
                Review(id = "rev_2", productId = "prod_black", userId = "user_2", userName = "Pooja", rating = 4, comment = "Classic, robust tea. Really refreshing in the mornings.", createdAt = System.currentTimeMillis() - 172800000)
            ),
            "prod_milk" to listOf(
                Review(id = "rev_3", productId = "prod_milk", userId = "user_3", userName = "Rohan", rating = 5, comment = "Aromatic spices make this the best milk tea ever! Perfectly sweet.", createdAt = System.currentTimeMillis() - 43200000),
                Review(id = "rev_4", productId = "prod_milk", userId = "user_4", userName = "Ananya", rating = 5, comment = "So creamy and rich. Truly comforting.", createdAt = System.currentTimeMillis() - 129600000)
            ),
            "prod_green" to listOf(
                Review(id = "rev_5", productId = "prod_green", userId = "user_5", userName = "Neha", rating = 4, comment = "Very soothing and clean taste. No bitter aftertaste.", createdAt = System.currentTimeMillis() - 259200000)
            )
        )
        _localReviews.value = defaultReviews
        
        // Setup initial default session as guest (or customer) for quick visual testing
        _currentUserState.value = customerUser
    }

    // ==========================================
    // AUTHENTICATION IMPLEMENTATION
    // ==========================================

    override fun getCurrentUserSync(): UserProfile? {
        return _currentUserState.value
    }

    override suspend fun login(emailOrPhone: String, password: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        Log.d(TAG, "Attempting login for $emailOrPhone")
        var resolvedEmail = emailOrPhone.trim()
        if (FirebaseManager.isAvailable) {
            try {
                if (!resolvedEmail.contains("@")) {
                    // It's a phone number, lookup email first
                    val db = FirebaseManager.firestore!!
                    val queryLatch = java.util.concurrent.CountDownLatch(1)
                    var queryEmail: String? = null
                    var queryError: Exception? = null
                    
                    db.collection("users").whereEqualTo("phone", resolvedEmail).get()
                        .addOnSuccessListener { querySnapshot ->
                            if (!querySnapshot.isEmpty) {
                                queryEmail = querySnapshot.documents[0].getString("email")
                            }
                            queryLatch.countDown()
                        }
                        .addOnFailureListener {
                            queryError = it
                            queryLatch.countDown()
                        }
                    queryLatch.await(5, java.util.concurrent.TimeUnit.SECONDS)
                    
                    if (queryEmail != null) {
                        resolvedEmail = queryEmail!!
                    } else {
                        val err = queryError?.message ?: "No account found with this phone number."
                        return@withContext Result.failure<UserProfile>(Exception(err))
                    }
                }

                val firebaseAuth = FirebaseManager.auth!!
                val loginLatch = java.util.concurrent.CountDownLatch(1)
                var loginException: Exception? = null
                firebaseAuth.signInWithEmailAndPassword(resolvedEmail, password)
                    .addOnCompleteListener { task ->
                        if (!task.isSuccessful) {
                            loginException = task.exception
                        }
                        loginLatch.countDown()
                    }
                loginLatch.await(5, java.util.concurrent.TimeUnit.SECONDS)

                if (loginException != null) {
                    val errorMsg = loginException?.localizedMessage ?: loginException?.message ?: "Unknown Firebase login error"
                    return@withContext Result.failure<UserProfile>(Exception("Firebase login failed: $errorMsg"))
                }

                val firebaseUser = firebaseAuth.currentUser
                if (firebaseUser != null) {
                    val db = FirebaseManager.firestore!!
                    var profile: UserProfile? = null
                    var errorMsg: String? = null
                    
                    val latch = java.util.concurrent.CountDownLatch(1)
                    db.collection("users").document(firebaseUser.uid).get()
                        .addOnSuccessListener { document ->
                            if (document.exists()) {
                                profile = UserProfile(
                                    id = firebaseUser.uid,
                                    name = document.getString("name") ?: "Customer",
                                    email = document.getString("email") ?: resolvedEmail,
                                    phone = document.getString("phone") ?: "",
                                    role = document.getString("role") ?: "customer",
                                    active = document.getBoolean("active") ?: true,
                                    emailVerified = true,
                                    createdAt = document.getLong("createdAt") ?: System.currentTimeMillis()
                                )
                            }
                            latch.countDown()
                        }
                        .addOnFailureListener {
                            errorMsg = it.message
                            latch.countDown()
                        }
                    latch.await(3, java.util.concurrent.TimeUnit.SECONDS)

                    val finalProfile = profile ?: UserProfile(
                        id = firebaseUser.uid,
                        name = firebaseUser.displayName ?: "User",
                        email = firebaseUser.email ?: resolvedEmail,
                        role = if (resolvedEmail.contains("admin")) "admin" else "customer",
                        emailVerified = true
                    )

                    if (!finalProfile.active) {
                        return@withContext Result.failure<UserProfile>(Exception("Your account is deactivated. Please contact support."))
                    }

                    _currentUserState.value = finalProfile
                    return@withContext Result.success(finalProfile)
                }
                return@withContext Result.failure<UserProfile>(Exception("Failed to fetch user from Firebase Auth"))
            } catch (e: Exception) {
                Log.e(TAG, "Firebase login failure: ${e.message}. Falling back to local offline mode.")
                val matchedUser = _localUsers.value.values.find { 
                    it.email.equals(resolvedEmail, ignoreCase = true) || it.phone == resolvedEmail 
                }
                if (matchedUser != null) {
                    if (!matchedUser.active) {
                        return@withContext Result.failure<UserProfile>(Exception("Account is deactivated by admin."))
                    }
                    val storedPassword = _localPasswords[matchedUser.email]
                    if (storedPassword != null && storedPassword != password) {
                        return@withContext Result.failure<UserProfile>(Exception("Invalid password. Please try again."))
                    }
                    _currentUserState.value = matchedUser
                    return@withContext Result.success(matchedUser)
                } else {
                    return@withContext Result.failure<UserProfile>(Exception("User not found or incorrect password. Please sign up first."))
                }
            }
        } else {
            // Local mock login logic
            val matchedUser = _localUsers.value.values.find { 
                it.email.equals(resolvedEmail, ignoreCase = true) || it.phone == resolvedEmail 
            }
            if (matchedUser != null) {
                if (!matchedUser.active) {
                    return@withContext Result.failure<UserProfile>(Exception("Account is deactivated by admin."))
                }
                val storedPassword = _localPasswords[matchedUser.email]
                if (storedPassword != null && storedPassword != password) {
                    return@withContext Result.failure<UserProfile>(Exception("Invalid password. Please try again."))
                }
                _currentUserState.value = matchedUser
                return@withContext Result.success(matchedUser)
            } else {
                return@withContext Result.failure<UserProfile>(Exception("User not found or incorrect password. Please sign up first."))
            }
        }
    }

    override suspend fun register(name: String, email: String, phone: String, role: String, password: String, verifyEmail: Boolean): Result<UserProfile> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val firebaseAuth = FirebaseManager.auth!!
                val registerLatch = java.util.concurrent.CountDownLatch(1)
                val finalPassword = if (password.isNotBlank()) password else "P@ssword123"
                var regException: Exception? = null
                firebaseAuth.createUserWithEmailAndPassword(email, finalPassword)
                    .addOnCompleteListener { task ->
                        if (!task.isSuccessful) {
                            regException = task.exception
                        }
                        registerLatch.countDown()
                    }
                registerLatch.await(5, java.util.concurrent.TimeUnit.SECONDS)

                if (regException != null) {
                    val errorMsg = regException?.localizedMessage ?: regException?.message ?: "Unknown Firebase auth error"
                    return@withContext Result.failure<UserProfile>(Exception("Firebase registration failed: $errorMsg"))
                }

                val firebaseUser = firebaseAuth.currentUser
                if (firebaseUser != null) {
                    if (verifyEmail) {
                        try {
                            val verifyLatch = java.util.concurrent.CountDownLatch(1)
                            firebaseUser.sendEmailVerification()
                                .addOnCompleteListener { verifyLatch.countDown() }
                            verifyLatch.await(5, java.util.concurrent.TimeUnit.SECONDS)
                        } catch (e: Exception) {
                            Log.e(TAG, "Error sending verification email: ${e.message}")
                        }
                    }

                    val db = FirebaseManager.firestore!!
                    val profile = UserProfile(
                        id = firebaseUser.uid,
                        name = name,
                        email = email,
                        phone = phone,
                        role = role,
                        active = true,
                        emailVerified = !verifyEmail,
                        createdAt = System.currentTimeMillis()
                    )
                    
                    val latch = java.util.concurrent.CountDownLatch(1)
                    var writeError: Exception? = null
                    db.collection("users").document(firebaseUser.uid).set(profile.toMap())
                        .addOnSuccessListener { latch.countDown() }
                        .addOnFailureListener { 
                            writeError = it
                            latch.countDown() 
                        }
                    latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
                    
                    if (writeError != null) {
                        val errorMsg = writeError?.localizedMessage ?: writeError?.message ?: "Unknown Firestore error"
                        return@withContext Result.failure<UserProfile>(Exception("Firestore database write failed: $errorMsg. Please check your Firestore rules."))
                    }
                    
                    if (verifyEmail) {
                        firebaseAuth.signOut()
                        _currentUserState.value = null
                    } else {
                        _currentUserState.value = profile
                    }
                    return@withContext Result.success(profile)
                }
                return@withContext Result.failure<UserProfile>(Exception("User creation completed but Firebase Auth user is null."))
            } catch (e: Exception) {
                Log.e(TAG, "Firebase registration failure: ${e.message}. Falling back to local offline mode.")
                val exist = _localUsers.value.values.any { it.email.equals(email, ignoreCase = true) }
                if (exist) {
                    return@withContext Result.failure<UserProfile>(Exception("Email already registered"))
                }
                val profile = UserProfile(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    email = email,
                    phone = phone,
                    role = role,
                    active = true,
                    emailVerified = !verifyEmail,
                    createdAt = System.currentTimeMillis()
                )
                if (password.isNotBlank()) {
                    _localPasswords[email] = password
                }
                val users = _localUsers.value.toMutableMap()
                users[profile.id] = profile
                _localUsers.value = users
                if (!verifyEmail) {
                    _currentUserState.value = profile
                } else {
                    _currentUserState.value = null
                }
                return@withContext Result.success(profile)
            }
        } else {
            val exist = _localUsers.value.values.any { it.email.equals(email, ignoreCase = true) }
            if (exist) {
                return@withContext Result.failure<UserProfile>(Exception("Email already registered"))
            }
            val profile = UserProfile(
                id = UUID.randomUUID().toString(),
                name = name,
                email = email,
                phone = phone,
                role = role,
                active = true,
                emailVerified = !verifyEmail,
                createdAt = System.currentTimeMillis()
            )
            if (password.isNotBlank()) {
                _localPasswords[email] = password
            }
            val users = _localUsers.value.toMutableMap()
            users[profile.id] = profile
            _localUsers.value = users
            if (!verifyEmail) {
                _currentUserState.value = profile
            } else {
                _currentUserState.value = null
            }
            return@withContext Result.success(profile)
        }
    }

    override suspend fun forgotPassword(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val auth = FirebaseManager.auth!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                auth.sendPasswordResetEmail(email)
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                return@withContext if (error != null) Result.failure<Unit>(error!!) else Result.success(Unit)
            } catch (e: Exception) {
                return@withContext Result.failure<Unit>(e)
            }
        } else {
            // Local simulation success
            return@withContext Result.success(Unit)
        }
    }

    override suspend fun logout() {
        if (FirebaseManager.isAvailable) {
            FirebaseManager.auth?.signOut()
        }
        _currentUserState.value = null
        _localCart.value = emptyList() // clear current cart
        _localWishlist.value = emptySet()
    }

    override suspend fun isEmailVerified(): Boolean {
        if (FirebaseManager.isAvailable) {
            return FirebaseManager.auth?.currentUser?.isEmailVerified ?: true
        }
        return true
    }

    override suspend fun sendEmailVerification(): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val user = FirebaseManager.auth?.currentUser
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                user?.sendEmailVerification()
                    ?.addOnSuccessListener { latch.countDown() }
                    ?.addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                return@withContext if (error != null) Result.failure<Unit>(error!!) else Result.success(Unit)
            } catch (e: Exception) {
                return@withContext Result.failure<Unit>(e)
            }
        }
        return@withContext Result.success(Unit)
    }

    override suspend fun verifyEmailLocally(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        val matchedUser = _localUsers.value.values.find { it.email.equals(email, ignoreCase = true) }
        if (matchedUser != null) {
            val updatedUser = matchedUser.copy(emailVerified = true)
            val users = _localUsers.value.toMutableMap()
            users[updatedUser.id] = updatedUser
            _localUsers.value = users
            Log.d(TAG, "Locally verified email for: ${matchedUser.email}")
            return@withContext Result.success(Unit)
        }
        return@withContext Result.failure(Exception("User not found"))
    }

    override suspend fun getUsers(): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                var list = emptyList<UserProfile>()
                val latch = java.util.concurrent.CountDownLatch(1)
                db.collection("users").get()
                    .addOnSuccessListener { snapshot ->
                        list = snapshot.documents.map { doc ->
                            UserProfile(
                                id = doc.id,
                                name = doc.getString("name") ?: "",
                                email = doc.getString("email") ?: "",
                                phone = doc.getString("phone") ?: "",
                                role = doc.getString("role") ?: "customer",
                                active = doc.getBoolean("active") ?: true,
                                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                            )
                        }
                        latch.countDown()
                    }
                    .addOnFailureListener { latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                return@withContext Result.success(list)
            } catch (e: Exception) {
                return@withContext Result.failure<List<UserProfile>>(e)
            }
        } else {
            return@withContext Result.success(_localUsers.value.values.toList())
        }
    }

    override suspend fun setUserActiveState(userId: String, active: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("users").document(userId).update("active", active)
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                return@withContext if (error != null) Result.failure<Unit>(error!!) else Result.success(Unit)
            } catch (e: Exception) {
                return@withContext Result.failure<Unit>(e)
            }
        } else {
            val users = _localUsers.value.toMutableMap()
            val u = users[userId]
            if (u != null) {
                users[userId] = u.copy(active = active)
                _localUsers.value = users
                return@withContext Result.success(Unit)
            }
            return@withContext Result.failure<Unit>(Exception("User not found"))
        }
    }

    // ==========================================
    // BEVERAGE MANAGEMENT IMPLEMENTATION
    // ==========================================

    override fun getCategories(): Flow<List<Category>> {
        // We can listen to live updates from Firestore, or use our Flow
        if (FirebaseManager.isAvailable) {
            // Live Firestore stream could be built, but to be robust and performant we'll stream our local cache which gets sync'd
            // We can also fetch once or periodically update the local cache from firestore
            refreshCategoriesFirestore()
        }
        return _localCategories.asStateFlow()
    }

    private fun refreshCategoriesFirestore() {
        val db = FirebaseManager.firestore ?: return
        db.collection("categories").get()
            .addOnSuccessListener { result ->
                val list = result.documents.map { doc ->
                    Category(
                        id = doc.id,
                        name = doc.getString("name") ?: "",
                        image = doc.getString("image") ?: ""
                    )
                }.filter { doc ->
                    doc.id == "cat_black" || doc.id == "cat_milk" || doc.id == "cat_green" || doc.name.contains("Tea", ignoreCase = true)
                }
                if (list.isNotEmpty()) {
                    _localCategories.value = list
                }
            }
    }

    override suspend fun addCategory(name: String, image: String): Result<Category> = withContext(Dispatchers.IO) {
        val cat = Category(id = UUID.randomUUID().toString(), name = name, image = image)
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("categories").document(cat.id).set(cat.toMap())
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Category>(error!!)
                refreshCategoriesFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Category>(e)
            }
        }
        val list = _localCategories.value.toMutableList()
        list.add(cat)
        _localCategories.value = list
        return@withContext Result.success(cat)
    }

    override suspend fun editCategory(id: String, name: String, image: String): Result<Category> = withContext(Dispatchers.IO) {
        val cat = Category(id = id, name = name, image = image)
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("categories").document(id).set(cat.toMap())
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Category>(error!!)
                refreshCategoriesFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Category>(e)
            }
        }
        val list = _localCategories.value.map { if (it.id == id) cat else it }
        _localCategories.value = list
        return@withContext Result.success(cat)
    }

    override suspend fun deleteCategory(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("categories").document(id).delete()
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Unit>(error!!)
                refreshCategoriesFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Unit>(e)
            }
        }
        val list = _localCategories.value.filter { it.id != id }
        _localCategories.value = list
        return@withContext Result.success(Unit)
    }

    override fun getProducts(): Flow<List<Product>> {
        if (FirebaseManager.isAvailable) {
            refreshProductsFirestore()
        }
        return _localProducts.asStateFlow()
    }

    private fun refreshProductsFirestore() {
        val db = FirebaseManager.firestore ?: return
        db.collection("products").get()
            .addOnSuccessListener { result ->
                val list = result.documents.map { doc ->
                    Product(
                        id = doc.id,
                        name = doc.getString("name") ?: "",
                        description = doc.getString("description") ?: "",
                        price = doc.getDouble("price") ?: 0.0,
                        stock = doc.getLong("stock")?.toInt() ?: 0,
                        categoryId = doc.getString("categoryId") ?: "",
                        imageUrl = doc.getString("imageUrl") ?: "",
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }.filter { doc ->
                    doc.id == "prod_black" || doc.id == "prod_milk" || doc.id == "prod_green" || doc.name.contains("Tea", ignoreCase = true)
                }
                if (list.isNotEmpty()) {
                    _localProducts.value = list
                }
            }
    }

    override suspend fun addProduct(name: String, description: String, price: Double, stock: Int, categoryId: String, imageUrl: String): Result<Product> = withContext(Dispatchers.IO) {
        val p = Product(
            id = UUID.randomUUID().toString(),
            name = name,
            description = description,
            price = price,
            stock = stock,
            categoryId = categoryId,
            imageUrl = imageUrl,
            createdAt = System.currentTimeMillis()
        )
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("products").document(p.id).set(p.toMap())
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Product>(error!!)
                refreshProductsFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Product>(e)
            }
        }
        val list = _localProducts.value.toMutableList()
        list.add(p)
        _localProducts.value = list
        return@withContext Result.success(p)
    }

    override suspend fun editProduct(id: String, name: String, description: String, price: Double, stock: Int, categoryId: String, imageUrl: String): Result<Product> = withContext(Dispatchers.IO) {
        val p = Product(
            id = id,
            name = name,
            description = description,
            price = price,
            stock = stock,
            categoryId = categoryId,
            imageUrl = imageUrl,
            createdAt = System.currentTimeMillis()
        )
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("products").document(id).set(p.toMap())
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Product>(error!!)
                refreshProductsFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Product>(e)
            }
        }
        val list = _localProducts.value.map { if (it.id == id) p else it }
        _localProducts.value = list
        return@withContext Result.success(p)
    }

    override suspend fun deleteProduct(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("products").document(id).delete()
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Unit>(error!!)
                refreshProductsFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Unit>(e)
            }
        }
        val list = _localProducts.value.filter { it.id != id }
        _localProducts.value = list
        return@withContext Result.success(Unit)
    }

    override suspend fun updateStock(productId: String, quantityChange: Int): Result<Unit> {
        val list = _localProducts.value.map {
            if (it.id == productId) {
                val newStock = (it.stock + quantityChange).coerceAtLeast(0)
                if (FirebaseManager.isAvailable) {
                    FirebaseManager.firestore!!.collection("products").document(productId).update("stock", newStock)
                }
                it.copy(stock = newStock)
            } else it
        }
        _localProducts.value = list
        return Result.success(Unit)
    }

    override fun getReviews(productId: String): Flow<List<Review>> {
        if (FirebaseManager.isAvailable) {
            refreshReviewsFirestore(productId)
        }
        return _localReviews.map { map -> map[productId] ?: emptyList() }
    }

    private fun refreshReviewsFirestore(productId: String) {
        val db = FirebaseManager.firestore ?: return
        db.collection("reviews")
            .whereEqualTo("productId", productId)
            .get()
            .addOnSuccessListener { result ->
                val list = result.documents.map { doc ->
                    Review(
                        id = doc.id,
                        productId = doc.getString("productId") ?: "",
                        userId = doc.getString("userId") ?: "",
                        userName = doc.getString("userName") ?: "Anonymous",
                        rating = doc.getLong("rating")?.toInt() ?: 5,
                        comment = doc.getString("comment") ?: "",
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }
                val currentMap = _localReviews.value.toMutableMap()
                currentMap[productId] = list
                _localReviews.value = currentMap
            }
    }

    override suspend fun addReview(
        productId: String,
        userId: String,
        userName: String,
        rating: Int,
        comment: String
    ): Result<Review> = withContext(Dispatchers.IO) {
        val r = Review(
            id = UUID.randomUUID().toString(),
            productId = productId,
            userId = userId,
            userName = userName,
            rating = rating,
            comment = comment,
            createdAt = System.currentTimeMillis()
        )
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("reviews").document(r.id).set(r.toMap())
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Review>(error!!)
                refreshReviewsFirestore(productId)
            } catch (e: Exception) {
                return@withContext Result.failure<Review>(e)
            }
        }
        
        // Update local review cache anyway for instant responsiveness & offline support
        val currentMap = _localReviews.value.toMutableMap()
        val currentList = (currentMap[productId] ?: emptyList()).toMutableList()
        currentList.add(r)
        currentMap[productId] = currentList
        _localReviews.value = currentMap

        return@withContext Result.success(r)
    }

    // ==========================================
    // CART & WISHLIST IMPLEMENTATION
    // ==========================================

    override fun getCart(): Flow<List<CartItem>> = _localCart.asStateFlow()

    override suspend fun addToCart(productId: String, quantity: Int): Result<Unit> {
        val current = _localCart.value.toMutableList()
        val index = current.indexOfFirst { it.productId == productId }
        if (index != -1) {
            current[index] = current[index].copy(quantity = current[index].quantity + quantity)
        } else {
            current.add(CartItem(productId, quantity))
        }
        _localCart.value = current
        
        // Sync to Firestore if user logged in & Firebase available
        _currentUserState.value?.let { user ->
            if (FirebaseManager.isAvailable) {
                val db = FirebaseManager.firestore!!
                val docData = mapOf("id" to user.id, "userId" to user.id, "items" to current.map { it.toMap() })
                db.collection("cart").document(user.id).set(docData)
            }
        }
        return Result.success(Unit)
    }

    override suspend fun removeFromCart(productId: String): Result<Unit> {
        val current = _localCart.value.filter { it.productId != productId }
        _localCart.value = current
        _currentUserState.value?.let { user ->
            if (FirebaseManager.isAvailable) {
                val db = FirebaseManager.firestore!!
                db.collection("cart").document(user.id).set(mapOf("id" to user.id, "userId" to user.id, "items" to current.map { it.toMap() }))
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateCartQuantity(productId: String, quantity: Int): Result<Unit> {
        if (quantity <= 0) return removeFromCart(productId)
        val current = _localCart.value.map {
            if (it.productId == productId) it.copy(quantity = quantity) else it
        }
        _localCart.value = current
        _currentUserState.value?.let { user ->
            if (FirebaseManager.isAvailable) {
                val db = FirebaseManager.firestore!!
                db.collection("cart").document(user.id).set(mapOf("id" to user.id, "userId" to user.id, "items" to current.map { it.toMap() }))
            }
        }
        return Result.success(Unit)
    }

    override suspend fun clearCart(): Result<Unit> {
        _localCart.value = emptyList()
        _currentUserState.value?.let { user ->
            if (FirebaseManager.isAvailable) {
                val db = FirebaseManager.firestore!!
                db.collection("cart").document(user.id).delete()
            }
        }
        return Result.success(Unit)
    }

    override fun getWishlist(): Flow<Set<String>> = _localWishlist.asStateFlow()

    override suspend fun toggleWishlist(productId: String): Result<Unit> {
        val current = _localWishlist.value.toMutableSet()
        val contains = current.contains(productId)
        if (contains) {
            current.remove(productId)
            _currentUserState.value?.let { user ->
                if (FirebaseManager.isAvailable) {
                    FirebaseManager.firestore!!.collection("wishlist")
                        .whereEqualTo("userId", user.id)
                        .whereEqualTo("productId", productId)
                        .get().addOnSuccessListener { snapshot ->
                            for (doc in snapshot.documents) {
                                doc.reference.delete()
                            }
                        }
                }
            }
        } else {
            current.add(productId)
            _currentUserState.value?.let { user ->
                if (FirebaseManager.isAvailable) {
                    val entryId = UUID.randomUUID().toString()
                    FirebaseManager.firestore!!.collection("wishlist").document(entryId).set(
                        mapOf("id" to entryId, "userId" to user.id, "productId" to productId)
                    )
                }
            }
        }
        _localWishlist.value = current
        return Result.success(Unit)
    }

    // ==========================================
    // ORDER HISTORY IMPLEMENTATION
    // ==========================================

    override fun getOrders(): Flow<List<Order>> {
        val currentUserId = _currentUserState.value?.id ?: ""
        if (FirebaseManager.isAvailable && currentUserId.isNotEmpty()) {
            refreshUserOrdersFirestore(currentUserId)
        }
        return _localOrders.map { orders ->
            orders.filter { it.userId == currentUserId }
        }
    }

    private fun refreshUserOrdersFirestore(userId: String) {
        val db = FirebaseManager.firestore ?: return
        db.collection("orders").whereEqualTo("userId", userId).get()
            .addOnSuccessListener { result ->
                val list = result.documents.map { doc ->
                    val itemsRaw = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                    val orderItems = itemsRaw.map {
                        OrderItem(
                            productId = it["productId"] as? String ?: "",
                            productName = it["productName"] as? String ?: "",
                            price = (it["price"] as? Number)?.toDouble() ?: 0.0,
                            quantity = (it["quantity"] as? Number)?.toInt() ?: 1
                        )
                    }
                    Order(
                        id = doc.id,
                        userId = doc.getString("userId") ?: "",
                        items = orderItems,
                        total = doc.getDouble("total") ?: 0.0,
                        status = doc.getString("status") ?: "Pending",
                        address = doc.getString("address") ?: "",
                        phone = doc.getString("phone") ?: "",
                        paymentMethod = doc.getString("paymentMethod") ?: "Credit Card",
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        transactionId = doc.getString("transactionId") ?: "",
                        paymentStatus = doc.getString("paymentStatus") ?: "UNPAID"
                    )
                }
                // Merge/update local orders list
                val existingOtherUsers = _localOrders.value.filter { it.userId != userId }
                _localOrders.value = existingOtherUsers + list
            }
    }

    override fun getAllOrdersAdmin(): Flow<List<Order>> {
        if (FirebaseManager.isAvailable) {
            refreshAllOrdersAdminFirestore()
        }
        return _localOrders.asStateFlow()
    }

    private fun refreshAllOrdersAdminFirestore() {
        val db = FirebaseManager.firestore ?: return
        db.collection("orders").get()
            .addOnSuccessListener { result ->
                val list = result.documents.map { doc ->
                    val itemsRaw = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                    val orderItems = itemsRaw.map {
                        OrderItem(
                            productId = it["productId"] as? String ?: "",
                            productName = it["productName"] as? String ?: "",
                            price = (it["price"] as? Number)?.toDouble() ?: 0.0,
                            quantity = (it["quantity"] as? Number)?.toInt() ?: 1
                        )
                    }
                    Order(
                        id = doc.id,
                        userId = doc.getString("userId") ?: "",
                        items = orderItems,
                        total = doc.getDouble("total") ?: 0.0,
                        status = doc.getString("status") ?: "Pending",
                        address = doc.getString("address") ?: "",
                        phone = doc.getString("phone") ?: "",
                        paymentMethod = doc.getString("paymentMethod") ?: "Credit Card",
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        transactionId = doc.getString("transactionId") ?: "",
                        paymentStatus = doc.getString("paymentStatus") ?: "UNPAID"
                    )
                }
                _localOrders.value = list
            }
    }

    override suspend fun placeOrder(
        userId: String,
        items: List<CartItem>,
        products: List<Product>,
        address: String,
        phone: String,
        paymentMethod: String,
        total: Double,
        status: String,
        transactionId: String,
        paymentStatus: String,
        createdAt: Long
    ): Result<Order> = withContext(Dispatchers.IO) {
        val orderItems = items.map { item ->
            val p = products.find { it.id == item.productId }
            OrderItem(
                productId = item.productId,
                productName = p?.name ?: "Premium Drink",
                price = p?.price ?: 0.0,
                quantity = item.quantity
            )
        }
        
        val order = Order(
            id = UUID.randomUUID().toString(),
            userId = userId,
            items = orderItems,
            total = total,
            status = status,
            address = address,
            phone = phone,
            paymentMethod = paymentMethod,
            createdAt = createdAt,
            transactionId = transactionId,
            paymentStatus = paymentStatus
        )

        // Decrement local inventory stock
        items.forEach { item ->
            updateStock(item.productId, -item.quantity)
        }

        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("orders").document(order.id).set(order.toMap())
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Order>(error!!)
                refreshUserOrdersFirestore(userId)
            } catch (e: Exception) {
                return@withContext Result.failure<Order>(e)
            }
        }

        val list = _localOrders.value.toMutableList()
        list.add(order)
        _localOrders.value = list
        
        // Clear cart after order is successfully placed
        clearCart()
        
        return@withContext Result.success(order)
    }

    override suspend fun updateOrderStatus(orderId: String, status: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirebaseManager.isAvailable) {
            try {
                val db = FirebaseManager.firestore!!
                val latch = java.util.concurrent.CountDownLatch(1)
                var error: Exception? = null
                db.collection("orders").document(orderId).update("status", status)
                    .addOnSuccessListener { latch.countDown() }
                    .addOnFailureListener { error = it; latch.countDown() }
                latch.await(3, java.util.concurrent.TimeUnit.SECONDS)
                if (error != null) return@withContext Result.failure<Unit>(error!!)
                refreshAllOrdersAdminFirestore()
            } catch (e: Exception) {
                return@withContext Result.failure<Unit>(e)
            }
        }
        val list = _localOrders.value.map {
            if (it.id == orderId) it.copy(status = status) else it
        }
        _localOrders.value = list
        return@withContext Result.success(Unit)
    }

    override suspend fun cancelOrder(orderId: String): Result<Unit> {
        // Return inventory stock back
        val matchedOrder = _localOrders.value.find { it.id == orderId }
        matchedOrder?.items?.forEach { item ->
            updateStock(item.productId, item.quantity)
        }

        return updateOrderStatus(orderId, "Cancelled")
    }
}
