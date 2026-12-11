package com.example.agrimarket.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.agrimarket.data.remote.supabase.FarmerVerificationDocument
import java.io.File
import java.util.UUID

@Composable
fun FarmerVerificationDocumentPicker(
    document: FarmerVerificationDocument,
    selectedUri: Uri?,
    previewBytes: ByteArray? = null,
    uploadState: String,
    enabled: Boolean,
    onSelected: (Uri?) -> Unit
) {
    val context = LocalContext.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraError by remember { mutableStateOf(false) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            cameraError = false
            onSelected(uri)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved && cameraUri != null) {
            cameraError = false
            onSelected(cameraUri)
        } else {
            cameraError = true
            cameraUri = null
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(document.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(document.guidance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (selectedUri != null) {
                    ProductImage(
                        imageUrl = selectedUri.toString(),
                        productName = document.title,
                        modifier = Modifier.fillMaxWidth().height(160.dp)
                    )
                } else if (previewBytes != null) {
                    coil.compose.SubcomposeAsyncImage(
                        model = previewBytes,
                        contentDescription = "Saved ${document.title} preview",
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Text(if (selectedUri == null && previewBytes == null) "Gallery" else "Replace")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val directory = File(context.cacheDir, "product-photos").apply { mkdirs() }
                                val file = File(directory, "verification-${UUID.randomUUID()}.jpg")
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                cameraUri = uri
                                cameraError = false
                                camera.launch(uri)
                            }.onFailure {
                                cameraError = true
                            }
                        },
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Text("Camera")
                    }
                }
                if (selectedUri != null || previewBytes != null) {
                    OutlinedButton(
                        onClick = { onSelected(null); cameraError = false },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                        Text("Remove image")
                    }
                }
                when {
                    cameraError -> DocumentStatus("Camera image was not captured. Try again or choose from your gallery.", error = true)
                    selectedUri == null -> DocumentStatus("Required · no image selected", error = true)
                    uploadState == "UPLOADING" -> DocumentStatus("Uploading securely…", error = false)
                    uploadState == "UPLOADED" -> DocumentStatus("Uploaded securely", error = false, success = true)
                    uploadState == "FAILED" -> DocumentStatus("Upload failed · retry the application", error = true)
                    else -> DocumentStatus("Image selected · ready to upload", error = false)
                }
        }
    }
}
@Composable
private fun DocumentStatus(text: String, error: Boolean, success: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (success) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        else if (error) Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(
            text,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium
        )
    }
}
