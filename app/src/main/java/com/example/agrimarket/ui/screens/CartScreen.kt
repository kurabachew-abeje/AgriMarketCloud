package com.example.agrimarket.ui.screens

import androidx.compose.runtime.Composable
import com.example.agrimarket.viewmodel.CartViewModel

/** Compatibility entry point; the cart now uses farmer-by-farmer requests. */
@Composable
fun CartScreen(
    cartViewModel: CartViewModel,
    isBuyer: Boolean = false,
    userRole: String? = null,
    onSignInClick: () -> Unit = {},
    onOpenConversation: (String) -> Unit = {}
) {
    FarmerMediatedCartScreen(
        cartViewModel = cartViewModel,
        isBuyer = isBuyer,
        userRole = userRole,
        onSignInClick = onSignInClick,
        onOpenConversation = onOpenConversation
    )
}
