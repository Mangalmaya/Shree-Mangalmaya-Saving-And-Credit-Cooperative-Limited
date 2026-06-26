package com.example.data

import java.util.UUID

data class UserProfile(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = "customer", // "customer" or "admin"
    val active: Boolean = true,
    val emailVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "name" to name,
            "email" to email,
            "phone" to phone,
            "role" to role,
            "active" to active,
            "emailVerified" to emailVerified,
            "createdAt" to createdAt
        )
    }
}

data class Category(
    val id: String = "",
    val name: String = "",
    val image: String = "" // URL or identifier
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "name" to name,
            "image" to image
        )
    }
}

data class Product(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Double = 0.0,
    val stock: Int = 0,
    val categoryId: String = "",
    val imageUrl: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "name" to name,
            "description" to description,
            "price" to price,
            "stock" to stock,
            "categoryId" to categoryId,
            "imageUrl" to imageUrl,
            "createdAt" to createdAt
        )
    }
}

data class CartItem(
    val productId: String = "",
    val quantity: Int = 1
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "productId" to productId,
            "quantity" to quantity
        )
    }
}

data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val price: Double = 0.0,
    val quantity: Int = 1
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "productId" to productId,
            "productName" to productName,
            "price" to price,
            "quantity" to quantity
        )
    }
}

data class Order(
    val id: String = "",
    val userId: String = "",
    val items: List<OrderItem> = emptyList(),
    val total: Double = 0.0,
    val status: String = "Pending", // "Pending", "Confirmed", "Shipped", "Delivered", "Cancelled"
    val address: String = "",
    val phone: String = "",
    val paymentMethod: String = "Credit Card",
    val createdAt: Long = System.currentTimeMillis(),
    val transactionId: String = "",
    val paymentStatus: String = "UNPAID" // "UNPAID", "PAID", "FAILED"
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "userId" to userId,
            "items" to items.map { it.toMap() },
            "total" to total,
            "status" to status,
            "address" to address,
            "phone" to phone,
            "paymentMethod" to paymentMethod,
            "createdAt" to createdAt,
            "transactionId" to transactionId,
            "paymentStatus" to paymentStatus
        )
    }
}

data class WishlistItem(
    val id: String = "",
    val userId: String = "",
    val productId: String = ""
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "userId" to userId,
            "productId" to productId
        )
    }
}

data class Review(
    val id: String = "",
    val productId: String = "",
    val userId: String = "",
    val userName: String = "Anonymous",
    val rating: Int = 5,
    val comment: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "id" to id,
            "productId" to productId,
            "userId" to userId,
            "userName" to userName,
            "rating" to rating,
            "comment" to comment,
            "createdAt" to createdAt
        )
    }
}

