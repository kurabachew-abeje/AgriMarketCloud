package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colors taken from the existing Smart Agri screens. Replace with your theme colors if you already have them. */
object AgriColors {
    val Background = Color(0xFFF4F4EF)
    val DarkGreen = Color(0xFF123D2B)
    val Primary = Color(0xFF1B7A4E)
    val Headline = Color(0xFF0F4D2F)
    val LeafGreen = Color(0xFF1F6B3F)
    val LeafText = Color(0xFF1B6B3F)
    val Lime = Color(0xFFD4E96B)
    val Ink = Color(0xFF14261C)
    val BodyGrey = Color(0xFF5C655F)
    val DotInactive = Color(0xFFC9D6CC)
}

/**
 * Leaf logo drawn in code. If you already have the logo as a drawable,
 * you can use painterResource(R.drawable.your_logo) instead.
 */
@Composable
fun LeafLogo(logoSize: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(logoSize)) {
        val k = this.size.width / 64f
        val leaf = Path().apply {
            moveTo(8f * k, 56f * k)
            cubicTo(6f * k, 30f * k, 24f * k, 8f * k, 58f * k, 6f * k)
            cubicTo(60f * k, 40f * k, 40f * k, 62f * k, 8f * k, 56f * k)
            close()
        }
        drawPath(leaf, AgriColors.LeafGreen)
        drawLine(
            color = AgriColors.Lime,
            start = Offset(17f * k, 49f * k),
            end = Offset(40f * k, 23f * k),
            strokeWidth = 5f * k,
            cap = StrokeCap.Round,
        )
        drawCircle(AgriColors.Lime, radius = 5f * k, center = Offset(45f * k, 17f * k))
    }
}

@Composable
fun AgriPrimaryButton(text: String, onClick: () -> Unit, showArrow: Boolean = false) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AgriColors.Primary,
            contentColor = Color.White,
        ),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        if (showArrow) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun AgriOutlinedButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(2.dp, AgriColors.Primary),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AgriColors.LeafText),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
