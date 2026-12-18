package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Represents a sale of Gorditas with item name, quantity, price, and timestamp.
 * Fully compatible with Firebase Firestore serialization and multi-user isolation.
 */
@IgnoreExtraProperties
data class GorditaSale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemName: String = "",
    val quantity: Long = 1L,
    val price: Double = 0.0,
    @ServerTimestamp val timestamp: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalAmount: Double
        get() = quantity * price

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "itemName" to itemName.trim().take(100),
        "quantity" to quantity,
        "price" to price,
        "timestamp" to (timestamp ?: FieldValue.serverTimestamp()),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "itemName" to itemName.trim().take(100),
        "quantity" to quantity,
        "price" to price,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
