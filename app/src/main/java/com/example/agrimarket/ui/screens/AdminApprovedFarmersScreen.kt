package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import com.example.agrimarket.data.remote.supabase.ApprovedFarmerDetailsDto
import com.example.agrimarket.data.remote.supabase.ApprovedFarmerSubmissionDto
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.viewmodel.AdminApprovedFarmersUiState
import com.example.agrimarket.viewmodel.AdminApprovedFarmersViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val approvedFarmersBackground = Color(0xFFF2F5FA)

@Composable
fun AdminApprovedFarmersScreen(
    onBack: () -> Unit,
    viewModel: AdminApprovedFarmersViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) {
        if (!state.hasLoadedFarmers) viewModel.loadFarmers()
    }

    val selectedFarmerId = state.selectedFarmerId
    if (selectedFarmerId != null) {
        ApprovedFarmerDetailsScreen(
            state = state,
            viewModel = viewModel,
            onBack = viewModel::closeFarmer,
            onRefresh = viewModel::retryFarmerDetails,
            onDismissMessage = viewModel::clearMessage
        )
    } else {
        ApprovedFarmersListScreen(
            state = state,
            onBack = onBack,
            onRefresh = viewModel::loadFarmers,
            onOpenFarmer = viewModel::openFarmer,
            onDismissMessage = viewModel::clearMessage
        )
    }
}

private enum class FarmerAccountFilter(val label: String) {
    ALL("All"), ACTIVE("Active"), DEACTIVATED("Deactivated")
}

@Composable
private fun ApprovedFarmersListScreen(
    state: AdminApprovedFarmersUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFarmer: (String) -> Unit,
    onDismissMessage: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FarmerAccountFilter.ALL) }
    val farmers = state.farmers
    val visibleFarmers = farmers.filter { farmer ->
        val matchesStatus = when (filter) {
            FarmerAccountFilter.ALL -> true
            FarmerAccountFilter.ACTIVE -> farmer.isActive
            FarmerAccountFilter.DEACTIVATED -> !farmer.isActive
        }
        val query = search.trim()
        val matchesSearch = query.isBlank() || farmer.displayName.contains(query, true) ||
            farmer.email.contains(query, true) || farmer.contactPhone.orEmpty().contains(query, true)
        matchesStatus && matchesSearch
    }

    Column(Modifier.fillMaxSize().background(approvedFarmersBackground)) {
        ApprovedFarmersPageHeader(
            title = "Approved Farmers",
            subtitle = "Review Farmer profiles and manage account access.",
            onBack = onBack,
            onRefresh = onRefresh,
            refreshing = state.isLoadingFarmers
        )
        if (state.message != null) ApprovedFarmerMessage(state, onDismissMessage)

        if (state.hasLoadedFarmers) {
            val activeCount = farmers.count { it.isActive }
            val deactivatedCount = farmers.size - activeCount
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                FarmerCountCard("Approved", farmers.size, Modifier.weight(1f))
                FarmerCountCard("Active", activeCount, Modifier.weight(1f))
                FarmerCountCard("Deactivated", deactivatedCount, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            placeholder = { Text("Search name, email, or phone") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotBlank()) TextButton(onClick = { search = "" }) { Text("Clear") }
            },
            singleLine = true,
            shape = RoundedCornerShape(15.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FarmerAccountFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = {
                        val count = when (option) {
                            FarmerAccountFilter.ALL -> farmers.size
                            FarmerAccountFilter.ACTIVE -> farmers.count { it.isActive }
                            FarmerAccountFilter.DEACTIVATED -> farmers.count { !it.isActive }
                        }
                        Text("${option.label} ($count)")
                    }
                )
            }
        }

        if (state.listError != null && state.hasLoadedFarmers) {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(state.listError, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    TextButton(onClick = onRefresh) { Text("Retry") }
                }
            }
        }

        when {
            state.isLoadingFarmers && !state.hasLoadedFarmers -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.hasLoadedFarmers && farmers.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                ApprovedFarmersEmptyState("No approved Farmers found.", "Approved Farmer accounts will appear here after verification.")
            }
            !state.hasLoadedFarmers && state.listError != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.listError, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onRefresh) { Text("Retry") }
                }
            }
            state.hasLoadedFarmers && visibleFarmers.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                ApprovedFarmersEmptyState("No matching Farmers.", "Change the search text or account-status filter.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleFarmers, key = { it.farmerId }) { farmer ->
                    ApprovedFarmerCard(farmer = farmer, onClick = { onOpenFarmer(farmer.farmerId) })
                }
            }
        }
    }
}

@Composable
private fun ApprovedFarmersPageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onRefresh != null) {
            IconButton(onClick = onRefresh, enabled = !refreshing) {
                if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.Refresh, contentDescription = "Refresh approved Farmers")
            }
        }
    }
}

@Composable
private fun FarmerCountCard(label: String, count: Int, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(count.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ApprovedFarmerCard(
    farmer: com.example.agrimarket.data.remote.supabase.ApprovedFarmerSummaryDto,
    onClick: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    farmer.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "F",
                    Modifier.padding(13.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(farmer.displayName.ifBlank { "Farmer" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(farmer.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!farmer.contactPhone.isNullOrBlank()) {
                    Text(farmer.contactPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    if (farmer.verificationStatus == "legacy_approved") "Legacy Farmer · no verification record"
                    else "Approved ${formatFarmerDate(farmer.approvalDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                FarmerStatusPill(farmer.isActive)
                Icon(Icons.Default.VerifiedUser, contentDescription = "Approved Farmer", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun FarmerStatusPill(isActive: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isActive) Color(0xFFE5F6EE) else MaterialTheme.colorScheme.errorContainer
    ) {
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
private fun ApprovedFarmersEmptyState(title: String, message: String) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ApprovedFarmerMessage(state: AdminApprovedFarmersUiState, onDismiss: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        shape = RoundedCornerShape(15.dp),
        color = if (state.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                state.message.orEmpty(), modifier = Modifier.weight(1f),
                color = if (state.isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

@Composable
private fun ApprovedFarmerDetailsScreen(
    state: AdminApprovedFarmersUiState,
    viewModel: AdminApprovedFarmersViewModel,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val farmer = state.selectedFarmer
    var showPaymentDetails by rememberSaveable(state.selectedFarmerId) { mutableStateOf(false) }
    var showDocuments by rememberSaveable(state.selectedFarmerId) { mutableStateOf(false) }
    var accessChange by remember(state.selectedFarmerId) { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(showDocuments, farmer?.farmerId) {
        if (showDocuments && farmer != null) {
            viewModel.loadDocumentPreview(farmer, FarmerVerificationDocument.NATIONAL_ID_FRONT)
            viewModel.loadDocumentPreview(farmer, FarmerVerificationDocument.NATIONAL_ID_BACK)
            viewModel.loadDocumentPreview(farmer, FarmerVerificationDocument.BUSINESS_LICENSE)
        }
    }

    Column(Modifier.fillMaxSize().background(approvedFarmersBackground)) {
        ApprovedFarmersPageHeader(
            title = "Farmer details",
            subtitle = farmer?.displayName ?: "Approved Farmer profile",
            onBack = onBack,
            onRefresh = onRefresh,
            refreshing = state.isLoadingDetails
        )
        if (state.message != null) ApprovedFarmerMessage(state, onDismissMessage)
        when {
            state.isLoadingDetails && farmer == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            farmer == null -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(state.detailsError ?: "Farmer details are unavailable.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onRefresh) { Text("Try again") }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isLoadingDetails) item { CircularProgressIndicator(Modifier.size(22.dp)) }
                if (state.detailsError != null) item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(15.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.detailsError.orEmpty(), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                            TextButton(onClick = onRefresh) { Text("Retry") }
                        }
                    }
                }
                item {
                    ApprovedFarmerInfoCard(title = "Account", icon = Icons.Default.Person) {
                        FarmerInfoRow("Name", farmer.displayName)
                        FarmerInfoRow("Email", farmer.email)
                        FarmerInfoRow("Role", farmer.role)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Account status", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FarmerStatusPill(farmer.isActive)
                        }
                        FarmerInfoRow("Account created", formatFarmerDate(farmer.profileCreatedAt))
                    }
                }
                item {
                    ApprovedFarmerInfoCard(title = "Verification", icon = Icons.Default.VerifiedUser) {
                        val legacy = farmer.verificationStatus == "legacy_approved"
                        FarmerInfoRow("Current status", if (legacy) "Legacy Farmer (grandfathered)" else farmer.verificationStatus.replace('_', ' ').replaceFirstChar { it.uppercase() })
                        FarmerInfoRow("Approved", formatFarmerDate(farmer.approvalDate))
                        if (!farmer.reviewerName.isNullOrBlank()) FarmerInfoRow("Reviewed by", farmer.reviewerName)
                        if (farmer.submissions.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Application history", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            farmer.submissions.forEach { submission -> SubmissionHistoryRow(submission) }
                        } else {
                            Text("No verification submission exists; this account is included under the legacy Farmer compatibility rule.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    ApprovedFarmerInfoCard(title = "Contact and address", icon = Icons.Default.LocationOn) {
                        FarmerInfoRow("Phone", farmer.contactPhone)
                        val address = listOf(farmer.addressCity, farmer.addressZone, farmer.addressRegion, farmer.addressCountry)
                            .filter { it.isNotBlank() }.joinToString(", ")
                        FarmerInfoRow("Address", address)
                    }
                }
                item {
                    ApprovedFarmerInfoCard(title = "Payment details", icon = Icons.Default.AccountBalance) {
                        TextButton(onClick = { showPaymentDetails = !showPaymentDetails }) {
                            Text(if (showPaymentDetails) "Hide payment details" else "Show payment details")
                        }
                        if (showPaymentDetails) {
                            FarmerInfoRow("Telebirr", farmer.telebirrNumber)
                            FarmerInfoRow("CBE account name", farmer.cbeAccountName)
                            FarmerInfoRow("CBE account number", farmer.cbeAccountNumber)
                            Text("These are farmer-provided contact/payment details; the app does not verify payments.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("Payment information is hidden until requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    ApprovedFarmerInfoCard(title = "Verification documents", icon = Icons.Default.CheckCircle) {
                        if (farmer.approvedDocumentPaths == null) {
                            Text("This legacy Farmer has no verification documents on file.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            OutlinedButton(onClick = { showDocuments = !showDocuments }) {
                                Text(if (showDocuments) "Hide private documents" else "Load private documents")
                            }
                            if (showDocuments) {
                                PrivateFarmerDocument(
                                    title = "National ID — Front Side", key = "${farmer.farmerId}:front", document = FarmerVerificationDocument.NATIONAL_ID_FRONT,
                                    state = state, farmer = farmer, viewModel = viewModel
                                )
                                PrivateFarmerDocument(
                                    title = "National ID — Back Side", key = "${farmer.farmerId}:back", document = FarmerVerificationDocument.NATIONAL_ID_BACK,
                                    state = state, farmer = farmer, viewModel = viewModel
                                )
                                PrivateFarmerDocument(
                                    title = "Renewed Business License", key = "${farmer.farmerId}:license", document = FarmerVerificationDocument.BUSINESS_LICENSE,
                                    state = state, farmer = farmer, viewModel = viewModel
                                )
                            }
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Account access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (farmer.isActive) "Deactivating disables this Farmer's sign-in access. Their role, products, orders, messages, payment details, and verification history are preserved."
                                else "Activating restores access under the existing Farmer role. This does not create or change a verification application.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { accessChange = !farmer.isActive },
                                enabled = state.processingFarmerId == null,
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)
                            ) {
                                if (state.processingFarmerId == farmer.farmerId) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (farmer.isActive) "Deactivate Farmer" else "Activate Farmer")
                            }
                        }
                    }
                }
            }
        }
    }

    accessChange?.let { shouldActivate ->
        AlertDialog(
            onDismissRequest = { if (state.processingFarmerId == null) accessChange = null },
            title = { Text(if (shouldActivate) "Activate Farmer account?" else "Deactivate Farmer account?") },
            text = {
                Text(
                    if (shouldActivate) "Restore sign-in access for ${farmer?.displayName ?: "this Farmer"}? Their approved status and existing data will remain unchanged."
                    else "Disable sign-in access for ${farmer?.displayName ?: "this Farmer"}? This does not delete data or change the approved verification record. The server may require unresolved orders to be completed first."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = state.processingFarmerId == null,
                    onClick = {
                        farmer?.let { viewModel.setFarmerActive(it.farmerId, shouldActivate) }
                        accessChange = null
                    }
                ) { Text(if (shouldActivate) "Activate" else "Deactivate") }
            },
            dismissButton = {
                TextButton(enabled = state.processingFarmerId == null, onClick = { accessChange = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ApprovedFarmerInfoCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun FarmerInfoRow(label: String, value: String?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, modifier = Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value?.takeIf { it.isNotBlank() } ?: "Not provided", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SubmissionHistoryRow(submission: ApprovedFarmerSubmissionDto) {
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, top = 3.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(submission.status.replace('_', ' ').replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text("Submitted ${formatFarmerDate(submission.submittedAt ?: submission.createdAt)} · reviewed ${formatFarmerDate(submission.reviewedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!submission.reviewerName.isNullOrBlank()) Text("Reviewer: ${submission.reviewerName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!submission.reviewReason.isNullOrBlank()) Text("Review note: ${submission.reviewReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PrivateFarmerDocument(
    title: String,
    key: String,
    document: FarmerVerificationDocument,
    state: AdminApprovedFarmersUiState,
    farmer: ApprovedFarmerDetailsDto,
    viewModel: AdminApprovedFarmersViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        val url = state.previewUrls[key]
        when {
            key in state.loadingPreviewKeys -> Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            url != null -> SubcomposeAsyncImage(
                model = url,
                contentDescription = title,
                modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Fit,
                loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
                error = {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("The secure preview expired or could not be loaded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { viewModel.refreshDocumentPreview(farmer, document) }) { Text("Refresh preview") }
                        }
                    }
                }
            )
            state.previewErrors[key] != null -> Column {
                Text(state.previewErrors.getValue(key), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.loadDocumentPreview(farmer, document) }) { Text("Retry document") }
            }
            else -> TextButton(onClick = { viewModel.loadDocumentPreview(farmer, document) }) { Text("Load document") }
        }
    }
}

private fun formatFarmerDate(value: String?): String {
    if (value.isNullOrBlank()) return "Not available"
    return runCatching {
        Instant.parse(value).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }.getOrElse { value.take(10) }
}
