package com.example.agrimarket.viewmodel

/** Safe account-routing state derived from the authenticated profile and verification history. */
sealed class AccountAccessState {
    object Buyer : AccountAccessState()
    object ApprovedFarmer : AccountAccessState()
    object FarmerApprovedAwaitingSignIn : AccountAccessState()
    object Admin : AccountAccessState()
    data class OtherRole(val role: String) : AccountAccessState()
    data class Unavailable(val message: String) : AccountAccessState()

    data class FarmerApplicant(
        val status: FarmerApplicationStatus,
        val submittedAt: String? = null,
        val reviewedAt: String? = null,
        val reviewReason: String? = null,
        /** True when a resumable draft already exists in the backend. */
        val hasDraft: Boolean = false
    ) : AccountAccessState()
}

enum class FarmerApplicationStatus {
    DRAFT,
    PENDING_REVIEW,
    REJECTED,
    DOCUMENT_CORRECTION_REQUIRED
}
