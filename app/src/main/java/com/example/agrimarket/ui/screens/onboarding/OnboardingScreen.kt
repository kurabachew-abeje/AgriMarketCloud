package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.agrimarket.data.AppContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit
) {
    var currentPage by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val sessionStore = AppContainer.sessionStore

    val finishAndNavigate = {
        scope.launch {
            sessionStore.setOnboardingCompleted(true)
            onFinishOnboarding()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                if (targetState > initialState) {
                    slideInHorizontally { width -> width } + fadeIn() togetherWith
                            slideOutHorizontally { width -> -width } + fadeOut()
                } else {
                    slideInHorizontally { width -> -width } + fadeIn() togetherWith
                            slideOutHorizontally { width -> width } + fadeOut()
                }
            },
            label = "OnboardingPageTransition"
        ) { page ->
            when (page) {
                0 -> WelcomeScreen(
                    onSkip = { finishAndNavigate() },
                    onNext = { currentPage = 1 }
                )
                1 -> MarketplaceIntroScreen(
                    onBack = { currentPage = 0 },
                    onSkip = { finishAndNavigate() },
                    onNext = { currentPage = 2 }
                )
                2 -> AdvisoryIntroScreen(
                    onBack = { currentPage = 1 },
                    onSkip = { finishAndNavigate() },
                    onNext = { currentPage = 3 }
                )
                3 -> SmartToolsIntroScreen(
                    onBack = { currentPage = 2 },
                    onGetStarted = { finishAndNavigate() }
                )
            }
        }
    }
}
