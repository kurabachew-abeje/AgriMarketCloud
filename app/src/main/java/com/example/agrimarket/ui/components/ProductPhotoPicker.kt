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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.agrimarket.R
import java.io.File
import java.util.UUID

@Composable
fun ProductPhotoPicker(
    currentImageUrl: String,
    productName: String,
    selectedPhoto: Uri?,
    onPhotoSelected: (Uri?) -> Unit,
    onRemovePhoto: () -> Unit,
    enabled: Boolean = true
) {
    val context = LocalContext.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var capturedPhotoFile by remember { mutableStateOf<File?>(null) }
    var cameraError by remember { mutableStateOf(false) }
    var confirmRemovePhoto by remember { mutableStateOf(false) }

    DisposableEffect(capturedPhotoFile) {
        onDispose { capturedPhotoFile?.delete() }
    }

    DisposableEffect(selectedPhoto) {
        val uri = selectedPhoto
        onDispose {
            if (uri != null) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            cameraError = false
            capturedPhotoFile?.delete()
            capturedPhotoFile = null
            cameraUri = null
            onPhotoSelected(uri)
        }
    }

    val camera = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        if (saved && cameraUri != null) {
            cameraError = false
            onPhotoSelected(cameraUri)
        } else {
            cameraError = true
            capturedPhotoFile?.delete()
            capturedPhotoFile = null
            cameraUri = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProductImage(
            imageUrl = selectedPhoto?.toString() ?: currentImageUrl,
            productName = productName.ifBlank { stringResource(R.string.product_photo_alt) },
            modifier = Modifier.fillMaxWidth().height(190.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Text(stringResource(R.string.product_photo_choose_file))
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        val directory = File(context.cacheDir, "product-photos").apply { mkdirs() }
                        val file = File(directory, "capture-${UUID.randomUUID()}.jpg")
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        capturedPhotoFile?.delete()
                        capturedPhotoFile = file
                        cameraUri = uri
                        cameraError = false
                        camera.launch(uri)
                    }.onFailure {
                        cameraError = true
                        capturedPhotoFile?.delete()
                        capturedPhotoFile = null
                        cameraUri = null
                    }
                },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Text(stringResource(R.string.product_photo_take_picture))
            }
        }
        if (cameraError) {
            Text(
                text = stringResource(R.string.product_photo_camera_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (selectedPhoto != null || currentImageUrl.isNotBlank()) {
            OutlinedButton(
                onClick = { confirmRemovePhoto = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null)
                Text(stringResource(R.string.product_photo_remove))
            }
        }
    }

    if (confirmRemovePhoto) AlertDialog(
        onDismissRequest = { confirmRemovePhoto = false },
        title = { Text(stringResource(R.string.product_photo_remove) + "?") },
        text = { Text("This product will no longer have this photo after you save your changes.") },
        confirmButton = {
            Button(
                onClick = {
                    capturedPhotoFile?.delete()
                    capturedPhotoFile = null
                    cameraUri = null
                    onPhotoSelected(null)
                    onRemovePhoto()
                    confirmRemovePhoto = false
                },
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text(stringResource(R.string.product_photo_remove)) }
        },
        dismissButton = { TextButton(onClick = { confirmRemovePhoto = false }) { Text(stringResource(R.string.common_cancel)) } },
        shape = RoundedCornerShape(24.dp)
    )
}
