
package com.example.agrimarket.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.example.agrimarket.BuildConfig
import com.example.agrimarket.R
import coil.compose.SubcomposeAsyncImage

@Composable
fun ProductImage(
    imageUrl: String,
    productName: String,
    modifier: Modifier = Modifier
) {
    val resolvedImage = remember(imageUrl) {
        if (imageUrl.isBlank() || !Uri.parse(imageUrl).scheme.isNullOrBlank()) {
            imageUrl
        } else {
            BuildConfig.API_BASE_URL.trimEnd('/') + "/" + imageUrl.trimStart('/')
        }
    }
    var imageFailed by remember(imageUrl) {
        mutableStateOf(imageUrl.isBlank())
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (imageFailed) {
            PlaceholderContent()
        } else {
            SubcomposeAsyncImage(
                model = resolvedImage,
                contentDescription = productName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                error = {
                    PlaceholderContent()
                },
                onError = {
                    imageFailed = true
                }
            )
        }
    }
}

@Composable
private fun PlaceholderContent() {
    androidx.compose.foundation.layout.Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(38.dp)
        )
        Text(
            text = stringResource(R.string.product_photo_placeholder),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}