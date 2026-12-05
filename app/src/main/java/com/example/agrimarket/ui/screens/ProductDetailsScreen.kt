package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.example.agrimarket.data.Product
import java.text.DecimalFormat
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.viewmodel.CartViewModel

private val SamaButtonGreen = Color(0xFF256B8A)
private val SamaBgColor = Color(0xFFF3F7FA)

@Composable
fun ProductDetailsScreen(
    product: Product,
    onBack: () -> Unit,
    onMessageSeller: (() -> Unit)? = null,
    cartViewModel: CartViewModel = viewModel(),
    adminReadOnly: Boolean = false
) {
    val accentColor = if (adminReadOnly) Color(0xFF3BA7F2) else SamaButtonGreen
    val pageColor = if (adminReadOnly) Color(0xFFF2F8FC) else SamaBgColor
    Scaffold(
        topBar = {
            Surface(
                color = pageColor,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.a11y_go_back),
                            tint = accentColor
                        )
                    }

                    Text(
                        text = if (adminReadOnly) stringResource(R.string.admin_product_preview) else stringResource(R.string.product_details_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E1E1E)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageColor)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (adminReadOnly) {
                    Surface(shape = RoundedCornerShape(50), color = Color(0xFFDFF1FF)) {
                        Text(
                            stringResource(R.string.admin_product_preview_hint),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            color = Color(0xFF123C5D),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                // Product Image Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        ProductImage(
                            imageUrl = product.imageUrl,
                            productName = product.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                }

                // Category & Title Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (adminReadOnly) Color(0xFFDFF1FF) else Color(0xFFE8F5E9)
                    ) {
                        Text(
                            text = product.category.ifBlank { stringResource(R.string.product_category_other) },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            color = accentColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (product.sellerName.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.product_sold_by, product.sellerName),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF555555)
                        )
                    }
                }

                Text(
                    text = product.name.ifBlank { stringResource(R.string.product_name_fallback) },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E1E1E)
                )

                // Price & Stock Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.product_price_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF666666)
                        )

                        Text(
                            text = stringResource(R.string.product_price_per_unit, product.priceETB, product.unit),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )

                        HorizontalDivider(color = Color(0xFFEEEEEE))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.product_available_quantity),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF666666)
                                )

                                Text(
                                    text = stringResource(R.string.product_quantity_value, DecimalFormat("#,##0.##").format(product.quantity), product.unit),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFF1E1E1E)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (product.quantity > 0.0) Color(0xFFE8F5E9) else Color(0xFFFDE8E8)
                            ) {
                                Text(
                                    text = if (product.quantity > 0.0) stringResource(R.string.product_in_stock) else stringResource(R.string.product_out_of_stock),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    color = if (product.quantity > 0.0) accentColor else Color(0xFFC62828),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Description Card
                if (product.description.isNotBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Description",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E)
                            )
                            Text(
                                text = product.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color(0xFF555555)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Actions
                if (!adminReadOnly && onMessageSeller != null) {
                    OutlinedButton(
                        onClick = onMessageSeller,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor)
                    ) {
                        Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = accentColor)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.product_message_farmer), color = accentColor, fontWeight = FontWeight.Bold)
                    }
                }

                if (!adminReadOnly) Button(
                    onClick = { cartViewModel.addToCart(product) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    enabled = product.status == "published" && product.quantity > 0.0
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.product_add_to_cart), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                cartViewModel.message?.let { message ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (message == stringResource(R.string.cart_added_message)) Color(0xFFE8F5E9) else Color(0xFFFDE8E8)
                        )
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (message == stringResource(R.string.cart_added_message)) Color(0xFF2E7D32) else Color(0xFFC62828),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
