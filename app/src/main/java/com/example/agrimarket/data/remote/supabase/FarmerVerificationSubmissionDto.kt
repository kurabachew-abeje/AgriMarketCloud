package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FarmerVerificationSubmissionDto(
    val id: String,
    @SerialName("farmer_id") val farmerId: String,
    val status: String,
    @SerialName("national_id_front_path") val nationalIdFrontPath: String? = null,
    @SerialName("national_id_back_path") val nationalIdBackPath: String? = null,
    @SerialName("business_license_path") val businessLicensePath: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("review_reason") val reviewReason: String? = null
)

data class FarmerVerificationApplication(
    val submission: FarmerVerificationSubmissionDto,
    val applicantName: String,
    val applicantEmail: String
) {
    val submittedDocumentCount: Int
        get() = listOf(
            submission.nationalIdFrontPath,
            submission.nationalIdBackPath,
            submission.businessLicensePath
        ).count { !it.isNullOrBlank() }
}
