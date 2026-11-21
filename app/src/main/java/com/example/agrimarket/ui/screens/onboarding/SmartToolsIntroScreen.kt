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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SmartToolsIntroScreen(
    onBack: () -> Unit,
    onGetStarted: () -> Unit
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
                title = "Weather, Orders & More — All in One App",
                description = "Plan your farming, track your orders, manage your account, and get the support you need — wherever you are."
            )

            // Banner Image
            OnboardingImageBanner(
                imageUrl = "https://images.unsplash.com/photo-1625246333195-78d9c38ad449?q=80&w=800",
                contentDescription = "Farmer checking smartphone weather widget in agricultural field",
                badgeText = "Smart Tools\nfor a Brighter Future",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(150.dp)
            )

            // 4 Vertical Feature Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmartToolRowCard(
                    title = "Real-Time Weather",
                    description = "Get accurate weather data for your location and plan ahead.",
                    icon = Icons.Default.WbSunny,
                    iconBgColor = Color(0xFFFFF8E1),
                    iconTint = SamaGold
                )
                SmartToolRowCard(
                    title = "Track Orders",
                    description = "From cart to your farm, see every step.",
                    icon = Icons.Default.Inventory2,
                    iconBgColor = Color(0xFFE8F5E9),
                    iconTint = SamaButtonGreen
                )
                SmartToolRowCard(
                    title = "Manage Your Account",
                    description = "Keep your profile, orders and preferences safe.",
                    icon = Icons.Default.Person,
                    iconBgColor = Color(0xFFE3F2FD),
                    iconTint = Color(0xFF1976D2)
                )
                SmartToolRowCard(
                    title = "Admin Panel",
                    description = "Secure and reliable management for a better system.",
                    icon = Icons.Default.AdminPanelSettings,
                    iconBgColor = Color(0xFFE0F2F1),
                    iconTint = Color(0xFF00897B)
                )
            }

            HandwrittenBadge(
                text = "Together for Sustainable Agriculture 🍃",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                rotationDegrees = -1f
            )
        }

        // Footer Navigation
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            OnboardingFooter(
                currentPage = 3,
                onBack = onBack,
                onSkip = onGetStarted,
                onNext = onGetStarted,
                isLastPage = true
            )
        }
    }
}

@Composable
private fun SmartToolRowCard(
    title: String,
    description: String,
    icon: ImageVector,
    iconBgColor: Color,
    iconTint: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = iconBgColor,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E1E1E),
                    fontSize = 15.sp
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666),
                    fontSize = 12.sp,
                    lineHeight = 15.sp
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF888888)
            )
        }
    }
}
