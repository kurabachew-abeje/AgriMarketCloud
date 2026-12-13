package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private class IntroPage(
    val title: String,
    val body: String,
    val illustration: @Composable () -> Unit,
)

private val introPages = listOf(
    IntroPage(
        "Buy and sell",
        "Find produce and farm supplies, manage stock and follow orders.",
    ) { ProductsIllustration() },
    IntroPage(
        "Weather and advice",
        "Check local conditions and read practical growing guidance.",
    ) { WeatherIllustration() },
    IntroPage(
        "Talk directly",
        "Message buyers or farmers about products and orders.",
    ) { ChatIllustration() },
    IntroPage(
        "Join the community",
        "Create an account to choose Buyer or Farmer. Farmer applications require document review.",
    ) { JoinIllustration() },
)

/** Shown on first launch. Calls [onFinished] on Skip and on the last "Get started" button. */
@Composable
fun IntroScreen(onFinished: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { introPages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == introPages.lastIndex

    Column(
        Modifier
            .fillMaxSize()
            .background(AgriColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
    ) {
        IntroHeader(showSkip = !isLast, onSkip = onFinished)

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
        ) { page ->
            IntroPageContent(introPages[page])
        }

        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PageDots(count = introPages.size, current = pagerState.currentPage)
            Spacer(Modifier.height(24.dp))
            AgriPrimaryButton(
                text = if (isLast) "Get started" else "Next",
                showArrow = true,
                onClick = {
                    if (isLast) {
                        onFinished()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
            )
        }
    }
}

@Composable
private fun IntroHeader(showSkip: Boolean, onSkip: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeafLogo(28.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                buildAnnotatedString {
                    append("Smart ")
                    withStyle(SpanStyle(color = AgriColors.LeafText)) { append("Agri") }
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = AgriColors.Ink,
            )
        }
        if (showSkip) {
            TextButton(onClick = onSkip) {
                Text("Skip", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = AgriColors.LeafText)
            }
        }
    }
}

@Composable
private fun IntroPageContent(page: IntroPage) {
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(max = 380.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(AgriColors.DarkGreen),
            contentAlignment = Alignment.Center,
        ) {
            page.illustration()
        }
        Spacer(Modifier.height(28.dp))
        Text(
            page.title,
            fontSize = 32.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.Bold,
            color = AgriColors.Headline,
        )
        Spacer(Modifier.height(12.dp))
        Text(page.body, fontSize = 16.sp, lineHeight = 24.sp, color = AgriColors.BodyGrey)
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
    ) {
        repeat(count) { index ->
            val dotWidth by animateDpAsState(if (index == current) 28.dp else 8.dp, label = "dotWidth")
            Box(
                Modifier
                    .height(8.dp)
                    .width(dotWidth)
                    .clip(CircleShape)
                    .background(if (index == current) AgriColors.Primary else AgriColors.DotInactive),
            )
        }
    }
}

/* ---------- Illustrations ---------- */

@Composable
private fun ProductsIllustration() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            ProductCard("Apple", "Tame Farmer", "75.00", Color(0xFFF6D6D2), Color(0xFFD9534F))
            ProductCard(
                "Banana", "Nani Farm", "90.00", Color(0xFFFBEFB5), Color(0xFFF2C230),
                Modifier.padding(top = 36.dp),
            )
        }
        Text(
            "+ New product",
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(AgriColors.Lime)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = AgriColors.Ink,
        )
    }
}

@Composable
private fun ProductCard(
    name: String,
    farm: String,
    price: String,
    tint: Color,
    fruit: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier.width(144.dp).clip(RoundedCornerShape(20.dp)).background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(88.dp).background(tint), contentAlignment = Alignment.Center) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(fruit))
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AgriColors.Ink)
            Text(farm, fontSize = 12.sp, color = AgriColors.LeafText)
            Spacer(Modifier.height(8.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AgriColors.Ink)) {
                        append("ETB $price ")
                    }
                    withStyle(SpanStyle(fontSize = 12.sp, color = AgriColors.BodyGrey)) { append("/ kg") }
                },
            )
        }
    }
}

@Composable
private fun WeatherIllustration() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SunIcon(96.dp)
        Text(
            "Local weather",
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1F5A40))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = AgriColors.Lime,
        )
        Column(
            Modifier
                .width(282.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Growing advice", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AgriColors.Ink)
            GreyBar(1f)
            GreyBar(0.85f)
            GreyBar(0.6f)
        }
    }
}

@Composable
private fun GreyBar(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFFD9E3DB)),
    )
}

@Composable
private fun SunIcon(iconSize: Dp) {
    Canvas(Modifier.size(iconSize)) {
        val k = this.size.width / 96f
        val center = Offset(48f * k, 48f * k)
        drawCircle(AgriColors.Lime, radius = 16f * k, center = center)
        for (i in 0 until 8) {
            val angle = Math.toRadians(i * 45.0)
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            drawLine(
                color = AgriColors.Lime,
                start = center + Offset(dx * 30f * k, dy * 30f * k),
                end = center + Offset(dx * 40f * k, dy * 40f * k),
                strokeWidth = 5f * k,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun ChatIllustration() {
    Column(Modifier.width(290.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(AgriColors.Lime),
                contentAlignment = Alignment.Center,
            ) {
                Text("T", fontWeight = FontWeight.Bold, color = AgriColors.Ink)
            }
            Text("Tame Farmer", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        ChatBubble("Is the cabbage still available?", mine = false)
        ChatBubble("Yes, fresh stock is ready.", mine = true)
        ChatBubble("Great, I will take 5 kg.", mine = false)
    }
}

@Composable
private fun ChatBubble(text: String, mine: Boolean) {
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Text(
            text,
            modifier = Modifier
                .widthIn(max = 230.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomEnd = if (mine) 6.dp else 20.dp,
                        bottomStart = if (mine) 20.dp else 6.dp,
                    ),
                )
                .background(if (mine) AgriColors.Lime else Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = AgriColors.Ink,
        )
    }
}

@Composable
private fun JoinIllustration() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Box(
            Modifier.size(150.dp).clip(CircleShape).background(AgriColors.Background),
            contentAlignment = Alignment.Center,
        ) {
            LeafLogo(88.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoleChip("Buyer", Color.White)
            RoleChip("Farmer", AgriColors.Lime)
        }
    }
}

@Composable
private fun RoleChip(label: String, background: Color) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = AgriColors.Ink,
    )
}
