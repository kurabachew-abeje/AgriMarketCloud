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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Psychology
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
fun AdvisoryIntroScreen(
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
                title = "Get Expert Advisory & Guidance",
                description = "Make better decisions with trusted advice on farming, pests, soil, and crop management — anytime, anywhere."
            )

            // Smartphone Chat Preview Frame
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Chat Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(shape = CircleShape, color = Color(0xFFE8F5E9), modifier = Modifier.size(36.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Eco, contentDescription = null, tint = SamaButtonGreen, modifier = Modifier.size(20.dp))
                            }
                        }
                        Column {
                            Text("AgriAdvisor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(8.dp).background(Color(0xFF4CAF50), CircleShape))
                                Text("Online", style = MaterialTheme.typography.labelSmall, color = Color(0xFF666666))
                            }
                        }
                    }

                    // Farmer Question Bubble (Green, right)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .align(Alignment.End)
                            .background(SamaButtonGreen, RoundedCornerShape(18.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Why are my tomato leaves turning yellow?",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Advisor Response Bubble (Light gray, left)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .align(Alignment.Start)
                            .background(Color(0xFFF4F5EE), RoundedCornerShape(18.dp))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "This could be due to nitrogen deficiency or poor drainage. Try using organic fertilizer and ensure proper watering.",
                                color = Color(0xFF222222),
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 16.sp
                            )
                            Text(
                                text = "Here are some tips:\n• Add compost or nitrogen-rich fertilizer\n• Avoid overwatering\n• Check for pests",
                                color = Color(0xFF444444),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 16.sp
                            )
                            Text(
                                text = "10:24 AM",
                                color = Color.Gray,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }

            // 4 Advisory Feature Cards (2x2 grid)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdvisoryFeatureCard("Crop Advice", "Best practices for healthy crops", Icons.Default.Eco, Color(0xFFE8F5E9), SamaButtonGreen, Modifier.weight(1f))
                    AdvisoryFeatureCard("Pest & Disease", "Identify & solve problems early", Icons.Default.BugReport, Color(0xFFFFEBEE), Color(0xFFD32F2F), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdvisoryFeatureCard("Soil Management", "Improve soil health & fertility", Icons.Default.Psychology, Color(0xFFFFF3E0), Color(0xFFE65100), Modifier.weight(1f))
                    AdvisoryFeatureCard("Weather Insights", "Plan with real-time updates", Icons.Default.WbSunny, Color(0xFFFFF8E1), SamaGold, Modifier.weight(1f))
                }
            }

            HandwrittenBadge(
                text = "Healthy Farms\nHigher Yields",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                rotationDegrees = -2f
            )
        }

        // Footer Navigation
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            OnboardingFooter(
                currentPage = 2,
                onBack = onBack,
                onSkip = onSkip,
                onNext = onNext
            )
        }
    }
}

@Composable
private fun AdvisoryFeatureCard(
    title: String,
    description: String,
    icon: ImageVector,
    bgColor: Color,
    tint: Color,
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
                .padding(12.dp),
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
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E), textAlign = TextAlign.Center, fontSize = 12.sp)
            Text(description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666), textAlign = TextAlign.Center, fontSize = 10.sp, lineHeight = 12.sp)
        }
    }
}
