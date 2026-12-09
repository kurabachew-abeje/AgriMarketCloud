package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApprovedFarmerSummaryDto(
    @SerialName("farmer_id") val farmerId: String,
    @SerialName("display_name") val displayName: String,
    val email: String,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("profile_created_at") val profileCreatedAt: String? = null,
    @SerialName("verification_status") val verificationStatus: String,
    @SerialName("approval_date") val approvalDate: String? = null,
    @SerialName("reviewer_name") val reviewerName: String? = null,
    @SerialName("contact_phone") val contactPhone: String? = null
)

@Serializable
data class ApprovedFarmerDetailsDto(
    @SerialName("farmer_id") val farmerId: String,
    @SerialName("display_name") val displayName: String,
    val email: String,
    val role: String,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("profile_created_at") val profileCreatedAt: String? = null,
    @SerialName("verification_status") val verificationStatus: String,
    @SerialName("approval_date") val approvalDate: String? = null,
    @SerialName("reviewer_name") val reviewerName: String? = null,
    @SerialName("contact_phone") val contactPhone: String = "",
    @SerialName("telebirr_number") val telebirrNumber: String = "",
    @SerialName("cbe_account_name") val cbeAccountName: String = "",
    @SerialName("cbe_account_number") val cbeAccountNumber: String = "",
    @SerialName("address_country") val addressCountry: String = "Ethiopia",
    @SerialName("address_region") val addressRegion: String = "",
    @SerialName("address_zone") val addressZone: String = "",
    @SerialName("address_city") val addressCity: String = "",
    val submissions: List<ApprovedFarmerSubmissionDto> = emptyList(),
    @SerialName("approved_document_paths") val approvedDocumentPaths: ApprovedFarmerDocumentPathsDto? = null
)

@Serializable
data class ApprovedFarmerSubmissionDto(
    @SerialName("submission_id") val submissionId: String,
    val status: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("review_reason") val reviewReason: String? = null,
    @SerialName("reviewer_name") val reviewerName: String? = null
)

@Serializable
data class ApprovedFarmerDocumentPathsDto(
    @SerialName("national_id_front_path") val nationalIdFrontPath: String? = null,
    @SerialName("national_id_back_path") val nationalIdBackPath: String? = null,
    @SerialName("business_license_path") val businessLicensePath: String? = null
)
