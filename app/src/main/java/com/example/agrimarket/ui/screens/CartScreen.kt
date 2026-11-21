package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.agrimarket.data.CartItem
import com.example.agrimarket.viewmodel.CartViewModel
import com.example.agrimarket.R
import com.example.agrimarket.ui.components.ProductImage
import java.text.DecimalFormat
import java.util.Locale
import androidx.compose.ui.platform.LocalUriHandler

private val SamaButtonGreen = Color(0xFF1B7A4C)
private val SamaBgColor = Color(0xFFF4F5EE)

@Composable
fun CartScreen(
    cartViewModel: CartViewModel,
    isBuyer: Boolean = false,
    userRole: String? = null,
    onSignInClick: () -> Unit = {}
) {
    val items = cartViewModel.items
    val moneyFormat = DecimalFormat("#,##0.00")
    val uriHandler = LocalUriHandler.current

    androidx.compose.runtime.LaunchedEffect(Unit) {
        cartViewModel.loadCart()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SamaBgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Secure checkout",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF666666),
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(R.string.cart_title),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E1E1E)
                )
            }

            if (
                cartViewModel.paymentId != null &&
                cartViewModel.paymentStatus in setOf("initializing", "pending")
            ) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CheckoutPendingCard(cartViewModel) { uriHandler.openUri(it) }
                }
            } else if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFE8F5E9),
                                modifier = Modifier.size(70.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingCart,
                                        contentDescription = null,
                                        tint = SamaButtonGreen,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.cart_empty),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E)
                            )
                            Text(
                                text = stringResource(R.string.cart_empty_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF666666),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = items,
                        key = { it.product.id }
                    ) { item ->
                        CartItemCard(
                            item = item,
                            cartViewModel = cartViewModel
                        )
                    }
                }

                // Summary and Checkout Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.cart_total),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E)
                            )

                            Text(
                                text = stringResource(R.string.cart_total_value, String.format(Locale.US, "%,.2f", cartViewModel.totalETB)),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = SamaButtonGreen
                            )
                        }

                        if (isBuyer) {
                            if (cartViewModel.paymentStatus == "pending" && cartViewModel.paymentId != null) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Secure payment in progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF795548))
                                        Text("Your items are reserved while you finish the hosted Chapa checkout.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5D4037))
                                        OutlinedButton(
                                            onClick = { cartViewModel.startCheckout { uriHandler.openUri(it) } },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            enabled = !cartViewModel.isSubmitting
                                        ) { Text("Continue to Chapa") }
                                        Button(
                                            onClick = cartViewModel::verifyPayment,
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen),
                                            enabled = !cartViewModel.isSubmitting
                                        ) {
                                            if (cartViewModel.isSubmitting) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                                            else Text("I paid — verify securely", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { cartViewModel.startCheckout { uriHandler.openUri(it) } },
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen),
                                    enabled = !cartViewModel.isSubmitting && items.isNotEmpty()
                                ) {
                                    if (cartViewModel.isSubmitting) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.5.dp)
                                    } else {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Pay ETB ${String.format(Locale.US, "%,.2f", cartViewModel.totalETB)} securely", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            if (userRole == null) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.cart_signin_buyer_hint), style = MaterialTheme.typography.bodyMedium, color = Color(0xFF666666))
                                    Button(
                                        onClick = onSignInClick,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen)
                                    ) { Text(stringResource(R.string.auth_sign_in), fontWeight = FontWeight.Bold) }
                                }
                            } else {
                                Text(stringResource(R.string.cart_only_buyer), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFC62828))
                            }
                        }
                    }
                }
            }

            if (cartViewModel.message != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (cartViewModel.message?.contains("could not", true) == true || cartViewModel.message?.contains("sign in", true) == true) Color(0xFFFDE8E8) else Color(0xFFE8F5E9)
                    )
                ) {
                    Text(
                        text = cartViewModel.message.orEmpty(),
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (cartViewModel.message?.contains("could not", true) == true) Color(0xFFC62828) else Color(0xFF2E7D32)
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckoutPendingCard(
    cartViewModel: CartViewModel,
    openCheckout: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Secure checkout in progress",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF795548)
            )
            Text(
                "Your items are reserved while Chapa confirms or cancels payment. Resume checkout or verify its status before starting another order.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF5D4037),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (cartViewModel.paymentAmountMinor > 0L) {
                Text(
                    "Reserved total: ETB ${String.format(Locale.US, "%,.2f", cartViewModel.paymentAmountMinor / 100.0)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SamaButtonGreen
                )
            }
            OutlinedButton(
                onClick = { cartViewModel.startCheckout(openCheckout) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !cartViewModel.isSubmitting
            ) {
                if (cartViewModel.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (cartViewModel.checkoutUrl.isNullOrBlank()) "Prepare checkout" else "Continue to Chapa")
                }
            }
            Button(
                onClick = cartViewModel::verifyPayment,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SamaButtonGreen),
                enabled = !cartViewModel.isSubmitting
            ) {
                Text("I paid — verify securely", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = cartViewModel::cancelCheckout,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !cartViewModel.isSubmitting
            ) { Text("Cancel checkout and return items") }
        }
    }
}

@Composable
private fun CartItemCard(
    item: CartItem,
    cartViewModel: CartViewModel
) {
    val product = item.product

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                ProductImage(
                    imageUrl = product.imageUrl,
                    productName = product.name,
                    modifier = Modifier.size(72.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E1E1E)
                    )
                    Text(
                        text = stringResource(R.string.cart_price_per_unit, String.format(Locale.US, "%,.2f", product.priceETB), product.unit),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666)
                    )
                    Text(
                        text = stringResource(R.string.cart_subtotal, String.format(Locale.US, "%,.2f", product.priceETB * item.quantity)),
                        style = MaterialTheme.typography.titleSmall,
                        color = SamaButtonGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF4F5EE)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Surface(
                            onClick = {
                                val newQuantity = item.quantity - 1.0
                                if (newQuantity > 0.0) {
                                    cartViewModel.updateQuantity(product.id, newQuantity)
                                }
                            },
                            modifier = Modifier.size(32.dp),
                            shape = CircleShape,
                            color = if (item.quantity > 1.0) Color.White else Color.White.copy(alpha = 0.5f),
                            shadowElevation = 1.dp,
                            enabled = item.quantity > 1.0
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Decrease",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (item.quantity > 1.0) Color(0xFF1E1E1E) else Color.Gray
                                )
                            }
                        }

                        Text(
                            text = "${item.quantity.toInt()} ${product.unit}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        Surface(
                            onClick = {
                                cartViewModel.updateQuantity(product.id, item.quantity + 1.0)
                            },
                            modifier = Modifier.size(32.dp),
                            shape = CircleShape,
                            color = if (item.quantity + 1.0 <= product.quantity) Color.White else Color.White.copy(alpha = 0.5f),
                            shadowElevation = 1.dp,
                            enabled = item.quantity + 1.0 <= product.quantity
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Increase",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (item.quantity + 1.0 <= product.quantity) Color(0xFF1E1E1E) else Color.Gray
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                OutlinedButton(
                    onClick = { cartViewModel.removeFromCart(product.id) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828))
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.cart_remove), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
