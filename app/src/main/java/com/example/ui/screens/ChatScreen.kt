package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.R
import com.example.data.cloud.ChatThreadModel
import com.example.data.cloud.CloudMessageModel
import com.example.data.cloud.OWNER_WHATSAPP_RAW
import com.example.data.cloud.WhatsAppHelper
import com.example.ui.CloudUiState
import com.example.ui.StudioViewModel
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioPillTag
import com.example.ui.components.formatTimeShort

private val quickPromptsCustomer = listOf(
    "ফটো কালার অর্ডার করতে চাই",
    "ভিডিও কালার এডিটিং এর খরচ কত?",
    "প্রোডাক্ট ডেলিভারি কিভাবে হবে?",
    "ভল্ট ফাইল সাপোর্ট দরকার"
)

private val quickPromptsOwner = listOf(
    "আসসালামু আলাইকুম! আপনার অর্ডার পেয়েছি।",
    "ছবিটি WhatsApp (9365527791) এ পাঠিয়ে দিন।",
    "কাজ শুরু করছি, দ্রুত জানিয়ে দেব।"
)

@Composable
fun ChatScreen(
    viewModel: StudioViewModel,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOwner = viewModel.isOwner
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val threadsState by viewModel.threadsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val draft by viewModel.chatDraft.collectAsStateWithLifecycle()

    // Owner Inbox View when no customer thread is currently open
    if (isOwner && activeThreadId.isBlank()) {
        OwnerInboxScreen(
            threadsState = threadsState,
            contentPadding = contentPadding,
            onOpenThread = viewModel::openThread,
            onOpenWhatsApp = {
                if (!WhatsAppHelper.openOwnerWhatsApp(context, "হ্যালো আর কে সানি স্টুডিও!")) {
                    viewModel.notifyMessage("হোয়াটসঅ্যাপ খোলা যায়নি ($OWNER_WHATSAPP_RAW)")
                }
            },
            modifier = modifier
        )
        return
    }

    // Owner back button from open customer thread returns to Inbox
    BackHandler(enabled = isOwner && activeThreadId.isNotBlank()) {
        viewModel.closeOwnerThread()
    }

    val activeThread = (threadsState as? CloudUiState.Success)
        ?.data?.firstOrNull { it.customerUid == activeThreadId }
    val listState = rememberLazyListState()
    val messages = (messagesState as? CloudUiState.Success)?.data ?: emptyList()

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
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isOwner) {
                    IconButton(
                        onClick = viewModel::closeOwnerThread,
                        modifier = Modifier.testTag("owner_back_to_inbox")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "ইনবক্সে ফিরুন"
                        )
                    }
                } else {
                    Box {
                        Image(
                            painter = painterResource(id = R.drawable.img_owner_avatar),
                            contentDescription = "আর কে সানি প্রোফাইল",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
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
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isOwner) {
                                activeThread?.customerName ?: "গ্রাহক"
                            } else {
                                "আর কে সানি"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isOwner) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "অ্যাপ মালিক",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isOwner) {
                            activeThread?.customerEmail ?: "সরাসরি রিপ্লাই দিন"
                        } else {
                            "অ্যাপ মালিক • WhatsApp: $OWNER_WHATSAPP_RAW"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isOwner) {
                    IconButton(
                        onClick = { WhatsAppHelper.openCallDialer(context) },
                        modifier = Modifier.testTag("chat_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "কল করুন",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    FilledTonalIconButton(
                        onClick = {
                            val msg = draft.ifBlank {
                                "আসসালামু আলাইকুম আর কে সানি ভাই, আমি আপনার স্টুডিও অ্যাপ থেকে মেসেজ করছি।"
                            }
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
                }
            }
        }

        // Messages Area
        when (val state = messagesState) {
            CloudUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is CloudUiState.Error -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    StudioEmptyState(
                        icon = Icons.Rounded.Forum,
                        title = "মেসেজ লোড করা যায়নি",
                        description = state.message
                    )
                }
            }
            is CloudUiState.Success -> {
                if (state.data.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        StudioEmptyState(
                            icon = Icons.Rounded.Forum,
                            title = if (isOwner) "এখনো কোনো মেসেজ নেই" else "আর কে সানিকে মেসেজ লিখুন",
                            description = if (isOwner) {
                                "নিচে লিখে গ্রাহককে উত্তর পাঠাতে পারেন।"
                            } else {
                                "এখানে পাঠানো মেসেজ সরাসরি আর কে সানির ইনবক্সে যাবে এবং তিনি অ্যাপ থেকেই রিপ্লাই দিতে পারবেন। চাইলে সরাসরি WhatsApp ($OWNER_WHATSAPP_RAW) এও যোগাযোগ করতে পারেন।"
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.data, key = { it.id }) { msg ->
                            val isMine = msg.senderUid == viewModel.currentUserId
                            CloudChatBubble(
                                message = msg,
                                isMine = isMine,
                                onWhatsApp = {
                                    WhatsAppHelper.openOwnerWhatsApp(
                                        context,
                                        "আর কে সানি স্টুডিও বার্তা:\n${msg.text}"
                                    )
                                },
                                onShare = {
                                    context.startActivity(
                                        Intent.createChooser(
                                            viewModel.buildShareTextIntent(msg.text),
                                            "বার্তা শেয়ার করুন"
                                        )
                                    )
                                },
                                onDelete = { viewModel.deleteChatMessage(msg.id) }
                            )
                        }
                    }
                }
            }
        }

        // Quick Reply Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val prompts = if (isOwner) quickPromptsOwner else quickPromptsCustomer
            items(prompts) { prompt ->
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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = viewModel::setChatDraft,
                    placeholder = {
                        Text(
                            text = if (isOwner) "গ্রাহককে রিপ্লাই লিখুন…" else "আর কে সানিকে লিখুন…",
                            maxLines = 1
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    IconButton(
                        onClick = { viewModel.sendChatMessage(draft) },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "পাঠান",
                            tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerInboxScreen(
    threadsState: CloudUiState<List<ChatThreadModel>>,
    contentPadding: PaddingValues,
    onOpenThread: (String) -> Unit,
    onOpenWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 10.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "মালিক ইনবক্স (আর কে সানি)",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "মালিক",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "গ্রাহকদের সব মেসেজ এখানে পড়ে সরাসরি রিপ্লাই দিন • WA: $OWNER_WHATSAPP_RAW",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(onClick = onOpenWhatsApp) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = "WhatsApp",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        when (threadsState) {
            CloudUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                }
            }
            is CloudUiState.Error -> {
                item {
                    StudioEmptyState(
                        icon = Icons.Rounded.Forum,
                        title = "ইনবক্স লোড করা যায়নি",
                        description = threadsState.message
                    )
                }
            }
            is CloudUiState.Success -> {
                if (threadsState.data.isEmpty()) {
                    item {
                        StudioEmptyState(
                            icon = Icons.Rounded.Forum,
                            title = "এখনো কোনো গ্রাহকের মেসেজ আসেনি",
                            description = "কেউ অ্যাপে লগইন করে মেসেজ পাঠালে সাথে সাথে এখানে দেখা যাবে এবং আপনি রিপ্লাই দিতে পারবেন।"
                        )
                    }
                } else {
                    items(threadsState.data, key = { it.id }) { thread ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenThread(thread.customerUid) }
                                .testTag("owner_thread_${thread.customerUid}"),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = thread.customerName.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.customerName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = thread.lastMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    thread.updatedAt?.let { ts ->
                                        Text(
                                            text = formatTimeShort(ts.toDate().time),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (thread.unreadByOwner > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StudioPillTag(
                                            text = "${thread.unreadByOwner}",
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudChatBubble(
    message: CloudMessageModel,
    isMine: Boolean,
    onWhatsApp: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val isOwnerMessage = message.senderRole == "owner"
    val bubbleColor = when {
        isMine -> MaterialTheme.colorScheme.primaryContainer
        isOwnerMessage -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = when {
        isMine -> MaterialTheme.colorScheme.onPrimaryContainer
        isOwnerMessage -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = bubbleColor,
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isOwnerMessage) "আর কে সানি (মালিক)" else message.senderName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isOwnerMessage) MaterialTheme.colorScheme.secondary else textColor.copy(alpha = 0.8f)
                    )
                    if (!message.tag.isNullOrBlank()) {
                        StudioPillTag(
                            text = message.tag,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                            contentColor = textColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = message.createdAt?.let { formatTimeShort(it.toDate().time) } ?: "পাঠানো হচ্ছে…",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.72f)
                    )
                    IconButton(onClick = onWhatsApp, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = "WhatsApp এ পাঠান",
                            tint = textColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "শেয়ার",
                            tint = textColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "মুছুন",
                                tint = textColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
