package com.example.agrimarket

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.ui.navigation.AgriNavigation
import com.example.agrimarket.ui.theme.SmartAgriculturalMarketplaceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContainer.initialize(applicationContext)

        setContent {
            SmartAgriculturalMarketplaceTheme {
                AgriNavigation()
            }
        }
    }
}
