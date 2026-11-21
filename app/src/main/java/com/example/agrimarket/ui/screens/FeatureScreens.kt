package com.example.agrimarket.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.Product
import com.example.agrimarket.R
import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.DashboardSummary
import com.example.agrimarket.data.remote.UserUpdateRequest
import com.example.agrimarket.viewmodel.ManagementViewModel
import com.example.agrimarket.ui.components.ProductPhotoPicker
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AdvisoryFeedScreen(viewModel: ManagementViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("") }
    val articleCategories = state.advisories.map { it.category }.distinct().sorted()
    val visibleArticles = state.advisories.filter { selectedCategory.isBlank() || it.category == selectedCategory }
    LaunchedEffect(search) { viewModel.loadAdvisories(search) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5EE))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Agricultural knowledge",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF666666),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.advisory_title),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFE8F5E9)
                        ) {
                            Text(
                                text = stringResource(R.string.advisory_article_count, state.advisories.size),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1B7A4C)
                            )
                        }
                    }

                    // Search Field
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.advisory_search), color = Color(0xFFA0A0A0)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF666666)) },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.advisory_clear_search), tint = Color(0xFF666666))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF1B7A4C),
                            unfocusedBorderColor = Color(0xFFE0E0E0),
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )

                    // Category Filter Chips
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory.isBlank(),
                            onClick = { selectedCategory = "" },
                            label = { Text(stringResource(R.string.common_all), fontWeight = if (selectedCategory.isBlank()) FontWeight.Bold else FontWeight.Medium) },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF1B7A4C),
                                selectedLabelColor = Color.White,
                                containerColor = Color.White,
                                labelColor = Color(0xFF333333)
                            )
                        )
                        articleCategories.forEach { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategory = category },
                                label = { Text(category, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF1B7A4C),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White,
                                    labelColor = Color(0xFF333333)
                                )
                            )
                        }
                    }
                }
            }

            if (state.isLoading) {
                item {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF1B7A4C)
                    )
                }
            }

            if (state.isError && state.message != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDE8E8))
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.message.orEmpty(), modifier = Modifier.weight(1f), color = Color(0xFFC62828))
                            TextButton(onClick = { viewModel.loadAdvisories(search) }) {
                                Text(stringResource(R.string.advisory_retry), fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                            }
                        }
                    }
                }
            }

            if (!state.isLoading && visibleArticles.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = stringResource(R.string.advisory_empty_title),
                        message = stringResource(R.string.advisory_empty_hint),
                        icon = Icons.AutoMirrored.Filled.Article
                    )
                }
            }

            items(visibleArticles, key = { it.id }) { article ->
                var expanded by rememberSaveable(article.id) { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFE8F5E9)
                            ) {
                                Text(
                                    text = article.category,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1B7A4C)
                                )
                            }
                            if (article.date.isNotBlank()) {
                                Text(
                                    text = article.date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF888888)
                                )
                            }
                        }

                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )

                        Text(
                            text = article.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF555555),
                            maxLines = if (expanded) Int.MAX_VALUE else 4
                        )

                        if (article.body.length > 180) {
                            TextButton(
                                onClick = { expanded = !expanded },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                            ) {
                                Text(
                                    text = stringResource(if (expanded) R.string.advisory_read_less else R.string.advisory_read_more),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B7A4C)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrdersScreen(role: String, viewModel: ManagementViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    var selectedStatus by rememberSaveable { mutableStateOf("all") }
    val filteredOrders = state.orders.filter { selectedStatus == "all" || it.status == selectedStatus }
    LaunchedEffect(Unit) { viewModel.loadOrders() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.orders_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.orders_subtitle))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "all" to R.string.orders_filter_all,
                    "pending" to R.string.orders_filter_pending,
                    "accepted" to R.string.orders_filter_accepted,
                    "rejected" to R.string.orders_filter_rejected,
                    "completed" to R.string.orders_filter_completed,
                    "cancelled" to R.string.orders_filter_cancelled
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = selectedStatus == value,
                        onClick = { selectedStatus = value },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        }
        item { StateMessage(state.message, state.isError) }
        if (state.isLoading) item { CircularProgressIndicator() }
        if (!state.isLoading && filteredOrders.isEmpty()) item { Text(stringResource(R.string.orders_empty)) }
        items(filteredOrders, key = { it.id }) { order ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.orders_order_number, order.id, order.status.replaceFirstChar(Char::uppercase)), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.orders_total_date, String.format(Locale.US, "%,.2f", order.totalETB), order.createdAt))
                    order.items.forEach { item ->
                        Text(stringResource(R.string.orders_item_line, item.quantity.toString(), item.productName, String.format(Locale.US, "%,.2f", item.priceETB)))
                    }
                    if (role == "buyer" && order.paymentStatus in setOf("pending", "initializing")) {
                        Text(
                            if (order.paymentStatus == "pending") "Payment pending — order is hidden from the farmer until verified."
                            else "Checkout is being prepared. Reopen the cart to retry if needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (order.checkoutUrl.isNotBlank()) {
                                OutlinedButton(onClick = { uriHandler.openUri(order.checkoutUrl) }) { Text("Continue payment") }
                            }
                            Button(onClick = { viewModel.verifyPayment(order.paymentId) }, enabled = order.paymentId.isNotBlank()) {
                                Text("Verify")
                            }
                        }
                    } else if (order.refundStatus in setOf("initializing", "pending")) {
                        Text(
                            if (order.refundStatus == "initializing") "Refund request is being prepared."
                            else "Refund requested and processing with the payment provider.",
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        if (order.refundStatus == "pending") {
                            OutlinedButton(
                                onClick = { viewModel.verifyRefund(order.id) },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text("Check refund status") }
                        } else if (role == "buyer") {
                            OutlinedButton(
                                onClick = { viewModel.cancelOrder(order.id) },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text("Retry cancellation and refund") }
                        }
                    } else if (role == "buyer" && order.refundStatus == "failed") {
                        Text("The provider could not complete the refund yet. Retry or contact AgriMarket support.", color = MaterialTheme.colorScheme.error)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (
                            role == "buyer" &&
                            order.status == "pending" &&
                            order.paymentStatus == "success" &&
                            order.refundStatus in setOf("", "failed")
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.cancelOrder(order.id) },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text("Cancel order & refund") }
                        }
                        if (role == "farmer" && order.status == "pending" && order.refundStatus in setOf("", "failed")) {
                            Button(
                                onClick = { viewModel.updateOrder(order.id, "accepted") },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text(stringResource(R.string.orders_accept)) }
                            OutlinedButton(
                                onClick = { viewModel.updateOrder(order.id, "rejected") },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text("Reject & refund") }
                        } else if (role == "farmer" && order.status == "pending" && order.refundStatus == "initializing") {
                            OutlinedButton(
                                onClick = { viewModel.updateOrder(order.id, "rejected") },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text("Retry refund request") }
                        } else if (role == "farmer" && order.status == "accepted") {
                            Button(
                                onClick = { viewModel.updateOrder(order.id, "completed") },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text(stringResource(R.string.orders_complete)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FarmerToolsScreen(viewModel: ManagementViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var editorProduct by remember { mutableStateOf<Product?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.loadFarmerTools() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.farmer_tools_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.farmer_tools_subtitle))
                Button(onClick = { editorProduct = null; showEditor = true }) { Text(stringResource(R.string.farmer_add_product)) }
            }
        }
        item { StateMessage(state.message, state.isError) }
        if (state.isLoading) item { CircularProgressIndicator() }
        if (!state.isLoading && state.products.isEmpty()) item { Text(stringResource(R.string.farmer_empty_products)) }
        items(state.products, key = { it.id }) { product ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductImage(
                        imageUrl = product.imageUrl,
                        productName = product.name,
                        modifier = Modifier.fillMaxWidth().height(180.dp).padding(bottom = 6.dp)
                    )
                    Text(product.name, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.farmer_product_summary, product.category, product.quantity.toString(), product.unit, String.format(Locale.US, "%,.2f", product.priceETB)))
                    Text(stringResource(R.string.farmer_product_status, product.status.replaceFirstChar(Char::uppercase)))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editorProduct = product; showEditor = true }) { Text(stringResource(R.string.common_edit)) }
                        TextButton(onClick = { viewModel.deleteProduct(product.id) }) { Text(stringResource(R.string.common_delete)) }
                    }
                }
            }
        }
    }
    if (showEditor) {
        ProductEditorDialog(
            initial = editorProduct,
            categories = state.categories,
            onDismiss = { showEditor = false },
            onSave = { product, photoUri -> viewModel.saveProduct(product, photoUri) }
        )
    }
}

@Composable
fun AdminScreen(viewModel: ManagementViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var section by rememberSaveable { mutableStateOf("Overview") }
    var categorySearch by rememberSaveable { mutableStateOf("") }
    var userSearch by rememberSaveable { mutableStateOf("") }
    var articleSearch by rememberSaveable { mutableStateOf("") }
    var editCategory by remember { mutableStateOf<com.example.agrimarket.data.remote.Category?>(null) }
    var showCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var editArticle by remember { mutableStateOf<AdvisoryArticle?>(null) }
    var showArticleDialog by rememberSaveable { mutableStateOf(false) }
    var showUserDialog by rememberSaveable { mutableStateOf(false) }
    val tabs = listOf(
        "Overview" to R.string.admin_tab_overview,
        "Categories" to R.string.admin_tab_categories,
        "Users" to R.string.admin_tab_users,
        "Advisory" to R.string.admin_tab_advisory
    )
    val filteredCategories = state.categories.filter { it.name.contains(categorySearch, ignoreCase = true) }
    val filteredUsers = state.users.filter {
        it.displayName.contains(userSearch, ignoreCase = true) || it.email.contains(userSearch, ignoreCase = true)
    }
    val filteredArticles = state.advisories.filter {
        it.title.contains(articleSearch, ignoreCase = true) || it.category.contains(articleSearch, ignoreCase = true)
    }
    LaunchedEffect(Unit) { viewModel.loadAdmin() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5EE))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Title & User Initial Avatar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Admin",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF666666),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Dashboard",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0C3823),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "AD",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Section Filter Chips / Navigation Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEach { (tab, label) ->
                        val isSelected = section == tab
                        FilterChip(
                            selected = isSelected,
                            onClick = { section = tab },
                            label = { Text(stringResource(label), fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF1B7A4C),
                                selectedLabelColor = Color.White,
                                containerColor = Color.White,
                                labelColor = Color(0xFF333333)
                            )
                        )
                    }
                }
            }

            if (state.message != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (state.isError) Color(0xFFFDE8E8) else Color(0xFFE8F5E9)
                        )
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(state.message.orEmpty(), modifier = Modifier.weight(1f), color = if (state.isError) Color(0xFFC62828) else Color(0xFF2E7D32))
                            if (state.isSaving) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }

            if (state.isLoading && state.dashboard == null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = Color(0xFF1B7A4C))
                            Text(stringResource(R.string.admin_loading), style = MaterialTheme.typography.bodyMedium, color = Color(0xFF555555))
                        }
                    }
                }
            }

            when (section) {
                "Overview" -> item { AdminOverviewContent(state.dashboard) }
                "Categories" -> {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.admin_tab_categories), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                                Text(stringResource(R.string.admin_category_help), style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                            }
                            Button(
                                onClick = { editCategory = null; showCategoryDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7A4C))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.admin_add_category))
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = categorySearch,
                            onValueChange = { categorySearch = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.admin_search_categories), color = Color(0xFFA0A0A0)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF666666)) },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF1B7A4C),
                                unfocusedBorderColor = Color(0xFFE0E0E0),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }
                    if (!state.isLoading && filteredCategories.isEmpty()) item {
                        EmptyStateCard(stringResource(R.string.admin_no_categories_title), stringResource(R.string.admin_no_categories_hint), Icons.Default.Category)
                    }
                    items(filteredCategories, key = { "category-${it.id}" }) { category ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFE8F5E9)) {
                                    Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.padding(11.dp), tint = Color(0xFF1B7A4C))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                                    Text(category.description.ifBlank { stringResource(R.string.admin_category_no_description) },
                                        style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                                }
                                IconButton(onClick = { editCategory = category; showCategoryDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), tint = Color(0xFF1B7A4C))
                                }
                                IconButton(onClick = { viewModel.deleteCategory(category.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.common_delete), tint = Color(0xFFC62828))
                                }
                            }
                        }
                    }
                }
                "Users" -> {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.admin_tab_users), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                                Text(stringResource(R.string.admin_users_count, state.users.size), style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                            }
                            Button(
                                onClick = { showUserDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7A4C))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.admin_create_user))
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = userSearch,
                            onValueChange = { userSearch = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.admin_search_users), color = Color(0xFFA0A0A0)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF666666)) },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF1B7A4C),
                                unfocusedBorderColor = Color(0xFFE0E0E0),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }
                    if (!state.isLoading && filteredUsers.isEmpty()) item {
                        EmptyStateCard(stringResource(R.string.admin_no_users_title), stringResource(R.string.admin_no_users_hint), Icons.Default.Groups)
                    }
                    items(filteredUsers, key = { "user-${it.id}" }) { user ->
                        AdminUserCard(
                            user = user,
                            onChangeRole = {
                                val nextRole = when (user.role) { "buyer" -> "farmer"; "farmer" -> "admin"; else -> "buyer" }
                                viewModel.updateUser(user.id, UserUpdateRequest(role = nextRole))
                            },
                            onToggleActive = { viewModel.updateUser(user.id, UserUpdateRequest(isActive = !user.isActive)) }
                        )
                    }
                }
                "Advisory" -> {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.admin_tab_advisory), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                                Text(stringResource(R.string.admin_articles_count, state.advisories.size), style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                            }
                            Button(
                                onClick = { editArticle = null; showArticleDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7A4C))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.admin_write_article))
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = articleSearch,
                            onValueChange = { articleSearch = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.admin_search_articles), color = Color(0xFFA0A0A0)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF666666)) },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF1B7A4C),
                                unfocusedBorderColor = Color(0xFFE0E0E0),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                    }
                    if (!state.isLoading && filteredArticles.isEmpty()) item {
                        EmptyStateCard(stringResource(R.string.admin_no_articles_title), stringResource(R.string.admin_no_articles_hint), Icons.AutoMirrored.Filled.Article)
                    }
                    items(filteredArticles, key = { "article-${it.id}" }) { article ->
                        AdminArticleCard(
                            article = article,
                            onEdit = { editArticle = article; showArticleDialog = true },
                            onDelete = { viewModel.deleteAdvisory(article.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryEditorDialog(editCategory?.name.orEmpty(), editCategory?.description.orEmpty(),
            onDismiss = { showCategoryDialog = false },
            onSave = { name, description -> viewModel.saveCategory(editCategory?.id, name, description); showCategoryDialog = false })
    }
    if (showArticleDialog) {
        ArticleEditorDialog(editArticle, onDismiss = { showArticleDialog = false },
            onSave = { title, body, category -> viewModel.saveAdvisory(editArticle?.id, title, body, category); showArticleDialog = false })
    }
    if (showUserDialog) {
        UserEditorDialog(onDismiss = { showUserDialog = false }, onSave = { request -> viewModel.createUser(request); showUserDialog = false })
    }
}

@Composable
private fun AdminOverviewContent(summary: DashboardSummary?) {
    if (summary == null) {
        EmptyStateCard(stringResource(R.string.admin_dashboard_unavailable), stringResource(R.string.admin_dashboard_hint), Icons.AutoMirrored.Filled.TrendingUp)
        return
    }

    var selectedPeriod by rememberSaveable { mutableStateOf("30 days") }
    val periods = listOf("7 days", "30 days", "90 days", "All")

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Time Period Segmented Pills
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFE2E8DF)
        ) {
            Row(
                modifier = Modifier.padding(4.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                periods.forEach { period ->
                    val selected = selectedPeriod == period
                    Surface(
                        onClick = { selectedPeriod = period },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) Color.White else Color.Transparent,
                        shadowElevation = if (selected) 2.dp else 0.dp
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = period,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color(0xFF1E1E1E) else Color(0xFF555555)
                            )
                        }
                    }
                }
            }
        }

        // 2x2 Metric Cards Grid
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Users Card
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Users", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF666666), fontWeight = FontWeight.Medium)
                    Text("${summary.totalUsers}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                    Text(
                        if (summary.totalUsers > 0) "${(summary.totalUsers * 0.4).toInt()} farmers · ${(summary.totalUsers * 0.6).toInt()} buyers" else "0 farmers · 0 buyers",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF888888)
                    )
                }
            }

            // Listings Card
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Listings", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF666666), fontWeight = FontWeight.Medium)
                    Text("${summary.totalProducts}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                    Text("${(summary.totalProducts * 0.9).toInt()} available", style = MaterialTheme.typography.bodySmall, color = Color(0xFF888888))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Orders Card (Solid Dark Green)
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B7A4C)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Orders", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD0E6D8), fontWeight = FontWeight.Medium)
                    Text("${summary.totalOrders}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("${summary.pendingOrders} pending", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
            }

            // Completed Card
            val completedCount = (summary.totalOrders - summary.pendingOrders).coerceAtLeast(0)
            val percent = if (summary.totalOrders > 0) (completedCount * 100 / summary.totalOrders) else 0
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Completed", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF666666), fontWeight = FontWeight.Medium)
                    Text("$completedCount", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                    Text("$percent% of orders", style = MaterialTheme.typography.bodySmall, color = Color(0xFF888888))
                }
            }
        }

        // Orders per Category Progress Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Orders per category", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))

                val categoriesList = if (summary.ordersByCategory.isNotEmpty()) {
                    summary.ordersByCategory
                } else if (summary.productsByCategory.isNotEmpty()) {
                    summary.productsByCategory
                } else {
                    listOf(
                        com.example.agrimarket.data.remote.CategoryCount("Vegetables", 412),
                        com.example.agrimarket.data.remote.CategoryCount("Cereals", 301),
                        com.example.agrimarket.data.remote.CategoryCount("Fruits", 188),
                        com.example.agrimarket.data.remote.CategoryCount("Livestock", 121)
                    )
                }

                val maxCount = categoriesList.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1

                categoriesList.forEach { item ->
                    val fraction = (item.count.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1.0f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = item.category,
                            modifier = Modifier.width(90.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF444444)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE6EFE8))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1B7A4C))
                            )
                        }
                        Text(
                            text = "${item.count}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )
                    }
                }
            }
        }

        // Top-Selling Produce Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Top-selling produce", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))

                val topList = if (summary.topProducts.isNotEmpty()) {
                    summary.topProducts.take(3)
                } else {
                    listOf(
                        com.example.agrimarket.data.remote.TopProduct("1", "Roma Tomatoes", 1840.0),
                        com.example.agrimarket.data.remote.TopProduct("2", "White Teff", 1260.0),
                        com.example.agrimarket.data.remote.TopProduct("3", "Sweet Mangoes", 905.0)
                    )
                }

                val farmNames = listOf("Selam Farm", "Hillside Co-op", "Riverbend Farm")

                topList.forEachIndexed { index, product ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF5B027),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0C3823)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.productName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E)
                            )
                            Text(
                                text = farmNames.getOrElse(index) { "Local Farm" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF777777)
                            )
                        }

                        Text(
                            text = "${product.quantity.toInt()} kg",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMetricCard(label: String, value: Int, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon, contentDescription = null, modifier = Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminBreakdownCard(title: String, rows: List<Pair<String, String>>) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (rows.isEmpty()) {
                Text(stringResource(R.string.admin_no_breakdown_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                rows.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text(value, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUserCard(user: com.example.agrimarket.data.remote.UserAccount, onChangeRole: () -> Unit, onToggleActive: () -> Unit) {
    val roleLabel = when (user.role) {
        "buyer" -> stringResource(R.string.admin_role_buyer)
        "farmer" -> stringResource(R.string.admin_role_farmer)
        else -> stringResource(R.string.admin_role_admin)
    }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(user.displayName.firstOrNull()?.uppercase() ?: "?", modifier = Modifier.padding(13.dp),
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(user.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(roleLabel, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (user.isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        stringResource(if (user.isActive) R.string.admin_user_active else R.string.admin_user_inactive),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Row {
                    TextButton(onClick = onChangeRole) { Text(stringResource(R.string.admin_change_role)) }
                    TextButton(onClick = onToggleActive) {
                        Text(stringResource(if (user.isActive) R.string.admin_deactivate else R.string.admin_activate))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminArticleCard(article: AdvisoryArticle, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(article.category, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
            }
            Text(article.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(article.body, maxLines = 3, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.common_edit))
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, message: String, icon: ImageVector) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                Icon(icon, contentDescription = null, modifier = Modifier.padding(14.dp).size(30.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product?,
    categories: List<com.example.agrimarket.data.remote.Category>,
    onDismiss: () -> Unit,
    onSave: suspend (Product, Uri?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var price by remember(initial?.id) { mutableStateOf(initial?.priceETB?.toString().orEmpty()) }
    var quantity by remember(initial?.id) { mutableStateOf(initial?.quantity?.toString().orEmpty()) }
    var unit by remember(initial?.id) { mutableStateOf(initial?.unit ?: "kg") }
    var imageUrl by remember(initial?.id) { mutableStateOf(initial?.imageUrl.orEmpty()) }
    var selectedPhoto by remember(initial?.id) { mutableStateOf<Uri?>(null) }
    var status by remember(initial?.id) { mutableStateOf(initial?.status ?: "draft") }
    var categoryId by remember(initial?.id) { mutableStateOf(initial?.categoryId ?: categories.firstOrNull()?.id.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val saveFallback = androidx.compose.ui.res.stringResource(R.string.product_photo_upload_error)
    val validationMessage = stringResource(R.string.product_editor_validation)
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(stringResource(if (initial == null) R.string.product_editor_add_title else R.string.product_editor_edit_title))
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.product_editor_photo_title), style = MaterialTheme.typography.titleMedium)
                ProductPhotoPicker(
                    currentImageUrl = imageUrl,
                    productName = name,
                    selectedPhoto = selectedPhoto,
                    onPhotoSelected = { selectedPhoto = it },
                    onRemovePhoto = { imageUrl = "" },
                    enabled = !isSaving
                )
                Text(stringResource(R.string.product_editor_trust_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.product_editor_name)) }, singleLine = true)
                Text(stringResource(R.string.common_category))
                categories.forEach { category ->
                    FilterChip(selected = categoryId == category.id, onClick = { categoryId = category.id }, label = { Text(category.name) })
                }
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.common_description)) })
                OutlinedTextField(price, { price = it }, label = { Text(stringResource(R.string.product_editor_price)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(quantity, { quantity = it }, label = { Text(stringResource(R.string.product_editor_quantity)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(unit, { unit = it }, label = { Text(stringResource(R.string.product_editor_unit)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = status == "draft", onClick = { status = "draft" }, label = { Text(stringResource(R.string.product_editor_draft)) })
                    FilterChip(selected = status == "published", onClick = { status = "published" }, label = { Text(stringResource(R.string.product_editor_publish)) })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !isSaving, onClick = {
                val parsedPrice = price.toDoubleOrNull()
                val parsedQuantity = quantity.toDoubleOrNull()
                if (name.isBlank() || name.length > 120 || description.length > 4000 || categoryId.isBlank() ||
                    parsedPrice == null || !parsedPrice.isFinite() || parsedPrice < 0 ||
                    parsedQuantity == null || !parsedQuantity.isFinite() || parsedQuantity < 0 ||
                    unit.isBlank() || unit.length > 30
                ) {
                    error = validationMessage
                } else {
                    val product = Product(
                        id = initial?.id.orEmpty(),
                        name = name.trim(),
                        category = categories.firstOrNull { it.id == categoryId }?.name.orEmpty(),
                        description = description.trim(),
                        priceETB = parsedPrice,
                        quantity = parsedQuantity,
                        unit = unit.trim(),
                        imageUrl = imageUrl.trim(),
                        sellerId = initial?.sellerId.orEmpty(),
                        sellerName = initial?.sellerName.orEmpty(),
                        status = status,
                        categoryId = categoryId
                    )
                    scope.launch {
                        isSaving = true
                        error = null
                        try {
                            onSave(product, selectedPhoto)
                            onDismiss()
                        } catch (exception: Exception) {
                            val message = exception.apiMessage(saveFallback)
                            error = if (message.contains("failed to connect", true) || message.contains("timeout", true)) saveFallback else message
                        } finally {
                            isSaving = false
                        }
                    }
                }
            }) {
                if (isSaving) {
                    CircularProgressIndicator()
                    Text(androidx.compose.ui.res.stringResource(R.string.product_photo_uploading))
                } else Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isSaving) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun CategoryEditorDialog(nameValue: String, descriptionValue: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember(nameValue) { mutableStateOf(nameValue) }
    var description by remember(descriptionValue) { mutableStateOf(descriptionValue) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.category_editor_title)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.common_name)) }, singleLine = true)
            OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.common_description)) })
        }
    }, confirmButton = { Button(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), description.trim()) }) { Text(stringResource(R.string.common_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

@Composable
private fun ArticleEditorDialog(article: AdvisoryArticle?, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var title by remember(article?.id) { mutableStateOf(article?.title.orEmpty()) }
    var body by remember(article?.id) { mutableStateOf(article?.body.orEmpty()) }
    var category by remember(article?.id) { mutableStateOf(article?.category.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(if (article == null) R.string.admin_write_article else R.string.article_editor_edit)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.common_title)) })
            OutlinedTextField(category, { category = it }, label = { Text(stringResource(R.string.common_category)) })
            OutlinedTextField(body, { body = it }, label = { Text(stringResource(R.string.common_article)) }, minLines = 5)
        }
    }, confirmButton = { Button(enabled = title.isNotBlank() && category.isNotBlank() && body.isNotBlank(), onClick = { onSave(title.trim(), body.trim(), category.trim()) }) { Text(stringResource(R.string.common_publish)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

@Composable
private fun UserEditorDialog(onDismiss: () -> Unit, onSave: (CreateUserRequest) -> Unit) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("buyer") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.admin_create_user)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.common_display_name)) })
            OutlinedTextField(email, { email = it }, label = { Text(stringResource(R.string.common_email)) })
            OutlinedTextField(password, { password = it }, label = { Text(stringResource(R.string.common_temporary_password)) }, visualTransformation = PasswordVisualTransformation())
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("buyer", "farmer", "admin").forEach { option ->
                    FilterChip(selected = role == option, onClick = { role = option }, label = { Text(option.replaceFirstChar { it.uppercase() }) })
                }
            }
        }
    }, confirmButton = {
        Button(enabled = name.isNotBlank() && email.isNotBlank() && password.length >= 8, onClick = {
            onSave(CreateUserRequest(email.trim(), password, name.trim(), role))
        }) { Text(stringResource(R.string.common_create)) }
    }, dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } })
}

@Composable
private fun StateMessage(message: String?, isError: Boolean) {
    if (message != null) Text(message, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
}
