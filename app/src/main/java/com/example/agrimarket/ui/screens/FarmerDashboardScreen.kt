package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.remote.MarketplaceOrder
import com.example.agrimarket.data.remote.OrderValueSummary
import com.example.agrimarket.viewmodel.ManagementViewModel
import java.util.Locale

private val FarmerInk = Color(0xFF123C2A)
private val FarmerMuted = Color(0xFF65766C)
private val FarmerSurface = Color(0xFFF2F6EF)

@Composable
fun FarmerDashboardScreen(
    displayName: String,
    onOpenProducts: () -> Unit,
    onNewProduct: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenAdvisory: () -> Unit,
    onOpenWeather: () -> Unit,
    viewModel: ManagementViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadFarmerDashboard() }

    val activeProducts = state.products.count { it.status.equals("published", true) && it.quantity > 0.0 }
    val draftProducts = state.products.count { it.status.equals("draft", true) }
    val ordersNeedingAction = state.orders.filter {
        it.status.equals("pending", true) &&
            it.paymentStatus.lowercase() in setOf("success", "simulated", "manual_unverified")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FarmerSurface),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Welcome back", style = MaterialTheme.typography.bodyMedium, color = FarmerMuted)
                Text(
                    displayName.ifBlank { "Your farm" },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = FarmerInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        item {
            Surface(shape = RoundedCornerShape(26.dp), color = FarmerInk) {
                Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Your farm, at a glance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Keep your products up to date and respond to buyer requests in one place.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD7E8DB))
                    }
                    Surface(shape = CircleShape, color = Color(0xFFD5EA78), modifier = Modifier.size(46.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = FarmerInk)
                        }
                    }
                }
            }
        }

        item {
            FarmerOrderValueCard(
                summary = state.orderValueSummary,
                error = state.orderValueError,
                isLoading = state.isLoading && state.orderValueSummary == null && state.orderValueError == null,
                onRetry = { viewModel.loadFarmerDashboard() }
            )
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onNewProduct, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(vertical = 13.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New product", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(onClick = onOpenProducts, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp), contentPadding = PaddingValues(vertical = 13.dp)) {
                    Text("My products", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FarmerMetric("Active products", activeProducts.toString(), Modifier.weight(1f))
                FarmerMetric("New orders", ordersNeedingAction.size.toString(), Modifier.weight(1f))
                FarmerMetric("Drafts", draftProducts.toString(), Modifier.weight(1f))
            }
        }

        state.farmerDataError?.let { error ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { viewModel.loadFarmerDashboard() }, enabled = !state.isLoading) { Text("Retry farm overview") }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Orders to respond to", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = FarmerInk)
                androidx.compose.material3.TextButton(onClick = onOpenOrders) {
                    Text("See all", color = MaterialTheme.colorScheme.primary)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
        }

        if (state.isLoading && state.products.isEmpty() && state.orders.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }

        state.ordersError?.let { error ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { viewModel.loadOrders() }, enabled = !state.isLoading) { Text("Retry orders") }
                    }
                }
            }
        }

        if (!state.isLoading && state.ordersError == null && ordersNeedingAction.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                    Text("No order requests need a response right now.", Modifier.fillMaxWidth().padding(18.dp), color = FarmerMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        items(ordersNeedingAction.take(3), key = { it.id }) { order ->
            FarmerOrderPreview(order, onOpenOrders)
        }

        item {
            Text("Plan your next farm day", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = FarmerInk)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FarmerShortcut("Agricultural advice", "Seasonal guidance", Icons.AutoMirrored.Filled.Article, onOpenAdvisory, Modifier.weight(1f))
                FarmerShortcut("Local weather", "Check the forecast", Icons.Default.WbSunny, onOpenWeather, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FarmerOrderValueCard(
    summary: OrderValueSummary?,
    error: String?,
    isLoading: Boolean,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = CircleShape, color = Color(0xFFE7F2E9), modifier = Modifier.size(38.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = FarmerInk, modifier = Modifier.size(20.dp))
                    }
                }
                Text("Completed order value", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = FarmerInk)
            }
            when {
                summary != null -> {
                    Text(
                        "ETB ${String.format(Locale.US, "%,.2f", summary.completedOrderValueETB)}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = FarmerInk
                    )
                    Text(
                        "Completed orders only. Payment is arranged directly with buyers and isn't verified in SAMA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FarmerMuted
                    )
                }
                error != null -> {
                    Text("Completed order value couldn't be loaded.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onRetry, enabled = !isLoading) { Text("Try again") }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Loading completed order value…", color = FarmerMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmerMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = FarmerInk)
            Text(label, style = MaterialTheme.typography.labelMedium, color = FarmerMuted, maxLines = 2)
        }
    }
}

@Composable
private fun FarmerOrderPreview(order: MarketplaceOrder, onOpenOrders: () -> Unit) {
    Card(
        onClick = onOpenOrders,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Order #${order.id.take(8)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = FarmerInk)
                Surface(shape = RoundedCornerShape(50), color = Color(0xFFFFF0D5)) {
                    Text("New", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, color = Color(0xFF805916), fontWeight = FontWeight.SemiBold)
                }
            }
            val itemSummary = order.items.firstOrNull()?.let { "${it.productName} · ${it.quantity.prettyOrderQuantity()}" } ?: "Order details"
            Text(itemSummary, style = MaterialTheme.typography.bodyMedium, color = FarmerMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ETB ${String.format(Locale.US, "%,.2f", order.totalETB)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = FarmerInk)
                Text("Review order", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FarmerShortcut(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = FarmerInk)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = FarmerMuted)
        }
    }
}

private fun Double.prettyOrderQuantity(): String = if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.US, "%.1f", this)
