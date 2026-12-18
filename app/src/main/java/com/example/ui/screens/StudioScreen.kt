package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.cloud.WhatsAppHelper
import com.example.data.color.ColorGradeState
import com.example.data.color.ColorMatrixEngine
import com.example.data.color.ColorPreset
import com.example.data.color.ColorPresets
import com.example.ui.CloudUiState
import com.example.ui.ColorMediaMode
import com.example.ui.StudioTab
import com.example.ui.StudioViewModel
import com.example.ui.components.OwnerBadgeChip
import com.example.ui.components.StudioPillTag
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val mediaMode by viewModel.mediaMode.collectAsStateWithLifecycle()
    val photoBitmap by viewModel.photoBitmap.collectAsStateWithLifecycle()
    val selectedVideoUri by viewModel.selectedVideoUri.collectAsStateWithLifecycle()
    val grade by viewModel.colorGrade.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingMedia.collectAsStateWithLifecycle()
    val productsState by viewModel.cloudProductsState.collectAsStateWithLifecycle()
    val vaultFiles by viewModel.vaultFiles.collectAsStateWithLifecycle()
    val productCount = (productsState as? CloudUiState.Success)?.data?.size ?: 0

    var showOriginal by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.setPhotoUri(uri)
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.setVideoUri(uri)
    }

    val activeFilter = remember(grade, showOriginal) {
        if (showOriginal) null else ColorMatrixEngine.buildComposeColorFilter(grade)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Header
        item {
            StudioHeroCard(
                isDark = isDark,
                productCount = productCount,
                vaultCount = vaultFiles.size,
                isOwner = viewModel.isOwner,
                onToggleTheme = viewModel::toggleTheme,
                onSignOut = { performSignOut(credentialManager, scope) },
                onWhatsApp = {
                    WhatsAppHelper.openOwnerWhatsApp(
                        context,
                        "আসসালামু আলাইকুম আর কে সানি ভাই, আমি আপনার স্টুডিও অ্যাপ থেকে যোগাযোগ করছি।"
                    )
                },
                onJumpTab = viewModel::selectTab
            )
        }

        // Photo / Video Mode Switcher
        item {
            ModeSwitcherRow(
                current = mediaMode,
                onSelect = viewModel::setMediaMode
            )
        }

        // Interactive Preview Stage
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    AnimatedContent(
                        targetState = mediaMode,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "media_stage"
                    ) { mode ->
                        if (mode == ColorMediaMode.PHOTO) {
                            PhotoPreviewStage(
                                bitmap = photoBitmap,
                                colorFilter = activeFilter,
                                vignette = if (showOriginal) 0f else grade.vignette,
                                showOriginal = showOriginal,
                                onToggleCompare = { showOriginal = !showOriginal },
                                onHoldCompare = { showOriginal = it }
                            )
                        } else {
                            VideoPreviewStage(
                                videoUri = selectedVideoUri,
                                grade = if (showOriginal) ColorGradeState() else grade,
                                onPickVideo = {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Picker & Reset Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (mediaMode == ColorMediaMode.PHOTO) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } else {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_pick_media_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (mediaMode == ColorMediaMode.PHOTO) {
                                    Icons.Rounded.PhotoLibrary
                                } else {
                                    Icons.Rounded.VideoLibrary
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (mediaMode == ColorMediaMode.PHOTO) "ছবি বাছাই" else "ভিডিও বাছাই",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (mediaMode == ColorMediaMode.PHOTO) {
                            OutlinedButton(
                                onClick = { viewModel.setPhotoUri(null) },
                                modifier = Modifier.testTag("studio_sample_button"),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "নমুনা ছবি",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("নমুনা", maxLines = 1)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            IconButton(
                                onClick = {
                                    showOriginal = false
                                    viewModel.resetGrade()
                                },
                                modifier = Modifier.testTag("studio_reset_colors_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "কালার রিসেট",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (mediaMode == ColorMediaMode.VIDEO) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ভিডিওর ওপর লাইভ কালার প্রিভিউ চালু আছে। মূল ভিডিও ভল্টে চিরদিন সেভ করতে পারেন।",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Preset Strips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "কালার প্রিসেট",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    StudioPillTag(
                        text = ColorPresets.all.firstOrNull { it.id == grade.presetId }?.label ?: "কাস্টম",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ColorPresets.all, key = { it.id }) { preset ->
                        PresetThumbnailCard(
                            preset = preset,
                            isSelected = grade.presetId == preset.id,
                            previewBitmap = photoBitmap,
                            onClick = {
                                showOriginal = false
                                viewModel.applyPreset(preset)
                            }
                        )
                    }
                }
            }
        }

        // Manual Color Adjustment Sliders
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ম্যানুয়াল কালার কন্ট্রোল",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    StudioSliderRow(
                        label = "উজ্জ্বলতা",
                        valueText = grade.brightness.roundToInt().toString(),
                        value = grade.brightness,
                        valueRange = -100f..100f,
                        icon = Icons.Rounded.Brightness6,
                        accent = MaterialTheme.colorScheme.primary,
                        onValueChange = { v -> viewModel.updateGrade { it.copy(brightness = v) } }
                    )
                    StudioSliderRow(
                        label = "কনট্রাস্ট",
                        valueText = "${(grade.contrast * 100).roundToInt()}%",
                        value = grade.contrast,
                        valueRange = 0.5f..1.8f,
                        icon = Icons.Rounded.Contrast,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onValueChange = { v -> viewModel.updateGrade { it.copy(contrast = v) } }
                    )
                    StudioSliderRow(
                        label = "স্যাচুরেশন",
                        valueText = "${(grade.saturation * 100).roundToInt()}%",
                        value = grade.saturation,
                        valueRange = 0f..2f,
                        icon = Icons.Rounded.Palette,
                        accent = MaterialTheme.colorScheme.secondary,
                        onValueChange = { v -> viewModel.updateGrade { it.copy(saturation = v) } }
                    )
                    StudioSliderRow(
                        label = "উষ্ণতা",
                        valueText = grade.warmth.roundToInt().toString(),
                        value = grade.warmth,
                        valueRange = -100f..100f,
                        icon = Icons.Rounded.WbSunny,
                        accent = MaterialTheme.colorScheme.primary,
                        onValueChange = { v -> viewModel.updateGrade { it.copy(warmth = v) } }
                    )
                    StudioSliderRow(
                        label = "রঙের টোন",
                        valueText = grade.tint.roundToInt().toString(),
                        value = grade.tint,
                        valueRange = -100f..100f,
                        icon = Icons.Rounded.Gradient,
                        accent = MaterialTheme.colorScheme.secondary,
                        onValueChange = { v -> viewModel.updateGrade { it.copy(tint = v) } }
                    )
                    StudioSliderRow(
                        label = "ভিনেট",
                        valueText = "${(grade.vignette * 100).roundToInt()}%",
                        value = grade.vignette,
                        valueRange = 0f..1f,
                        icon = Icons.Rounded.AutoAwesome,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onValueChange = { v -> viewModel.updateGrade { it.copy(vignette = v) } }
                    )
                }
            }
        }

        // Save Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (mediaMode == ColorMediaMode.PHOTO) {
                    Button(
                        onClick = viewModel::saveGradedPhotoToGallery,
                        enabled = !isSaving && photoBitmap != null,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("studio_save_gallery_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("গ্যালারিতে সেভ", maxLines = 1)
                    }
                }

                Button(
                    onClick = viewModel::saveCurrentMediaToVault,
                    enabled = !isSaving && (mediaMode == ColorMediaMode.PHOTO && photoBitmap != null || selectedVideoUri != null),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("studio_save_vault_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderSpecial,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ভল্টে সেভ", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StudioHeroCard(
    isDark: Boolean,
    productCount: Int,
    vaultCount: Int,
    isOwner: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    onWhatsApp: () -> Unit,
    onJumpTab: (StudioTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_banner),
            contentDescription = "আর কে সানি ক্রিয়েটিভ স্টুডিও ব্যানার",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x990D1017),
                            Color(0x550D1017),
                            Color(0xE80D1017)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OwnerBadgeChip(subtitle = if (isOwner) "মালিক মোড সক্রিয়" else "অ্যাপ মালিক ও কালার আর্টিস্ট")

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xAA161A23)
                    ) {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "থিম পরিবর্তন",
                                tint = Color(0xFFF6B93B)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xAA161A23)
                    ) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "লগআউট",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Column {
                Text(
                    text = "ফটো ও ভিডিও কালার স্টুডিও",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        QuickNavMiniPill(
                            icon = Icons.Rounded.Storefront,
                            text = "দোকান ($productCount)",
                            onClick = { onJumpTab(StudioTab.SHOP) }
                        )
                    }
                    item {
                        QuickNavMiniPill(
                            icon = Icons.Rounded.Shield,
                            text = "ভল্ট ($vaultCount)",
                            onClick = { onJumpTab(StudioTab.VAULT) }
                        )
                    }
                    item {
                        QuickNavMiniPill(
                            icon = Icons.Rounded.ChatBubble,
                            text = if (isOwner) "ইনবক্স" else "মেসেজ",
                            onClick = { onJumpTab(StudioTab.CHAT) }
                        )
                    }
                    item {
                        QuickNavMiniPill(
                            icon = Icons.Rounded.Phone,
                            text = "WhatsApp",
                            onClick = onWhatsApp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickNavMiniPill(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = Color(0xCC1E2430)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFFF8A5C),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModeSwitcherRow(
    current: ColorMediaMode,
    onSelect: (ColorMediaMode) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ColorMediaMode.entries.forEach { mode ->
                val selected = mode == current
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(mode) }
                        .testTag("studio_mode_${mode.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (mode == ColorMediaMode.PHOTO) {
                                Icons.Rounded.PhotoLibrary
                            } else {
                                Icons.Rounded.VideoLibrary
                            },
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoPreviewStage(
    bitmap: android.graphics.Bitmap?,
    colorFilter: androidx.compose.ui.graphics.ColorFilter?,
    vignette: Float,
    showOriginal: Boolean,
    onToggleCompare: () -> Unit,
    onHoldCompare: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0A0C10))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onHoldCompare(true)
                        tryAwaitRelease()
                        onHoldCompare(false)
                    }
                )
            }
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "কালার এডিটিং ফটো প্রিভিউ",
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.img_studio_sample),
                contentDescription = "নমুনা ফটো প্রিভিউ",
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (vignette > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = max(size.width, size.height) * 0.72f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = (vignette * 0.8f).coerceIn(0f, 0.82f))
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = radius
                    )
                )
            }
        }

        // Before / After Chip
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onToggleCompare)
                .testTag("studio_compare_button"),
            shape = RoundedCornerShape(50),
            color = if (showOriginal) Color(0xE6FF6B35) else Color(0xB80E1117)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Compare,
                    contentDescription = "আসল ও কালার তুলনা",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (showOriginal) "আসল" else "তুলনা",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun VideoPreviewStage(
    videoUri: Uri?,
    grade: ColorGradeState,
    onPickVideo: () -> Unit
) {
    var isPlaying by remember(videoUri) { mutableStateOf(true) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    val overlayColor = remember(grade) { ColorMatrixEngine.buildVideoOverlayColor(grade) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0A0C10)),
        contentAlignment = Alignment.Center
    ) {
        if (videoUri != null) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(videoUri)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            start()
                            isPlaying = true
                        }
                        videoViewRef = this
                    }
                },
                update = { view ->
                    if (view.tag != videoUri.toString()) {
                        view.tag = videoUri.toString()
                        view.setVideoURI(videoUri)
                        view.start()
                        isPlaying = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Translucent color tint overlay simulating live video color grade
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(overlayColor)
            )

            if (grade.vignette > 0.01f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = max(size.width, size.height) * 0.72f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = (grade.vignette * 0.8f).coerceIn(0f, 0.8f))
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = radius
                        )
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                shape = CircleShape,
                color = Color(0xBB0E1117)
            ) {
                IconButton(
                    onClick = {
                        videoViewRef?.let { v ->
                            if (v.isPlaying) {
                                v.pause()
                                isPlaying = false
                            } else {
                                v.start()
                                isPlaying = true
                            }
                        }
                    },
                    modifier = Modifier.testTag("studio_video_play_toggle")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "বিরতি" else "চালান",
                        tint = Color.White
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onPickVideo)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "ভিডিও কালার করতে এখানে ট্যাপ করুন",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "গ্যালারি থেকে যেকোনো ভিডিও বেছে লাইভ কালার দেখুন",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9DA7B8)
                )
            }
        }
    }
}

@Composable
private fun PresetThumbnailCard(
    preset: ColorPreset,
    isSelected: Boolean,
    previewBitmap: android.graphics.Bitmap?,
    onClick: () -> Unit
) {
    val filter = remember(preset) { ColorMatrixEngine.buildComposeColorFilter(preset.state) }
    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("preset_${preset.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) preset.accentColor else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = preset.label,
                    contentScale = ContentScale.Crop,
                    colorFilter = filter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_sample),
                    contentDescription = preset.label,
                    contentScale = ContentScale.Crop,
                    colorFilter = filter,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(preset.accentColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = preset.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) preset.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    icon: ImageVector,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
