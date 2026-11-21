package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MarketplaceIntroScreen(
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SamaBgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 80.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OnboardingTopHeader(tagline = "Buy • Sell • Grow")

            OnboardingHeaderTitle(
                title = "Buy & Sell Agricultural Products",
                description = "Find quality seeds, fertilizers, tools, and fresh produce — or sell your harvest to a wider market."
            )

            // Search Bar Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                OutlinedTextField(
                    value = "",
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search products...", color = Color(0xFFA0A0A0)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF666666)) },
                    readOnly = true,
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SamaButtonGreen,
                        unfocusedBorderColor = Color(0xFFE0E0E0),
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )
            }

            // Product Category Cards (4 Items)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MarketCategoryChip("Seeds", Icons.Default.Eco, Color(0xFFE8F5E9), SamaButtonGreen, Modifier.weight(1f))
                MarketCategoryChip("Fertilizers", Icons.Default.WaterDrop, Color(0xFFFFF3E0), Color(0xFFE65100), Modifier.weight(1f))
                MarketCategoryChip("Tools", Icons.Default.Build, Color(0xFFE1F5FE), Color(0xFF0288D1), Modifier.weight(1f))
                MarketCategoryChip("Produce", Icons.Default.ShoppingCart, Color(0xFFFFF8E1), SamaGold, Modifier.weight(1f))
            }

            // Featured Products Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Featured Products",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E1E1E)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "See all",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = SamaButtonGreen
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = SamaButtonGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Featured Sample Product Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SampleOnboardingProductCard(
                    title = "Urea Fertilizer",
                    subtitle = "50 kg • High quality",
                    price = "1,250 ETB",
                    imageUrl = "https://images.unsplash.com/photo-1585314062340-f1a5a7c9328d?q=80&w=400",
                    modifier = Modifier.weight(1f)
                )
                SampleOnboardingProductCard(
                    title = "Improved Maize Seeds",
                    subtitle = "2 kg • Certified",
                    price = "850 ETB",
                    imageUrl = "https://images.unsplash.com/photo-1551754655-cd27e38d2076?q=80&w=400",
                    modifier = Modifier.weight(1f)
                )
            }

            // Banner Image
            OnboardingImageBanner(
                imageUrl = "https://images.unsplash.com/photo-1500937386664-56d1dfef3854?q=80&w=800",
                contentDescription = "Farmer in field with fresh harvest",
                badgeText = "Local Farmers\nGlobal Opportunities",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(140.dp)
            )
        }

        // Footer Navigation
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            OnboardingFooter(
                currentPage = 1,
                onBack = onBack,
                onSkip = onSkip,
                onNext = onNext
            )
        }
    }
}

@Composable
private fun MarketCategoryChip(
    title: String,
    icon: ImageVector,
    bgColor: Color,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bgColor,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E1E1E),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SampleOnboardingProductCard(
    title: String,
    subtitle: String,
    price: String,
    imageUrl: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(Color(0xFFF9E8C9), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Eco, contentDescription = null, tint = SamaButtonGreen, modifier = Modifier.size(32.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E), maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF777777), maxLines = 1, fontSize = 11.sp)
            Text(price, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SamaButtonGreen)
            Button(
                onClick = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)
            ) {
                Text("Add to Cart", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
