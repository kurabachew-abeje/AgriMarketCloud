package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.R
import com.example.agrimarket.data.remote.SupportConversation
import com.example.agrimarket.viewmodel.SupportViewModel
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.ui.res.stringResource

private val SupportBlue = Color(0xFF3BA7F2)

@Composable
fun SupportInboxScreen(
    isAdmin: Boolean,
    onOpenConversation: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: SupportViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    var category by rememberSaveable { mutableStateOf("all") }
    var showNewRequest by rememberSaveable { mutableStateOf(false) }
    var subject by rememberSaveable { mutableStateOf("") }
    var firstMessage by rememberSaveable { mutableStateOf("") }
    var selectedAdminId by rememberSaveable { mutableStateOf("") }
    val visible = state.conversations.filter {
        !isAdmin || category == "all" || (category == "unread" && it.unreadCount > 0) || it.openedByRole == category
    }

    LaunchedEffect(isAdmin) { viewModel.loadInbox(isAdmin) }

    Scaffold(containerColor = Color(0xFFF3F8FC)) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                if (onBack != null) {
                    Surface(shape = CircleShape, color = Color.White, shadowElevation = 1.dp) {
                        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = SupportBlue)
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFDFF1FF)) {
                    Icon(Icons.Default.SupportAgent, null, Modifier.padding(12.dp), tint = SupportBlue)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.support_inbox_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (isAdmin) stringResource(R.string.admin_support_inbox_hint) else stringResource(R.string.support_user_inbox_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val unread = state.conversations.sumOf { it.unreadCount }
                if (unread > 0) Surface(shape = CircleShape, color = Color(0xFFFFE4E6)) {
                    Text(unread.toString(), Modifier.padding(horizontal = 11.dp, vertical = 6.dp), color = Color(0xFFB42332), fontWeight = FontWeight.Bold)
                }
            }

            state.successMessage?.let { SupportSuccessCard(it) }

            if (!isAdmin) {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.support_contact_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.support_contact_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = {
                            selectedAdminId = ""
                            showNewRequest = true
                            viewModel.loadSupportAdmins()
                        }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = SupportBlue)) {
                            Text(stringResource(R.string.support_contact_action))
                        }
                    }
                }
            }

            if (isAdmin) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("all" to R.string.common_all, "buyer" to R.string.admin_role_buyer, "farmer" to R.string.admin_role_farmer, "expert" to R.string.admin_role_expert, "admin" to R.string.admin_role_admin).forEach { (value, label) ->
                        FilterChip(selected = category == value, onClick = { category = value }, label = { Text(stringResource(label)) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = category == "unread", onClick = { category = "unread" }, label = { Text(stringResource(R.string.support_unread_filter)) })
                }
            }

            when {
                state.isLoading && state.conversations.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SupportBlue) }
                state.error != null && state.conversations.isEmpty() -> Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        stringResource(R.string.support_load_failed_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        state.error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.loadInbox(isAdmin) },
                        enabled = !state.isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = SupportBlue)
                    ) { Text(stringResource(R.string.common_retry)) }
                }
                visible.isEmpty() -> SupportEmptyState(
                    Modifier.weight(1f).fillMaxWidth(),
                    if (isAdmin) stringResource(R.string.admin_support_empty_title) else stringResource(R.string.support_empty_title),
                    if (isAdmin) stringResource(R.string.admin_support_empty_hint) else stringResource(R.string.support_empty_hint)
                )
                else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(visible, key = { it.id }) { conversation ->
                        SupportConversationCard(conversation, isAdmin) { onOpenConversation(conversation.id) }
                    }
                }
            }
            if (state.error != null && state.conversations.isNotEmpty()) {
                SupportErrorCard(state.error!!)
                OutlinedButton(onClick = { viewModel.loadInbox(isAdmin) }, enabled = !state.isLoading) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        }
    }

    val selectedAdmin = state.supportAdmins.firstOrNull { it.id == selectedAdminId }
    if (showNewRequest) AlertDialog(
        onDismissRequest = { if (!state.isSending) showNewRequest = false },
        title = { Text(stringResource(R.string.support_new_request_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Choose which Admin should receive your request.", style = MaterialTheme.typography.bodyMedium)
                when {
                    state.isLoadingSupportAdmins -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = SupportBlue)
                        Text("Loading active Admin accounts…", style = MaterialTheme.typography.bodySmall)
                    }
                    state.supportAdminsError != null -> {
                        SupportErrorCard(state.supportAdminsError!!)
                        OutlinedButton(onClick = viewModel::loadSupportAdmins, enabled = !state.isLoadingSupportAdmins) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                    state.supportAdmins.isEmpty() -> {
                        Text(
                            "No active Admin accounts are available right now. Please try again later.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = viewModel::loadSupportAdmins, enabled = !state.isLoadingSupportAdmins) {
                            Text(stringResource(R.string.common_retry))
                        }
                    }
                    else -> state.supportAdmins.forEach { admin ->
                        ContactRecipientCard(
                            recipient = admin,
                            selected = selectedAdminId == admin.id,
                            onSelect = { selectedAdminId = admin.id },
                            enabled = !state.isSending
                        )
                    }
                }
                OutlinedTextField(subject, { subject = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.support_subject)) }, singleLine = true, enabled = !state.isSending)
                OutlinedTextField(firstMessage, { firstMessage = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.support_message)) }, minLines = 4, enabled = !state.isSending)
                state.error?.let { SupportErrorCard(it) }
                state.successMessage?.let { SupportSuccessCard(it) }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.createConversation(subject, firstMessage, selectedAdminId) { id -> showNewRequest = false; subject = ""; firstMessage = ""; selectedAdminId = ""; onOpenConversation(id) } },
                enabled = !state.isSending && selectedAdmin != null && subject.isNotBlank() && firstMessage.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SupportBlue)
            ) {
                if (state.isSending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                else Text(selectedAdmin?.let { "Send to ${it.displayName}" } ?: stringResource(R.string.support_send_request))
            }
        },
        dismissButton = { TextButton(onClick = { showNewRequest = false }) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun ContactRecipientCard(
    recipient: com.example.agrimarket.data.remote.ContactRecipient,
    selected: Boolean,
    onSelect: () -> Unit,
    enabled: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onSelect),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onSelect, enabled = enabled)
            Column(Modifier.weight(1f).padding(vertical = 9.dp)) {
                Text(recipient.displayName.ifBlank { "Administrator" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("SAMA administrator", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SupportConversationCard(conversation: SupportConversation, isAdmin: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFDFF1FF)) {
                    Icon(Icons.Default.ChatBubbleOutline, null, Modifier.padding(9.dp), tint = SupportBlue)
                }
                Column(Modifier.weight(1f)) {
                    Text(conversation.subject, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (isAdmin) "${conversation.openedByName} · ${conversation.openedByRole.replaceFirstChar { it.uppercase() }}" else "To ${conversation.assignedAdminName.ifBlank { "Support team" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (conversation.unreadCount > 0) Surface(shape = CircleShape, color = Color(0xFFFFE4E6)) {
                    Text(conversation.unreadCount.toString(), Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Color(0xFFB42332), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(conversation.lastMessage.ifBlank { stringResource(R.string.support_no_message_preview) }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                SupportRolePill(conversation.openedByRole.ifBlank { "open" })
                Text(formatSupportDate(conversation.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SupportChatScreen(
    conversationId: String,
    isAdmin: Boolean,
    onBack: () -> Unit,
    viewModel: SupportViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    var draft by rememberSaveable(conversationId) { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(conversationId, isAdmin) {
        viewModel.openConversation(conversationId, isAdmin)
        while (true) {
            delay(4000)
            viewModel.refreshThread(isAdmin)
        }
    }
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }
    LaunchedEffect(state.successMessage) {
        if (state.successMessage != null) {
            delay(5000)
            viewModel.clearSuccessMessage()
        }
    }

    Scaffold(containerColor = Color(0xFFF3F8FC)) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text(stringResource(R.string.common_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.support_chat_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(if (isAdmin) R.string.admin_support_chat_hint else R.string.support_chat_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            state.successMessage?.let { SupportSuccessCard(it, Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) }
            if (state.isLoading && state.messages.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SupportBlue) }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
                ) {
                    items(state.messages, key = { it.id }) { message ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start) {
                            Card(
                                Modifier.fillMaxWidth(0.86f),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = if (message.isMine) Color(0xFFDFF1FF) else Color.White)
                            ) {
                                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(if (message.isMine) stringResource(R.string.support_you) else message.senderName, style = MaterialTheme.typography.labelMedium, color = SupportBlue, fontWeight = FontWeight.Bold)
                                    Text(message.body, style = MaterialTheme.typography.bodyMedium)
                                    Text(formatSupportDate(message.createdAt), Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            state.error?.let { SupportErrorCard(it, Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 4000) draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.support_reply_hint)) },
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    enabled = !state.isSending
                )
                IconButton(
                    onClick = { viewModel.sendMessage(draft, isAdmin) { draft = "" } },
                    enabled = draft.isNotBlank() && !state.isSending,
                    modifier = Modifier.size(50.dp).background(SupportBlue, CircleShape)
                ) { Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.support_send), tint = Color.White) }
            }
        }
    }
}

@Composable
private fun SupportRolePill(role: String) {
    val label = when (role.lowercase()) {
        "buyer" -> stringResource(R.string.admin_role_buyer)
        "farmer" -> stringResource(R.string.admin_role_farmer)
        "expert" -> stringResource(R.string.admin_role_expert)
        "admin" -> stringResource(R.string.admin_role_admin)
        else -> stringResource(R.string.support_status_open)
    }
    Surface(shape = CircleShape, color = Color(0xFFEAF6FF)) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = Color(0xFF17699F), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SupportEmptyState(modifier: Modifier, title: String, description: String) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Surface(shape = CircleShape, color = Color(0xFFDFF1FF)) { Icon(Icons.Default.SupportAgent, null, Modifier.padding(18.dp).size(34.dp), tint = SupportBlue) }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SupportErrorCard(error: String, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))) {
        Text(error, Modifier.padding(13.dp), color = Color(0xFFB32635), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SupportSuccessCard(message: String, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE5F4E9))) {
        Text(message, Modifier.padding(13.dp), color = Color(0xFF24613B), style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatSupportDate(value: String): String = runCatching {
    Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
}.getOrDefault(value)
