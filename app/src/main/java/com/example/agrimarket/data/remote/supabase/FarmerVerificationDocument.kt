package com.example.agrimarket.data.remote.supabase

enum class FarmerVerificationDocument(val objectName: String, val title: String, val guidance: String) {
    NATIONAL_ID_FRONT(
        objectName = "national_id_front",
        title = "National ID · front side",
        guidance = "Take a clear, readable photo of the front of your National ID."
    ),
    NATIONAL_ID_BACK(
        objectName = "national_id_back",
        title = "National ID · back side",
        guidance = "Take a clear, readable photo of the back of your National ID."
    ),
    BUSINESS_LICENSE(
        objectName = "business_license",
        title = "Renewed business license",
        guidance = "Upload a clear image of your current, renewed business license."
    )
}

data class FarmerVerificationDocumentUpload(
    val document: FarmerVerificationDocument,
    val extension: String,
    val bytes: ByteArray
)
