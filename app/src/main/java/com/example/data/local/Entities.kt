package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val priceTaka: Double,
    val originalPriceTaka: Double = 0.0,
    val description: String,
    val highlights: String = "",
    val badge: String = "", // e.g. "নতুন", "অফার", "বেস্টসেলার"
    val imagePath: String = "",
    val drawableKey: String = "",
    val inStock: Boolean = true,
    val isFeatured: Boolean = false,
    val isFavorite: Boolean = false,
    val sellerNote: String = "Rk Shops • আর কে সানি",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey val productId: Long,
    val quantity: Int = 1,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderCode: String,
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val note: String = "",
    val itemsSummary: String,
    val totalTaka: Double,
    val status: String = "WhatsApp-এ পাঠানো হয়েছে",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_files")
data class VaultFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val localPath: String,
    val mimeType: String,
    val fileType: String,
    val sizeBytes: Long,
    val note: String = "",
    val isPinned: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val isFromOwner: Boolean,
    val attachmentPath: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val tag: String = "",
    val sentAt: Long = System.currentTimeMillis()
)
