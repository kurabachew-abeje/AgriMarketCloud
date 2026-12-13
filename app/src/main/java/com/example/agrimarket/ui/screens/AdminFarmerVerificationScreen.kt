package com.example.agrimarket.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.SubcomposeAsyncImage
import com.example.agrimarket.data.remote.supabase.FarmerVerificationApplication
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.data.remote.supabase.FarmerVerificationSubmissionDto
import com.example.agrimarket.viewmodel.AdminFarmerVerificationViewModel
import com.example.agrimarket.viewmodel.AdminFarmerVerificationUiState
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val verificationReviewBackground = Color(0xFFF2F5FA)

@Composable
fun AdminFarmerVerificationScreen(
    onBack: () -> Unit,
    onDecisionComplete: () -> Unit = {},
    viewModel: AdminFarmerVerificationViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var selectedSubmissionId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedApplication = state.pendingApplications.firstOrNull {
        it.submission.id == selectedSubmissionId
    }

    LaunchedEffect(Unit) {
        // The ViewModel outlives navigation to this page. Refresh on every entry so
        // applications submitted while Admin was elsewhere appear without a restart.
        viewModel.loadPendingApplications()
    }

    if (selectedApplication != null) {
        AdminFarmerVerificationDetails(
            application = selectedApplication,
            state = state,
            viewModel = viewModel,
            onBack = { selectedSubmissionId = null },
            onDecisionComplete = onDecisionComplete
        )
    } else {
        AdminFarmerVerificationList(
            state = state,
            onBack = onBack,
            onRefresh = viewModel::loadPendingApplications,
            onOpen = { selectedSubmissionId = it.submission.id },
            onDismissMessage = viewModel::clearMessage
        )
    }
}

@Composable
private fun AdminFarmerVerificationList(
    state: AdminFarmerVerificationUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (FarmerVerificationApplication) -> Unit,
    onDismissMessage: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(verificationReviewBackground),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to users")
            }
            Column(Modifier.weight(1f)) {
                Text("Admin Tools · Users", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("New Farmers", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh applications")
            }
        }
        Text(
            "Pending verification · ${state.pendingApplications.size} application${if (state.pendingApplications.size == 1) "" else "s"}",
            modifier = Modifier.padding(horizontal = 22.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        state.message?.takeIf { state.hasLoadedPending || !state.isError }?.let { message ->
            ReviewMessage(message, state.isError, onDismissMessage, Modifier.padding(horizontal = 18.dp))
        }

        when {
            state.isLoading && !state.hasLoadedPending -> CenteredReviewState("Loading pending Farmer applications…", loading = true)
            !state.hasLoadedPending -> ReviewErrorState(
                message = state.message ?: "Pending applications could not be loaded.",
                onRetry = onRefresh
            )
            state.pendingApplications.isEmpty() -> CenteredReviewState(
                "No Farmer applications are waiting for review.",
                loading = false,
                icon = true
            )
            else -> androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.pendingApplications.size, key = { state.pendingApplications[it].submission.id }) { index ->
                    val application = state.pendingApplications[index]
                    PendingFarmerApplicationCard(application = application, onClick = { onOpen(application) })
                }
            }
        }
    }
}

@Composable
private fun PendingFarmerApplicationCard(application: FarmerVerificationApplication, onClick: () -> Unit) {
    val submission = application.submission
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        application.applicantName.firstOrNull()?.uppercase() ?: "F",
                        modifier = Modifier.padding(13.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(application.applicantName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(application.applicantEmail.ifBlank { "Email unavailable" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill("Pending review", Color(0xFFFFF0CC), Color(0xFF825600))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Submitted · ${formatReviewDate(submission.submittedAt ?: submission.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Documents · ${application.submittedDocumentCount}/3", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
            Text("Open application to inspect all documents and review", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AdminFarmerVerificationDetails(
    application: FarmerVerificationApplication,
    state: AdminFarmerVerificationUiState,
    viewModel: AdminFarmerVerificationViewModel,
    onBack: () -> Unit,
    onDecisionComplete: () -> Unit
) {
    var reviewDialog by remember(application.submission.id) { mutableStateOf<ReviewDecision?>(null) }
    var expandedDocument by remember { mutableStateOf<FarmerVerificationDocument?>(null) }
    val documents = FarmerVerificationDocument.entries

    LaunchedEffect(application.submission.id) {
        documents.forEach { viewModel.loadDocumentPreview(application, it) }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(verificationReviewBackground)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, enabled = !state.isProcessingDecision) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to pending applications")
            }
            Column(Modifier.weight(1f)) {
                Text("Farmer verification", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Application review", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.message?.let { ReviewMessage(it, state.isError, viewModel::clearMessage) }
            ApplicantDetailsCard(application)
            Text("Submitted documents", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            documents.forEach { document ->
                VerificationDocumentCard(
                    document = document,
                    application = application,
                    state = state,
                    onRetry = { viewModel.loadDocumentPreview(application, document) },
                    onOpenLarge = { expandedDocument = document }
                )
            }

            if (application.submission.farmerId == state.adminUserId) {
                ReviewMessage("You cannot review your own Farmer application.", true, null, Modifier)
            }
            Text("Review decision", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Choose a decision after checking all three documents. Each decision is recorded in the review history.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { reviewDialog = ReviewDecision.APPROVE },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !state.isProcessingDecision && application.submission.farmerId != state.adminUserId,
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF237A4B))
            ) {
                if (state.isProcessingDecision) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Approve Farmer", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { reviewDialog = ReviewDecision.REJECT },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !state.isProcessingDecision && application.submission.farmerId != state.adminUserId,
                shape = RoundedCornerShape(15.dp)
            ) { Text("Reject application", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) }
            OutlinedButton(
                onClick = { reviewDialog = ReviewDecision.DOCUMENT_ISSUE },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !state.isProcessingDecision && application.submission.farmerId != state.adminUserId,
                shape = RoundedCornerShape(15.dp)
            ) { Text("Request document correction", fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(18.dp))
        }
    }

    reviewDialog?.let { decision ->
        ReviewDecisionDialog(
            decision = decision,
            applicantName = application.applicantName,
            isProcessing = state.isProcessingDecision,
            onDismiss = { if (!state.isProcessingDecision) reviewDialog = null },
            onConfirm = { reason ->
                val rpcDecision = when (decision) {
                    ReviewDecision.APPROVE -> "approved"
                    ReviewDecision.REJECT -> "rejected"
                    ReviewDecision.DOCUMENT_ISSUE -> "document_correction_required"
                }
                viewModel.reviewApplication(application, rpcDecision, reason) {
                    reviewDialog = null
                    onBack()
                    onDecisionComplete()
                }
            }
        )
    }

    expandedDocument?.let { document ->
        val key = previewKey(application.submission.id, document)
        val url = state.previewUrls[key]
        Dialog(
            onDismissRequest = { expandedDocument = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.9f),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(document.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { expandedDocument = null }) { Text("Close") }
                    }
                    SecureDocumentImage(url, document.title, Modifier.fillMaxSize(), onRetry = { viewModel.loadDocumentPreview(application, document) })
                }
            }
        }
    }
}

@Composable
private fun ApplicantDetailsCard(application: FarmerVerificationApplication) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(application.applicantName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(application.applicantEmail.ifBlank { "Email unavailable" }, style = MaterialTheme.typography.bodyMedium)
            Text("Application ID · ${application.submission.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Submitted · ${formatReviewDate(application.submission.submittedAt ?: application.submission.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("Pending review", Color(0xFFFFF0CC), Color(0xFF825600))
                Text("${application.submittedDocumentCount}/3 documents received", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun VerificationDocumentCard(
    document: FarmerVerificationDocument,
    application: FarmerVerificationApplication,
    state: AdminFarmerVerificationUiState,
    onRetry: () -> Unit,
    onOpenLarge: () -> Unit
) {
    val key = previewKey(application.submission.id, document)
    val url = state.previewUrls[key]
    val path = documentPath(application.submission, document)
    val loading = key in state.loadingPreviewKeys
    val error = state.previewErrors[key]

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(document.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(if (path.isNullOrBlank()) "Missing document" else "Private document · submitted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                loading -> Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                error != null -> Column(Modifier.fillMaxWidth().height(190.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRetry) { Text("Retry secure preview") }
                }
                url != null -> {
                    SecureDocumentImage(url, document.title, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenLarge), onRetry = onRetry)
                    TextButton(onClick = onOpenLarge, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("View larger")
                    }
                }
                else -> Column(Modifier.fillMaxWidth().height(150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("Secure preview is not ready.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onRetry) { Text("Load document") }
                }
            }
        }
    }
}

@Composable
private fun SecureDocumentImage(url: String?, title: String, modifier: Modifier, onRetry: () -> Unit) {
    if (url.isNullOrBlank()) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text("Secure document preview unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = title,
            modifier = modifier,
            contentScale = ContentScale.Fit,
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            },
            error = {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("This secure preview expired or could not be loaded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = onRetry) { Text("Refresh preview") }
                    }
                }
            }
        )
    }
}

private enum class ReviewDecision { APPROVE, REJECT, DOCUMENT_ISSUE }

@Composable
private fun ReviewDecisionDialog(
    decision: ReviewDecision,
    applicantName: String,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var reason by remember(decision) { mutableStateOf("") }
    val title = when (decision) {
        ReviewDecision.APPROVE -> "Approve Farmer application?"
        ReviewDecision.REJECT -> "Reject Farmer application?"
        ReviewDecision.DOCUMENT_ISSUE -> "Request document correction?"
    }
    val needsReason = decision != ReviewDecision.APPROVE
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when (decision) {
                        ReviewDecision.APPROVE -> "Approve $applicantName? Their account will receive Farmer access after the database confirms the decision."
                        ReviewDecision.REJECT -> "Reject $applicantName? Rejection prevents Farmer marketplace access. The account and review record will remain."
                        ReviewDecision.DOCUMENT_ISSUE -> "Ask $applicantName to correct their documents. The account and previous application history will remain."
                    }
                )
                if (needsReason) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 1000) reason = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (decision == ReviewDecision.REJECT) "Rejection reason" else "Correction reason") },
                        placeholder = { Text("Explain what needs to change") },
                        minLines = 3,
                        maxLines = 5,
                        enabled = !isProcessing
                    )
                    Text("${reason.length}/1,000 characters · required", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason.takeIf { needsReason }) },
                enabled = !isProcessing && (!needsReason || reason.isNotBlank())
            ) {
                if (isProcessing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(when (decision) {
                    ReviewDecision.APPROVE -> "Confirm approval"
                    ReviewDecision.REJECT -> "Confirm rejection"
                    ReviewDecision.DOCUMENT_ISSUE -> "Send correction request"
                })
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isProcessing) { Text("Cancel") } }
    )
}

@Composable
private fun ReviewMessage(message: String, isError: Boolean, onDismiss: (() -> Unit)?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, modifier = Modifier.weight(1f), color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer)
            if (onDismiss != null) TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

@Composable
private fun ReviewErrorState(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(10.dp))
        Text(message, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun CenteredReviewState(message: String, loading: Boolean, icon: Boolean = false) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (loading) CircularProgressIndicator()
        else if (icon) Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusPill(label: String, background: Color, foreground: Color) {
    Surface(shape = RoundedCornerShape(50), color = background) {
        Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = foreground)
    }
}

private fun documentPath(submission: FarmerVerificationSubmissionDto, document: FarmerVerificationDocument): String? = when (document) {
    FarmerVerificationDocument.NATIONAL_ID_FRONT -> submission.nationalIdFrontPath
    FarmerVerificationDocument.NATIONAL_ID_BACK -> submission.nationalIdBackPath
    FarmerVerificationDocument.BUSINESS_LICENSE -> submission.businessLicensePath
}

private fun previewKey(submissionId: String, document: FarmerVerificationDocument) = "$submissionId:${document.objectName}"

private fun formatReviewDate(value: String): String = runCatching {
    val instant = runCatching { Instant.parse(value) }.getOrElse { OffsetDateTime.parse(value).toInstant() }
    DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(instant)
}.getOrDefault(value)
