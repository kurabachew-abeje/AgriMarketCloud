package com.example.agrimarket.ui.screens

import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.BuildConfig
import com.example.agrimarket.R
import com.example.agrimarket.viewmodel.AuthViewModel
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val SamaDarkGreen = Color(0xFF0C3823)
private val SamaButtonGreen = Color(0xFF1B7A4C)
private val SamaGold = Color(0xFFF5B027)
private val SamaBgColor = Color(0xFFF4F5EE)
private val SamaSubtextColor = Color(0xFFD0E6D8)

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    var showForm by rememberSaveable { mutableStateOf(false) }
    var isRegistering by rememberSaveable { mutableStateOf(true) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var isGoogleLoading by rememberSaveable { mutableStateOf(false) }
    var googleMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val uiState by authViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val coroutineScope = rememberCoroutineScope()

    val startGoogleSignIn: () -> Unit = {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            googleMessage = "Google sign-in is not set up yet. You can use your email instead."
        } else if (!isGoogleLoading && !uiState.isLoading) {
            googleMessage = null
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
                        googleMessage = "Google sign-in could not be completed. Please try again or use email."
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: GetCredentialException) {
                    googleMessage = "Google sign-in was cancelled or is unavailable. You can use your email instead."
                } catch (exception: Exception) {
                    googleMessage = "Google sign-in could not be completed. Please try again or use email."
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
                uiState.isAuthenticated -> {
                    SignedInCard(
                        displayName = uiState.displayName,
                        email = uiState.email.orEmpty(),
                        role = uiState.role,
                        message = uiState.message,
                        isError = uiState.isError,
                        onContinue = onAuthenticated,
                        onSignOut = { authViewModel.signOut() }
                    )
                }
                !showForm -> {
                    WelcomeContent(
                        isLoading = uiState.isLoading || isGoogleLoading,
                        message = googleMessage,
                        isError = false,
                        onCreateAccount = {
                            isRegistering = true
                            showForm = true
                            googleMessage = null
                            authViewModel.clearMessage()
                        },
                        onSignIn = {
                            isRegistering = false
                            showForm = true
                            googleMessage = null
                            authViewModel.clearMessage()
                        },
                        onGoogleSignIn = startGoogleSignIn
                    )
                }
                else -> {
                    AccountForm(
                        isRegistering = isRegistering,
                        displayName = displayName,
                        onDisplayNameChange = { displayName = it },
                        email = email,
                        onEmailChange = { email = it },
                        password = password,
                        onPasswordChange = { password = it },
                        showPassword = showPassword,
                        onTogglePassword = { showPassword = !showPassword },
                        isLoading = uiState.isLoading || isGoogleLoading,
                        message = googleMessage ?: uiState.message,
                        isError = if (googleMessage != null) false else uiState.isError,
                        onSubmit = {
                            googleMessage = null
                            if (isRegistering) authViewModel.register(email, password, displayName)
                            else authViewModel.signIn(email, password)
                        },
                        onGoogleSignIn = startGoogleSignIn,
                        onToggleMode = {
                            isRegistering = !isRegistering
                            googleMessage = null
                            authViewModel.clearMessage()
                        },
                        onBack = {
                            showForm = false
                            googleMessage = null
                            authViewModel.clearMessage()
                        }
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = SamaGold, modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Eco, contentDescription = null, tint = SamaDarkGreen, modifier = Modifier.size(29.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("SAMA", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = SamaDarkGreen)
            Text("Farm products and advice, in one place", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667168))
        }
    }
}

@Composable
private fun WelcomeContent(
    isLoading: Boolean,
    message: String?,
    isError: Boolean,
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
    onGoogleSignIn: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Find local produce. Connect with farmers.",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
                fontWeight = FontWeight.Bold,
                color = SamaDarkGreen
            )
            Text(
                text = "Browse farm products, follow your orders, and get practical weather and growing updates—all from one account.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF59645C)
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                FeatureRow(Icons.Default.Inventory2, "Buy and sell", "Find produce and farm supplies, manage stock and follow orders.")
                FeatureRow(Icons.Default.WbSunny, "Weather and advice", "Check local conditions and read practical growing guidance.")
                FeatureRow(Icons.Default.ChatBubbleOutline, "Talk directly", "Message buyers or farmers about products and orders.")
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Join the community", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                Text(
                    "Create an account to browse products and use SAMA services. New accounts start with buyer access; ask an administrator to enable farmer selling tools.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF656B65)
                )
                Button(
                    onClick = onCreateAccount,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    enabled = !isLoading,
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)
                ) {
                    Text("Create an account", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                GoogleSignInButton(isLoading = isLoading, onClick = onGoogleSignIn)
                HorizontalDivider(color = Color(0xFFE8EAE5))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text("Already registered?", color = Color(0xFF59645C), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onSignIn, enabled = !isLoading) {
                        Text("Sign in", fontWeight = FontWeight.Bold, color = SamaButtonGreen)
                    }
                }
                StatusMessage(message, isError)
            }
        }
    }
}

@Composable
private fun FeatureRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
        Surface(shape = RoundedCornerShape(13.dp), color = Color(0xFFEAF3EC), modifier = Modifier.size(42.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = SamaButtonGreen, modifier = Modifier.size(22.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF26362B))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF69716A))
        }
    }
}

@Composable
private fun AccountForm(
    isRegistering: Boolean,
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    showPassword: Boolean,
    onTogglePassword: () -> Unit,
    isLoading: Boolean,
    message: String?,
    isError: Boolean,
    onSubmit: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onToggleMode: () -> Unit,
    onBack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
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
                    if (isRegistering) "Join SAMA to browse produce, follow orders and connect with the farming community."
                    else "Sign in to pick up where you left off.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF656B65)
                )
                GoogleSignInButton(isLoading = isLoading, onClick = onGoogleSignIn)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E5E0))
                    Text("or use email", style = MaterialTheme.typography.bodySmall, color = Color(0xFF747A74))
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE2E5E0))
                }

                if (isRegistering) {
                    AuthFieldLabel(stringResource(R.string.common_display_name))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = onDisplayNameChange,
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
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("you@example.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    shape = RoundedCornerShape(13.dp),
                    colors = authFieldColors()
                )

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
                if (isRegistering) {
                    Text("Use at least 8 characters.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF747A74))
                    Text("New accounts start with buyer access. Farmer selling tools require an approved farmer account.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF747A74))
                }

                StatusMessage(message, isError)

                Button(
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    enabled = !isLoading && email.isNotBlank() && password.isNotBlank() &&
                        (!isRegistering || displayName.trim().isNotBlank()) &&
                        (!isRegistering || password.length >= 8),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)
                ) {
                    if (isLoading) CircularProgressIndicator(modifier = Modifier.size(23.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(if (isRegistering) "Create account" else "Sign in", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isRegistering) "Already registered?" else "New to SAMA?", color = Color(0xFF59645C), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onToggleMode, enabled = !isLoading) {
                        Text(if (isRegistering) "Sign in" else "Create an account", color = SamaButtonGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleSignInButton(isLoading: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        enabled = !isLoading,
        shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF303830))
    ) {
        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SamaButtonGreen)
        else Text("Continue with Google", fontWeight = FontWeight.SemiBold)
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
private fun StatusMessage(message: String?, isError: Boolean) {
    AnimatedVisibility(visible = !message.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
        if (!message.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(13.dp),
                color = if (isError) Color(0xFFFDE8E8) else Color(0xFFE8F5E9)
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(13.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) Color(0xFFC62828) else Color(0xFF2E7D32)
                )
            }
        }
    }
}

@Composable
private fun SignedInCard(
    displayName: String,
    email: String,
    role: String?,
    message: String?,
    isError: Boolean,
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
            StatusMessage(message, isError)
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

private fun sha256(value: String): String = Base64.encodeToString(
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)),
    Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
)
