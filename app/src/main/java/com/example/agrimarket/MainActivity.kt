package com.example.agrimarket

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.ui.navigation.AgriNavigation
import com.example.agrimarket.ui.theme.SmartAgriculturalMarketplaceTheme
import com.example.agrimarket.viewmodel.AuthViewModel

class MainActivity : ComponentActivity() {
    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContainer.initialize(applicationContext)

        setContent {
            SmartAgriculturalMarketplaceTheme {
                AgriNavigation()
            }
        }
        authViewModel.handleAuthRedirect(intent?.data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        authViewModel.handleAuthRedirect(intent.data)
    }
}
