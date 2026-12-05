package com.example.agrimarket.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.R
import com.example.agrimarket.data.Product
import com.example.agrimarket.data.remote.Category
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.viewmodel.ProductViewModel
import java.time.Duration
import java.time.Instant
import java.util.Locale

private val BuyerBlue = Color(0xFF256B8A)
private val BuyerInk = Color(0xFF183448)
private val BuyerBackground = Color(0xFFF3F7FA)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun BuyerMarketplaceScreen(
    displayName: String,
    onProductClick: (Product) -> Unit,
    productViewModel: ProductViewModel = viewModel()
) {
    val uiState by productViewModel.uiState.collectAsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf("") }
    var selectedSeller by rememberSaveable { mutableStateOf("") }
    var selectedPriceBand by rememberSaveable { mutableStateOf("all") }
    var selectedUnit by rememberSaveable { mutableStateOf("all") }
    var selectedStockBand by rememberSaveable { mutableStateOf("all") }
    var selectedDateBand by rememberSaveable { mutableStateOf("all") }
    var selectedSort by rememberSaveable { mutableStateOf("newest") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery, selectedCategoryId) {
        productViewModel.loadProducts(searchQuery, selectedCategoryId.takeUnless(String::isBlank))
    }
    LaunchedEffect(Unit) { productViewModel.loadCategories() }

    val sellerOptions = remember(uiState.products) {
        uiState.products.map { it.sellerName.trim() }.filter(String::isNotBlank).distinct().sorted()
    }
    val unitOptions = remember(uiState.products) {
        uiState.products.map { it.unit.trim() }.filter(String::isNotBlank).distinct().sorted()
    }
    val filteredProducts = remember(
        uiState.products,
        selectedSeller,
        selectedPriceBand,
        selectedUnit,
        selectedStockBand,
        selectedDateBand,
        selectedSort
    ) {
        val now = System.currentTimeMillis()
        uiState.products.asSequence()
            .filter { selectedSeller.isBlank() || it.sellerName == selectedSeller }
            .filter { product ->
                when (selectedPriceBand) {
                    "under100" -> product.priceETB < 100.0
                    "100to500" -> product.priceETB >= 100.0 && product.priceETB < 500.0
                    "500to1000" -> product.priceETB >= 500.0 && product.priceETB <= 1000.0
                    "over1000" -> product.priceETB > 1000.0
                    else -> true
                }
            }
            .filter { selectedUnit == "all" || it.unit.equals(selectedUnit, ignoreCase = true) }
            .filter { product ->
                when (selectedStockBand) {
                    "under10" -> product.quantity < 10.0
                    "10to50" -> product.quantity >= 10.0 && product.quantity < 50.0
                    "50plus" -> product.quantity >= 50.0
                    else -> true
                }
            }
            .filter { product ->
                val listedAt = product.createdAt.toEpochMillisOrNull()
                when (selectedDateBand) {
                    "last7" -> listedAt != null && listedAt >= now - Duration.ofDays(7).toMillis()
                    "last30" -> listedAt != null && listedAt >= now - Duration.ofDays(30).toMillis()
                    "older" -> listedAt != null && listedAt < now - Duration.ofDays(30).toMillis()
                    else -> true
                }
            }
            .let { sequence ->
                when (selectedSort) {
                    "priceLow" -> sequence.sortedBy { it.priceETB }
                    "priceHigh" -> sequence.sortedByDescending { it.priceETB }
                    "stockLow" -> sequence.sortedBy { it.quantity }
                    "stockHigh" -> sequence.sortedByDescending { it.quantity }
                    else -> sequence.sortedByDescending { it.createdAt.toEpochMillisOrNull() ?: 0L }
                }
            }
            .toList()
    }
    val activeFilters = listOf(
        selectedCategoryId.isNotBlank(), selectedSeller.isNotBlank(), selectedPriceBand != "all",
        selectedUnit != "all", selectedStockBand != "all", selectedDateBand != "all"
    ).count { it }

    Box(Modifier.fillMaxSize().background(BuyerBackground)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Good to see you, ${displayName.ifBlank { "buyer" }}", style = MaterialTheme.typography.bodyMedium, color = BuyerBlue)
                        Text("Marketplace", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = BuyerInk)
                        Text("Find something fresh for home or farm.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF61727D))
                    }
                    Surface(shape = CircleShape, color = Color(0xFFDDECF3), modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Storefront, contentDescription = "Marketplace", tint = BuyerBlue, modifier = Modifier.size(25.dp))
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search produce and farm supplies") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        { IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") } }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BuyerBlue,
                        unfocusedBorderColor = Color(0xFFD9E3E9),
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedLeadingIconColor = BuyerBlue,
                        unfocusedLeadingIconColor = Color(0xFF71838D)
                    )
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Shop by category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BuyerInk)
                    OutlinedButton(
                        onClick = { showFilters = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(17.dp), tint = BuyerBlue)
                        Spacer(Modifier.width(5.dp))
                        Text(if (activeFilters > 0) "Filters $activeFilters" else "Filters", color = BuyerBlue)
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarketplaceCategoryChip("All", selectedCategoryId.isBlank()) { selectedCategoryId = "" }
                    uiState.categories.forEach { category ->
                        MarketplaceCategoryChip(category.name, selectedCategoryId == category.id) { selectedCategoryId = category.id }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${filteredProducts.size} ${if (filteredProducts.size == 1) "listing" else "listings"}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF526570))
                    Box {
                        OutlinedButton(onClick = { sortExpanded = true }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp), tint = BuyerBlue)
                            Spacer(Modifier.width(5.dp))
                            Text(sortLabel(selectedSort), color = BuyerBlue, maxLines = 1)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp), tint = BuyerBlue)
                        }
                        DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                            sortOptions.filter { (key, _) ->
                                !key.startsWith("stock") || selectedUnit != "all" || unitOptions.size <= 1
                            }.forEach { (key, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = { selectedSort = key; sortExpanded = false })
                            }
                        }
                    }
                }
            }

            if (unitOptions.size > 1 && selectedUnit == "all") {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Choose a listed unit in Filters to compare available amounts fairly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF667680)
                    )
                }
            }

            if (uiState.isLoading && uiState.products.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp, color = BuyerBlue)
                    }
                }
            }

            uiState.message?.let { message ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                            if (uiState.isError) OutlinedButton(onClick = { productViewModel.loadProducts(searchQuery, selectedCategoryId.takeUnless(String::isBlank)) }, enabled = !uiState.isLoading) { Text("Try again") }
                        }
                    }
                }
            }

            if (!uiState.isLoading && uiState.message == null && filteredProducts.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = BuyerBlue, modifier = Modifier.size(30.dp))
                            Text("No products match these choices", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BuyerInk)
                            Text("Try another search or clear a filter.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF667680))
                            TextButtonLike(onClick = {
                                selectedCategoryId = ""; selectedSeller = ""; selectedPriceBand = "all"; selectedUnit = "all"; selectedStockBand = "all"; selectedDateBand = "all"; searchQuery = ""
                            })
                        }
                    }
                }
            }

            items(filteredProducts, key = { it.id }) { product ->
                BuyerProductCard(product, onClick = { onProductClick(product) })
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Filter products", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BuyerInk)
                Text("Narrow the listings to what you need.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF667680))
                FilterDropdown("Category", categoryLabel(selectedCategoryId, uiState.categories), listOf("" to "All categories") + uiState.categories.map { it.id to it.name }) { selectedCategoryId = it }
                FilterDropdown("Publisher", selectedSeller.ifBlank { "All farmers" }, listOf("" to "All farmers") + sellerOptions.map { it to it }) { selectedSeller = it }
                FilterDropdown("Price", priceLabel(selectedPriceBand), priceOptions) { selectedPriceBand = it }
                FilterDropdown("Listed unit", if (selectedUnit == "all") "Any unit" else selectedUnit, listOf("all" to "Any unit") + unitOptions.map { it to it }) {
                    selectedUnit = it
                    if (it == "all" && unitOptions.size > 1) {
                        selectedStockBand = "all"
                        if (selectedSort.startsWith("stock")) selectedSort = "newest"
                    }
                }
                FilterDropdown(
                    "Available amount",
                    stockLabel(selectedStockBand),
                    if (selectedUnit != "all" || unitOptions.size <= 1) stockOptions else listOf("all" to "Choose a unit first")
                ) { selectedStockBand = it }
                if (selectedUnit == "all" && unitOptions.size > 1) {
                    Text("Available amounts use the farmer’s listed unit. Choose one unit before filtering or sorting by quantity.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667680))
                }
                FilterDropdown("Date listed", dateLabel(selectedDateBand), dateOptions) { selectedDateBand = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = {
                        selectedCategoryId = ""; selectedSeller = ""; selectedPriceBand = "all"; selectedUnit = "all"; selectedStockBand = "all"; selectedDateBand = "all"
                        if (unitOptions.size > 1 && selectedSort.startsWith("stock")) selectedSort = "newest"
                    }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Clear filters") }
                    Button(onClick = { showFilters = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = BuyerBlue)) { Text("Show ${filteredProducts.size} products") }
                }
            }
        }
    }
}

@Composable
private fun MarketplaceCategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
        shape = RoundedCornerShape(14.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = BuyerBlue,
            selectedLabelColor = Color.White,
            containerColor = Color.White,
            labelColor = BuyerInk
        )
    )
}

@Composable
private fun BuyerProductCard(product: Product, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(132.dp).background(productBackdrop(product)), contentAlignment = Alignment.Center) {
                if (product.imageUrl.isNotBlank()) ProductImage(product.imageUrl, product.name, Modifier.fillMaxSize())
                else Surface(shape = CircleShape, color = productAccent(product), modifier = Modifier.size(58.dp)) {}
            }
            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(product.name.ifBlank { "Farm product" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BuyerInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(product.sellerName.ifBlank { "Local farmer" }, style = MaterialTheme.typography.bodySmall, color = BuyerBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (product.category.isNotBlank()) Text(product.category, style = MaterialTheme.typography.labelSmall, color = Color(0xFF687984), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("ETB ${String.format(Locale.US, "%,.2f", product.priceETB)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BuyerInk)
                    Text("/ ${product.unit}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF687984))
                }
                Text("${product.quantity.prettyQuantity()} ${product.unit} available", style = MaterialTheme.typography.bodySmall, color = Color(0xFF687984))
            }
        }
    }
}

@Composable
private fun FilterDropdown(label: String, selectedLabel: String, options: List<Pair<String, String>>, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = BuyerInk)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(selectedLabel, color = BuyerInk)
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = BuyerBlue)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (key, labelText) -> DropdownMenuItem(text = { Text(labelText) }, onClick = { onSelected(key); expanded = false }) }
            }
        }
    }
}

@Composable
private fun TextButtonLike(onClick: () -> Unit) {
    Text(
        "Clear search and filters",
        modifier = Modifier.clickable(onClick = onClick).padding(8.dp),
        color = BuyerBlue,
        fontWeight = FontWeight.SemiBold
    )
}

private val sortOptions = listOf(
    "newest" to "Newest",
    "priceLow" to "Price: low to high",
    "priceHigh" to "Price: high to low",
    "stockHigh" to "Amount: most first",
    "stockLow" to "Amount: least first"
)
private val priceOptions = listOf("all" to "Any price", "under100" to "Under ETB 100", "100to500" to "ETB 100 to under 500", "500to1000" to "ETB 500–1,000", "over1000" to "Over ETB 1,000")
private val stockOptions = listOf("all" to "Any amount", "under10" to "Under 10", "10to50" to "10 to under 50", "50plus" to "50 and above")
private val dateOptions = listOf("all" to "Any time", "last7" to "Listed in the last 7 days", "last30" to "Listed in the last 30 days", "older" to "More than 30 days ago")

private fun sortLabel(key: String) = sortOptions.firstOrNull { it.first == key }?.second ?: "Newest"
private fun priceLabel(key: String) = priceOptions.firstOrNull { it.first == key }?.second ?: "Any price"
private fun stockLabel(key: String) = stockOptions.firstOrNull { it.first == key }?.second ?: "Any amount"
private fun dateLabel(key: String) = dateOptions.firstOrNull { it.first == key }?.second ?: "Any time"
private fun categoryLabel(id: String, categories: List<Category>) = categories.firstOrNull { it.id == id }?.name ?: "All categories"
private fun String.toEpochMillisOrNull(): Long? = takeIf(String::isNotBlank)?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
private fun Double.prettyQuantity(): String = if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.US, "%.1f", this)

private fun productBackdrop(product: Product): Color = when {
    product.category.contains("fruit", true) -> Color(0xFFFFF0D8)
    product.category.contains("grain", true) -> Color(0xFFF5EDD8)
    product.category.contains("vegetable", true) -> Color(0xFFE2F2E9)
    else -> Color(0xFFE5F1F6)
}

private fun productAccent(product: Product): Color = when {
    product.category.contains("fruit", true) -> Color(0xFFF1B858)
    product.category.contains("grain", true) -> Color(0xFFC99E49)
    product.category.contains("vegetable", true) -> Color(0xFF5A9B70)
    else -> BuyerBlue
}
