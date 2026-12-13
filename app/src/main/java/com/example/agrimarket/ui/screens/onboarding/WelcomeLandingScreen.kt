package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Page after the intro: the user chooses between registering and signing in. */
@Composable
fun WelcomeLandingScreen(onRegister: () -> Unit, onSignIn: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(AgriColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeafLogo(56.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    buildAnnotatedString {
                        append("Smart ")
                        withStyle(SpanStyle(color = AgriColors.LeafText)) { append("Agri") }
                    },
                    fontSize = 40.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = AgriColors.Ink,
                )
                Text(
                    "MARKET AND ADVISORY",
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    color = AgriColors.BodyGrey,
                )
            }
        }

        Spacer(Modifier.height(40.dp))
        Text(
            "Find local produce. Connect with farmers.",
            fontSize = 32.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.Bold,
            color = AgriColors.Headline,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Browse farm products, follow your orders, and get practical weather and growing updates, all from one account.",
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = AgriColors.BodyGrey,
        )

        Spacer(Modifier.weight(1f))

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Join the community", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AgriColors.Ink)
            Text(
                "Register as a Buyer or Farmer. Farmer applications require document review.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = AgriColors.BodyGrey,
            )
            Spacer(Modifier.height(4.dp))
            AgriPrimaryButton("Register", onRegister)
            AgriOutlinedButton("Sign in", onSignIn)
        }
    }
}
