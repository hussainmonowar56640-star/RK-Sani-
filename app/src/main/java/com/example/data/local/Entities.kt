package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val priceTaka: Double,
    val description: String,
    val imagePath: String = "",
    val drawableKey: String = "",
    val inStock: Boolean = true,
    val sellerNote: String = "আর কে সানি স্টুডিও",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_files")
data class VaultFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val localPath: String,
    val mimeType: String,
    val fileType: String, // "image", "video", "document", "audio"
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
    val tag: String = "", // e.g. "অর্ডার", "ফটো কালার", "সাধারণ"
    val sentAt: Long = System.currentTimeMillis()
)
