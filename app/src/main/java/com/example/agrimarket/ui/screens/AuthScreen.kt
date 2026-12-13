package com.example.agrimarket.ui.screens

import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.BuildConfig
import com.example.agrimarket.R
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.ui.components.FarmerVerificationDocumentPicker
import com.example.agrimarket.ui.components.SmartAgriLogo
import com.example.agrimarket.viewmodel.AuthViewModel
import com.example.agrimarket.viewmodel.FarmerDocumentUploadStatus
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val SamaDarkGreen = Color(0xFF125033)
private val SamaButtonGreen = Color(0xFF1B7A4C)
private val SamaGold = Color(0xFFF5B027)
private val SamaBgColor = Color(0xFFF4F5EE)
private val SamaSubtextColor = Color(0xFFD0E6D8)

enum class AuthScreenEntry {
    REGISTER,
    SIGN_IN
}

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    onBackToWelcome: () -> Unit,
    initialEntry: AuthScreenEntry = AuthScreenEntry.SIGN_IN,
    authViewModel: AuthViewModel = viewModel()
) {
    var isRegistering by rememberSaveable(initialEntry.name, "isRegistering") {
        mutableStateOf(initialEntry == AuthScreenEntry.REGISTER)
    }
    var registrationType by rememberSaveable { mutableStateOf("BUYER") }
    var email by rememberSaveable { mutableStateOf("") }
    // Passwords should not be written into Compose's saved-instance state.
    var password by remember { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var nationalIdFrontUri by rememberSaveable { mutableStateOf<String?>(null) }
    var nationalIdBackUri by rememberSaveable { mutableStateOf<String?>(null) }
    var businessLicenseUri by rememberSaveable { mutableStateOf<String?>(null) }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var isGoogleLoading by rememberSaveable { mutableStateOf(false) }

    val uiState by authViewModel.uiState.collectAsState()
    val farmerDraft by authViewModel.farmerRegistrationDraft.collectAsState()
    LaunchedEffect(uiState.farmerApplicationSubmitted) {
        if (uiState.farmerApplicationSubmitted) {
            // Leave registration as soon as the backend confirms pending review.
            // The application-status gate prevents access to the Buyer marketplace.
            onAuthenticated()
        }
    }
    LaunchedEffect(
        uiState.isFarmerRegistrationActive,
        uiState.isAuthenticated,
        uiState.email,
        uiState.displayName
    ) {
        if (uiState.isFarmerRegistrationActive) {
            isRegistering = true
            registrationType = "FARMER"
            if (uiState.isAuthenticated && !uiState.email.isNullOrBlank()) {
                email = uiState.email.orEmpty()
            } else if (email.isBlank() && !uiState.email.isNullOrBlank()) {
                email = uiState.email.orEmpty()
            }
            if (displayName.isBlank() && uiState.displayName.isNotBlank()) {
                displayName = uiState.displayName
            }
        }
    }
    LaunchedEffect(farmerDraft?.email, uiState.isAuthenticated, uiState.email, uiState.isFarmerRegistrationActive) {
        val draft = farmerDraft ?: return@LaunchedEffect
        if (!uiState.isAuthenticated || uiState.email.equals(draft.email, ignoreCase = true)) {
            isRegistering = true
            registrationType = "FARMER"
            if (email.isBlank() || !email.equals(draft.email, ignoreCase = true)) email = draft.email
            if (displayName.isBlank()) displayName = draft.displayName
            authViewModel.resumeFarmerRegistrationDraft()
        }
    }
    LaunchedEffect(uiState.isAuthenticated, uiState.isFarmerRegistrationActive, uiState.userId) {
        if (uiState.isAuthenticated && uiState.isFarmerRegistrationActive) password = ""
    }
    LaunchedEffect(uiState.openSignInAfterSignOut) {
        if (uiState.openSignInAfterSignOut) {
            isRegistering = false
            registrationType = "FARMER"
            email = uiState.email.orEmpty()
            password = ""
            authViewModel.consumeOpenSignInAfterSignOut()
        }
    }
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val coroutineScope = rememberCoroutineScope()

    val startGoogleSignIn: () -> Unit = {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            authViewModel.reportAuthenticationError("Google sign-in is not set up yet. You can use your email instead.")
        } else if (!isGoogleLoading && !uiState.isLoading) {
            authViewModel.clearMessage()
            isGoogleLoading = true
            coroutineScope.launch {
                try {
                    val rawNonce = createSecureNonce()
                    val googleOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(webClientId)
                        .setNonce(sha256(rawNonce))
                        .setAutoSelectEnabled(false)
                        .build()
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(googleOption)
                        .build()
                    val result = credentialManager.getCredential(context, request)
                    val credential = result.credential
                    if (credential is CustomCredential &&
                        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                        authViewModel.signInWithGoogle(idToken, rawNonce)
                    } else {
                        authViewModel.reportAuthenticationError("Google sign-in could not be completed. Please try again or use email.")
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: GetCredentialCancellationException) {
                    // Choosing to dismiss the Google account picker is not an error.
                } catch (exception: GetCredentialException) {
                    authViewModel.reportAuthenticationError("Google sign-in is unavailable right now. Check your Google account and try again, or use email.")
                } catch (exception: Exception) {
                    authViewModel.reportAuthenticationError("Google sign-in could not be completed. Please try again or use email.")
                } finally {
                    isGoogleLoading = false
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SamaBgColor)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            BrandHeader()

            when {
                uiState.farmerApplicationSubmitted -> {
                    FarmerApplicationSubmittedCard(
                        displayName = uiState.displayName,
                        email = uiState.email.orEmpty(),
                        onContinue = onAuthenticated
                    )
                }
                uiState.isAuthenticated && !uiState.isFarmerRegistrationActive -> {
                    SignedInCard(
                        displayName = uiState.displayName,
                        email = uiState.email.orEmpty(),
                        role = uiState.role,
                        onContinue = onAuthenticated,
                        onSignOut = { authViewModel.signOut() }
                    )
                }
                else -> {
                    AccountForm(
                        isRegistering = isRegistering,
                        registrationType = registrationType,
                        onRegistrationTypeChange = { registrationType = it },
                        displayName = displayName,
                        onDisplayNameChange = { displayName = it },
                        email = email,
                        onEmailChange = { email = it },
                        password = password,
                        onPasswordChange = { password = it },
                        showPassword = showPassword,
                        onTogglePassword = { showPassword = !showPassword },
                        isLoading = uiState.isLoading || isGoogleLoading,
                        nationalIdFrontUri = nationalIdFrontUri?.let(Uri::parse),
                        onNationalIdFrontChange = {
                            nationalIdFrontUri = it?.toString()
                            if (it == null) authViewModel.clearFarmerRegistrationDocument(FarmerVerificationDocument.NATIONAL_ID_FRONT)
                            authViewModel.clearFarmerDocumentStatus(FarmerVerificationDocument.NATIONAL_ID_FRONT)
                        },
                        nationalIdBackUri = nationalIdBackUri?.let(Uri::parse),
                        onNationalIdBackChange = {
                            nationalIdBackUri = it?.toString()
                            if (it == null) authViewModel.clearFarmerRegistrationDocument(FarmerVerificationDocument.NATIONAL_ID_BACK)
                            authViewModel.clearFarmerDocumentStatus(FarmerVerificationDocument.NATIONAL_ID_BACK)
                        },
                        businessLicenseUri = businessLicenseUri?.let(Uri::parse),
                        onBusinessLicenseChange = {
                            businessLicenseUri = it?.toString()
                            if (it == null) authViewModel.clearFarmerRegistrationDocument(FarmerVerificationDocument.BUSINESS_LICENSE)
                            authViewModel.clearFarmerDocumentStatus(FarmerVerificationDocument.BUSINESS_LICENSE)
                        },
                        farmerDocumentStatuses = uiState.farmerDocumentStatuses,
                        farmerDocumentPreviews = farmerDraft?.documents?.mapValues { it.value.bytes }.orEmpty(),
                        farmerAccountMayExist = uiState.farmerAccountMayExist,
                        farmerEmailConfirmationRequired = uiState.farmerEmailConfirmationRequired,
                        canContinueFarmerWithoutPassword = uiState.isAuthenticated && uiState.isFarmerRegistrationActive,
                        canSwitchRegistrationType = !uiState.isFarmerRegistrationActive,
                        allowRetryFarmerSignUp = uiState.farmerAccountMayExist && !uiState.isAuthenticated,
                        onSubmit = {
                            when {
                                !isRegistering -> authViewModel.signIn(email, password)
                                registrationType == "BUYER" -> authViewModel.register(email, password, displayName)
                                else -> authViewModel.registerFarmer(
                                    email = email,
                                    password = password,
                                    displayName = displayName,
                                    documentUris = mapOf(
                                        FarmerVerificationDocument.NATIONAL_ID_FRONT to nationalIdFrontUri.orEmpty(),
                                        FarmerVerificationDocument.NATIONAL_ID_BACK to nationalIdBackUri.orEmpty(),
                                        FarmerVerificationDocument.BUSINESS_LICENSE to businessLicenseUri.orEmpty()
                                    ),
                                    resumeExistingAccount = uiState.farmerAccountMayExist
                                )
                            }
                        },
                        onGoogleSignIn = startGoogleSignIn,
                        onToggleMode = {
                            if (!uiState.isFarmerRegistrationActive) {
                                isRegistering = !isRegistering
                                authViewModel.clearMessage()
                            }
                        },
                        onBack = {
                            if (!uiState.isFarmerRegistrationActive) {
                                authViewModel.clearMessage()
                                onBackToWelcome()
                            }
                        },
                        onRetryFarmerSignUp = { authViewModel.retryFarmerSignUp() },
                        isFarmerRegistrationActive = uiState.isFarmerRegistrationActive
                    )
                }
            }

            Text(
                text = "Your account keeps your orders, messages and farm activity in one place.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF72776F),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
private fun BrandHeader() {
    SmartAgriLogo(
        modifier = Modifier.fillMaxWidth().height(64.dp),
        contentDescription = "Smart Agri — Market and Advisory"
    )
}

@Composable
private fun AccountForm(
    isRegistering: Boolean,
    registrationType: String,
    onRegistrationTypeChange: (String) -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    isLoading: Boolean,
    nationalIdFrontUri: Uri?,
    onNationalIdFrontChange: (Uri?) -> Unit,
    nationalIdBackUri: Uri?,
    onNationalIdBackChange: (Uri?) -> Unit,
    businessLicenseUri: Uri?,
    onBusinessLicenseChange: (Uri?) -> Unit,
    farmerDocumentStatuses: Map<String, FarmerDocumentUploadStatus>,
    farmerDocumentPreviews: Map<FarmerVerificationDocument, ByteArray>,
    farmerAccountMayExist: Boolean,
    farmerEmailConfirmationRequired: Boolean,
    canContinueFarmerWithoutPassword: Boolean,
    canSwitchRegistrationType: Boolean,
    allowRetryFarmerSignUp: Boolean,
    isFarmerRegistrationActive: Boolean,
    onSubmit: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onToggleMode: () -> Unit,
    onBack: () -> Unit,
    onRetryFarmerSignUp: () -> Unit
) {
    val missingFarmerDocuments = buildList {
        if (nationalIdFrontUri == null && farmerDocumentPreviews[FarmerVerificationDocument.NATIONAL_ID_FRONT] == null) add("National ID front")
        if (nationalIdBackUri == null && farmerDocumentPreviews[FarmerVerificationDocument.NATIONAL_ID_BACK] == null) add("National ID back")
        if (businessLicenseUri == null && farmerDocumentPreviews[FarmerVerificationDocument.BUSINESS_LICENSE] == null) add("renewed business license")
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(
            onClick = onBack,
            enabled = !isLoading && !isFarmerRegistrationActive,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) {
            Text("← Back", color = SamaButtonGreen, fontWeight = FontWeight.SemiBold)
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    if (isRegistering) "Create your account" else "Welcome back",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = SamaDarkGreen
                )
                Text(
                    if (!isRegistering) "Sign in to pick up where you left off."
                    else if (registrationType == "FARMER") "Apply to sell on SAMA. Your documents will be reviewed before Farmer tools are enabled."
                    else "Join SAMA to browse produce, follow orders and connect with the farming community.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF656B65)
                )
                if (isRegistering) {
                    Text("Choose your account type", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = registrationType == "BUYER",
                            onClick = { if (canSwitchRegistrationType) onRegistrationTypeChange("BUYER") },
                            enabled = canSwitchRegistrationType && !isLoading,
                            label = { Text("Buyer") }
                        )
                        FilterChip(
                            selected = registrationType == "FARMER",
                            onClick = { if (canSwitchRegistrationType) onRegistrationTypeChange("FARMER") },
                            enabled = canSwitchRegistrationType && !isLoading,
                            label = { Text("Farmer") }
                        )
                    }
                    if (registrationType == "FARMER") {
                        Text(
                            "All three images are required. Your account remains Buyer-only until an Admin approves the documents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SamaButtonGreen
                        )
                        if (farmerEmailConfirmationRequired) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5DB))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "Confirm your email to continue",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF674A13)
                                    )
                                    Text(
                                        "Your account exists, but your Farmer application has not reached Admin review. Open the confirmation email for ${email.trim()}; its link should return to SAMA. If it does not, return here and continue with this same account.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF674A13)
                                    )
                                    Text(
                                        "The three required photos are saved encrypted on this device and will upload securely after email confirmation. Do not create another account.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF674A13)
                                    )
                                }
                            }
                        }
                    }
                }

                if (isRegistering) {
                    AuthFieldLabel(stringResource(R.string.common_display_name))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = onDisplayNameChange,
                        enabled = !isLoading && !(isFarmerRegistrationActive && farmerAccountMayExist),
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Your name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(13.dp),
                        colors = authFieldColors()
                    )
                }

                AuthFieldLabel(stringResource(R.string.auth_email_address))
                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    enabled = !isLoading && !(isFarmerRegistrationActive && farmerAccountMayExist),
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("kura1529@gmail.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(13.dp),
                    colors = authFieldColors()
                )

                if (isRegistering && registrationType == "FARMER" && canContinueFarmerWithoutPassword) {
                    Text(
                        "Your email is confirmed and this account is securely signed in. You do not need to enter or save your password again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SamaButtonGreen
                    )
                } else {
                    AuthFieldLabel("Password")
                    OutlinedTextField(
                        value = password,
                        onValueChange = onPasswordChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Enter your password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        trailingIcon = {
                            IconButton(onClick = onTogglePassword) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = if (showPassword) "Hide password" else "Show password",
                                    tint = Color(0xFF666666)
                                )
                            }
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = authFieldColors()
                    )
                }
                if (isRegistering && !(registrationType == "FARMER" && canContinueFarmerWithoutPassword)) {
                    Text("Use at least 8 characters.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF747A74))
                    if (registrationType == "BUYER") {
                        Text("Buyer accounts can browse products, place requests, and contact farmers.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF747A74))
                    } else if (farmerAccountMayExist) {
                        Text(
                            "For your security, SAMA never saves passwords. If the confirmation link did not sign you in, enter the same password you used to create this account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF747A74)
                        )
                    }
                }

                if (isRegistering && registrationType == "FARMER") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FarmerVerificationDocumentPicker(
                            document = FarmerVerificationDocument.NATIONAL_ID_FRONT,
                            selectedUri = nationalIdFrontUri,
                            previewBytes = farmerDocumentPreviews[FarmerVerificationDocument.NATIONAL_ID_FRONT],
                            uploadState = farmerDocumentStatuses[FarmerVerificationDocument.NATIONAL_ID_FRONT.objectName]?.name.orEmpty(),
                            enabled = !isLoading,
                            onSelected = onNationalIdFrontChange
                        )
                        FarmerVerificationDocumentPicker(
                            document = FarmerVerificationDocument.NATIONAL_ID_BACK,
                            selectedUri = nationalIdBackUri,
                            previewBytes = farmerDocumentPreviews[FarmerVerificationDocument.NATIONAL_ID_BACK],
                            uploadState = farmerDocumentStatuses[FarmerVerificationDocument.NATIONAL_ID_BACK.objectName]?.name.orEmpty(),
                            enabled = !isLoading,
                            onSelected = onNationalIdBackChange
                        )
                        FarmerVerificationDocumentPicker(
                            document = FarmerVerificationDocument.BUSINESS_LICENSE,
                            selectedUri = businessLicenseUri,
                            previewBytes = farmerDocumentPreviews[FarmerVerificationDocument.BUSINESS_LICENSE],
                            uploadState = farmerDocumentStatuses[FarmerVerificationDocument.BUSINESS_LICENSE.objectName]?.name.orEmpty(),
                            enabled = !isLoading,
                            onSelected = onBusinessLicenseChange
                        )
                        Text(
                            "JPEG, PNG, or WebP · up to 5 MB each. Images are sent to private verification storage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF747A74)
                        )
                        if (missingFarmerDocuments.isNotEmpty()) {
                            Text(
                                "Still required: ${missingFarmerDocuments.joinToString()}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (farmerAccountMayExist && !farmerEmailConfirmationRequired) {
                        Text(
                            "Continue with the same email and password to finish this application. This will not create another account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SamaButtonGreen
                        )
                    }
                }

                Button(
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    enabled = !isLoading && email.isNotBlank() &&
                        (password.isNotBlank() || canContinueFarmerWithoutPassword) &&
                        (!isRegistering || displayName.trim().isNotBlank()) &&
                        (!isRegistering || password.length >= 8 || canContinueFarmerWithoutPassword),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)
                ) {
                    if (isLoading) CircularProgressIndicator(modifier = Modifier.size(23.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(
                        when {
                            !isRegistering -> "Sign in"
                            registrationType == "FARMER" &&
                                (farmerEmailConfirmationRequired || canContinueFarmerWithoutPassword) ->
                                "I confirmed email — continue application"
                            registrationType == "FARMER" && farmerAccountMayExist -> "Continue Farmer application"
                            registrationType == "FARMER" -> "Create Farmer account & submit"
                            else -> "Create Buyer account"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                if (!isRegistering || registrationType == "BUYER") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E5E0))
                        Text("or", style = MaterialTheme.typography.bodySmall, color = Color(0xFF747A74))
                        HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E5E0))
                    }
                    GoogleSignInButton(
                        isLoading = isLoading,
                        label = if (isRegistering) "Continue with Google as Buyer" else "Continue with Google",
                        onClick = onGoogleSignIn
                    )
                }

                if (isRegistering && registrationType == "FARMER" && allowRetryFarmerSignUp && !farmerEmailConfirmationRequired) {
                    TextButton(onClick = onRetryFarmerSignUp, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                        Text("Try sign-up again if no account was created", color = Color(0xFF59645C))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isRegistering) "Already registered?" else "New to SAMA?", color = Color(0xFF59645C), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onToggleMode, enabled = !isLoading && !isFarmerRegistrationActive) {
                        Text(if (isRegistering) "Sign in" else "Create an account", color = SamaButtonGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmerApplicationSubmittedCard(
    displayName: String,
    email: String,
    onContinue: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = CircleShape, color = Color(0xFFE8F5E9), modifier = Modifier.size(54.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Eco, contentDescription = null, tint = SamaButtonGreen, modifier = Modifier.size(30.dp))
                }
            }
            Text("Farmer application submitted", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = SamaDarkGreen)
            if (displayName.isNotBlank()) Text("Thanks, $displayName.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (email.isNotBlank()) Text(email, style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
            Text(
                "Your documents are awaiting Admin review. You’ll receive an update after the review. Farmer selling tools are not available until your application is approved.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF59645C)
            )
            Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFF5DB)) {
                Text("Status · Pending review", modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), color = Color(0xFF805500), fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)
            ) {
                Text("View application status", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GoogleSignInButton(
    isLoading: Boolean,
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        enabled = !isLoading,
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF303830))
    ) {
        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SamaButtonGreen)
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_google_logo),
                contentDescription = "Google",
                tint = Color.Unspecified,
                modifier = Modifier.size(20.dp)
            )
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AuthFieldLabel(label: String) {
    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF343A35))
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SamaButtonGreen,
    unfocusedBorderColor = Color(0xFFD6DCD6),
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White
)

@Composable
private fun SignedInCard(
    displayName: String,
    email: String,
    role: String?,
    onContinue: () -> Unit,
    onSignOut: () -> Unit
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("You’re signed in", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = SamaDarkGreen)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = SamaGold, modifier = Modifier.size(52.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(displayName.firstOrNull()?.uppercase() ?: "S", fontWeight = FontWeight.Bold, color = SamaDarkGreen, fontSize = 21.sp)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(displayName.ifBlank { "SAMA member" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (email.isNotBlank()) Text(email, style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                    Text(role?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() } ?: "Member", style = MaterialTheme.typography.labelMedium, color = SamaButtonGreen)
                }
            }
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)) {
                Text("Continue to SAMA", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth()) { Text("Use another account", color = Color(0xFF59645C)) }
        }
    }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text("Sign out of SAMA?", fontWeight = FontWeight.Bold) },
        text = { Text("You can sign back in any time to continue using your account.") },
        confirmButton = {
            TextButton(onClick = { confirmSignOut = false; onSignOut() }) {
                Text("Sign out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Stay signed in") } },
        shape = RoundedCornerShape(24.dp)
    )
}

private fun createSecureNonce(): String {
    val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8))
    .joinToString(separator = "") { byte ->
        (byte.toInt() and 0xff).toString(16).padStart(2, '0')
    }
