package com.example.agrimarket.ui.screens.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.agrimarket.data.AppContainer
import kotlinx.coroutines.launch

/** Persists completion through the app's existing DataStore-backed session preferences. */
@Composable
fun OnboardingScreen(onFinishOnboarding: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sessionStore = remember { AppContainer.sessionStore }
    var isFinishing by rememberSaveable { mutableStateOf(false) }

    IntroScreen(
        onFinished = {
            if (!isFinishing) {
                isFinishing = true
                scope.launch {
                    sessionStore.setOnboardingCompleted(true)
                    onFinishOnboarding()
                }
            }
        }
    )
}
