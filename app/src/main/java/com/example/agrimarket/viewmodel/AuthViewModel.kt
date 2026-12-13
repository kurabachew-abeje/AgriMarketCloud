package com.example.agrimarket.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.FarmerRegistrationDraft
import com.example.agrimarket.data.FarmerRegistrationDraftStore
import com.example.agrimarket.data.readFarmerVerificationImage
import com.example.agrimarket.data.remote.SessionUser
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocumentUpload
import com.example.agrimarket.data.remote.supabase.SupabaseAuthRedirect
import com.example.agrimarket.data.remote.supabase.supabaseClient
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.repository.RegistrationResult
import com.example.agrimarket.data.repository.SessionRestoreResult
import com.example.agrimarket.notifications.FirebaseTokenProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.serialization.json.JsonPrimitive

enum class FarmerDocumentUploadStatus { UPLOADING, UPLOADED, FAILED }

data class AuthUiState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isProfileVerified: Boolean = false,
    val isAccountStateLoading: Boolean = false,
    val accountAccess: AccountAccessState? = null,
    val userId: String? = null,
    val email: String? = null,
    val displayName: String = "",
    val role: String? = null,
    val message: String? = null,
    val isError: Boolean = false,
    val isSavingProfile: Boolean = false,
    val isChangingPassword: Boolean = false,
    val passwordChangeMessage: String? = null,
    val passwordChangeIsError: Boolean = false,
    val passwordChangeSucceeded: Boolean = false,
    val isFarmerRegistrationActive: Boolean = false,
    val farmerAccountMayExist: Boolean = false,
    val farmerEmailConfirmationRequired: Boolean = false,
    val farmerApplicationSubmitted: Boolean = false,
    val farmerSubmissionId: String? = null,
    val farmerDocumentStatuses: Map<String, FarmerDocumentUploadStatus> = emptyMap(),
    val openSignInAfterSignOut: Boolean = false
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val supabaseAuthRepo = AppContainer.supabaseAuthRepository
    private val farmerRegistrationDraftStore = FarmerRegistrationDraftStore(application)
    private val farmerLifecyclePrefs = application.getSharedPreferences("farmer_lifecycle", Application.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(AuthUiState(isLoading = true))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()
    private val _farmerRegistrationDraft = MutableStateFlow<FarmerRegistrationDraft?>(null)
    val farmerRegistrationDraft: StateFlow<FarmerRegistrationDraft?> = _farmerRegistrationDraft.asStateFlow()

    @Volatile
    private var isRestoringSession = false
    @Volatile
    private var accountResolutionGeneration = 0

    init {
        viewModelScope.launch {
            supabaseClient.auth.sessionStatus.collect { status ->
                val current = _uiState.value
                if (status is SessionStatus.Authenticated && current.isAuthenticated &&
                    !current.isLoading && !current.isProfileVerified && !current.isAccountStateLoading
                ) {
                    refreshAuthState()
                }
            }
        }
        viewModelScope.launch {
            _farmerRegistrationDraft.value = withContext(Dispatchers.IO) {
                runCatching { farmerRegistrationDraftStore.load() }.getOrNull()
            }
            refreshAuthState()
        }
    }

    /** Exchanges the Farmer signup PKCE callback for an authenticated app session. */
    fun handleAuthRedirect(uri: Uri?) {
        val callback = uri ?: return
        if (callback.scheme != SupabaseAuthRedirect.SCHEME || callback.host != SupabaseAuthRedirect.HOST) return

        val callbackError = listOfNotNull(
            callback.getQueryParameter("error_description"),
            callback.getQueryParameter("error_code"),
            callback.getQueryParameter("error")
        ).joinToString(" ").takeIf(String::isNotBlank)
        val code = callback.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            if (!callbackError.isNullOrBlank()) {
                val safeConfirmationMessage = when {
                    callbackError.contains("otp_expired", ignoreCase = true) ||
                        callbackError.contains("otp_invalid", ignoreCase = true) ||
                        callbackError.contains("expired", ignoreCase = true) ->
                        "This confirmation link has expired or was already used. Request a new email and open the latest link."
                    else -> "We couldn't confirm this email link. Request a fresh confirmation email and try again."
                }
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isAccountStateLoading = false,
                    isFarmerRegistrationActive = true,
                    farmerAccountMayExist = true,
                    farmerEmailConfirmationRequired = true,
                    message = safeConfirmationMessage,
                    isError = true
                )
            }
            return
        }

        val generation = invalidateAccountResolution()
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            isAccountStateLoading = true,
            isFarmerRegistrationActive = true,
            farmerAccountMayExist = true,
            farmerEmailConfirmationRequired = false,
            farmerApplicationSubmitted = false,
            message = "Email confirmed. Restoring your account…",
            isError = false
        )
        viewModelScope.launch {
            try {
                supabaseClient.auth.exchangeCodeForSession(code)
                if (generation != accountResolutionGeneration) return@launch
                when (val result = supabaseAuthRepo.restoreSession()) {
                    is SessionRestoreResult.Authenticated -> {
                        resolveAuthenticatedUser(
                            result.user,
                            message = "Your email is confirmed. Continue to securely submit your Farmer application."
                        )
                        _uiState.value = _uiState.value.copy(
                            isFarmerRegistrationActive = true,
                            farmerAccountMayExist = true,
                            farmerEmailConfirmationRequired = false,
                            farmerApplicationSubmitted = false,
                            isError = false
                        )
                    }
                    SessionRestoreResult.NotAuthenticated -> throw IllegalStateException(
                        "Email confirmation finished, but the app session could not be restored. Continue with the same account and password."
                    )
                    is SessionRestoreResult.TemporarilyUnavailable -> {
                        _uiState.value = unavailableSessionState(
                            result,
                            "Email confirmed. Your saved session is being refreshed. Reconnect and tap continue to finish your Farmer application."
                        ).copy(
                            isFarmerRegistrationActive = true,
                            farmerAccountMayExist = true,
                            farmerEmailConfirmationRequired = false
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (generation == accountResolutionGeneration) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isAuthenticated = false,
                        isProfileVerified = false,
                        isAccountStateLoading = false,
                        accountAccess = null,
                        isFarmerRegistrationActive = true,
                        farmerAccountMayExist = true,
                        farmerEmailConfirmationRequired = true,
                        message = exception.apiMessage(
                            "Email confirmation returned to the app, but the secure session could not be restored. Continue with this same account and password."
                        ),
                        isError = true
                    )
                }
            }
        }
    }

    /** Requires a fresh sign-in after an Admin approves a Farmer application. */
    fun continueAfterFarmerApproval() {
        val userId = _uiState.value.userId ?: return
        farmerLifecyclePrefs.edit().putBoolean(approvalPromptKey(userId), true).apply()
        signOut(openSignInAfterSignOut = true)
    }

    /** Restores the safe, local Farmer draft without restoring or persisting a password. */
    fun resumeFarmerRegistrationDraft() {
        val draft = _farmerRegistrationDraft.value ?: return
        val current = _uiState.value
        if (current.isAuthenticated && !current.email.equals(draft.email, ignoreCase = true)) return
        _uiState.value = current.copy(
            isFarmerRegistrationActive = true,
            farmerAccountMayExist = true,
            farmerEmailConfirmationRequired = !current.isAuthenticated,
            email = current.email ?: draft.email,
            displayName = current.displayName.ifBlank { draft.displayName },
            message = current.message ?: if (current.isAuthenticated) {
                "Your email is confirmed. Your saved documents are ready; continue to submit your Farmer application."
            } else {
                "Your Farmer application details and encrypted photos are saved on this device. Confirm your email, then return here to continue."
            },
            isError = false
        )
    }

    fun clearFarmerRegistrationDocument(document: FarmerVerificationDocument) {
        val current = _farmerRegistrationDraft.value ?: return
        runCatching { farmerRegistrationDraftStore.remove(document) }.onFailure {
            showError("The saved ${document.title.lowercase()} could not be removed. Try again.")
            return
        }
        _farmerRegistrationDraft.value = current.copy(documents = current.documents - document)
    }

    fun consumeOpenSignInAfterSignOut() {
        if (_uiState.value.openSignInAfterSignOut) {
            _uiState.value = _uiState.value.copy(openSignInAfterSignOut = false)
        }
    }

    fun register(email: String, password: String, displayName: String) {
        if (_uiState.value.isLoading) return
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_email)); return
        }
        if (cleanName.isBlank() || cleanName.length > 50) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_display_name)); return
        }
        if (password.length < 8) {
            showError(getApplication<Application>().getString(R.string.auth_password_too_short)); return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                // Pass password exactly as entered (NO TRIMMING!)
                when (val result = supabaseAuthRepo.register(cleanEmail, password, cleanName)) {
                    is RegistrationResult.Authenticated -> {
                        runCatching {
                            val token = FirebaseTokenProvider.currentToken()
                            AppContainer.communicationRepository.registerToken(token)
                        }
                        resolveAuthenticatedUser(
                            result.user,
                            message = getApplication<Application>().getString(R.string.auth_account_created)
                        )
                    }
                    is RegistrationResult.EmailConfirmationRequired -> {
                        _uiState.value = AuthUiState(
                            isLoading = false,
                            isAuthenticated = false,
                            isProfileVerified = false,
                            message = "Your sign-up request was received for ${result.email}. Check that inbox for a confirmation link. You can sign in after you confirm your email.",
                            isError = false
                        )
                    }
                    is RegistrationResult.TemporarilyUnavailable -> {
                        _uiState.value = AuthUiState(
                            isLoading = false,
                            isAuthenticated = false,
                            isProfileVerified = false,
                            message = "We couldn't reach SAMA right now. Check your connection and try again.",
                            isError = true
                        )
                    }
                    is RegistrationResult.ProfileNotReady -> {
                        _uiState.value = AuthUiState(
                            isLoading = false,
                            isAuthenticated = false,
                            isProfileVerified = false,
                            message = "Account created, but profile verification is pending. Please sign in.",
                            isError = false
                        )
                    }
                }
            } catch (exception: Exception) {
                _uiState.value = AuthUiState(
                    isLoading = false,
                    isAuthenticated = false,
                    isProfileVerified = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_error)),
                    isError = true
                )
            }
        }
    }

    /** Creates or resumes a Farmer application without ever assigning a Farmer role client-side. */
    fun registerFarmer(
        email: String,
        password: String,
        displayName: String,
        documentUris: Map<FarmerVerificationDocument, String>,
        resumeExistingAccount: Boolean
    ) {
        if (_uiState.value.isLoading) return
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        val currentState = _uiState.value
        val continuingAuthenticatedAccount = resumeExistingAccount && currentState.isAuthenticated
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_email)); return
        }
        if (cleanName.isBlank() || cleanName.length > 50) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_display_name)); return
        }
        if (continuingAuthenticatedAccount && !currentState.email.equals(cleanEmail, ignoreCase = true)) {
            showError("The signed-in account does not match this Farmer application. Use the email address of the confirmed account.")
            return
        }
        if (password.length < 8 && !continuingAuthenticatedAccount) {
            showError(getApplication<Application>().getString(R.string.auth_password_too_short)); return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            val uploads = try {
                val savedDraft = _farmerRegistrationDraft.value ?: withContext(Dispatchers.IO) {
                    farmerRegistrationDraftStore.load()
                }
                val matchingDraft = savedDraft?.takeIf { it.email.equals(cleanEmail, ignoreCase = true) }
                withContext(Dispatchers.IO) {
                    FarmerVerificationDocument.entries.map { document ->
                        val selectedUri = documentUris[document].orEmpty()
                        if (selectedUri.isNotBlank()) {
                            readFarmerVerificationImage(getApplication<Application>(), document, selectedUri)
                        } else {
                            matchingDraft?.documents?.get(document)
                                ?: throw IllegalStateException("Select or restore ${document.title} before continuing.")
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = exception.apiMessage("Check each selected image and try again."),
                    isError = true
                )
                return@launch
            }

            val registrationDraft = FarmerRegistrationDraft(
                displayName = cleanName,
                email = cleanEmail,
                documents = uploads.associateBy { it.document }
            )
            try {
                withContext(Dispatchers.IO) { farmerRegistrationDraftStore.save(registrationDraft) }
                _farmerRegistrationDraft.value = registrationDraft
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = exception.apiMessage("Your documents could not be saved securely for recovery. Nothing was submitted; try again."),
                    isError = true
                )
                return@launch
            }

            var authenticatedUser: SessionUser? = null
            try {
                val user = if (resumeExistingAccount) {
                    when (val session = supabaseAuthRepo.restoreSession()) {
                        is SessionRestoreResult.Authenticated -> {
                            if (!session.user.email.equals(cleanEmail, ignoreCase = true)) {
                                throw IllegalStateException("The signed-in account does not match this Farmer application. Use the email address of the confirmed account.")
                            }
                            session.user
                        }
                        SessionRestoreResult.NotAuthenticated -> {
                            if (password.isBlank()) {
                                throw IllegalStateException("Your email is confirmed, but SAMA has no active sign-in session. Open the confirmation link again or enter the password for this same account.")
                            }
                            supabaseAuthRepo.signIn(cleanEmail, password)
                        }
                        is SessionRestoreResult.TemporarilyUnavailable ->
                            throw IllegalStateException("Connect to the internet before continuing your Farmer application.")
                    }
                } else {
                    val result = try {
                        supabaseAuthRepo.register(
                            cleanEmail,
                            password,
                            cleanName,
                            redirectUrl = SupabaseAuthRedirect.URL,
                            farmerApplicantIntent = true
                        )
                    } catch (registrationException: Exception) {
                        if (registrationException is CancellationException) throw registrationException
                        val registrationMessage = registrationException.apiMessage("Farmer sign-up could not be completed.")
                        if (!registrationMessage.isDuplicateEmailMessage()) throw registrationException

                        try {
                            RegistrationResult.Authenticated(supabaseAuthRepo.signIn(cleanEmail, password))
                        } catch (signInException: Exception) {
                            if (signInException is CancellationException) throw signInException
                            val signInMessage = signInException.apiMessage(
                                fallback = "Sign in with the existing account to continue.",
                                invalidCredentialsMessage = "Email or password is incorrect. Check your details and try again."
                            )
                            if (signInMessage.requiresEmailConfirmation()) {
                                _uiState.value = _uiState.value.copy(
                                    isLoading = false,
                                    isFarmerRegistrationActive = true,
                                    farmerAccountMayExist = true,
                                    farmerEmailConfirmationRequired = true,
                                    message = "An account already exists for this email, but its email is not confirmed. Open the confirmation email; its link should return to SAMA. Continue with this same account—no second account was created.",
                                    isError = false
                                )
                                return@launch
                            }
                            throw IllegalStateException(
                                if (signInMessage.contains("email or password is incorrect", ignoreCase = true)) {
                                    "An account with this email already exists, but that password doesn't match. Enter the password chosen during registration to continue this Farmer application."
                                } else signInMessage
                            )
                        }
                    }
                    when (result) {
                        is RegistrationResult.Authenticated -> result.user
                        is RegistrationResult.EmailConfirmationRequired -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                isFarmerRegistrationActive = true,
                                farmerAccountMayExist = true,
                                farmerEmailConfirmationRequired = true,
                                message = "Your sign-up request was received, but your Farmer application has not been submitted for review yet. Check ${result.email} for a confirmation link, then return to SAMA to continue with this account.",
                                isError = false
                            )
                            return@launch
                        }
                        is RegistrationResult.TemporarilyUnavailable -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                isFarmerRegistrationActive = true,
                                farmerAccountMayExist = true,
                                message = "We could not confirm whether sign-up finished. Check your email, then continue with this same account here. Do not create another account.",
                                isError = false
                            )
                            return@launch
                        }
                        is RegistrationResult.ProfileNotReady -> {
                            _uiState.value = _uiState.value.copy(
                                isLoading = false,
                                isFarmerRegistrationActive = true,
                                farmerAccountMayExist = true,
                                message = "Your account was created, but it is not ready yet. Sign in here with the same email and password to continue; do not register again.",
                                isError = false
                            )
                            return@launch
                        }
                    }
                }

                if (!user.role.equals("BUYER", ignoreCase = true)) {
                    throw IllegalStateException("Use an active Buyer account to start a Farmer verification application.")
                }
                authenticatedUser = user
                _uiState.value = user.toUiState().copy(
                    isLoading = true,
                    isAccountStateLoading = true,
                    isFarmerRegistrationActive = true,
                    farmerAccountMayExist = true,
                    farmerEmailConfirmationRequired = false,
                    farmerDocumentStatuses = emptyMap()
                )

                runCatching {
                    AppContainer.communicationRepository.registerToken(FirebaseTokenProvider.currentToken())
                }

                val verificationRepository = AppContainer.farmerVerificationRepository
                val submissionId = verificationRepository.beginApplication()
                _uiState.value = _uiState.value.copy(farmerSubmissionId = submissionId)

                val existingSubmission = verificationRepository.getMyLatestSubmission()
                if (existingSubmission?.id == submissionId && existingSubmission.status == "pending_review") {
                    markFarmerApplicationSubmitted(user, submissionId)
                    return@launch
                }
                if (existingSubmission?.id == submissionId && existingSubmission.status != "draft") {
                    throw IllegalStateException("This Farmer application is already under review. Please wait for the Admin's decision.")
                }

                val uploadedPaths = mutableMapOf<FarmerVerificationDocument, String>()
                uploads.forEach { upload ->
                    _uiState.value = _uiState.value.copy(
                        farmerDocumentStatuses = _uiState.value.farmerDocumentStatuses +
                            (upload.document.objectName to FarmerDocumentUploadStatus.UPLOADING)
                    )
                    try {
                        uploadedPaths[upload.document] = verificationRepository.uploadDocument(
                            submissionId = submissionId,
                            document = upload.document,
                            extension = upload.extension,
                            bytes = upload.bytes
                        )
                        _uiState.value = _uiState.value.copy(
                            farmerDocumentStatuses = _uiState.value.farmerDocumentStatuses +
                                (upload.document.objectName to FarmerDocumentUploadStatus.UPLOADED)
                        )
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (exception: Exception) {
                        _uiState.value = _uiState.value.copy(
                            farmerDocumentStatuses = _uiState.value.farmerDocumentStatuses +
                                (upload.document.objectName to FarmerDocumentUploadStatus.FAILED)
                        )
                        throw exception
                    }
                }

                verificationRepository.submitApplication(
                    submissionId = submissionId,
                    nationalIdFrontPath = uploadedPaths.getValue(FarmerVerificationDocument.NATIONAL_ID_FRONT),
                    nationalIdBackPath = uploadedPaths.getValue(FarmerVerificationDocument.NATIONAL_ID_BACK),
                    businessLicensePath = uploadedPaths.getValue(FarmerVerificationDocument.BUSINESS_LICENSE)
                )
                markFarmerApplicationSubmitted(user, submissionId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                val message = exception.apiMessage("Your Farmer application could not be completed. Retry with this same account.")
                val duplicateEmail = message.isDuplicateEmailMessage()
                val requiresEmailConfirmation = message.requiresEmailConfirmation()
                val activeUser = authenticatedUser
                if (activeUser != null) {
                    resolveAuthenticatedUser(activeUser)
                    if ((_uiState.value.accountAccess as? AccountAccessState.FarmerApplicant)?.status ==
                        FarmerApplicationStatus.PENDING_REVIEW
                    ) {
                        clearFarmerRegistrationDraft()
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isFarmerRegistrationActive = false,
                            farmerAccountMayExist = true,
                                farmerApplicationSubmitted = true,
                            message = "Your Farmer application was submitted successfully and is awaiting Admin review.",
                            isError = false,
                            farmerDocumentStatuses = FarmerVerificationDocument.entries.associate {
                                it.objectName to FarmerDocumentUploadStatus.UPLOADED
                            }
                        )
                        return@launch
                    }
                }
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isFarmerRegistrationActive = true,
                    farmerAccountMayExist = _uiState.value.farmerAccountMayExist ||
                        activeUser != null || resumeExistingAccount || duplicateEmail,
                    farmerEmailConfirmationRequired = _uiState.value.farmerEmailConfirmationRequired || requiresEmailConfirmation,
                    message = when {
                        requiresEmailConfirmation -> "Confirm your email first. The link should return to SAMA; if it does not, return here and continue with this same account. No second account will be created."
                        duplicateEmail -> "An account with this email already exists. Continue with that same account to submit the Farmer application; a second account was not created."
                        resumeExistingAccount && message.contains("email or password is incorrect", ignoreCase = true) -> "Your email is confirmed, but you're not signed in yet. Enter the same password you chose during registration to continue this Farmer application."
                        else -> message
                    },
                    isError = !duplicateEmail && !requiresEmailConfirmation
                )
            }
        }
    }

    fun retryFarmerSignUp() {
        if (_uiState.value.isLoading) return
        _uiState.value = _uiState.value.copy(
            farmerAccountMayExist = false,
            farmerEmailConfirmationRequired = false,
            message = "Try sign-up again only if the earlier attempt did not create an account.",
            isError = false
        )
    }

    /** Completes a draft or reviewed Farmer application for the already authenticated account. */
    fun submitFarmerApplicationDocuments(documentUris: Map<FarmerVerificationDocument, String>) {
        val current = _uiState.value
        if (current.isLoading || current.isAccountStateLoading) return
        val applicant = current.accountAccess as? AccountAccessState.FarmerApplicant ?: run {
            showError("Refresh your account status before submitting Farmer documents.")
            return
        }
        if (applicant.status == FarmerApplicationStatus.PENDING_REVIEW) {
            showError("Your application is already awaiting Admin review.")
            return
        }
        if (FarmerVerificationDocument.entries.any { documentUris[it].isNullOrBlank() }) {
            showError("Select the National ID front, National ID back, and renewed business license images.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            val uploads = try {
                withContext(Dispatchers.IO) {
                    FarmerVerificationDocument.entries.map { document ->
                        readFarmerVerificationImage(
                            getApplication<Application>(),
                            document,
                            documentUris.getValue(document)
                        )
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = exception.apiMessage("Check each selected image and try again."),
                    isError = true
                )
                return@launch
            }

            var account: SessionUser? = null
            try {
                val signedInAccount = when (val restored = supabaseAuthRepo.restoreSession()) {
                    is SessionRestoreResult.Authenticated -> restored.user
                    SessionRestoreResult.NotAuthenticated -> throw IllegalStateException("Your session expired. Sign in with this same account to continue.")
                    is SessionRestoreResult.TemporarilyUnavailable -> throw IllegalStateException("Connect to the internet before submitting your Farmer documents.")
                }
                account = signedInAccount
                if (signedInAccount.id != current.userId || !signedInAccount.role.equals("BUYER", ignoreCase = true)) {
                    throw IllegalStateException("Sign in with the account that owns this Farmer application.")
                }

                val verificationRepository = AppContainer.farmerVerificationRepository
                val before = verificationRepository.getMySubmissions()
                val currentSubmission = before.firstOrNull()
                if (currentSubmission?.status == "pending_review") {
                    resolveAuthenticatedUser(signedInAccount, "Your application is already awaiting Admin review.")
                    return@launch
                }
                if (currentSubmission != null && currentSubmission.status !in setOf(
                        "draft", "rejected", "document_correction_required"
                    )) {
                    throw IllegalStateException("This application cannot be resubmitted in its current status. Refresh and try again.")
                }

                val submissionId = verificationRepository.beginApplication()
                val draft = verificationRepository.getMyLatestSubmission()
                if (draft?.id != submissionId || draft.status != "draft") {
                    if (draft?.status == "pending_review") {
                        resolveAuthenticatedUser(signedInAccount, "Your application is already awaiting Admin review.")
                        return@launch
                    }
                    throw IllegalStateException("The application draft could not be confirmed. Refresh your status before retrying.")
                }

                val uploadedPaths = mutableMapOf<FarmerVerificationDocument, String>()
                uploads.forEach { upload ->
                    _uiState.value = _uiState.value.copy(
                        farmerDocumentStatuses = _uiState.value.farmerDocumentStatuses +
                            (upload.document.objectName to FarmerDocumentUploadStatus.UPLOADING)
                    )
                    try {
                        uploadedPaths[upload.document] = verificationRepository.uploadDocument(
                            submissionId = submissionId,
                            document = upload.document,
                            extension = upload.extension,
                            bytes = upload.bytes
                        )
                        _uiState.value = _uiState.value.copy(
                            farmerDocumentStatuses = _uiState.value.farmerDocumentStatuses +
                                (upload.document.objectName to FarmerDocumentUploadStatus.UPLOADED)
                        )
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (exception: Exception) {
                        _uiState.value = _uiState.value.copy(
                            farmerDocumentStatuses = _uiState.value.farmerDocumentStatuses +
                                (upload.document.objectName to FarmerDocumentUploadStatus.FAILED)
                        )
                        throw exception
                    }
                }

                verificationRepository.submitApplication(
                    submissionId = submissionId,
                    nationalIdFrontPath = uploadedPaths.getValue(FarmerVerificationDocument.NATIONAL_ID_FRONT),
                    nationalIdBackPath = uploadedPaths.getValue(FarmerVerificationDocument.NATIONAL_ID_BACK),
                    businessLicensePath = uploadedPaths.getValue(FarmerVerificationDocument.BUSINESS_LICENSE)
                )
                resolveAuthenticatedUser(
                    signedInAccount,
                    "Your Farmer application was submitted successfully and is awaiting Admin review."
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                val message = exception.apiMessage("Your Farmer application could not be submitted. Retry safely with this same account.")
                val user = account
                if (user != null) {
                    resolveAuthenticatedUser(user)
                    if ((_uiState.value.accountAccess as? AccountAccessState.FarmerApplicant)?.status ==
                        FarmerApplicationStatus.PENDING_REVIEW
                    ) {
                        _uiState.value = _uiState.value.copy(
                            message = "Your Farmer application was submitted successfully and is awaiting Admin review.",
                            isError = false,
                            farmerDocumentStatuses = FarmerVerificationDocument.entries.associate {
                                it.objectName to FarmerDocumentUploadStatus.UPLOADED
                            }
                        )
                        return@launch
                    }
                }
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = message,
                    isError = true
                )
            }
        }
    }

    fun clearFarmerDocumentStatus(document: FarmerVerificationDocument) {
        val updatedStatuses = _uiState.value.farmerDocumentStatuses - document.objectName
        if (updatedStatuses != _uiState.value.farmerDocumentStatuses) {
            _uiState.value = _uiState.value.copy(farmerDocumentStatuses = updatedStatuses)
        }
    }

    fun signIn(email: String, password: String) {
        if (_uiState.value.isLoading) return
        val cleanEmail = email.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() || password.isBlank()) {
            showError(getApplication<Application>().getString(R.string.auth_invalid_credentials_format)); return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                // Pass password exactly as entered (NO TRIMMING!)
                val user = supabaseAuthRepo.signIn(cleanEmail, password)
                runCatching {
                    val token = FirebaseTokenProvider.currentToken()
                    AppContainer.communicationRepository.registerToken(token)
                }
                resolveAuthenticatedUser(
                    user,
                    message = getApplication<Application>().getString(R.string.auth_signed_in)
                )
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isAuthenticated = false,
                    isProfileVerified = false,
                    isAccountStateLoading = false,
                    accountAccess = null,
                    message = exception.apiMessage(
                        fallback = getApplication<Application>().getString(R.string.auth_error),
                        invalidCredentialsMessage = "Email or password is incorrect. Check your details and try again."
                    ),
                    isError = true
                )
            }
        }
    }

    fun signInWithGoogle(idToken: String, rawNonce: String) {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                val user = supabaseAuthRepo.signInWithGoogle(idToken, rawNonce)
                runCatching {
                    AppContainer.communicationRepository.registerToken(FirebaseTokenProvider.currentToken())
                }
                resolveAuthenticatedUser(
                    user,
                    message = getApplication<Application>().getString(R.string.auth_signed_in)
                )
            } catch (exception: Exception) {
                if (exception is kotlinx.coroutines.CancellationException) throw exception
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isAuthenticated = false,
                    isProfileVerified = false,
                    isAccountStateLoading = false,
                    accountAccess = null,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_google_error)),
                    isError = true
                )
            }
        }
    }

    fun signOut(openSignInAfterSignOut: Boolean = false) {
        invalidateAccountResolution()
        val previous = _uiState.value
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
            try {
                runCatching {
                    val token = FirebaseTokenProvider.currentToken()
                    AppContainer.communicationRepository.removeToken(token)
                }
                supabaseAuthRepo.signOut()
                _uiState.value = AuthUiState(
                    email = previous.email.takeIf { openSignInAfterSignOut },
                    displayName = previous.displayName.takeIf { openSignInAfterSignOut }.orEmpty(),
                    message = if (openSignInAfterSignOut) {
                        "Your Farmer application is approved. Sign in with the same account to continue."
                    } else {
                        getApplication<Application>().getString(R.string.auth_signed_out)
                    },
                    openSignInAfterSignOut = openSignInAfterSignOut
                )
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_sign_out_error)),
                    isError = true
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, isError = false)
    }

    fun reportAuthenticationError(message: String) {
        showError(message)
    }

    fun refreshAuthState() {
        if (isRestoringSession) return
        isRestoringSession = true
        val generation = invalidateAccountResolution()

        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true, isAccountStateLoading = true)
            try {
                when (val result = supabaseAuthRepo.restoreSession()) {
                    is SessionRestoreResult.Authenticated -> {
                        runCatching {
                            AppContainer.communicationRepository.registerToken(FirebaseTokenProvider.currentToken())
                        }
                        if (generation == accountResolutionGeneration) {
                            resolveAuthenticatedUser(result.user)
                        }
                    }
                    is SessionRestoreResult.NotAuthenticated -> {
                        if (generation == accountResolutionGeneration) {
                            _uiState.value = AuthUiState(isLoading = false, isAuthenticated = false, isProfileVerified = false)
                        }
                    }
                    is SessionRestoreResult.TemporarilyUnavailable -> {
                        if (generation == accountResolutionGeneration) {
                            _uiState.value = unavailableSessionState(
                                result,
                                "Your saved session is being refreshed. Connect to the internet and try again; you should not need to sign in again."
                            )
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (generation == accountResolutionGeneration) {
                    _uiState.value = AuthUiState(
                        isLoading = false,
                        isAccountStateLoading = false,
                        accountAccess = AccountAccessState.Unavailable(
                            "We could not restore your account session. Reconnect and try again."
                        ),
                        message = exception.apiMessage("Connect to the internet and try again."),
                        isError = true
                    )
                }
            } finally {
                isRestoringSession = false
            }
        }
    }

    /** Refetches the authenticated profile and latest verification history. */
    fun refreshAccountState() {
        val current = _uiState.value
        if (current.isLoading || current.isAccountStateLoading) return
        if (!current.isAuthenticated) {
            refreshAuthState()
            return
        }
        val generation = invalidateAccountResolution()
        _uiState.value = current.copy(
            isAccountStateLoading = true,
            accountAccess = current.accountAccess,
            message = null,
            isError = false
        )
        viewModelScope.launch {
            try {
                when (val result = supabaseAuthRepo.restoreSession()) {
                    is SessionRestoreResult.Authenticated -> {
                        if (generation == accountResolutionGeneration) {
                            resolveAuthenticatedUser(result.user, preserveExistingAccess = true)
                            if (current.accountAccess is AccountAccessState.FarmerApplicant &&
                                _uiState.value.accountAccess == AccountAccessState.ApprovedFarmer
                            ) {
                                _uiState.value = _uiState.value.copy(
                                    message = "Your Farmer application was approved. Your Farmer workspace is ready.",
                                    isError = false
                                )
                            }
                        }
                    }
                    SessionRestoreResult.NotAuthenticated -> {
                        if (generation == accountResolutionGeneration) {
                            _uiState.value = AuthUiState(isAuthenticated = false, isProfileVerified = false)
                        }
                    }
                    is SessionRestoreResult.TemporarilyUnavailable -> {
                        if (generation == accountResolutionGeneration) {
                            _uiState.value = current.copy(
                                isAccountStateLoading = false,
                                accountAccess = current.accountAccess,
                                message = null,
                                isError = false
                            )
                        }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (generation == accountResolutionGeneration) {
                    _uiState.value = current.copy(
                        isAccountStateLoading = false,
                        accountAccess = current.accountAccess,
                        message = null,
                        isError = false
                    )
                }
            }
        }
    }

    fun loadProfile() = refreshAuthState()

    fun saveDisplayName(name: String) {
        val cleaned = name.trim()
        if (cleaned.isBlank() || cleaned.length > 50) {
            showError(getApplication<Application>().getString(R.string.auth_profile_name_invalid)); return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingProfile = true, message = null, isError = false)
            try {
                val user = supabaseAuthRepo.updateDisplayName(cleaned)
                resolveAuthenticatedUser(
                    user,
                    message = getApplication<Application>().getString(R.string.auth_profile_updated)
                )
                _uiState.value = _uiState.value.copy(isSavingProfile = false)
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSavingProfile = false,
                    message = exception.apiMessage(getApplication<Application>().getString(R.string.auth_profile_save_error)),
                    isError = true
                )
            }
        }
    }

    fun changePassword(newPassword: String) {
        if (_uiState.value.isChangingPassword) return
        val current = _uiState.value
        if (!current.isAuthenticated || current.userId.isNullOrBlank()) {
            _uiState.value = current.copy(
                passwordChangeMessage = "Sign in again before changing your password.",
                passwordChangeIsError = true,
                passwordChangeSucceeded = false
            )
            return
        }
        if (newPassword.length < 8 || newPassword.toByteArray(Charsets.UTF_8).size > 72) {
            _uiState.value = current.copy(
                passwordChangeMessage = if (newPassword.length < 8) {
                    "Use a password with at least 8 characters."
                } else {
                    "Password is too long. Choose a shorter password."
                },
                passwordChangeIsError = true,
                passwordChangeSucceeded = false
            )
            return
        }

        _uiState.value = current.copy(
            isChangingPassword = true,
            passwordChangeMessage = null,
            passwordChangeIsError = false,
            passwordChangeSucceeded = false
        )
        viewModelScope.launch {
            try {
                supabaseAuthRepo.changePassword(newPassword)
                _uiState.value = _uiState.value.copy(
                    isChangingPassword = false,
                    passwordChangeMessage = "Password changed. Use your new password next time you sign in.",
                    passwordChangeIsError = false,
                    passwordChangeSucceeded = true
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    isChangingPassword = false,
                    passwordChangeMessage = exception.apiMessage("Password could not be changed. Check your connection and try again."),
                    passwordChangeIsError = true,
                    passwordChangeSucceeded = false
                )
            }
        }
    }

    fun clearPasswordChangeState() {
        _uiState.value = _uiState.value.copy(
            isChangingPassword = false,
            passwordChangeMessage = null,
            passwordChangeIsError = false,
            passwordChangeSucceeded = false
        )
    }

    private fun SessionUser.toUiState() = AuthUiState(
        isLoading = false,
        isAuthenticated = true,
        isProfileVerified = true,
        userId = id,
        email = email,
        displayName = displayName,
        role = role
    )

    private fun unavailableSessionState(
        result: SessionRestoreResult.TemporarilyUnavailable,
        message: String
    ): AuthUiState {
        val cached = result.cachedUser?.toUiState()
        return (cached ?: AuthUiState()).copy(
            isLoading = false,
            isAuthenticated = result.sessionMayBeActive || cached != null,
            isProfileVerified = false,
            isAccountStateLoading = false,
            accountAccess = AccountAccessState.Unavailable(message),
            message = message,
            isError = false
        )
    }

    private suspend fun markFarmerApplicationSubmitted(user: SessionUser, submissionId: String) {
        resolveAuthenticatedUser(
            user,
            message = "Your Farmer application was submitted successfully and is awaiting Admin review. Farmer marketplace access is available after approval."
        )
        clearFarmerRegistrationDraft()
        _uiState.value = _uiState.value.copy(
            isFarmerRegistrationActive = false,
            farmerAccountMayExist = true,
            farmerApplicationSubmitted = true,
            farmerSubmissionId = submissionId,
            farmerDocumentStatuses = FarmerVerificationDocument.entries.associate {
                it.objectName to FarmerDocumentUploadStatus.UPLOADED
            },
            isError = false
        )
    }

    private suspend fun clearFarmerRegistrationDraft() {
        runCatching { withContext(Dispatchers.IO) { farmerRegistrationDraftStore.clear() } }
        _farmerRegistrationDraft.value = null
    }

    private suspend fun resolveAuthenticatedUser(
        user: SessionUser,
        message: String? = null,
        preserveExistingAccess: Boolean = false
    ) {
        val generation = invalidateAccountResolution()
        val current = _uiState.value
        val existingAccess = current.accountAccess.takeIf {
            preserveExistingAccess && current.isAuthenticated && current.userId == user.id
        }
        val base = user.toUiState().copy(
            isAccountStateLoading = true,
            accountAccess = existingAccess
        )
        _uiState.value = base
        try {
            val normalizedRole = user.role.trim().uppercase(java.util.Locale.ROOT)
            val history = if (normalizedRole in setOf("ADMIN", "EXPERT")) {
                emptyList()
            } else {
                AppContainer.farmerVerificationRepository.getMySubmissions()
            }
            val hasFarmerRegistrationIntent = supabaseClient.auth.currentUserOrNull()
                ?.takeIf { it.id == user.id }
                ?.userMetadata
                ?.get("registration_intent") == JsonPrimitive("farmer_verification")
            val access = resolveAccountAccess(user.id, user.role, history, hasFarmerRegistrationIntent)
            if (generation == accountResolutionGeneration) {
                _uiState.value = base.copy(
                    isAccountStateLoading = false,
                    accountAccess = access,
                    message = message,
                    isError = false
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            if (generation == accountResolutionGeneration) {
                _uiState.value = base.copy(
                    isAccountStateLoading = false,
                    accountAccess = existingAccess ?: AccountAccessState.Unavailable(
                        "We could not verify your account status. Check your connection and try again."
                    ),
                    message = null,
                    isError = false
                )
            }
        }
    }

    private fun resolveAccountAccess(
        userId: String,
        role: String,
        history: List<com.example.agrimarket.data.remote.supabase.FarmerVerificationSubmissionDto>,
        hasFarmerRegistrationIntent: Boolean = false
    ): AccountAccessState {
        val normalizedRole = role.trim().uppercase(java.util.Locale.ROOT)
        if (normalizedRole == "ADMIN") return AccountAccessState.Admin
        if (normalizedRole == "EXPERT") return AccountAccessState.OtherRole(role)

        val latest = history.firstOrNull()
        val previousDecision = history.drop(1).firstOrNull {
            it.status in setOf("approved", "rejected", "document_correction_required")
        }
        val effective = if (latest?.status == "draft" && previousDecision != null) previousDecision else latest

        fun applicant(status: String, hasDraft: Boolean = false): AccountAccessState = when (status) {
            "draft" -> AccountAccessState.FarmerApplicant(
                FarmerApplicationStatus.DRAFT,
                submittedAt = null,
                hasDraft = true
            )
            "pending_review" -> AccountAccessState.FarmerApplicant(
                FarmerApplicationStatus.PENDING_REVIEW,
                submittedAt = effective?.submittedAt,
                reviewedAt = effective?.reviewedAt,
                reviewReason = effective?.reviewReason
            )
            "rejected" -> AccountAccessState.FarmerApplicant(
                FarmerApplicationStatus.REJECTED,
                submittedAt = effective?.submittedAt,
                reviewedAt = effective?.reviewedAt,
                reviewReason = effective?.reviewReason,
                hasDraft = hasDraft
            )
            "document_correction_required" -> AccountAccessState.FarmerApplicant(
                FarmerApplicationStatus.DOCUMENT_CORRECTION_REQUIRED,
                submittedAt = effective?.submittedAt,
                reviewedAt = effective?.reviewedAt,
                reviewReason = effective?.reviewReason,
                hasDraft = hasDraft
            )
            else -> AccountAccessState.Unavailable("Your Farmer application has an unknown status. Contact support for help.")
        }

        if (latest?.status == "draft") {
            if (effective !== latest) {
                val priorStatus = effective?.status.orEmpty()
                if (priorStatus == "rejected" || priorStatus == "document_correction_required") {
                    return applicant(priorStatus, hasDraft = true)
                }
            }
            return applicant("draft", hasDraft = true)
        }

        return when (normalizedRole) {
            "BUYER" -> when (latest?.status) {
                null -> if (hasFarmerRegistrationIntent) applicant("draft") else AccountAccessState.Buyer
                "pending_review", "rejected", "document_correction_required" -> applicant(latest.status)
                "approved" -> AccountAccessState.Unavailable(
                    "Your approved Farmer account is still being synchronized. Refresh your account status."
                )
                else -> applicant(latest.status)
            }
            "FARMER" -> when (latest?.status) {
                null -> AccountAccessState.ApprovedFarmer // Legacy Farmers have no verification row.
                "approved" -> if (farmerLifecyclePrefs.getBoolean(approvalPromptKey(userId), false)) {
                    AccountAccessState.ApprovedFarmer
                } else {
                    AccountAccessState.FarmerApprovedAwaitingSignIn
                }
                else -> applicant(latest.status)
            }
            else -> AccountAccessState.Unavailable("Your account role could not be verified. Sign out and try again.")
        }
    }

    @Synchronized
    private fun invalidateAccountResolution(): Int {
        accountResolutionGeneration += 1
        return accountResolutionGeneration
    }

    private fun String.isDuplicateEmailMessage(): Boolean =
        contains("already registered", ignoreCase = true) ||
            contains("already exists", ignoreCase = true) ||
            contains("already been registered", ignoreCase = true)

    private fun String.requiresEmailConfirmation(): Boolean =
        contains("email not confirmed", ignoreCase = true) ||
            contains("email_not_confirmed", ignoreCase = true) ||
            contains("confirm your email", ignoreCase = true) ||
            contains("email confirmation", ignoreCase = true)

    private fun approvalPromptKey(userId: String): String = "approved_farmer_sign_in_seen_$userId"

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(isLoading = false, message = message, isError = true)
    }
}
