package com.example.agrimarket.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.ui.components.FarmerVerificationDocumentPicker
import com.example.agrimarket.viewmodel.AccountAccessState
import com.example.agrimarket.viewmodel.AuthUiState
import com.example.agrimarket.viewmodel.FarmerApplicationStatus
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

@Composable
fun FarmerApplicationStatusScreen(
    state: AuthUiState,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    onContinueApproved: () -> Unit,
    onDocumentChanged: (FarmerVerificationDocument) -> Unit,
    onSubmitDocuments: (Map<FarmerVerificationDocument, String>) -> Unit
) {
    val applicant = state.accountAccess as? AccountAccessState.FarmerApplicant
    val lifecycleOwner = LocalLifecycleOwner.current
    val refreshLatest by rememberUpdatedState(onRefresh)
    var editDocuments by rememberSaveable(state.userId, applicant?.status, applicant?.hasDraft) {
        mutableStateOf(applicant?.status == FarmerApplicationStatus.DRAFT || applicant?.hasDraft == true)
    }
    var frontUri by rememberSaveable(state.userId, applicant?.status) { mutableStateOf<String?>(null) }
    var backUri by rememberSaveable(state.userId, applicant?.status) { mutableStateOf<String?>(null) }
    var licenseUri by rememberSaveable(state.userId, applicant?.status) { mutableStateOf<String?>(null) }
    var localValidationError by rememberSaveable(state.userId, applicant?.status) { mutableStateOf<String?>(null) }

    LaunchedEffect(applicant?.status, applicant?.hasDraft) {
        if (applicant?.status == FarmerApplicationStatus.DRAFT || applicant?.hasDraft == true) {
            editDocuments = true
        }
        if (applicant?.status == FarmerApplicationStatus.PENDING_REVIEW) editDocuments = false
    }

    LaunchedEffect(state.userId, applicant?.status, lifecycleOwner) {
        if (applicant?.status == FarmerApplicationStatus.PENDING_REVIEW) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(60_000)
                    refreshLatest()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF2F6EF))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (state.accountAccess is AccountAccessState.FarmerApplicant ||
                        state.accountAccess == AccountAccessState.ApprovedFarmer ||
                        state.accountAccess == AccountAccessState.FarmerApprovedAwaitingSignIn
                    )
                        "Farmer application" else "Account status",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Your account status and next steps", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onSignOut, enabled = !state.isLoading) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Text("Sign out")
            }
        }

        if (state.isAccountStateLoading) {
            StatusCard(title = "Checking your application", color = Color(0xFFE7F0E8)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Getting the latest status from SAMA…", style = MaterialTheme.typography.bodyLarge)
                }
            }
        } else when (val access = state.accountAccess) {
            AccountAccessState.FarmerApprovedAwaitingSignIn -> {
                StatusCard(title = "Your Farmer application is approved", color = Color(0xFFE7F0E8)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF1B7047))
                    Text(
                        "The Admin approved your documents. Continue to the sign-in page and sign in with this same account to open your Farmer workspace.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Button(
                        onClick = onContinueApproved,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7047))
                    ) {
                        Text("Continue to sign in")
                    }
                }
            }
            is AccountAccessState.FarmerApplicant -> {
                val (title, explanation, color) = when (access.status) {
                    FarmerApplicationStatus.DRAFT -> Triple(
                        "Application not submitted",
                        "Complete the required documents and submit your application for Admin review.",
                        Color(0xFFE7F0E8)
                    )
                    FarmerApplicationStatus.PENDING_REVIEW -> Triple(
                        "Pending review",
                        "Your application has been submitted and is waiting for Admin review. We do not have a confirmed review date to share. This page checks for updates while open; you can also refresh manually.",
                        Color(0xFFFFF5D9)
                    )
                    FarmerApplicationStatus.REJECTED -> Triple(
                        "Sorry, your application was rejected",
                        "The Admin reviewed your application and found it ineligible for Farmer access. Read the reason below. You may start a new application with this same account; the rejected review record will remain in your history.",
                        Color(0xFFFCE8E8)
                    )
                    FarmerApplicationStatus.DOCUMENT_CORRECTION_REQUIRED -> Triple(
                        "Documents need correction",
                        "Please correct the documents described below. Your account and previous review are preserved; you do not need to register or confirm your email again.",
                        Color(0xFFFFF5D9)
                    )
                }
                StatusCard(title = title, color = color) {
                    Text(explanation, style = MaterialTheme.typography.bodyLarge)
                    access.submittedAt?.let { Text("Submitted: ${formatStatusDate(it)}", style = MaterialTheme.typography.bodyMedium) }
                    access.reviewedAt?.let { Text("Last reviewed: ${formatStatusDate(it)}", style = MaterialTheme.typography.bodyMedium) }
                    if (!access.reviewReason.isNullOrBlank()) {
                        Text("Admin feedback", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(access.reviewReason, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (access.status != FarmerApplicationStatus.PENDING_REVIEW && !editDocuments) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { editDocuments = true; localValidationError = null },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7047))
                        ) {
                            Text(
                                when (access.status) {
                                    FarmerApplicationStatus.REJECTED -> if (access.hasDraft) "Continue new application" else "Start a new application"
                                    FarmerApplicationStatus.DOCUMENT_CORRECTION_REQUIRED -> if (access.hasDraft) "Continue corrections" else "Return to registration"
                                    else -> "Continue application"
                                }
                            )
                        }
                    }
                }

                if (access.status == FarmerApplicationStatus.PENDING_REVIEW) {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !state.isAccountStateLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Refresh application status")
                    }
                }

                if (editDocuments && access.status != FarmerApplicationStatus.PENDING_REVIEW) {
                    StatusCard(
                        title = if (access.status == FarmerApplicationStatus.DRAFT) "Complete your documents" else "Update your documents",
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            "Select all three current documents. Your previous application and Admin feedback stay in the review history. Files remain private.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        FarmerVerificationDocument.entries.forEach { document ->
                            val selected = when (document) {
                                FarmerVerificationDocument.NATIONAL_ID_FRONT -> frontUri
                                FarmerVerificationDocument.NATIONAL_ID_BACK -> backUri
                                FarmerVerificationDocument.BUSINESS_LICENSE -> licenseUri
                            }
                            FarmerVerificationDocumentPicker(
                                document = document,
                                selectedUri = selected?.let(Uri::parse),
                                uploadState = state.farmerDocumentStatuses[document.objectName]?.name ?: "SELECTED",
                                enabled = !state.isLoading,
                                onSelected = { uri ->
                                    when (document) {
                                        FarmerVerificationDocument.NATIONAL_ID_FRONT -> frontUri = uri?.toString()
                                        FarmerVerificationDocument.NATIONAL_ID_BACK -> backUri = uri?.toString()
                                        FarmerVerificationDocument.BUSINESS_LICENSE -> licenseUri = uri?.toString()
                                    }
                                    if (uri != null) onDocumentChanged(document)
                                    localValidationError = null
                                }
                            )
                        }
                        localValidationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (!state.message.isNullOrBlank()) {
                            Text(
                                state.message,
                                color = if (state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Button(
                            onClick = {
                                val documents = mapOf(
                                    FarmerVerificationDocument.NATIONAL_ID_FRONT to frontUri.orEmpty(),
                                    FarmerVerificationDocument.NATIONAL_ID_BACK to backUri.orEmpty(),
                                    FarmerVerificationDocument.BUSINESS_LICENSE to licenseUri.orEmpty()
                                )
                                if (documents.values.any(String::isBlank)) {
                                    localValidationError = "Choose all three required documents before submitting."
                                } else {
                                    localValidationError = null
                                    onSubmitDocuments(documents)
                                }
                            },
                            enabled = !state.isLoading,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7047))
                        ) {
                            if (state.isLoading) CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.VerifiedUser, contentDescription = null)
                            Text(if (state.isLoading) "Submitting securely…" else if (access.status == FarmerApplicationStatus.DRAFT) "Submit for Admin review" else "Resubmit application")
                        }
                    }
                }

                if (access.status != FarmerApplicationStatus.PENDING_REVIEW) {
                    OutlinedButton(onClick = onRefresh, enabled = !state.isAccountStateLoading, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Refresh application status")
                    }
                }
            }
            is AccountAccessState.Unavailable -> {
                StatusCard(title = "Status unavailable", color = Color(0xFFFCE8E8)) {
                    Text(access.message, style = MaterialTheme.typography.bodyLarge)
                    if (!state.message.isNullOrBlank()) Text(state.message, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onRefresh, enabled = !state.isAccountStateLoading, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Try again")
                    }
                }
            }
            AccountAccessState.ApprovedFarmer -> {
                StatusCard(title = "Farmer application approved", color = Color(0xFFE7F0E8)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF1B7047))
                    Text("Your application was approved. Opening your Farmer workspace…", style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
                }
            }
            else -> {
                StatusCard(title = "Application status", color = Color(0xFFE7F0E8)) {
                    Text("Refresh your account status to continue.", style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) { Text("Refresh") }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(title: String, color: Color, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                content()
            }
        )
    }
}

private fun formatStatusDate(value: String): String = value
    .replace('T', ' ')
    .removeSuffix("Z")
    .substringBefore('.')
