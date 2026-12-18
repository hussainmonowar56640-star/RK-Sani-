package com.example.data.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudStudioRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUser() = auth.currentUser
        ?: throw IllegalStateException("Google লগইন ছাড়া ক্লাউড ডেটা ব্যবহার করা যাবে না।")

    private fun requireUserId(): String = requireUser().uid

    fun isCurrentUserOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(OWNER_EMAIL, ignoreCase = true)
    }

    // --- User Profile ---
    suspend fun syncUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("লগইন নেই"))
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            val name = (user.displayName ?: user.email?.substringBefore("@") ?: "ব্যবহারকারী").take(80)
            val email = (user.email ?: "").take(120)
            val photoUrl = user.photoUrl?.toString()?.take(500)

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to name,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to name,
                    "email" to email,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (photoUrl != null) updateMap["photoUrl"] = photoUrl
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Chat Threads (Customer sees own thread; Owner sees ALL threads!) ---
    fun observeThreads(): Flow<List<ChatThreadModel>> = flow {
        val uid = requireUserId()
        val isOwner = isCurrentUserOwner()
        val path = "threads"
        val query: Query = if (isOwner) {
            db.collection(path).orderBy("updatedAt", Query.Direction.DESCENDING)
        } else {
            db.collection(path).whereEqualTo("customerUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatThreadModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(threadId: String): Flow<List<CloudMessageModel>> = flow {
        val uid = requireUserId()
        val safeThreadId = threadId.ifBlank { uid }
        val path = "threads/$safeThreadId/messages"
        emitAll(
            db.collection("threads")
                .document(safeThreadId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudMessageModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendCloudMessage(
        threadId: String,
        text: String,
        tag: String? = null
    ): Result<Unit> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("মেসেজ খালি রাখা যাবে না"))
        val safeText = cleaned.take(2000)
        val safePreview = cleaned.take(500)
        val path = "threads/$threadId/messages"

        return try {
            val user = requireUser()
            val isOwner = isCurrentUserOwner()
            val role = if (isOwner) "owner" else "customer"
            val senderName = if (isOwner) {
                "আর কে সানি"
            } else {
                (user.displayName ?: user.email?.substringBefore("@") ?: "গ্রাহক").take(80)
            }

            val threadRef = db.collection("threads").document(threadId)
            val msgRef = threadRef.collection("messages").document()

            val msgPayload = mapOf(
                "customerUid" to threadId,
                "senderUid" to user.uid,
                "senderName" to senderName,
                "senderRole" to role,
                "text" to safeText,
                "tag" to tag?.take(40)?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(msgPayload).await()

            val threadSnap = threadRef.get().await()
            if (!threadSnap.exists() && !isOwner && threadId == user.uid) {
                threadRef.set(
                    mapOf(
                        "customerUid" to user.uid,
                        "customerName" to senderName,
                        "customerEmail" to (user.email ?: "").take(120),
                        "lastMessage" to safePreview,
                        "lastSenderRole" to "customer",
                        "unreadByOwner" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (threadSnap.exists()) {
                val updates = if (isOwner) {
                    mapOf(
                        "lastMessage" to safePreview,
                        "lastSenderRole" to "owner",
                        "unreadByOwner" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                } else {
                    mapOf(
                        "customerName" to senderName,
                        "customerEmail" to (user.email ?: "").take(120),
                        "lastMessage" to safePreview,
                        "lastSenderRole" to "customer",
                        "unreadByOwner" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                }
                threadRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markThreadReadByOwner(threadId: String): Result<Unit> {
        if (!isCurrentUserOwner()) return Result.success(Unit)
        val path = "threads/$threadId"
        return try {
            val threadRef = db.collection("threads").document(threadId)
            val snap = threadRef.get().await()
            if (snap.exists()) {
                val lastMsg = snap.getString("lastMessage") ?: ""
                val lastRole = snap.getString("lastSenderRole") ?: "customer"
                threadRef.update(
                    mapOf(
                        "lastMessage" to lastMsg,
                        "lastSenderRole" to lastRole,
                        "unreadByOwner" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMessage(threadId: String, messageId: String): Result<Unit> {
        val path = "threads/$threadId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("threads").document(threadId).collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Cloud Shop Products ---
    fun observeCloudProducts(): Flow<List<CloudProductModel>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudProductModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCloudProduct(
        existing: CloudProductModel? = null,
        name: String,
        category: String,
        priceTaka: Double,
        description: String,
        inStock: Boolean,
        drawableKey: String = "img_product_lut"
    ): Result<Unit> {
        val path = if (existing == null) "products" else "products/${existing.id}"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(120)
            val safeCat = category.trim().take(60)
            val safeDesc = description.trim().take(1000)
            val safePrice = priceTaka.coerceIn(0.0, 10_000_000.0)
            require(safeName.isNotEmpty() && safeCat.isNotEmpty()) { "নাম ও ক্যাটাগরি প্রয়োজন" }

            if (existing == null) {
                val docRef = db.collection("products").document()
                val payload = mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "category" to safeCat,
                    "priceTaka" to safePrice,
                    "description" to safeDesc,
                    "drawableKey" to drawableKey.take(60),
                    "inStock" to inStock,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = db.collection("products").document(existing.id)
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "category" to safeCat,
                        "priceTaka" to safePrice,
                        "description" to safeDesc,
                        "drawableKey" to (existing.drawableKey ?: drawableKey).take(60),
                        "inStock" to inStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterProductsIfOwnerEmpty() {
        if (!isCurrentUserOwner()) return
        runCatching {
            val snap = db.collection("products").limit(1).get().await()
            if (snap.isEmpty) {
                val starters = listOf(
                    Triple("সানি সিনেমা LUT প্যাক (১৫টি)", "প্রিসেট ও লুট", 450.0 to "ফটো ও ভিডিওতে প্রফেশনাল গোল্ডেন আওয়ার ও সিনেমাটিক লুক দেওয়ার এক্সক্লুসিভ কালার প্যাক।"),
                    Triple("রাইটার পোর্ট্রেট প্রিসেট বান্ডেল", "প্রিসেট ও লুট", 320.0 to "আউটডোর ও ইনডোর পোর্ট্রেটের স্কিন টোন ন্যাচারাল রাখার বাছাই করা ১০টি প্রিসেট।"),
                    Triple("স্টুডিও কালার গ্রেডিং ফুল গাইড", "ডিজিটাল ফাইল", 890.0 to "বাংলায় সহজে ফটো ও ভিডিও কালার এডিটিং শেখার কমপ্লিট টিউটোরিয়াল ফাইল।"),
                    Triple("প্রফেশনাল কালার প্রিজম ও লেন্স সেট", "ফটোগ্রাফি গিয়ার", 1650.0 to "ক্রিয়েটিভ লেন্স ফ্লেয়ার ও রিফ্লেকশন তোলার জন্য ক্রিস্টাল গ্লাস প্রিজম কিট।")
                )
                starters.forEachIndexed { idx, (name, cat, priceDesc) ->
                    val key = when (idx) {
                        1 -> "img_studio_sample"
                        2 -> "img_studio_banner"
                        else -> "img_product_lut"
                    }
                    saveCloudProduct(
                        name = name,
                        category = cat,
                        priceTaka = priceDesc.first,
                        description = priceDesc.second,
                        inStock = true,
                        drawableKey = key
                    )
                }
            }
        }
    }
}
