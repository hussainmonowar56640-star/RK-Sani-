package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.color.ColorGradeState
import com.example.data.color.ColorMatrixEngine
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ProductEntity
import com.example.data.local.VaultFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

class StudioRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    private val productDao = db.productDao()
    private val vaultDao = db.vaultFileDao()
    private val chatDao = db.chatMessageDao()

    private val vaultDir: File get() = File(context.filesDir, "vault").apply { mkdirs() }
    private val productDir: File get() = File(context.filesDir, "products").apply { mkdirs() }
    private val chatDir: File get() = File(context.filesDir, "chat").apply { mkdirs() }

    val productsFlow: Flow<List<ProductEntity>> = productDao.observeAll()
    val vaultFilesFlow: Flow<List<VaultFileEntity>> = vaultDao.observeAll()
    val messagesFlow: Flow<List<ChatMessageEntity>> = chatDao.observeAll()

    suspend fun ensureStarterData() = withContext(Dispatchers.IO) {
        if (productDao.count() == 0) {
            productDao.insertAll(
                listOf(
                    ProductEntity(
                        name = "সানি সিনেমা LUT প্যাক (১৫টি)",
                        category = "প্রিসেট ও লুট",
                        priceTaka = 450.0,
                        description = "ফটো ও ভিডিওতে প্রফেশনাল গোল্ডেন আওয়ার, টিল-অরেঞ্জ ও মুডি সিনেমাটিক লুক দেওয়ার জন্য আর কে সানির এক্সক্লুসিভ কালার প্যাক।",
                        drawableKey = "img_product_lut",
                        inStock = true
                    ),
                    ProductEntity(
                        name = "রাইটার পোর্ট্রেট প্রিসেট বান্ডেল",
                        category = "প্রিসেট ও লুট",
                        priceTaka = 320.0,
                        description = "আউটডোর ও ইনডোর পোর্ট্রেট ছবির স্কিন টোন ন্যাচারাল ও উজ্জ্বল রাখার ১০টি বাছাই করা কালার প্রিসেট।",
                        drawableKey = "img_studio_sample",
                        inStock = true
                    ),
                    ProductEntity(
                        name = "স্টুডিও কালার গ্রেডিং ফুল গাইড",
                        category = "ডিজিটাল ফাইল",
                        priceTaka = 890.0,
                        description = "বাংলায় সহজে ফটো ও ভিডিও কালার এডিটিং শেখার কমপ্লিট ডিজিটাল টিউটোরিয়াল ও প্র্যাকটিস ফাইল।",
                        drawableKey = "img_studio_banner",
                        inStock = true
                    ),
                    ProductEntity(
                        name = "প্রফেশনাল কালার প্রিজম ও লেন্স সেট",
                        category = "ফটোগ্রাফি গিয়ার",
                        priceTaka = 1650.0,
                        description = "ক্রিয়েটিভ লেন্স ফ্লেয়ার ও রেইনবো রিফ্লেকশন তোলার জন্য ক্রিস্টাল গ্লাস প্রিজম ও ক্লিনিং কিট।",
                        drawableKey = "img_product_lut",
                        inStock = true
                    )
                )
            )
        }
        if (chatDao.count() == 0) {
            chatDao.insertAll(
                listOf(
                    ChatMessageEntity(
                        text = "আসসালামু আলাইকুম! আমি আর কে সানি। আমার স্টুডিওতে স্বাগতম — এখানে কোনো লগইন ছাড়াই ফটো-ভিডিও কালার করতে পারবেন, পছন্দের প্রোডাক্ট দেখতে পারবেন এবং জরুরি ফাইল চিরদিনের জন্য ভল্টে সেভ করে রাখতে পারবেন।",
                        isFromOwner = true,
                        tag = "স্বাগতম",
                        sentAt = System.currentTimeMillis() - 60_000L
                    ),
                    ChatMessageEntity(
                        text = "যেকোনো অর্ডার বা কালার এডিটিং সেবার জন্য নিচে লিখে জানান। (নোট: আপনার বার্তাগুলো এই ফোনেই সংরক্ষিত থাকে; বাইরে পাঠাতে উপরের শেয়ার বাটন ব্যবহার করুন।)",
                        isFromOwner = true,
                        tag = "সাধারণ",
                        sentAt = System.currentTimeMillis() - 30_000L
                    )
                )
            )
        }
    }

    // --- Products ---
    suspend fun saveProduct(
        existing: ProductEntity? = null,
        name: String,
        category: String,
        priceTaka: Double,
        description: String,
        inStock: Boolean,
        imageUri: Uri?
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val savedPath = if (imageUri != null) {
                copyUriToFolder(imageUri, productDir, "prod")
            } else {
                existing?.imagePath ?: ""
            }
            val entity = ProductEntity(
                id = existing?.id ?: 0,
                name = name.trim(),
                category = category.trim(),
                priceTaka = priceTaka,
                description = description.trim(),
                imagePath = savedPath,
                drawableKey = if (savedPath.isNotEmpty()) "" else (existing?.drawableKey ?: "img_product_lut"),
                inStock = inStock,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            if (existing == null) productDao.insert(entity) else {
                productDao.update(entity)
                existing.id
            }
        }
    }

    suspend fun deleteProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        if (product.imagePath.isNotEmpty()) {
            runCatching { File(product.imagePath).delete() }
        }
        productDao.delete(product)
    }

    // --- Permanent File Vault ---
    suspend fun importUriToVault(uri: Uri, note: String = ""): Result<VaultFileEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (displayName, mimeType) = resolveFileMeta(uri)
                val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-\\u0980-\\u09FF ]"), "_")
                    .ifBlank { "saved_file_${System.currentTimeMillis()}" }
                val dest = File(vaultDir, "${UUID.randomUUID().toString().take(8)}_$safeName")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                    }
                } ?: throw IllegalStateException("ফাইলটি পড়া যায়নি")

                val fileType = classifyMime(mimeType, safeName)
                val entity = VaultFileEntity(
                    displayName = displayName.ifBlank { safeName },
                    localPath = dest.absolutePath,
                    mimeType = mimeType,
                    fileType = fileType,
                    sizeBytes = dest.length(),
                    note = note.trim()
                )
                val id = vaultDao.insert(entity)
                entity.copy(id = id)
            }
        }

    suspend fun saveBitmapToVault(
        bitmap: Bitmap,
        grade: ColorGradeState,
        label: String
    ): Result<VaultFileEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val graded = ColorMatrixEngine.applyToBitmap(bitmap, grade)
            val fileName = "${label}_${System.currentTimeMillis()}.jpg"
            val dest = File(vaultDir, "${UUID.randomUUID().toString().take(8)}_$fileName")
            FileOutputStream(dest).use { out ->
                graded.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            if (graded !== bitmap) graded.recycle()

            val entity = VaultFileEntity(
                displayName = fileName,
                localPath = dest.absolutePath,
                mimeType = "image/jpeg",
                fileType = "image",
                sizeBytes = dest.length(),
                note = "কালার স্টুডিও (${grade.presetId}) থেকে সেভ করা"
            )
            val id = vaultDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun saveBitmapToGallery(
        bitmap: Bitmap,
        grade: ColorGradeState,
        label: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val graded = ColorMatrixEngine.applyToBitmap(bitmap, grade)
            val fileName = "${label}_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RK_Sani_Studio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("গ্যালারিতে সেভ করা যায়নি")
            resolver.openOutputStream(uri)?.use { out ->
                graded.compress(Bitmap.CompressFormat.JPEG, 94, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            if (graded !== bitmap) graded.recycle()
            uri
        }
    }

    suspend fun exportVaultFileToDownloads(entity: VaultFileEntity): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(entity.localPath)
                if (!src.exists()) throw IllegalStateException("মূল ফাইলটি পাওয়া যায়নি")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, entity.displayName)
                        put(MediaStore.Downloads.MIME_TYPE, entity.mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/RK_Sani_Vault")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("ডাউনলোডে সেভ করা যায়নি")
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(src).use { inp -> inp.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri
                } else {
                    val pubDir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        "RK_Sani_Vault"
                    ).apply { mkdirs() }
                    val dst = File(pubDir, entity.displayName)
                    src.copyTo(dst, overwrite = true)
                    buildShareUri(dst)
                }
            }
        }

    suspend fun toggleVaultPin(entity: VaultFileEntity) = withContext(Dispatchers.IO) {
        vaultDao.setPinned(entity.id, !entity.isPinned)
    }

    suspend fun updateVaultNote(id: Long, note: String) = withContext(Dispatchers.IO) {
        vaultDao.updateNote(id, note.trim())
    }

    suspend fun deleteVaultFile(entity: VaultFileEntity) = withContext(Dispatchers.IO) {
        runCatching { File(entity.localPath).delete() }
        vaultDao.delete(entity)
    }

    // --- Chat Messages ---
    suspend fun sendMessage(
        text: String,
        tag: String = "সাধারণ",
        attachmentUri: Uri? = null,
        existingVaultAttachment: VaultFileEntity? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            var attachPath = ""
            var attachName = ""
            var attachMime = ""

            if (existingVaultAttachment != null) {
                attachPath = existingVaultAttachment.localPath
                attachName = existingVaultAttachment.displayName
                attachMime = existingVaultAttachment.mimeType
            } else if (attachmentUri != null) {
                val (name, mime) = resolveFileMeta(attachmentUri)
                attachPath = copyUriToFolder(attachmentUri, chatDir, "msg")
                attachName = name
                attachMime = mime
            }

            chatDao.insert(
                ChatMessageEntity(
                    text = text.trim(),
                    isFromOwner = false,
                    attachmentPath = attachPath,
                    attachmentName = attachName,
                    attachmentMime = attachMime,
                    tag = tag
                )
            )
        }
    }

    suspend fun deleteMessage(msg: ChatMessageEntity) = withContext(Dispatchers.IO) {
        chatDao.delete(msg)
    }

    suspend fun clearChat() = withContext(Dispatchers.IO) {
        chatDao.clearAll()
        ensureStarterData()
    }

    // --- Share & Open Helpers ---
    fun buildShareUri(file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun shareFileIntent(entity: VaultFileEntity): Intent? {
        val file = File(entity.localPath)
        if (!file.exists()) return null
        val uri = buildShareUri(file)
        return Intent(Intent.ACTION_SEND).apply {
            type = entity.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, entity.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openFileIntent(entity: VaultFileEntity): Intent? {
        val file = File(entity.localPath)
        if (!file.exists()) return null
        val uri = buildShareUri(file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, entity.mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun shareTextIntent(text: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "আর কে সানি স্টুডিও বার্তা")
            putExtra(Intent.EXTRA_TEXT, text)
        }
    }

    private fun copyUriToFolder(uri: Uri, folder: File, prefix: String): String {
        val (_, mime) = resolveFileMeta(uri)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        val dst = File(folder, "${prefix}_${UUID.randomUUID().toString().take(8)}.$ext")
        context.contentResolver.openInputStream(uri)?.use { inp ->
            FileOutputStream(dst).use { out -> inp.copyTo(out) }
        }
        return dst.absolutePath
    }

    private fun resolveFileMeta(uri: Uri): Pair<String, String> {
        var name = "file_${System.currentTimeMillis()}"
        var mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val queried = cursor.getString(idx)
                    if (!queried.isNullOrBlank()) name = queried
                }
            }
        }
        if (mime == "application/octet-stream" && name.contains('.')) {
            val ext = name.substringAfterLast('.').lowercase()
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { mime = it }
        }
        return name to mime
    }

    private fun classifyMime(mime: String, name: String): String {
        val lower = mime.lowercase()
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            lower.startsWith("image/") || ext in listOf("jpg", "jpeg", "png", "webp", "gif") -> "image"
            lower.startsWith("video/") || ext in listOf("mp4", "mkv", "mov", "avi", "webm") -> "video"
            lower.startsWith("audio/") || ext in listOf("mp3", "wav", "m4a", "aac") -> "audio"
            else -> "document"
        }
    }
}
