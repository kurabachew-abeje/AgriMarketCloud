package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.supabase.FarmerVerificationSubmissionDto
import com.example.agrimarket.data.remote.supabase.FarmerVerificationApplication
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/** Authenticated client operations for the private Farmer verification workflow. */
class SupabaseFarmerVerificationRepository {
    suspend fun beginApplication(): String = supabaseClient.postgrest.rpc(
        function = "begin_farmer_verification_application",
        parameters = buildJsonObject {}
    ).decodeAs<String>()

    suspend fun getMyLatestSubmission(): FarmerVerificationSubmissionDto? = getMySubmissions(limit = 1).firstOrNull()

    /** RLS restricts these records to the authenticated applicant or an Admin. */
    suspend fun getMySubmissions(limit: Int = 10): List<FarmerVerificationSubmissionDto> = supabaseClient
        .from("farmer_verification_submissions")
        .select(Columns.raw(SUBMISSION_COLUMNS)) {
            order("created_at", Order.DESCENDING)
            limit(limit.coerceIn(1, 25).toLong())
        }
        .decodeList<FarmerVerificationSubmissionDto>()

    suspend fun getAdminSubmissions(status: String? = null): List<FarmerVerificationSubmissionDto> =
        supabaseClient.from("farmer_verification_submissions").select(Columns.raw(SUBMISSION_COLUMNS)) {
            if (!status.isNullOrBlank()) filter { eq("status", status.trim().lowercase(Locale.ROOT)) }
            order("created_at", Order.DESCENDING)
            limit(500)
        }.decodeList()

    /** Reads pending applications and their profiles through the existing Admin RLS policies. */
    suspend fun getAdminPendingApplications(): List<FarmerVerificationApplication> {
        val submissions = supabaseClient.from("farmer_verification_submissions")
            .select(Columns.raw(SUBMISSION_COLUMNS)) {
                filter { eq("status", "pending_review") }
                order("submitted_at", Order.DESCENDING)
                limit(500)
            }
            .decodeList<FarmerVerificationSubmissionDto>()
        if (submissions.isEmpty()) return emptyList()

        val profiles = supabaseClient.from("profiles")
            .select(Columns.raw("id, email, display_name")) {
                filter { isIn("id", submissions.map { it.farmerId }.distinct()) }
            }
            .decodeList<VerificationApplicantProfileDto>()
            .associateBy { it.id }

        return submissions.map { submission ->
            val profile = profiles[submission.farmerId]
            FarmerVerificationApplication(
                submission = submission,
                applicantName = profile?.displayName.orEmpty().ifBlank { "Farmer applicant" },
                applicantEmail = profile?.email.orEmpty()
            )
        }
    }

    suspend fun uploadDocument(
        submissionId: String,
        document: FarmerVerificationDocument,
        extension: String,
        bytes: ByteArray
    ): String {
        val userId = requireCurrentUserId()
        val safeSubmissionId = UUID.fromString(submissionId).toString()
        require(bytes.isNotEmpty()) { "Choose a verification image before uploading." }
        require(bytes.size <= MAX_DOCUMENT_BYTES) { "Each verification image must be 5 MB or smaller." }

        val (safeExtension, contentType) = when (extension.trim().lowercase(Locale.ROOT).removePrefix(".")) {
            "jpg", "jpeg" -> "jpg" to ContentType.Image.JPEG
            "png" -> "png" to ContentType.Image.PNG
            "webp" -> "webp" to ContentType("image", "webp")
            else -> throw IllegalArgumentException("Use a JPEG, PNG, or WebP image.")
        }
        val path = "$userId/$safeSubmissionId/${document.objectName}.$safeExtension"
        supabaseClient.storage.from(VERIFICATION_BUCKET).upload(path, bytes) {
            // Repeating an upload after a lost network response safely replaces
            // only this user's file while its application is still a draft.
            upsert = true
            this.contentType = contentType
        }
        return path
    }

    suspend fun submitApplication(
        submissionId: String,
        nationalIdFrontPath: String,
        nationalIdBackPath: String,
        businessLicensePath: String
    ): String {
        val result = supabaseClient.postgrest.rpc(
            function = "submit_farmer_verification_application",
            parameters = buildJsonObject {
                put("p_submission_id", UUID.fromString(submissionId).toString())
                put("p_national_id_front_path", nationalIdFrontPath)
                put("p_national_id_back_path", nationalIdBackPath)
                put("p_business_license_path", businessLicensePath)
            }
        )
        return result.decodeAs<String>()
    }

    suspend fun reviewApplication(submissionId: String, decision: String, reason: String? = null): String {
        val normalizedDecision = decision.trim().lowercase(Locale.ROOT)
        require(normalizedDecision in setOf("approved", "rejected", "document_correction_required")) {
            "Choose a valid verification decision."
        }
        val result = supabaseClient.postgrest.rpc(
            function = "admin_review_farmer_verification",
            parameters = buildJsonObject {
                put("p_submission_id", UUID.fromString(submissionId).toString())
                put("p_decision", normalizedDecision)
                put("p_reason", reason?.trim()?.takeIf { it.isNotEmpty() })
            }
        )
        return result.decodeAs<String>()
    }

    /** Creates a short-lived URL; storage RLS still decides whether this user may read the path. */
    suspend fun createDocumentPreviewUrl(path: String): String {
        require(path.matches(VERIFICATION_DOCUMENT_PATH)) {
            "Invalid verification document path."
        }
        requireCurrentUserId()
        return supabaseClient.storage
            .from(VERIFICATION_BUCKET)
            .createSignedUrl(path, 300.seconds)
    }

    private fun requireCurrentUserId(): String =
        supabaseClient.auth.currentUserOrNull()?.id ?: error("Sign in to access Farmer verification documents.")

    private companion object {
        const val VERIFICATION_BUCKET = "farmer-verification-documents"
        const val MAX_DOCUMENT_BYTES = 5 * 1024 * 1024
        const val SUBMISSION_COLUMNS =
            "id, farmer_id, status, national_id_front_path, national_id_back_path, business_license_path, created_at, submitted_at, updated_at, reviewed_by, reviewed_at, review_reason"
        val VERIFICATION_DOCUMENT_PATH = Regex(
            "^[0-9a-fA-F-]{36}/[0-9a-fA-F-]{36}/(national_id_front|national_id_back|business_license)\\.(jpg|jpeg|png|webp)$"
        )
    }
}

@Serializable
private data class VerificationApplicantProfileDto(
    val id: String,
    val email: String? = null,
    @SerialName("display_name") val displayName: String? = null
)
