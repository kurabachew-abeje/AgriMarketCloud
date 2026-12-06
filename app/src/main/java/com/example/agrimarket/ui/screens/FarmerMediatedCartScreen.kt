package com.example.agrimarket.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.R
import com.example.agrimarket.data.CartItem
import com.example.agrimarket.data.remote.supabase.FarmerCartContactDto
import com.example.agrimarket.viewmodel.CartViewModel
import java.util.Locale

private val RequestBuyerBlue = Color(0xFF256B8A)
private val RequestBuyerBackground = Color(0xFFF3F7FA)

@Composable
fun FarmerMediatedCartScreen(
    cartViewModel: CartViewModel,
    isBuyer: Boolean,
    userRole: String?,
    onSignInClick: () -> Unit,
    onOpenConversation: (String) -> Unit,
) {
    val cartItems = cartViewModel.items
    val sortedItems = cartItems.sortedWith(
        compareBy<CartItem> { it.product.sellerName.lowercase(Locale.ROOT) }
            .thenBy { it.product.name.lowercase(Locale.ROOT) }
    )
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { cartViewModel.loadCart() }

    Box(Modifier.fillMaxSize().background(RequestBuyerBackground)) {
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Arrange directly with each farmer", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF666666))
                Text(stringResource(R.string.cart_title), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
            }

            if (cartItems.isEmpty() && cartViewModel.pendingOrderRequests.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(shape = CircleShape, color = Color(0xFFE8F5E9), modifier = Modifier.size(68.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.ShoppingCart, null, tint = RequestBuyerBlue, modifier = Modifier.size(32.dp))
                                }
                            }
                            Text(stringResource(R.string.cart_empty), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Add products and send a separate order request for each one.", textAlign = TextAlign.Center, color = Color(0xFF666666))
                            if (userRole == null) Button(onClick = onSignInClick) { Text(stringResource(R.string.auth_sign_in)) }
                        }
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (cartItems.isNotEmpty()) {
                        item(key = "cart_summary") {
                            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(cartItems.size.toString() + " cart items", fontWeight = FontWeight.Bold)
                                        Text("Each product gets its own order request and chat.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                                    }
                                    Text("ETB " + String.format(Locale.US, "%,.2f", cartViewModel.totalETB), fontWeight = FontWeight.Bold, color = RequestBuyerBlue, fontSize = 18.sp)
                                }
                            }
                        }
                        items(sortedItems, key = { "product_" + it.product.id }) { item ->
                            val farmerId = item.product.sellerId
                            val contact = cartViewModel.farmerContacts[farmerId]
                            FarmerCartRequestCard(
                                farmerId = farmerId,
                                cartItem = item,
                                contact = contact,
                                cartViewModel = cartViewModel,
                                isBuyer = isBuyer && userRole.equals("buyer", true),
                                userRole = userRole,
                                onSignInClick = onSignInClick,
                                onOpenConversation = onOpenConversation,
                                onRemove = { removeId = it }
                            )
                        }
                    }

                    val orphaned = cartViewModel.pendingOrderRequests.keys.filterNot { productId -> sortedItems.any { it.product.id == productId } }
                    items(orphaned, key = { "pending_" + it }) { productId ->
                        val pending = cartViewModel.pendingOrderRequests[productId]
                        val farmerName = pending?.farmerId?.let { cartViewModel.farmerContacts[it]?.displayName }.orEmpty().ifBlank { "the farmer" }
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (pending?.conversationId.isNullOrBlank()) "Earlier product request needs confirmation"
                                    else "Your order request is ready",
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF795548)
                                )
                                Text(
                                    if (pending?.conversationId.isNullOrBlank()) {
                                        "Retry this product's request with $farmerName. It uses the same request ID, so it will not create a duplicate order."
                                    } else {
                                        "Your request has already been created. Open the conversation with $farmerName to continue."
                                    },
                                    color = Color(0xFF5D4037)
                                )
                                OutlinedButton(
                                    onClick = { cartViewModel.retryFarmerOrderRequest(productId, onOpenConversation) },
                                    enabled = !cartViewModel.isSubmitting
                                ) { Text("Send Request and Message") }
                            }
                        }
                    }
                }
            }
        }
    }

    removeId?.let { id ->
        val item = cartItems.firstOrNull { it.product.id == id }
        if (item != null) AlertDialog(
            onDismissRequest = { if (!cartViewModel.isSubmitting) removeId = null },
            title = { Text("Remove item from cart?", fontWeight = FontWeight.Bold) },
            text = { Text(item.product.name + " will be removed from your cart.") },
            confirmButton = {
                Button(
                    onClick = { cartViewModel.removeFromCart(id); removeId = null },
                    enabled = !cartViewModel.isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.cart_remove)) }
            },
            dismissButton = { TextButton(onClick = { removeId = null }) { Text(stringResource(R.string.common_cancel)) } },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun FarmerCartRequestCard(
    farmerId: String,
    cartItem: CartItem,
    contact: FarmerCartContactDto?,
    cartViewModel: CartViewModel,
    isBuyer: Boolean,
    userRole: String?,
    onSignInClick: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    val subtotal = cartItem.product.priceETB * cartItem.quantity
    val farmerName = contact?.displayName?.ifBlank { null } ?: cartItem.product.sellerName.ifBlank { "Local farmer" }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Farmer", style = MaterialTheme.typography.labelMedium, color = RequestBuyerBlue, fontWeight = FontWeight.Bold)
                    Text(farmerName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                }
                Text("1 product", style = MaterialTheme.typography.labelLarge, color = Color(0xFF666666))
            }

            Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFF3F7FA)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Payment & contact", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RequestBuyerBlue)
                    Text("Email: " + (contact?.email?.ifBlank { null } ?: "Ask the farmer in chat"), style = MaterialTheme.typography.bodySmall)
                    Text("Phone: " + (contact?.contactPhone?.ifBlank { null } ?: "Not provided"), style = MaterialTheme.typography.bodySmall)
                    Text("Telebirr: " + (contact?.telebirrNumber?.ifBlank { null } ?: "Not provided"), style = MaterialTheme.typography.bodySmall)
                    val cbe = listOfNotNull(contact?.cbeAccountName?.takeIf(String::isNotBlank), contact?.cbeAccountNumber?.takeIf(String::isNotBlank)).joinToString(" · ").ifBlank { "Not provided" }
                    Text("CBE: " + cbe, style = MaterialTheme.typography.bodySmall)
                    val address = listOfNotNull(
                        contact?.addressCity?.takeIf(String::isNotBlank),
                        contact?.addressZone?.takeIf(String::isNotBlank),
                        contact?.addressRegion?.takeIf(String::isNotBlank),
                        contact?.addressCountry?.takeIf(String::isNotBlank)
                    ).joinToString(", ").ifBlank { "Not provided" }
                    Text("Address: $address", style = MaterialTheme.typography.bodySmall)
                    Text("Payment and delivery are agreed directly with the farmer. The app does not collect or verify payment.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5D4037))
                }
            }
            CartItemCard(cartItem, cartViewModel) { onRemove(cartItem.product.id) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Request total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("ETB " + String.format(Locale.US, "%,.2f", subtotal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RequestBuyerBlue)
            }
            if (isBuyer) {
                val productId = cartItem.product.id
                val pending = cartViewModel.hasPendingRequest(productId)
                Button(
                    onClick = {
                        if (pending) cartViewModel.retryFarmerOrderRequest(productId, onOpenConversation)
                        else cartViewModel.submitFarmerOrderRequest(farmerId, productId, onOpenConversation)
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    enabled = farmerId.isNotBlank() && !cartViewModel.isSubmitting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RequestBuyerBlue)
                ) {
                    if (cartViewModel.isSubmitting) CircularProgressIndicator(Modifier.size(21.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Send Request and Message", fontWeight = FontWeight.Bold)
                }
                Text("Only ${cartItem.product.name} will be included in this request. The chat opens for this product and its farmer.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
            } else if (userRole == null) {
                Button(onClick = onSignInClick, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = RequestBuyerBlue)) {
                    Text("Sign in to send a request")
                }
            }
        }
    }
}
