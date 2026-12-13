package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.supabase.GeneralUserDetailsDto
import com.example.agrimarket.data.remote.supabase.GeneralUserSummaryDto
import com.example.agrimarket.viewmodel.AdminGeneralUsersUiState
import com.example.agrimarket.viewmodel.AdminGeneralUsersViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val generalUsersBackground = Color(0xFFF2F5FA)

@Composable
fun AdminGeneralUsersScreen(
    onBack: () -> Unit,
    viewModel: AdminGeneralUsersViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { if (!state.hasLoaded) viewModel.loadUsers() }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    if (state.selectedUserId != null) {
        GeneralUserDetailsScreen(
            state = state,
            viewModel = viewModel,
            onBack = viewModel::closeUser,
            onRefresh = viewModel::retryDetails,
            onDismissMessage = viewModel::clearMessage
        )
    } else {
        GeneralUsersListScreen(
            state = if (showCreateDialog) state.copy(message = null) else state,
            onBack = onBack,
            onRefresh = viewModel::loadUsers,
            onOpen = viewModel::openUser,
            onCreate = {
                viewModel.clearMessage()
                showCreateDialog = true
            },
            onDismissMessage = viewModel::clearMessage
        )
    }

    if (showCreateDialog) {
        GeneralUserCreateDialog(
            isCreating = state.isCreatingUser,
            message = state.message.takeIf { state.isError },
            onDismiss = { if (!state.isCreatingUser) showCreateDialog = false },
            onCreate = { request -> viewModel.createUser(request) { showCreateDialog = false } }
        )
    }
}

private enum class GeneralRoleFilter(val label: String) {
    ALL("All roles"), BUYER("Buyers"), EXPERT("Experts"), OTHER("Other roles")
}

private enum class GeneralStatusFilter(val label: String) {
    ALL("All status"), ACTIVE("Active"), DEACTIVATED("Deactivated")
}

@Composable
private fun GeneralUsersListScreen(
    state: AdminGeneralUsersUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    onDismissMessage: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var roleFilter by rememberSaveable { mutableStateOf(GeneralRoleFilter.ALL) }
    var statusFilter by rememberSaveable { mutableStateOf(GeneralStatusFilter.ALL) }
    val users = state.users
    val buyers = users.count { it.role.equals("BUYER", true) }
    val experts = users.count { it.role.equals("EXPERT", true) }
    val active = users.count { it.isActive }
    val other = users.size - buyers - experts
    val visibleUsers = users.filter { user ->
        val matchesRole = when (roleFilter) {
            GeneralRoleFilter.ALL -> true
            GeneralRoleFilter.BUYER -> user.role.equals("BUYER", true)
            GeneralRoleFilter.EXPERT -> user.role.equals("EXPERT", true)
            GeneralRoleFilter.OTHER -> !user.role.equals("BUYER", true) && !user.role.equals("EXPERT", true)
        }
        val matchesStatus = when (statusFilter) {
            GeneralStatusFilter.ALL -> true
            GeneralStatusFilter.ACTIVE -> user.isActive
            GeneralStatusFilter.DEACTIVATED -> !user.isActive
        }
        val query = search.trim()
        val matchesSearch = query.isBlank() || user.displayName.contains(query, true) || user.email.contains(query, true)
        matchesRole && matchesStatus && matchesSearch
    }

    Column(Modifier.fillMaxSize().background(generalUsersBackground)) {
        GeneralUsersHeader(
            title = "General Users",
            subtitle = "Manage Buyers and supported non-Farmer accounts.",
            onBack = onBack,
            onRefresh = onRefresh,
            refreshing = state.isLoading,
            action = {
                TextButton(onClick = onCreate, enabled = !state.isCreatingUser) { Text("Create user") }
            }
        )
        if (state.message != null) GeneralUsersMessage(state.message, state.isError, onDismissMessage)

        if (state.hasLoaded) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GeneralUserCountCard("Total", users.size, Modifier.weight(1f))
                GeneralUserCountCard("Buyers", buyers, Modifier.weight(1f))
                GeneralUserCountCard("Experts", experts, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GeneralUserCountCard("Active", active, Modifier.weight(1f))
                GeneralUserCountCard("Deactivated", users.size - active, Modifier.weight(1f))
                if (other > 0) GeneralUserCountCard("Other roles", other, Modifier.weight(1f))
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
            placeholder = { Text("Search name or email") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = { if (search.isNotBlank()) TextButton(onClick = { search = "" }) { Text("Clear") } },
            singleLine = true,
            shape = RoundedCornerShape(15.dp)
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GeneralRoleFilter.entries.forEach { filter ->
                val count = when (filter) {
                    GeneralRoleFilter.ALL -> users.size
                    GeneralRoleFilter.BUYER -> buyers
                    GeneralRoleFilter.EXPERT -> experts
                    GeneralRoleFilter.OTHER -> other
                }
                FilterChip(
                    selected = roleFilter == filter,
                    onClick = { roleFilter = filter },
                    label = { Text("${filter.label} ($count)") }
                )
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GeneralStatusFilter.entries.forEach { filter ->
                val count = when (filter) {
                    GeneralStatusFilter.ALL -> users.size
                    GeneralStatusFilter.ACTIVE -> active
                    GeneralStatusFilter.DEACTIVATED -> users.size - active
                }
                FilterChip(
                    selected = statusFilter == filter,
                    onClick = { statusFilter = filter },
                    label = { Text("${filter.label} ($count)") }
                )
            }
        }

        if (state.listError != null && state.hasLoaded) {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(15.dp)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(state.listError, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                    TextButton(onClick = onRefresh) { Text("Retry") }
                }
            }
        }

        when {
            state.isLoading && !state.hasLoaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            !state.hasLoaded && state.listError != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.listError, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onRefresh) { Text("Retry") }
                }
            }
            state.hasLoaded && users.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                GeneralUsersEmptyState("No general users found.", "Buyer and supported non-Farmer accounts will appear here.")
            }
            state.hasLoaded && visibleUsers.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                GeneralUsersEmptyState("No matching users.", "Change the search text or filters and try again.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(visibleUsers, key = { it.userId }) { user ->
                    GeneralUserCard(user, onClick = { onOpen(user.userId) })
                }
            }
        }
    }
}

@Composable
private fun GeneralUsersHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (action != null) action()
        if (onRefresh != null) IconButton(onClick = onRefresh, enabled = !refreshing) {
            if (refreshing) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
            else Icon(Icons.Default.Refresh, contentDescription = "Refresh General Users")
        }
    }
}

@Composable
private fun GeneralUserCountCard(label: String, count: Int, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GeneralUserCard(user: GeneralUserSummaryDto, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(user.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "U", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(user.displayName.ifBlank { "User" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${generalRoleLabel(user.role)} · Created ${formatGeneralUserDate(user.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            GeneralUserStatusPill(user.isActive)
        }
    }
}

@Composable
private fun GeneralUserStatusPill(isActive: Boolean) {
    Surface(shape = RoundedCornerShape(50), color = if (isActive) Color(0xFFE5F6EE) else MaterialTheme.colorScheme.errorContainer) {
        Text(
            if (isActive) "Active" else "Deactivated",
            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isActive) Color(0xFF216B4B) else MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun GeneralUsersMessage(message: String, isError: Boolean, onDismiss: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

@Composable
private fun GeneralUsersEmptyState(title: String, message: String) {
    Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GeneralUserDetailsScreen(
    state: AdminGeneralUsersUiState,
    viewModel: AdminGeneralUsersViewModel,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val user = state.selectedUser
    var accessChange by remember(state.selectedUserId) { mutableStateOf<Boolean?>(null) }
    Column(Modifier.fillMaxSize().background(generalUsersBackground)) {
        GeneralUsersHeader(
            title = "User details",
            subtitle = user?.displayName ?: "General User profile",
            onBack = onBack,
            onRefresh = onRefresh,
            refreshing = state.isLoadingDetails
        )
        if (state.message != null) GeneralUsersMessage(state.message, state.isError, onDismissMessage)
        when {
            state.isLoadingDetails && user == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            user == null -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(state.detailsError ?: "User details are unavailable.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onRefresh) { Text("Try again") }
                }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isLoadingDetails) item { CircularProgressIndicator(Modifier.size(20.dp)) }
                item {
                    GeneralUserDetailCard("Account information") {
                        GeneralUserInfoRow("Display name", user.displayName)
                        GeneralUserInfoRow("Email", user.email)
                        GeneralUserInfoRow("Role", generalRoleLabel(user.role))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Account status", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            GeneralUserStatusPill(user.isActive)
                        }
                        GeneralUserInfoRow("Account created", formatGeneralUserDate(user.createdAt))
                        GeneralUserInfoRow("Last updated", formatGeneralUserDate(user.updatedAt))
                    }
                }
                item {
                    GeneralUserDetailCard("Account access") {
                        Text(
                            if (user.isActive) "Deactivating prevents this account from accessing protected application features. Existing records remain in place."
                            else "Activating restores access for this account under its current role.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (user.role.equals("BUYER", true) || user.role.equals("EXPERT", true)) {
                            OutlinedButton(
                                onClick = { accessChange = !user.isActive },
                                enabled = state.processingUserId == null,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(13.dp)
                            ) {
                                if (state.processingUserId == user.userId) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (user.isActive) "Deactivate account" else "Activate account")
                            }
                        } else {
                            Text("This role can be viewed, but its access cannot be changed through the General Users screen.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    accessChange?.let { activate ->
        AlertDialog(
            onDismissRequest = { if (state.processingUserId == null) accessChange = null },
            title = { Text(if (activate) "Activate this account?" else "Deactivate this account?") },
            text = {
                Text(
                    if (activate) "Restore access for ${user?.displayName ?: "this user"}? Their role and existing records will not change."
                    else "Disable access for ${user?.displayName ?: "this user"}? The profile, role, orders, products, conversations, and messages will remain. The backend may require unresolved orders to be resolved first."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = state.processingUserId == null,
                    onClick = { user?.let { viewModel.setUserActive(it.userId, activate) }; accessChange = null }
                ) { Text(if (activate) "Activate" else "Deactivate") }
            },
            dismissButton = { TextButton(enabled = state.processingUserId == null, onClick = { accessChange = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GeneralUserDetailCard(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun GeneralUserInfoRow(label: String, value: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value?.takeIf { it.isNotBlank() } ?: "Not available", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun GeneralUserCreateDialog(
    isCreating: Boolean,
    message: String?,
    onDismiss: () -> Unit,
    onCreate: (CreateUserRequest) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var role by remember { mutableStateOf("BUYER") }
    var confirmAdminCreation by remember { mutableStateOf(false) }
    val emailValid = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())
    val passwordBytes = password.toByteArray(Charsets.UTF_8).size
    val canCreate = name.trim().isNotEmpty() && name.trim().length <= 50 && emailValid && email.trim().length <= 254 &&
        password.length >= 8 && passwordBytes <= 72 && !isCreating

    AlertDialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        title = { Text("Create general user", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Display name") },
                    singleLine = true, enabled = !isCreating, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email, onValueChange = { email = it }, label = { Text("Email") },
                    singleLine = true, enabled = !isCreating, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it }, label = { Text("Temporary password") },
                    singleLine = true, enabled = !isCreating,
                    visualTransformation = if (showPassword) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }, enabled = !isCreating) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    supportingText = { Text("Use at least 8 characters. Avoid very long passwords.") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Account role", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("BUYER", "EXPERT", "ADMIN").forEach { option ->
                        FilterChip(selected = role == option, onClick = { if (!isCreating) role = option }, label = { Text(option.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                if (role == "ADMIN") Text(
                    "Admin accounts can access administrative tools. Grant this role only to trusted staff.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                )
                Text("This creates an account through the existing secure Admin service. It does not send an invitation email.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (message != null) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (role == "ADMIN") confirmAdminCreation = true
                    else onCreate(CreateUserRequest(email.trim(), password, name.trim(), role))
                },
                enabled = canCreate
            ) {
                if (isCreating) {
                    CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(7.dp))
                }
                Text(if (isCreating) "Creating…" else "Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isCreating) { Text("Cancel") } }
    )

    if (confirmAdminCreation) {
        AlertDialog(
            onDismissRequest = { if (!isCreating) confirmAdminCreation = false },
            title = { Text("Create an Admin account?") },
            text = { Text("This account will have access to administrative tools. Confirm only if this person is authorized to manage the project.") },
            confirmButton = {
                TextButton(
                    enabled = !isCreating,
                    onClick = {
                        confirmAdminCreation = false
                        onCreate(CreateUserRequest(email.trim(), password, name.trim(), role))
                    }
                ) { Text("Create Admin") }
            },
            dismissButton = { TextButton(onClick = { confirmAdminCreation = false }, enabled = !isCreating) { Text("Cancel") } }
        )
    }
}

private fun generalRoleLabel(role: String): String = when (role.trim().uppercase(Locale.ROOT)) {
    "BUYER" -> "Buyer"
    "EXPERT" -> "Expert"
    else -> "Other: ${role.ifBlank { "Unknown" }}"
}

private fun formatGeneralUserDate(value: String?): String {
    if (value.isNullOrBlank()) return "Not available"
    return runCatching {
        Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }.getOrElse { value.take(10) }
}
