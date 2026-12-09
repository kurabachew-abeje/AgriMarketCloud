package com.example.agrimarket.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.agrimarket.R

@Composable
fun SamaBrandMark(
    modifier: Modifier = Modifier,
    contentDescription: String? = "Smart Agri app icon"
) {
    Image(
        painter = painterResource(R.drawable.ic_sama_brand_mark),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit
    )
}

@Composable
fun SmartAgriLogo(
    modifier: Modifier = Modifier,
    onDarkBackground: Boolean = false,
    contentDescription: String = "Smart Agri — Market and Advisory"
) {
    Image(
        painter = painterResource(
            if (onDarkBackground) R.drawable.smart_agri_logo_inverse else R.drawable.smart_agri_logo
        ),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit
    )
}
