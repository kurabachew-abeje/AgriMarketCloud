package com.example.agrimarket.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.agrimarket.R
import com.example.agrimarket.data.CartItem
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.viewmodel.CartViewModel
import java.util.Locale

private val SamaButtonGreen = Color(0xFF256B8A)
@Composable
internal fun CartItemCard(
    item: CartItem,
    cartViewModel: CartViewModel,
    onRequestRemove: () -> Unit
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
                    onClick = onRequestRemove,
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
