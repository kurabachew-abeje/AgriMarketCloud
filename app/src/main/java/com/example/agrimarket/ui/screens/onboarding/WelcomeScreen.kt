package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WelcomeScreen(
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
            OnboardingTopHeader(tagline = "Better Farmers • Healthier Food • Brighter Future")

            OnboardingHeaderTitle(
                title = "Your Farm, Smarter Every Day",
                description = "Buy and sell agricultural products, get expert advice, check the weather, and grow your farm — all in one app."
            )

            // Farmer Photography Banner with Badge
            OnboardingImageBanner(
                imageUrl = "https://images.unsplash.com/photo-1592982537447-7440770cbfc9?q=80&w=800",
                contentDescription = "Ethiopian farmer using smartphone in green field",
                badgeText = "Healthy Crops\nBetter Tomorrow",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(180.dp)
            )

            // 6 Feature Cards (Grid 3 columns x 2 rows)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WelcomeFeatureCard(
                        title = "Marketplace",
                        description = "Buy & sell farm products",
                        icon = Icons.Default.ShoppingCart,
                        iconBgColor = Color(0xFFE8F5E9),
                        iconTint = SamaButtonGreen,
                        modifier = Modifier.weight(1f)
                    )
                    WelcomeFeatureCard(
                        title = "Expert Advisory",
                        description = "Get trusted farming advice",
                        icon = Icons.Default.Eco,
                        iconBgColor = Color(0xFFE8F5E9),
                        iconTint = SamaButtonGreen,
                        modifier = Modifier.weight(1f)
                    )
                    WelcomeFeatureCard(
                        title = "Weather Forecast",
                        description = "Plan better with real-time weather",
                        icon = Icons.Default.WbSunny,
                        iconBgColor = Color(0xFFFFF8E1),
                        iconTint = SamaGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WelcomeFeatureCard(
                        title = "Your Account",
                        description = "Manage your profile & orders",
                        icon = Icons.Default.Person,
                        iconBgColor = Color(0xFFF3E5F5),
                        iconTint = Color(0xFF8E24AA),
                        modifier = Modifier.weight(1f)
                    )
                    WelcomeFeatureCard(
                        title = "Track Orders",
                        description = "From farm to your door",
                        icon = Icons.Default.Inventory2,
                        iconBgColor = Color(0xFFFFF3E0),
                        iconTint = Color(0xFFF57C00),
                        modifier = Modifier.weight(1f)
                    )
                    WelcomeFeatureCard(
                        title = "Admin Panel",
                        description = "Keep the platform safe & reliable",
                        icon = Icons.Default.AdminPanelSettings,
                        iconBgColor = Color(0xFFE0F2F1),
                        iconTint = Color(0xFF00897B),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Footer Navigation
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            OnboardingFooter(
                currentPage = 0,
                onSkip = onSkip,
                onNext = onNext
            )
        }
    }
}

@Composable
private fun WelcomeFeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    iconBgColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconBgColor,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1E1E1E),
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                color = Color(0xFF666666),
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
