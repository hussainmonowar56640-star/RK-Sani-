package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.OWNER_WHATSAPP_RAW
import com.example.data.cloud.WhatsAppHelper
import com.example.data.local.ChatMessageEntity
import com.example.data.local.VaultFileEntity
import com.example.ui.StudioViewModel
import com.example.ui.components.StudioPillTag
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatTimeShort
import java.io.File

private val quickPrompts = listOf(
    "ফটো কালার অর্ডার করতে চাই",
    "ভিডিও কালার এডিটিং এর খরচ কত?",
    "প্রোডাক্ট ডেলিভারি কিভাবে হবে?",
    "ভল্ট ফাইল সাপোর্ট দরকার"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: StudioViewModel,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val vaultFiles by viewModel.vaultFiles.collectAsStateWithLifecycle()
    val draft by viewModel.chatDraft.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    var showVaultPicker by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val attachPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendChatMessage(
                text = draft.ifBlank { "এই ছবিটি দেখুন আর কে সানি ভাই" },
                attachmentUri = uri
            )
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding()
            )
            .imePadding()
    ) {
        // Owner Header with Direct WhatsApp & Call
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Image(
                        painter = painterResource(id = R.drawable.img_owner_avatar),
                        contentDescription = "আর কে সানি প্রোফাইল",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "আর কে সানি",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "অ্যাপ মালিক",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "WhatsApp: $OWNER_WHATSAPP_RAW",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { WhatsAppHelper.openCallDialer(context) },
                    modifier = Modifier.testTag("chat_call_button")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "কল করুন")
                }

                FilledTonalIconButton(
                    onClick = {
                        val msg = viewModel.formatWhatsAppMessage(
                            draft.ifBlank { "আসসালামু আলাইকুম আর কে সানি ভাই, আমি আপনার স্টুডিও অ্যাপ থেকে মেসেজ করছি।" }
                        )
                        if (!WhatsAppHelper.openOwnerWhatsApp(context, msg)) {
                            viewModel.notifyMessage("হোয়াটসঅ্যাপ খোলা যায়নি ($OWNER_WHATSAPP_RAW)")
                        }
                    },
                    modifier = Modifier.testTag("chat_whatsapp_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = "WhatsApp এ পাঠান",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }

                IconButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.testTag("chat_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "চ্যাট পরিষ্কার",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Direct WhatsApp Quick Banner
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    val msg = viewModel.formatWhatsAppMessage(
                        draft.ifBlank { "আসসালামু আলাইকুম আর কে সানি ভাই!" }
                    )
                    WhatsAppHelper.openOwnerWhatsApp(context, msg)
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "সরাসরি আর কে সানির WhatsApp ($OWNER_WHATSAPP_RAW) এ মেসেজ পাঠাতে এখানে ট্যাপ করুন",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        // Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                LocalChatBubble(
                    message = msg,
                    onWhatsApp = {
                        WhatsAppHelper.openOwnerWhatsApp(context, viewModel.formatWhatsAppMessage(msg.text))
                    },
                    onShare = {
                        context.startActivity(
                            Intent.createChooser(viewModel.buildShareTextIntent(msg.text), "বার্তা শেয়ার করুন")
                        )
                    },
                    onDelete = { viewModel.deleteChatMessage(msg) }
                )
            }
        }

        // Quick Prompts
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                SuggestionChip(
                    onClick = { viewModel.setChatDraft(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Input Composer
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        attachPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("chat_attach_photo_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "ছবি যুক্ত করুন", tint = MaterialTheme.colorScheme.primary)
                }

                IconButton(
                    onClick = { showVaultPicker = true },
                    modifier = Modifier.testTag("chat_attach_vault_button")
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "ভল্ট ফাইল যুক্ত করুন", tint = MaterialTheme.colorScheme.secondary)
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = viewModel::setChatDraft,
                    placeholder = { Text("আর কে সানিকে লিখুন…", maxLines = 1) },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = CircleShape,
                    color = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    IconButton(
                        onClick = {
                            val textToSend = draft
                            viewModel.sendChatMessage(textToSend)
                        },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "সেভ করুন",
                            tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showVaultPicker) {
        ModalBottomSheet(onDismissRequest = { showVaultPicker = false }) {
            VaultAttachSheet(
                files = vaultFiles,
                onSelect = { file ->
                    showVaultPicker = false
                    viewModel.sendChatMessage(
                        text = draft.ifBlank { "ভল্ট ফাইল: ${file.displayName}" },
                        vaultAttachment = file
                    )
                }
            )
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("চ্যাট পরিষ্কার করবেন?") },
            text = { Text("পূর্বের সব বার্তা মুছে নতুন করে শুরু হবে।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearChatThread()
                        showClearDialog = false
                    }
                ) { Text("পরিষ্কার করুন", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
private fun LocalChatBubble(
    message: ChatMessageEntity,
    onWhatsApp: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val isOwner = message.isFromOwner
    val bubbleColor = if (isOwner) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer
    val textColor = if (isOwner) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOwner) Alignment.Start else Alignment.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isOwner) 4.dp else 18.dp,
                bottomEnd = if (isOwner) 18.dp else 4.dp
            ),
            color = bubbleColor,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isOwner) {
                        Text(
                            text = "আর কে সানি",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (message.tag.isNotBlank() && message.tag != "সাধারণ") {
                        StudioPillTag(
                            text = message.tag,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            contentColor = textColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))

                if (message.attachmentPath.isNotEmpty() && File(message.attachmentPath).exists()) {
                    if (message.attachmentMime.startsWith("image/")) {
                        AsyncImage(
                            model = File(message.attachmentPath),
                            contentDescription = message.attachmentName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.FolderSpecial, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(message.attachmentName.ifBlank { "সংযুক্ত ফাইল" }, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Text(text = message.text, style = MaterialTheme.typography.bodyLarge, color = textColor)
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatTimeShort(message.sentAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f)
                    )
                    if (!isOwner) {
                        IconButton(onClick = onWhatsApp, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Phone, contentDescription = "WhatsApp এ পাঠান", tint = textColor.copy(alpha = 0.78f), modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Share, contentDescription = "শেয়ার", tint = textColor.copy(alpha = 0.72f), modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = textColor.copy(alpha = 0.72f), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultAttachSheet(files: List<VaultFileEntity>, onSelect: (VaultFileEntity) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("ভল্ট থেকে ফাইল যুক্ত করুন", style = MaterialTheme.typography.titleLarge)
        if (files.isEmpty()) {
            Text(
                "ভল্টে এখনো কোনো ফাইল সেভ করা নেই। ভল্ট ট্যাব থেকে আগে ফাইল সেভ করুন।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            files.take(10).forEach { file ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(file) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderSpecial, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatFileSize(file.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
