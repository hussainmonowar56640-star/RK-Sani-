package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.cloud.ChatThreadModel
import com.example.data.cloud.CloudMessageModel
import com.example.data.cloud.CloudProductModel
import com.example.data.cloud.CloudStudioRepository
import com.example.data.color.ColorGradeState
import com.example.data.color.ColorMatrixEngine
import com.example.data.color.ColorPreset
import com.example.data.local.AppDatabase
import com.example.data.local.VaultFileEntity
import com.example.data.repository.StudioRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StudioTab(val label: String) {
    STUDIO("স্টুডিও"),
    SHOP("দোকান"),
    VAULT("ভল্ট"),
    CHAT("মেসেজ")
}

enum class ColorMediaMode(val label: String) {
    PHOTO("ফটো কালার"),
    VIDEO("ভিডিও কালার")
}

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(
    private val appContext: Application,
    val currentUserId: String
) : ViewModel() {
    private val localRepo = StudioRepository(
        appContext,
        AppDatabase.getInstance(appContext)
    )
    private val cloudRepo = CloudStudioRepository(appContext)

    val isOwner: Boolean = cloudRepo.isCurrentUserOwner()
    val userDisplayName: String = Firebase.auth.currentUser?.displayName
        ?: Firebase.auth.currentUser?.email?.substringBefore("@")
        ?: "ব্যবহারকারী"
    val userEmail: String = Firebase.auth.currentUser?.email ?: ""

    // Theme & Navigation
    private val _isDarkTheme = MutableStateFlow(true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _activeTab = MutableStateFlow(StudioTab.STUDIO)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    // Snackbar Events
    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    // Studio Color Editor State
    private val _mediaMode = MutableStateFlow(ColorMediaMode.PHOTO)
    val mediaMode: StateFlow<ColorMediaMode> = _mediaMode.asStateFlow()

    private val _selectedPhotoUri = MutableStateFlow<Uri?>(null)
    val selectedPhotoUri: StateFlow<Uri?> = _selectedPhotoUri.asStateFlow()

    private val _selectedVideoUri = MutableStateFlow<Uri?>(null)
    val selectedVideoUri: StateFlow<Uri?> = _selectedVideoUri.asStateFlow()

    private val _photoBitmap = MutableStateFlow<Bitmap?>(null)
    val photoBitmap: StateFlow<Bitmap?> = _photoBitmap.asStateFlow()

    private val _colorGrade = MutableStateFlow(ColorGradeState())
    val colorGrade: StateFlow<ColorGradeState> = _colorGrade.asStateFlow()

    private val _isSavingMedia = MutableStateFlow(false)
    val isSavingMedia: StateFlow<Boolean> = _isSavingMedia.asStateFlow()

    // Shop State
    private val _shopSearch = MutableStateFlow("")
    val shopSearch: StateFlow<String> = _shopSearch.asStateFlow()

    private val _shopCategory = MutableStateFlow("সব")
    val shopCategory: StateFlow<String> = _shopCategory.asStateFlow()

    // Vault State
    private val _vaultFilter = MutableStateFlow("সব")
    val vaultFilter: StateFlow<String> = _vaultFilter.asStateFlow()

    // Chat State (Customer uses own UID; Owner selects customer thread from inbox)
    private val _activeThreadId = MutableStateFlow(if (isOwner) "" else currentUserId)
    val activeThreadId: StateFlow<String> = _activeThreadId.asStateFlow()

    private val _chatDraft = MutableStateFlow("")
    val chatDraft: StateFlow<String> = _chatDraft.asStateFlow()

    private val _chatTag = MutableStateFlow("সাধারণ")
    val chatTag: StateFlow<String> = _chatTag.asStateFlow()

    // Local Vault Flow
    val vaultFiles: StateFlow<List<VaultFileEntity>> = localRepo.vaultFilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Cloud Products StateFlow (Two-tier safe error unwrapping)
    val cloudProductsState: StateFlow<CloudUiState<List<CloudProductModel>>> =
        cloudRepo.observeCloudProducts()
            .map<List<CloudProductModel>, CloudUiState<List<CloudProductModel>>> { CloudUiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(CloudUiState.Error((fe ?: error).message ?: "পণ্য লোড করা যায়নি"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    // Cloud Threads StateFlow (Owner sees all; Customer sees own)
    val threadsState: StateFlow<CloudUiState<List<ChatThreadModel>>> =
        cloudRepo.observeThreads()
            .map<List<ChatThreadModel>, CloudUiState<List<ChatThreadModel>>> { CloudUiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(CloudUiState.Error((fe ?: error).message ?: "মেসেজ তালিকা লোড করা যায়নি"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    // Cloud Messages StateFlow for active thread
    val messagesState: StateFlow<CloudUiState<List<CloudMessageModel>>> =
        _activeThreadId
            .flatMapLatest { threadId ->
                if (threadId.isBlank()) {
                    flowOf(CloudUiState.Success(emptyList()))
                } else {
                    cloudRepo.observeMessages(threadId)
                        .map<List<CloudMessageModel>, CloudUiState<List<CloudMessageModel>>> {
                            CloudUiState.Success(it)
                        }
                        .catch { error ->
                            val fe = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fe == null && error is CancellationException) throw error
                            emit(CloudUiState.Error((fe ?: error).message ?: "মেসেজ লোড করা যায়নি"))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CloudUiState.Loading)

    init {
        viewModelScope.launch {
            loadSampleBitmap()
            cloudRepo.syncUserProfile()
            if (isOwner) {
                cloudRepo.seedStarterProductsIfOwnerEmpty()
            }
        }
    }

    fun toggleTheme() {
        _isDarkTheme.value = !_isDarkTheme.value
    }

    fun selectTab(tab: StudioTab) {
        _activeTab.value = tab
    }

    fun setMediaMode(mode: ColorMediaMode) {
        _mediaMode.value = mode
    }

    fun setPhotoUri(uri: Uri?) {
        _selectedPhotoUri.value = uri
        if (uri == null) {
            viewModelScope.launch { loadSampleBitmap() }
            return
        }
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                ColorMatrixEngine.decodeSampledBitmap(appContext, uri, maxDim = 1600)
            }
            if (decoded != null) {
                _photoBitmap.value = decoded
                _mediaMode.value = ColorMediaMode.PHOTO
                emitToast("ছবি লোড হয়েছে — এখন কালার এডিট করুন")
            } else {
                emitToast("ছবিটি পড়া যায়নি, অন্য ছবি নির্বাচন করুন")
            }
        }
    }

    fun setVideoUri(uri: Uri?) {
        _selectedVideoUri.value = uri
        if (uri != null) {
            _mediaMode.value = ColorMediaMode.VIDEO
            emitToast("ভিডিও লোড হয়েছে — লাইভ কালার প্রিভিউ চালু")
        }
    }

    private suspend fun loadSampleBitmap() {
        val sample = withContext(Dispatchers.IO) {
            BitmapFactory.decodeResource(appContext.resources, R.drawable.img_studio_sample)
        }
        _photoBitmap.value = sample
    }

    fun applyPreset(preset: ColorPreset) {
        _colorGrade.value = preset.state
    }

    fun updateGrade(transform: (ColorGradeState) -> ColorGradeState) {
        _colorGrade.value = transform(_colorGrade.value).copy(presetId = "custom")
    }

    fun resetGrade() {
        _colorGrade.value = ColorGradeState()
    }

    fun saveGradedPhotoToGallery() {
        val bmp = _photoBitmap.value ?: return
        if (_isSavingMedia.value) return
        _isSavingMedia.value = true
        viewModelScope.launch {
            val result = localRepo.saveBitmapToGallery(bmp, _colorGrade.value, "rksani_color")
            _isSavingMedia.value = false
            result.onSuccess {
                emitToast("কালার করা ছবি গ্যালারিতে সেভ হয়েছে!")
            }.onFailure {
                emitToast("গ্যালারিতে সেভ করা যায়নি")
            }
        }
    }

    fun saveCurrentMediaToVault() {
        if (_isSavingMedia.value) return
        _isSavingMedia.value = true
        viewModelScope.launch {
            if (_mediaMode.value == ColorMediaMode.VIDEO && _selectedVideoUri.value != null) {
                val res = localRepo.importUriToVault(
                    _selectedVideoUri.value!!,
                    note = "ভিডিও কালার প্রিভিউ (${_colorGrade.value.presetId})"
                )
                _isSavingMedia.value = false
                res.onSuccess {
                    emitToast("ভিডিও স্থায়ীভাবে ভল্টে সেভ হয়েছে!")
                }.onFailure {
                    emitToast("ভল্টে সেভ করা যায়নি")
                }
            } else {
                val bmp = _photoBitmap.value
                if (bmp == null) {
                    _isSavingMedia.value = false
                    return@launch
                }
                val res = localRepo.saveBitmapToVault(bmp, _colorGrade.value, "rksani_vault")
                _isSavingMedia.value = false
                res.onSuccess {
                    emitToast("ছবি চিরদিনের জন্য ভল্টে সেভ হয়েছে!")
                }.onFailure {
                    emitToast("ভল্টে সেভ করা যায়নি")
                }
            }
        }
    }

    // --- Cloud Shop Actions ---
    fun setShopSearch(query: String) {
        _shopSearch.value = query
    }

    fun setShopCategory(category: String) {
        _shopCategory.value = category
    }

    fun saveProduct(
        existing: CloudProductModel? = null,
        name: String,
        category: String,
        priceTaka: Double,
        description: String,
        inStock: Boolean,
        drawableKey: String = "img_product_lut"
    ) {
        viewModelScope.launch {
            val res = cloudRepo.saveCloudProduct(
                existing = existing,
                name = name,
                category = category,
                priceTaka = priceTaka,
                description = description,
                inStock = inStock,
                drawableKey = drawableKey
            )
            res.onSuccess {
                emitToast(if (existing == null) "নতুন পণ্য ক্লাউড শপে যোগ হয়েছে!" else "পণ্য আপডেট হয়েছে!")
            }.onFailure {
                emitToast("পণ্য সেভ করা যায়নি: ${it.localizedMessage ?: "ত্রুটি"}")
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            val res = cloudRepo.deleteCloudProduct(productId)
            res.onSuccess {
                emitToast("পণ্য মুছে ফেলা হয়েছে")
            }.onFailure {
                emitToast("পণ্য মুছে ফেলা যায়নি")
            }
        }
    }

    fun orderProductViaChat(product: CloudProductModel) {
        val priceText = if (product.priceTaka % 1.0 == 0.0) "৳${product.priceTaka.toLong()}" else "৳${product.priceTaka}"
        _chatDraft.value = "আসসালামু আলাইকুম আর কে সানি ভাই, আমি \"${product.name}\" ($priceText) পণ্যটি অর্ডার করতে চাই। বিস্তারিত জানাবেন প্লিজ।"
        _chatTag.value = "অর্ডার"
        if (!isOwner) _activeThreadId.value = currentUserId
        _activeTab.value = StudioTab.CHAT
    }

    // --- Local Permanent Vault Actions ---
    fun setVaultFilter(filter: String) {
        _vaultFilter.value = filter
    }

    fun importFileToVault(uri: Uri, note: String = "") {
        viewModelScope.launch {
            val res = localRepo.importUriToVault(uri, note)
            res.onSuccess {
                emitToast("\"${it.displayName}\" চিরদিনের জন্য ভল্টে সেভ হয়েছে!")
            }.onFailure {
                emitToast("ফাইলটি ভল্টে সেভ করা যায়নি")
            }
        }
    }

    fun toggleVaultPin(entity: VaultFileEntity) {
        viewModelScope.launch { localRepo.toggleVaultPin(entity) }
    }

    fun updateVaultNote(id: Long, note: String) {
        viewModelScope.launch {
            localRepo.updateVaultNote(id, note)
            emitToast("নোট আপডেট হয়েছে")
        }
    }

    fun exportVaultFile(entity: VaultFileEntity) {
        viewModelScope.launch {
            val res = localRepo.exportVaultFileToDownloads(entity)
            res.onSuccess {
                emitToast("ফাইলটি Downloads/RK_Sani_Vault ফোল্ডারে কপি হয়েছে!")
            }.onFailure {
                emitToast("ফাইল কপি করা যায়নি")
            }
        }
    }

    fun deleteVaultFile(entity: VaultFileEntity) {
        viewModelScope.launch {
            localRepo.deleteVaultFile(entity)
            emitToast("ফাইল ভল্ট থেকে মুছে ফেলা হয়েছে")
        }
    }

    fun buildShareFileIntent(entity: VaultFileEntity): Intent? = localRepo.shareFileIntent(entity)
    fun buildOpenFileIntent(entity: VaultFileEntity): Intent? = localRepo.openFileIntent(entity)
    fun buildShareTextIntent(text: String): Intent = localRepo.shareTextIntent(text)

    // --- Cloud Chat & Owner Inbox Actions ---
    fun openThread(threadId: String) {
        _activeThreadId.value = threadId
        if (isOwner && threadId.isNotBlank()) {
            viewModelScope.launch {
                cloudRepo.markThreadReadByOwner(threadId)
            }
        }
    }

    fun closeOwnerThread() {
        if (isOwner) {
            _activeThreadId.value = ""
        }
    }

    fun setChatDraft(text: String) {
        _chatDraft.value = text
    }

    fun sendChatMessage(text: String) {
        val targetThread = _activeThreadId.value
        if (targetThread.isBlank() || text.isBlank()) return
        val tag = _chatTag.value.takeIf { it != "সাধারণ" }
        viewModelScope.launch {
            val res = cloudRepo.sendCloudMessage(
                threadId = targetThread,
                text = text,
                tag = tag
            )
            res.onSuccess {
                _chatDraft.value = ""
                _chatTag.value = "সাধারণ"
            }.onFailure {
                emitToast("মেসেজ পাঠানো যায়নি: ${it.localizedMessage ?: "ইন্টারনেট যাচাই করুন"}")
            }
        }
    }

    fun deleteChatMessage(messageId: String) {
        val targetThread = _activeThreadId.value
        if (targetThread.isBlank()) return
        viewModelScope.launch {
            val res = cloudRepo.deleteCloudMessage(targetThread, messageId)
            res.onFailure { emitToast("মেসেজ মুছে ফেলা যায়নি") }
        }
    }

    fun notifyMessage(text: String) {
        emitToast(text)
    }

    private fun emitToast(text: String) {
        _toastMessage.tryEmit(text)
    }

    class Factory(
        private val appContext: Application,
        private val userId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(appContext, userId) as T
        }
    }
}
