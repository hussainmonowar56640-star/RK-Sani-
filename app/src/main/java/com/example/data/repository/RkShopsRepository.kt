package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.AppDatabase
import com.example.data.local.CartItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.ProductEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class RkShopsRepository(private val context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val productDao = db.productDao()
    private val cartDao = db.cartDao()
    private val orderDao = db.orderDao()

    private val productImagesDir: File
        get() = File(context.filesDir, "rk_product_images").apply { if (!exists()) mkdirs() }

    val productsFlow: Flow<List<ProductEntity>> = productDao.observeAll()
    val cartFlow: Flow<List<CartItemEntity>> = cartDao.observeAll()
    val ordersFlow: Flow<List<OrderEntity>> = orderDao.observeAll()

    suspend fun ensureSeedCatalog() = withContext(Dispatchers.IO) {
        if (productDao.count() > 0) return@withContext
        val now = System.currentTimeMillis()
        productDao.insertAll(
            listOf(
                ProductEntity(
                    name = "Rk প্রিমিয়াম ওয়্যারলেস হেডসেট",
                    category = "গ্যাজেট ও অ্যাক্সেসরিজ",
                    priceTaka = 1850.0,
                    originalPriceTaka = 2400.0,
                    description = "ডিপ বেস ও নয়েজ রিডাকশন সুবিধাসহ আরামদায়ক ওয়্যারলেস হেডসেট। দীর্ঘ ব্যাটারি ব্যাকআপ ও স্মার্ট লুক।",
                    highlights = "ব্লুটুথ ৫.৩|৩০ ঘণ্টা ব্যাটারি|ফাস্ট চার্জিং|৬ মাস সাপোর্ট",
                    badge = "বেস্টসেলার",
                    drawableKey = "rk_hero",
                    inStock = true,
                    isFeatured = true,
                    createdAt = now - 10_000
                ),
                ProductEntity(
                    name = "মিনিমাল ম্যাট ব্ল্যাক ওয়াচ",
                    category = "ফ্যাশন ও লাইফস্টাইল",
                    priceTaka = 1490.0,
                    originalPriceTaka = 1950.0,
                    description = "ক্লাসিক গোল্ডেন ডায়াল ও নরম লেদার স্ট্র্যাপযুক্ত প্রিমিয়াম ঘড়ি—প্রতিদিনের ব্যবহার বা গিফটের জন্য দারুণ।",
                    highlights = "ওয়াটার রেজিস্ট্যান্ট|প্রিমিয়াম লেদার স্ট্র্যাপ|গিফট বক্সসহ",
                    badge = "অফার",
                    drawableKey = "rk_placeholder",
                    inStock = true,
                    isFeatured = true,
                    createdAt = now - 20_000
                ),
                ProductEntity(
                    name = "সিনেমাটিক কালার LUT প্যাক",
                    category = "ডিজিটাল ও লুটস",
                    priceTaka = 499.0,
                    originalPriceTaka = 799.0,
                    description = "ফটো ও ভিডিওর জন্য আর কে সানির হাতে তৈরি ১৫টি প্রফেশনাল সিনেম্যাটিক কালার প্রিসেট প্যাক।",
                    highlights = "১৫টি প্রো প্রিসেট|মোবাইল ও পিসি সাপোর্ট|ইনস্ট্যান্ট ডেলিভারি",
                    badge = "নতুন",
                    drawableKey = "lut",
                    inStock = true,
                    isFeatured = false,
                    createdAt = now - 30_000
                ),
                ProductEntity(
                    name = "লাক্সারি ব্ল্যাক গিফট বক্স সেট",
                    category = "হোম ও গিফট",
                    priceTaka = 990.0,
                    originalPriceTaka = 0.0,
                    description = "জন্মদিন, অ্যানিভার্সারি বা প্রিয়জনকে উপহার দেওয়ার জন্য সাজানো স্পেশাল ম্যাট-ব্ল্যাক গিফট প্যাক।",
                    highlights = "কাস্টম নোট কার্ড|প্রিমিয়াম প্যাকেজিং|দ্রুত ডেলিভারি",
                    badge = "নতুন",
                    drawableKey = "sample",
                    inStock = true,
                    isFeatured = false,
                    createdAt = now - 40_000
                )
            )
        )
    }

    suspend fun addProduct(product: ProductEntity): Long = withContext(Dispatchers.IO) {
        productDao.insert(product)
    }

    suspend fun updateProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        productDao.update(product)
    }

    suspend fun deleteProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        if (product.imagePath.isNotBlank()) {
            runCatching { File(product.imagePath).delete() }
        }
        cartDao.remove(product.id)
        productDao.delete(product)
    }

    suspend fun setFavorite(productId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        productDao.setFavorite(productId, isFavorite)
    }

    suspend fun setInStock(productId: Long, inStock: Boolean) = withContext(Dispatchers.IO) {
        productDao.setInStock(productId, inStock)
    }

    suspend fun addToCart(productId: Long, delta: Int = 1) = withContext(Dispatchers.IO) {
        val current = cartDao.getByProductId(productId)
        val nextQty = (current?.quantity ?: 0) + delta
        if (nextQty <= 0) {
            cartDao.remove(productId)
        } else {
            cartDao.upsert(CartItemEntity(productId = productId, quantity = nextQty))
        }
    }

    suspend fun removeFromCart(productId: Long) = withContext(Dispatchers.IO) {
        cartDao.remove(productId)
    }

    suspend fun clearCart() = withContext(Dispatchers.IO) {
        cartDao.clearAll()
    }

    suspend fun saveOrder(order: OrderEntity): Long = withContext(Dispatchers.IO) {
        orderDao.insert(order)
    }

    suspend fun deleteOrder(order: OrderEntity) = withContext(Dispatchers.IO) {
        orderDao.delete(order)
    }

    suspend fun importProductImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "rk_${UUID.randomUUID().toString().take(8)}_${safeName(uri)}"
            val target = File(productImagesDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            target.absolutePath
        }.getOrNull()
    }

    private fun safeName(uri: Uri): String {
        val raw = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        } ?: "img.jpg"
        return raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").takeLast(40)
    }
}
