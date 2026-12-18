package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiChatTurn
import com.example.data.ai.RkAiAssistantService
import com.example.data.cloud.LocalSessionStore
import com.example.data.cloud.LocalUserProfile
import com.example.data.cloud.OWNER_NAME
import com.example.data.cloud.OWNER_WHATSAPP_RAW
import com.example.data.local.CartItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.ProductEntity
import com.example.data.repository.RkShopsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

private const val TAG = "RkShopsVM"

data class CartProductLine(
    val product: ProductEntity,
    val quantity: Int
) {
    val lineTotal: Double get() = product.priceTaka * quantity
    val lineSavings: Double get() =
        if (product.originalPriceTaka > product.priceTaka) (product.originalPriceTaka - product.priceTaka) * quantity else 0.0
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

enum class ShopSortOption(val label: String) {
    NEWEST("নতুন"),
    PRICE_LOW("দাম: কম → বেশি"),
    PRICE_HIGH("দাম: বেশি → কম"),
    FAVORITES("পছন্দের তালিকা")
}

class RkShopsViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = RkShopsRepository(appContext)
    private val aiService = RkAiAssistantService()
    private val messageIdCounter = AtomicLong(10L)

    val products: StateFlow<List<ProductEntity>> = repository.productsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rawCart: StateFlow<List<CartItemEntity>> = repository.cartFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val orders: StateFlow<List<OrderEntity>> = repository.ordersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cartLines: StateFlow<List<CartProductLine>> = combine(products, rawCart) { prods, cart ->
        val byId = prods.associateBy { it.id }
        cart.mapNotNull { item ->
            byId[item.productId]?.let { CartProductLine(product = it, quantity = item.quantity) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cartCount: StateFlow<Int> = combine(cartLines) { arr ->
        arr[0].sumOf { it.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _profile = MutableStateFlow(LocalSessionStore.load(appContext))
    val profile: StateFlow<LocalUserProfile> = _profile.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _aiMessages = MutableStateFlow(
        listOf(
            AiChatTurn(
                id = 1L,
                text = "স্বাগতম Rk Shops-এ! আমি আপনার AI সাপোর্ট অ্যাসিস্ট্যান্ট। পণ্য, দাম, অর্ডার প্রক্রিয়া বা যেকোনো সমস্যার কথা আমাকে জিজ্ঞাসা করুন—আর সরাসরি কথা বলতে $OWNER_NAME-এর WhatsApp ($OWNER_WHATSAPP_RAW) সবসময় খোলা আছে।",
                isFromUser = false
            )
        )
    )
    val aiMessages: StateFlow<List<AiChatTurn>> = _aiMessages.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _pendingOwnerAddDialog = MutableStateFlow(false)
    val pendingOwnerAddDialog: StateFlow<Boolean> = _pendingOwnerAddDialog.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvent: SharedFlow<String> = _toastEvent.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeedCatalog()
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun requestOpenAddProduct() {
        if (!_profile.value.isOwnerUnlocked) {
            emitToast("শুধুমাত্র দোকানের মালিক নতুন পণ্য যোগ করতে পারবেন।")
            return
        }
        _selectedTab.value = 0
        _pendingOwnerAddDialog.value = true
    }

    fun consumePendingOwnerAddDialog() {
        _pendingOwnerAddDialog.value = false
    }

    fun unlockOwner(identity: String, pin: String): Boolean {
        val ok = LocalSessionStore.unlockOwner(appContext, identity, pin)
        if (ok) {
            _profile.value = LocalSessionStore.load(appContext)
            emitToast("স্বাগতম মালিক $OWNER_NAME! এখন আপনি পণ্য যোগ ও এডিট করতে পারবেন।")
        } else {
            emitToast("ইমেইল/নম্বর অথবা পিন মেলেনি। আবার চেষ্টা করুন।")
        }
        return ok
    }

    fun lockOwner() {
        LocalSessionStore.lockOwner(appContext)
        _profile.value = LocalSessionStore.load(appContext)
        emitToast("গ্রাহক মোড চালু হয়েছে। এখন আর পণ্য এডিট করা যাবে না।")
    }

    fun updateOwnerPin(newPin: String): Boolean {
        if (!_profile.value.isOwnerUnlocked) return false
        val ok = LocalSessionStore.setOwnerPin(appContext, newPin)
        emitToast(if (ok) "মালিকের নতুন পিন সেভ হয়েছে।" else "কমপক্ষে ৪ সংখ্যার পিন দিন।")
        return ok
    }

    fun saveCustomerProfile(name: String, contact: String, phone: String, address: String) {
        _profile.value = LocalSessionStore.saveCustomerProfile(appContext, name, contact, phone, address)
        emitToast("প্রোফাইল তথ্য সংরক্ষিত হয়েছে।")
    }

    // Owner-only product actions
    fun saveProduct(
        editing: ProductEntity?,
        name: String,
        category: String,
        priceTaka: Double,
        originalPriceTaka: Double,
        description: String,
        highlights: String,
        badge: String,
        inStock: Boolean,
        isFeatured: Boolean,
        pickedImageUri: Uri?
    ) {
        if (!_profile.value.isOwnerUnlocked) {
            emitToast("অনুমতি নেই: শুধুমাত্র মালিক পণ্য পরিবর্তন করতে পারবেন।")
            return
        }
        viewModelScope.launch {
            val savedPath = if (pickedImageUri != null) {
                repository.importProductImage(pickedImageUri) ?: editing?.imagePath.orEmpty()
            } else {
                editing?.imagePath.orEmpty()
            }
            val cleanName = name.trim()
            if (editing == null) {
                repository.addProduct(
                    ProductEntity(
                        name = cleanName,
                        category = category,
                        priceTaka = priceTaka,
                        originalPriceTaka = originalPriceTaka,
                        description = description.trim(),
                        highlights = highlights.trim(),
                        badge = badge.trim(),
                        imagePath = savedPath,
                        drawableKey = if (savedPath.isBlank()) "rk_placeholder" else "",
                        inStock = inStock,
                        isFeatured = isFeatured
                    )
                )
                emitToast("নতুন পণ্য '$cleanName' দোকানে যোগ হয়েছে।")
            } else {
                repository.updateProduct(
                    editing.copy(
                        name = cleanName,
                        category = category,
                        priceTaka = priceTaka,
                        originalPriceTaka = originalPriceTaka,
                        description = description.trim(),
                        highlights = highlights.trim(),
                        badge = badge.trim(),
                        imagePath = savedPath,
                        drawableKey = if (savedPath.isNotBlank()) "" else editing.drawableKey.ifBlank { "rk_placeholder" },
                        inStock = inStock,
                        isFeatured = isFeatured
                    )
                )
                emitToast("পণ্যের তথ্য আপডেট হয়েছে।")
            }
        }
    }

    fun toggleProductStock(product: ProductEntity) {
        if (!_profile.value.isOwnerUnlocked) {
            emitToast("শুধুমাত্র মালিক স্টক পরিবর্তন করতে পারবেন।")
            return
        }
        viewModelScope.launch {
            repository.setInStock(product.id, !product.inStock)
            emitToast(if (!product.inStock) "পণ্যটি এখন স্টকে আছে।" else "পণ্যটি স্টক শেষ হিসেবে চিহ্নিত।")
        }
    }

    fun deleteProduct(product: ProductEntity) {
        if (!_profile.value.isOwnerUnlocked) {
            emitToast("শুধুমাত্র মালিক পণ্য মুছে ফেলতে পারবেন।")
            return
        }
        viewModelScope.launch {
            repository.deleteProduct(product)
            emitToast("'${product.name}' মুছে ফেলা হয়েছে।")
        }
    }

    // Customer actions
    fun toggleFavorite(product: ProductEntity) {
        viewModelScope.launch {
            repository.setFavorite(product.id, !product.isFavorite)
            emitToast(if (!product.isFavorite) "পছন্দের তালিকায় যুক্ত হয়েছে।" else "পছন্দের তালিকা থেকে সরানো হয়েছে।")
        }
    }

    fun addToCart(product: ProductEntity, qty: Int = 1) {
        if (!product.inStock) {
            emitToast("দুঃখিত, এই পণ্যটি বর্তমানে স্টকে নেই।")
            return
        }
        viewModelScope.launch {
            repository.addToCart(product.id, qty)
            emitToast("'${product.name}' ব্যাগে যোগ হয়েছে।")
        }
    }

    fun changeCartQuantity(productId: Long, delta: Int) {
        viewModelScope.launch {
            repository.addToCart(productId, delta)
        }
    }

    fun removeFromCart(productId: Long) {
        viewModelScope.launch {
            repository.removeFromCart(productId)
            emitToast("পণ্যটি ব্যাগ থেকে সরানো হয়েছে।")
        }
    }

    fun buildSingleProductWhatsAppMessage(product: ProductEntity): String {
        val user = _profile.value
        val customerLine = if (user.name.isNotBlank()) "\nগ্রাহক: ${user.name}" else ""
        val phoneLine = if (user.phone.isNotBlank()) "\nফোন: ${user.phone}" else ""
        return buildString {
            append("আসসালামু আলাইকুম $OWNER_NAME ভাই,\n")
            append("আমি *Rk Shops* অ্যাপ থেকে নিচের পণ্যটি অর্ডার করতে চাই:\n\n")
            append("🛍 পণ্য: ${product.name}\n")
            append("📂 ক্যাটাগরি: ${product.category}\n")
            append("💰 মূল্য: ৳${product.priceTaka.toInt()}")
            append(customerLine)
            append(phoneLine)
            append("\n\nঅনুগ্রহ করে ডেলিভারি ও পেমেন্ট তথ্য জানাবেন। ধন্যবাদ!")
        }
    }

    fun placeCartOrder(
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        note: String,
        onReadyForWhatsApp: (String) -> Unit
    ) {
        val lines = cartLines.value
        if (lines.isEmpty()) {
            emitToast("আপনার ব্যাগ খালি। আগে পণ্য যোগ করুন।")
            return
        }
        val orderCode = "RKS-${Random.nextInt(1000, 9999)}"
        val total = lines.sumOf { it.lineTotal }
        val itemsSummary = lines.joinToString("\n") { line ->
            "• ${line.product.name} × ${line.quantity} = ৳${line.lineTotal.toInt()}"
        }
        val message = buildString {
            append("আসসালামু আলাইকুম $OWNER_NAME ভাই,\n")
            append("*Rk Shops* নতুন অর্ডার (#$orderCode)\n\n")
            append(itemsSummary)
            append("\n\n💰 মোট মূল্য: ৳${total.toInt()}")
            if (customerName.isNotBlank()) append("\n👤 নাম: ${customerName.trim()}")
            if (customerPhone.isNotBlank()) append("\n📞 ফোন: ${customerPhone.trim()}")
            if (deliveryAddress.isNotBlank()) append("\n📍 ঠিকানা: ${deliveryAddress.trim()}")
            if (note.isNotBlank()) append("\n📝 নোট: ${note.trim()}")
            append("\n\nঅনুগ্রহ করে অর্ডারটি কনফার্ম করে জানাবেন। ধন্যবাদ!")
        }

        viewModelScope.launch {
            _profile.value = LocalSessionStore.saveCustomerProfile(
                appContext,
                name = customerName,
                contact = _profile.value.contact,
                phone = customerPhone,
                address = deliveryAddress
            )
            repository.saveOrder(
                OrderEntity(
                    orderCode = orderCode,
                    customerName = customerName.trim().ifBlank { "গ্রাহক" },
                    customerPhone = customerPhone.trim(),
                    deliveryAddress = deliveryAddress.trim(),
                    note = note.trim(),
                    itemsSummary = itemsSummary,
                    totalTaka = total,
                    status = "WhatsApp-এ পাঠানো হয়েছে"
                )
            )
            repository.clearCart()
            emitToast("অর্ডার #$orderCode সেভ হয়েছে! WhatsApp খোলা হচ্ছে…")
            onReadyForWhatsApp(message)
        }
    }

    fun buildReorderMessage(order: OrderEntity): String {
        return buildString {
            append("আসসালামু আলাইকুম $OWNER_NAME ভাই,\n")
            append("*Rk Shops* অর্ডার (#${order.orderCode}) সম্পর্কে জানতে চাই:\n\n")
            append(order.itemsSummary)
            append("\n\n💰 মোট: ৳${order.totalTaka.toInt()}")
            if (order.customerName.isNotBlank()) append("\n👤 নাম: ${order.customerName}")
            if (order.customerPhone.isNotBlank()) append("\n📞 ফোন: ${order.customerPhone}")
            if (order.deliveryAddress.isNotBlank()) append("\n📍 ঠিকানা: ${order.deliveryAddress}")
        }
    }

    fun deleteOrder(order: OrderEntity) {
        viewModelScope.launch {
            repository.deleteOrder(order)
            emitToast("অর্ডার হিস্ট্রি থেকে মুছে ফেলা হয়েছে।")
        }
    }

    // Real Gemini AI Support Assistant (Firebase AI Logic with split-timeout failover)
    fun sendAiMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _aiState.value is AiUiState.Loading || _aiState.value is AiUiState.Streaming) {
            return
        }
        val priorHistory = _aiMessages.value
        val userTurn = AiChatTurn(
            id = messageIdCounter.incrementAndGet(),
            text = prompt,
            isFromUser = true
        )
        _aiMessages.value = priorHistory + userTurn
        _aiState.value = AiUiState.Loading

        viewModelScope.launch {
            try {
                val reply = aiService.streamReply(
                    context = appContext,
                    history = priorHistory,
                    userMessage = prompt,
                    products = products.value,
                    onChunk = { accumulated ->
                        _aiState.value = AiUiState.Streaming(accumulated)
                    }
                )
                if (reply.isNotBlank()) {
                    _aiMessages.value = _aiMessages.value + AiChatTurn(
                        id = messageIdCounter.incrementAndGet(),
                        text = reply.trim(),
                        isFromUser = false
                    )
                    _aiState.value = AiUiState.Idle
                } else {
                    val emptyMsg = "এই মুহূর্তে উত্তর পাওয়া যায়নি। আবার চেষ্টা করুন অথবা WhatsApp ($OWNER_WHATSAPP_RAW)-এ নক করুন।"
                    _aiMessages.value = _aiMessages.value + AiChatTurn(
                        id = messageIdCounter.incrementAndGet(),
                        text = emptyMsg,
                        isFromUser = false,
                        isError = true
                    )
                    _aiState.value = AiUiState.Error(emptyMsg)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI support request timed out", e)
                val msg = "সময় শেষ হয়েছে। ইন্টারনেট চেক করে আবার চেষ্টা করুন বা WhatsApp ($OWNER_WHATSAPP_RAW)-এ যোগাযোগ করুন।"
                _aiMessages.value = _aiMessages.value + AiChatTurn(
                    id = messageIdCounter.incrementAndGet(),
                    text = msg,
                    isFromUser = false,
                    isError = true
                )
                _aiState.value = AiUiState.Error(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI support request failed", e)
                val detail = e.localizedMessage?.take(140) ?: "অজানা ত্রুটি"
                val msg = "AI সাপোর্টে এই মুহূর্তে সংযোগ করা যায়নি ($detail)। অনুগ্রহ করে পরে চেষ্টা করুন অথবা সরাসরি WhatsApp ($OWNER_WHATSAPP_RAW)-এ মেসেজ দিন।"
                _aiMessages.value = _aiMessages.value + AiChatTurn(
                    id = messageIdCounter.incrementAndGet(),
                    text = msg,
                    isFromUser = false,
                    isError = true
                )
                _aiState.value = AiUiState.Error(msg)
            }
        }
    }

    fun resetAiChat() {
        _aiState.value = AiUiState.Idle
        _aiMessages.value = listOf(
            AiChatTurn(
                id = messageIdCounter.incrementAndGet(),
                text = "নতুন চ্যাট শুরু হয়েছে! Rk Shops-এর পণ্য, দাম, ডেলিভারি বা যেকোনো সহায়তায় আমাকে প্রশ্ন করুন।",
                isFromUser = false
            )
        )
    }

    fun emitToast(message: String) {
        _toastEvent.tryEmit(message)
    }
}
