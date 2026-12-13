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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Lock
import com.example.agrimarket.ui.components.ChangePasswordDialog
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.data.Product
import com.example.agrimarket.R
import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.data.remote.DashboardSummary
import com.example.agrimarket.viewmodel.ManagementViewModel
import com.example.agrimarket.viewmodel.AdminFarmerVerificationViewModel
import com.example.agrimarket.viewmodel.AdminApprovedFarmersViewModel
import com.example.agrimarket.viewmodel.AdminGeneralUsersViewModel
import com.example.agrimarket.ui.components.ProductPhotoPicker
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.viewmodel.ExpertConsultationViewModel
import com.example.agrimarket.data.remote.apiMessage
import kotlinx.coroutines.launch
import java.util.Locale
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private val advisoryInlineMarkdownToken = Regex("\\*\\*.+?\\*\\*|(?<!\\*)\\*(?!\\s).+?(?<!\\s)\\*(?!\\*)|`[^`]+`|\\[[^\\]]+\\]\\([^)]+\\)")

private fun AnnotatedString.Builder.appendAdvisoryInlineMarkdown(source: String) {
    var cursor = 0
    advisoryInlineMarkdownToken.findAll(source).forEach { match ->
        append(source, cursor, match.range.first)
        val token = match.value
        when {
            token.startsWith("**") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(token.substring(2, token.length - 2))
            }
            token.startsWith("`") -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                append(token.substring(1, token.length - 1))
            }
            token.startsWith("[") -> {
                val labelEnd = token.indexOf("](")
                append(token.substring(1, labelEnd))
                append(" (")
                append(token.substring(labelEnd + 2, token.length - 1))
                append(")")
            }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(token.substring(1, token.length - 1))
            }
        }
        cursor = match.range.last + 1
    }
    append(source, cursor, source.length)
}

private fun advisoryBodyText(markdown: String): AnnotatedString = buildAnnotatedString {
    markdown.lines().forEachIndexed { index, line ->
        if (index > 0) append("\n")
        val content = line.trimStart()
        val heading = Regex("^(#{1,6})\\s+(.+)$").matchEntire(content)
        when {
            heading != null -> {
                val headingSize = when (heading.groupValues[1].length) {
                    1 -> 18.sp
                    2 -> 16.sp
                    else -> 14.sp
                }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = headingSize)) {
                    appendAdvisoryInlineMarkdown(heading.groupValues[2])
                }
            }
            content.startsWith("- ") || content.startsWith("* ") || content.startsWith("+ ") -> {
                append("• ")
                appendAdvisoryInlineMarkdown(content.substring(2))
            }
            else -> appendAdvisoryInlineMarkdown(line)
        }
    }
}

@Composable
fun AdvisoryFeedScreen(
    viewModel: ManagementViewModel = viewModel(),
    canAskExpert: Boolean = false,
    consultationViewModel: ExpertConsultationViewModel? = null
) {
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

            if (canAskExpert && consultationViewModel != null) {
                item { CommunityConsultationPanel(consultationViewModel) }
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
                val formattedBody = remember(article.id, article.body) { advisoryBodyText(article.body) }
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
                            text = formattedBody,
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
fun OrdersScreen(
    role: String,
    onBack: () -> Unit = {},
    onContactSupport: () -> Unit = {},
    viewModel: ManagementViewModel = viewModel()
) {
    if (role.equals("admin", ignoreCase = true)) {
        AdminOrdersScreen(onBack, viewModel)
    } else {
        StandardOrdersScreen(role, onBack, onContactSupport, viewModel)
    }
}

@Composable
private fun StandardOrdersScreen(role: String, onBack: () -> Unit, onContactSupport: () -> Unit, viewModel: ManagementViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedStatus by rememberSaveable { mutableStateOf("all") }
    var buyerCancelOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var farmerAcceptOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    var farmerRejectOrderId by rememberSaveable { mutableStateOf<String?>(null) }
    val filteredOrders = state.orders.filter { selectedStatus == "all" || it.status.equals(selectedStatus, ignoreCase = true) }
    LaunchedEffect(Unit) { viewModel.loadOrders() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = CircleShape, color = Color.White, shadowElevation = 2.dp) {
                        IconButton(onClick = onBack, modifier = Modifier.size(46.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            if (role == "buyer") "PURCHASES & DELIVERY" else stringResource(R.string.orders_title).uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (role == "buyer") stringResource(R.string.profile_my_orders) else stringResource(R.string.orders_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    if (role == "buyer") "Follow each purchase, payment and seller update here." else stringResource(R.string.orders_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (role == "buyer" && state.orders.isNotEmpty()) {
                    val activeCount = state.orders.count { it.status in setOf("pending", "accepted") }
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${state.orders.size} ${if (state.orders.size == 1) "order" else "orders"}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("${activeCount} active", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f))
                            }
                            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.8f)) {
                                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.padding(11.dp).size(22.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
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
                    val count = when (value) {
                        "all" -> state.orders.size
                        else -> state.orders.count { it.status.equals(value, ignoreCase = true) }
                    }
                    FilterChip(
                        selected = selectedStatus == value,
                        onClick = { selectedStatus = value },
                        label = { Text("${stringResource(label)}  $count") }
                    )
                }
            }
        }
        if (state.isLoading) item {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }
        }
        if (!state.isLoading && state.ordersError != null) item {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.ordersError.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { viewModel.loadOrders() }, enabled = !state.isLoading) { Text("Try again") }
                }
            }
        }
        if (!state.isLoading && state.ordersError == null && filteredOrders.isEmpty()) item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(1.dp)) {
                Column(Modifier.fillMaxWidth().padding(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.padding(16.dp).size(28.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(stringResource(R.string.orders_empty), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Your purchases and their progress will appear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(filteredOrders, key = { it.id }) { order ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.padding(10.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Order #${order.id.take(8).uppercase(Locale.ROOT)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (order.createdAt.isNotBlank()) Text(order.createdAt.take(10), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OrderStatusPill(order.status)
                    }
                    Card(shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f))) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            order.items.forEach { item ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Text("${item.quantity} ${item.productName}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("ETB ${String.format(Locale.US, "%,.2f", item.subtotalETB)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Order total", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("ETB ${String.format(Locale.US, "%,.2f", order.totalETB)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        when (order.paymentStatus) {
                            "manual_unverified" -> "Payment arrangement · Direct with farmer"
                            "simulated" -> "Checkout · Demo (no money charged)"
                            else -> "Payment · ${order.paymentStatus.replace('_', ' ').replaceFirstChar { it.uppercase() }}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (order.paymentStatus == "manual_unverified") {
                        Text("The buyer and farmer arrange payment and delivery directly in chat. Payment is not verified by the app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                        val orderProgressNote = when {
                            role == "farmer" && order.status == "pending" -> "Pending: accept only after confirming you can supply the requested items."
                            role == "farmer" && order.status == "accepted" -> "Accepted: you agreed to supply the items. Mark fulfilled only after delivery or handover; accepted orders are not included in the completed order value."
                            role == "buyer" && order.status == "pending" -> "Pending: the farmer has not accepted or declined the request yet."
                            role == "buyer" && order.status == "accepted" -> "Accepted: the farmer agreed to supply the items. The order is still in progress until it is fulfilled."
                            order.status == "completed" -> "Completed: fulfillment has been marked done. Direct payment remains unverified by SAMA."
                            else -> null
                        }
                        orderProgressNote?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else if (order.paymentStatus == "simulated") {
                        Text("This order was created by the demo checkout. It does not represent a real payment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    } else if (order.paymentStatus in setOf("legacy_unverified", "pending", "initializing")) {
                        Text(
                            "This order belongs to the earlier online-checkout flow. Its payment cannot be checked or refunded in this demo app; contact support before changing it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    } else if (order.paymentStatus == "success") {
                        Text("Payment was recorded as successful by the previous checkout provider. This app no longer processes or refunds that payment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (role == "buyer" && order.status in setOf("pending", "accepted") && order.paymentStatus !in setOf("simulated", "manual_unverified")) {
                        Text(
                            "This order belongs to the previous online-payment flow. Contact support if you need help changing or cancelling it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onContactSupport,
                            enabled = !state.isSaving,
                            shape = RoundedCornerShape(13.dp)
                        ) { Text("Contact support") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (
                            role == "buyer" &&
                            order.status in setOf("pending", "accepted") &&
                            order.paymentStatus in setOf("simulated", "manual_unverified")
                        ) {
                            OutlinedButton(
                                onClick = { buyerCancelOrderId = order.id },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text(if (order.paymentStatus == "manual_unverified") "Cancel request" else "Cancel demo order") }
                        }
                        if (role == "farmer" && order.status == "pending" && order.paymentStatus in setOf("success", "simulated", "manual_unverified")) {
                            Button(
                                onClick = {
                                    if (order.paymentStatus == "manual_unverified") farmerAcceptOrderId = order.id
                                    else viewModel.updateOrder(order.id, "accepted")
                                },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text(stringResource(R.string.orders_accept)) }
                            if (order.paymentStatus in setOf("simulated", "manual_unverified")) OutlinedButton(
                                onClick = { farmerRejectOrderId = order.id },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text(if (order.paymentStatus == "manual_unverified") "Decline request" else "Reject demo order") }
                        } else if (role == "farmer" && order.status == "accepted" && order.paymentStatus in setOf("success", "simulated", "manual_unverified")) {
                            Button(
                                onClick = { viewModel.updateOrder(order.id, "completed") },
                                enabled = !state.isLoading && !state.isSaving
                            ) { Text(if (order.paymentStatus == "manual_unverified") "Mark fulfilled" else stringResource(R.string.orders_complete)) }
                        }
                    }
                }
            }
        }
    }

    buyerCancelOrderId?.let { orderId ->
        val order = state.orders.firstOrNull { it.id == orderId }
        if (order != null) AlertDialog(
            onDismissRequest = { if (!state.isSaving) buyerCancelOrderId = null },
            title = { Text(if (order.paymentStatus == "manual_unverified") "Cancel this order request?" else "Cancel this demo order?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (order.paymentStatus == "manual_unverified") "The request will be cancelled and reserved stock returned. Any payment arrangement is between you and the farmer; the app cannot verify or refund it."
                    else "The order will be cancelled and its reserved stock returned to the farmer. This is a simulated order and no money was charged.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.cancelOrder(order.id); buyerCancelOrderId = null },
                    enabled = !state.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(if (order.paymentStatus == "manual_unverified") "Cancel request" else "Cancel demo order") }
            },
            dismissButton = { TextButton(onClick = { buyerCancelOrderId = null }, enabled = !state.isSaving) { Text("Keep order") } },
            shape = RoundedCornerShape(24.dp)
        )
    }

    farmerAcceptOrderId?.let { orderId ->
        val order = state.orders.firstOrNull { it.id == orderId }
        if (order != null) AlertDialog(
            onDismissRequest = { if (!state.isSaving) farmerAcceptOrderId = null },
            title = { Text("Accept this order request?", fontWeight = FontWeight.Bold) },
            text = { Text("This confirms you can supply the requested items. Contact the buyer in chat to agree on payment and delivery; the app does not collect or verify payment.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = { viewModel.updateOrder(order.id, "accepted"); farmerAcceptOrderId = null },
                    enabled = !state.isSaving
                ) { Text("Accept request") }
            },
            dismissButton = { TextButton(onClick = { farmerAcceptOrderId = null }, enabled = !state.isSaving) { Text("Review later") } },
            shape = RoundedCornerShape(24.dp)
        )
    }

    farmerRejectOrderId?.let { orderId ->
        val order = state.orders.firstOrNull { it.id == orderId }
        if (order != null) AlertDialog(
            onDismissRequest = { if (!state.isSaving) farmerRejectOrderId = null },
            title = { Text(if (order.paymentStatus == "manual_unverified") "Decline this request?" else "Reject this order?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (order.paymentStatus == "manual_unverified") "The buyer will be notified and the reserved stock returned to the marketplace. Any payment already arranged is outside the app and must be settled directly between you and the buyer."
                    else "This demo order will be rejected and its reserved stock returned to the marketplace. No real payment or refund is involved."
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.updateOrder(order.id, "rejected"); farmerRejectOrderId = null },
                    enabled = !state.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(if (order.paymentStatus == "manual_unverified") "Decline request" else "Reject demo order") }
            },
            dismissButton = { TextButton(onClick = { farmerRejectOrderId = null }, enabled = !state.isSaving) { Text("Keep order") } },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun AdminOrdersScreen(onBack: () -> Unit, viewModel: ManagementViewModel) {
    val state by viewModel.uiState.collectAsState()
    var selectedStatus by rememberSaveable { mutableStateOf("all") }
    var selectedPayment by rememberSaveable { mutableStateOf("all") }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.loadOrders() }

    val filteredOrders = state.orders.filter { order ->
        val statusMatches = selectedStatus == "all" || order.status.equals(selectedStatus, ignoreCase = true)
        val paymentMatches = when (selectedPayment) {
            "success" -> order.paymentStatus.equals("success", ignoreCase = true)
            "simulated" -> order.paymentStatus.equals("simulated", ignoreCase = true)
            "pending" -> order.paymentStatus.equals("pending", ignoreCase = true) || order.paymentStatus.equals("initializing", ignoreCase = true)
            "legacy_unverified" -> order.paymentStatus.equals("legacy_unverified", ignoreCase = true)
            "manual_unverified" -> order.paymentStatus.equals("manual_unverified", ignoreCase = true)
            "failed" -> order.paymentStatus in setOf("failed", "cancelled", "incomplete")
            else -> true
        }
        val cleanSearch = search.trim()
        val searchMatches = cleanSearch.isBlank() ||
            order.id.contains(cleanSearch, ignoreCase = true) ||
            order.buyerName.contains(cleanSearch, ignoreCase = true) ||
            order.farmerName.contains(cleanSearch, ignoreCase = true) ||
            order.items.any { it.productName.contains(cleanSearch, ignoreCase = true) }
        statusMatches && paymentMatches && searchMatches
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.common_back))
                }
                Text(stringResource(R.string.admin_navigation_tools), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.admin_orders_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.admin_orders_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminStatTile(
                    stringResource(R.string.admin_orders_summary_all),
                    state.orders.size.toString(),
                    stringResource(R.string.admin_orders_summary_all_hint),
                    Icons.Default.Receipt,
                    Modifier.weight(1f)
                )
                AdminStatTile(
                    stringResource(R.string.orders_filter_pending),
                    state.orders.count { it.status.equals("pending", ignoreCase = true) }.toString(),
                    stringResource(R.string.admin_orders_summary_pending_hint),
                    Icons.Default.PendingActions,
                    Modifier.weight(1f)
                )
                AdminStatTile(
                    stringResource(R.string.admin_label_unverified),
                    state.orders.count { it.paymentStatus.equals("legacy_unverified", ignoreCase = true) || it.paymentStatus.equals("manual_unverified", ignoreCase = true) }.toString(),
                    stringResource(R.string.admin_orders_summary_unverified_hint),
                    Icons.Default.AdminPanelSettings,
                    Modifier.weight(1f)
                )
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.admin_orders_search)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(stringResource(R.string.admin_orders_filter_status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(
                        "all" to R.string.orders_filter_all,
                        "pending" to R.string.orders_filter_pending,
                        "accepted" to R.string.orders_filter_accepted,
                        "completed" to R.string.orders_filter_completed,
                        "rejected" to R.string.orders_filter_rejected,
                        "cancelled" to R.string.orders_filter_cancelled
                    ).forEach { (value, label) ->
                        val count = if (value == "all") state.orders.size else state.orders.count { it.status.equals(value, ignoreCase = true) }
                        FilterChip(
                            selected = selectedStatus == value,
                            onClick = { selectedStatus = value },
                            label = { Text(stringResource(label) + "  " + count) }
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(stringResource(R.string.admin_orders_filter_payment), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(
                        "all" to R.string.admin_payment_filter_all,
                        "success" to R.string.admin_payment_filter_verified,
                        "simulated" to R.string.admin_payment_filter_all,
                        "pending" to R.string.admin_payment_filter_pending,
                        "legacy_unverified" to R.string.admin_payment_filter_unverified,
                        "manual_unverified" to R.string.admin_payment_filter_direct,
                        "failed" to R.string.admin_payment_filter_failed
                    ).forEach { (value, label) ->
                        val count = when (value) {
                            "success" -> state.orders.count { it.paymentStatus.equals("success", ignoreCase = true) }
                            "simulated" -> state.orders.count { it.paymentStatus.equals("simulated", ignoreCase = true) }
                            "pending" -> state.orders.count { it.paymentStatus.equals("pending", ignoreCase = true) || it.paymentStatus.equals("initializing", ignoreCase = true) }
                            "legacy_unverified" -> state.orders.count { it.paymentStatus.equals("legacy_unverified", ignoreCase = true) }
                            "manual_unverified" -> state.orders.count { it.paymentStatus.equals("manual_unverified", ignoreCase = true) }
                            "failed" -> state.orders.count { it.paymentStatus in setOf("failed", "cancelled", "incomplete") }
                            else -> state.orders.size
                        }
                        FilterChip(
                            selected = selectedPayment == value,
                            onClick = { selectedPayment = value },
                            label = { Text((if (value == "simulated") "Demo checkout" else stringResource(label)) + "  " + count) }
                        )
                    }
                }
            }
        }
        if (state.isLoading && state.orders.isEmpty()) item {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        if (!state.isLoading && state.ordersError != null) item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.ordersError.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer)
                    OutlinedButton(onClick = { viewModel.loadOrders() }, enabled = !state.isLoading) { Text(stringResource(R.string.common_retry)) }
                }
            }
        }
        if (!state.isLoading && state.ordersError == null && filteredOrders.isEmpty()) item {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.admin_orders_empty_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.admin_orders_empty_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (filteredOrders.isNotEmpty()) item {
            Text(stringResource(R.string.admin_orders_results, filteredOrders.size, state.orders.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(filteredOrders, key = { "admin-order-${it.id}" }) { order ->
            AdminOrderCard(order)
        }
    }
}

@Composable
private fun AdminOrderCard(order: com.example.agrimarket.data.remote.MarketplaceOrder) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.admin_order_number, order.id.take(8).uppercase(Locale.ROOT)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(formatAdminOrderDate(order.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OrderStatusPill(order.status)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminOrderParty(
                    title = stringResource(R.string.admin_orders_buyer),
                    name = order.buyerName,
                    userId = order.buyerId,
                    modifier = Modifier.weight(1f)
                )
                AdminOrderParty(
                    title = stringResource(R.string.admin_orders_farmer),
                    name = order.farmerName,
                    userId = order.farmerId,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.admin_orders_items, order.items.size), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (order.items.isEmpty()) {
                    Text(stringResource(R.string.admin_orders_items_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    order.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    stringResource(R.string.admin_order_item_quantity_price, item.quantity.prettyAdminQuantity(), String.format(Locale.US, "%,.2f", item.priceETB)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("ETB " + String.format(Locale.US, "%,.2f", item.subtotalETB), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AdminOrderStatePill(stringResource(R.string.admin_orders_payment), order.paymentStatus)
                if (order.refundStatus.isNotBlank()) {
                    AdminOrderStatePill(stringResource(R.string.admin_orders_refund), order.refundStatus)
                }
            }
            if (order.paymentStatus.equals("manual_unverified", ignoreCase = true)) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text("Payment and delivery are arranged directly by buyer and farmer. The app does not verify payment or count it as revenue.", Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            } else if (order.paymentStatus.equals("legacy_unverified", ignoreCase = true)) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(stringResource(R.string.admin_orders_legacy_note), Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                }
            } else if (order.paymentStatus.equals("simulated", ignoreCase = true)) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("Demo order only. No money was charged; this amount is excluded from revenue.", Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }

            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.admin_orders_total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("ETB " + String.format(Locale.US, "%,.2f", order.totalETB), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (order.updatedAt.isNotBlank() && order.updatedAt != order.createdAt) {
                Text(stringResource(R.string.admin_orders_updated, formatAdminOrderDate(order.updatedAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AdminOrderParty(title: String, name: String, userId: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(name.ifBlank { stringResource(R.string.admin_orders_unknown_person) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.admin_orders_account_id, userId.take(8)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = .78f))
        }
    }
}

@Composable
private fun AdminOrderStatePill(title: String, status: String) {
    val normalized = status.ifBlank { "unknown" }.lowercase(Locale.ROOT)
    val colorPair = when (normalized) {
        "success", "simulated" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        "pending", "initializing" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "legacy_unverified" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "manual_unverified" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "failed", "cancelled", "incomplete" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = colorPair.first) {
        Text(
            title + ": " + normalized.replace('_', ' ').replaceFirstChar { it.uppercase() },
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = colorPair.second,
            maxLines = 1
        )
    }
}

private fun formatAdminOrderDate(value: String): String {
    if (value.isBlank()) return "—"
    val instant = runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
    return instant?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.getDefault()))
        ?: value.replace('T', ' ').take(16)
}

@Composable
private fun OrderStatusPill(status: String) {
    val normalized = status.lowercase(Locale.ROOT)
    val (background, foreground) = when (normalized) {
        "completed" -> Color(0xFFE4F3EA) to Color(0xFF286546)
        "accepted" -> Color(0xFFE5F0F8) to Color(0xFF285D7A)
        "rejected", "cancelled" -> Color(0xFFFCE8E7) to Color(0xFFA33B35)
        else -> Color(0xFFFFF1D9) to Color(0xFF8B5A13)
    }
    Surface(shape = RoundedCornerShape(50), color = background) {
        Text(
            normalized.replaceFirstChar(Char::uppercase),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = foreground
        )
    }
}

@Composable
fun FarmerToolsScreen(
    viewModel: ManagementViewModel = viewModel(),
    initiallyCreateProduct: Boolean = false,
    onCreateProductHandled: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    var editorProduct by remember { mutableStateOf<Product?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var productToDelete by remember { mutableStateOf<Product?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf("all") }
    var productSearch by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.loadFarmerTools() }
    LaunchedEffect(initiallyCreateProduct) {
        if (initiallyCreateProduct) {
            editorProduct = null
            selectedFilter = "all"
            productSearch = ""
            showEditor = true
            onCreateProductHandled()
        }
    }
    val activeProducts = state.products.filter { it.status.equals("published", true) && it.quantity > 0.0 }
    val soldOutProducts = state.products.filter { it.status.equals("published", true) && it.quantity <= 0.0 }
    val draftProducts = state.products.filter { it.status.equals("draft", true) }
    val unavailableProducts = state.products.filter { it.status.equals("unavailable", true) }
    val filteredProducts = when (selectedFilter) {
        "active" -> activeProducts
        "soldOut" -> soldOutProducts
        "drafts" -> draftProducts
        "unavailable" -> unavailableProducts
        else -> state.products
    }.filter { product ->
        productSearch.isBlank() || product.name.contains(productSearch, ignoreCase = true) ||
            product.category.contains(productSearch, ignoreCase = true)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.farmer_tools_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.farmer_tools_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.Inventory2, contentDescription = stringResource(R.string.farmer_navigation_products), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp).size(26.dp))
            }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { editorProduct = null; showEditor = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text(stringResource(R.string.farmer_add_product), fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("all", "All", state.products.size),
                    Triple("active", "Active", activeProducts.size),
                    Triple("soldOut", "Sold out", soldOutProducts.size),
                    Triple("drafts", "Drafts", draftProducts.size),
                    Triple("unavailable", "Unavailable", unavailableProducts.size)
                ).forEach { (filter, label, count) ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("$label $count") },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = productSearch,
                onValueChange = { productSearch = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search your products") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (productSearch.isNotBlank()) {
                    { IconButton(onClick = { productSearch = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(15.dp)
            )
        }
        if (state.isLoading && state.products.isEmpty()) item {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        state.farmerDataError?.let { error ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(error, color = MaterialTheme.colorScheme.onErrorContainer)
                        OutlinedButton(onClick = { viewModel.loadFarmerTools() }, enabled = !state.isLoading) { Text("Try again") }
                    }
                }
            }
        }
        if (!state.isLoading && state.farmerDataError == null && filteredProducts.isEmpty()) item {
            EmptyStateCard(
                title = when {
                    state.products.isEmpty() -> stringResource(R.string.farmer_empty_products)
                    productSearch.isNotBlank() -> "No products match this search"
                    else -> "No products in this group"
                },
                message = when {
                    state.products.isEmpty() -> "Add a product with a price and available quantity to start selling."
                    productSearch.isNotBlank() -> "Try a different product or category name."
                    else -> "Choose another status or add a new product."
                },
                icon = Icons.Default.Inventory2
            )
        }
        items(filteredProducts, key = { it.id }) { product ->
            FarmerProductCard(
                product = product,
                onEdit = { editorProduct = product; showEditor = true },
                onDelete = { productToDelete = product }
            )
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
    productToDelete?.let { product ->
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("Delete ${product.name}?") },
            text = { Text("This removes the product from your listings and the marketplace. This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteProduct(product.id); productToDelete = null }) {
                    Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { productToDelete = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
}

@Composable
private fun FarmerProductCard(product: Product, onEdit: () -> Unit, onDelete: () -> Unit) {
    val status = when {
        product.status.equals("draft", true) -> "Draft"
        product.status.equals("unavailable", true) -> "Unavailable"
        product.quantity <= 0.0 -> "Sold out"
        else -> "Active"
    }
    val statusBackground = when (status) {
        "Active" -> Color(0xFFE4F1E5)
        "Draft" -> Color(0xFFFFF0D5)
        "Sold out", "Unavailable" -> Color(0xFFFCE8E7)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusForeground = when (status) {
        "Active" -> Color(0xFF286546)
        "Draft" -> Color(0xFF805916)
        "Sold out", "Unavailable" -> Color(0xFFA33B35)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ProductImage(product.imageUrl, product.name, Modifier.size(86.dp).clip(RoundedCornerShape(17.dp)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(product.category.ifBlank { "Farm product" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text("${product.quantity.prettyFarmerQuantity()} ${product.unit} available", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("ETB ${String.format(Locale.US, "%,.2f", product.priceETB)} / ${product.unit}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Surface(shape = RoundedCornerShape(50), color = statusBackground) {
                    Text(status, Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = statusForeground, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onEdit, shape = RoundedCornerShape(12.dp)) { Text(stringResource(R.string.common_edit)) }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onDelete) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

private fun Double.prettyFarmerQuantity(): String = if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.US, "%.1f", this)

@Composable
fun AdminScreen(
    onOpenOrders: () -> Unit = {},
    onOpenProduct: (Product) -> Unit = {},
    viewModel: ManagementViewModel = viewModel(),
    verificationViewModel: AdminFarmerVerificationViewModel = viewModel(),
    approvedFarmersViewModel: AdminApprovedFarmersViewModel = viewModel(),
    generalUsersViewModel: AdminGeneralUsersViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val verificationState by verificationViewModel.uiState.collectAsState()
    val approvedFarmersState by approvedFarmersViewModel.uiState.collectAsState()
    val generalUsersState by generalUsersViewModel.uiState.collectAsState()
    var section by rememberSaveable { mutableStateOf("Tools") }
    var categorySearch by rememberSaveable { mutableStateOf("") }
    var articleSearch by rememberSaveable { mutableStateOf("") }
    var productSearch by rememberSaveable { mutableStateOf("") }
    var editCategory by remember { mutableStateOf<com.example.agrimarket.data.remote.Category?>(null) }
    var showCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var editArticle by remember { mutableStateOf<AdvisoryArticle?>(null) }
    var showArticleDialog by rememberSaveable { mutableStateOf(false) }
    var categoryToDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var articleToDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val filteredCategories = state.categories.filter { it.name.contains(categorySearch, ignoreCase = true) }
    val filteredArticles = state.advisories.filter {
        it.title.contains(articleSearch, ignoreCase = true) || it.category.contains(articleSearch, ignoreCase = true)
    }
    val publishedProducts = state.products.filter { it.status.equals("published", ignoreCase = true) }
    val filteredProducts = publishedProducts.filter {
        it.name.contains(productSearch, ignoreCase = true) || it.sellerName.contains(productSearch, ignoreCase = true)
    }
    LaunchedEffect(Unit) {
        viewModel.loadAdmin()
        verificationViewModel.loadPendingApplications()
        approvedFarmersViewModel.loadFarmers()
        generalUsersViewModel.loadUsers()
    }

    LaunchedEffect(section) {
        when (section) {
            "NewFarmers" -> verificationViewModel.loadPendingApplications()
            "ApprovedFarmers" -> approvedFarmersViewModel.loadFarmers()
            "Users" -> generalUsersViewModel.loadUsers()
        }
    }

    if (section == "NewFarmers") {
        AdminFarmerVerificationScreen(
            onBack = { section = "Tools" },
            onDecisionComplete = { viewModel.loadAdmin() },
            viewModel = verificationViewModel
        )
        return
    }

    if (section == "ApprovedFarmers") {
        AdminApprovedFarmersScreen(
            onBack = { section = "Tools" },
            viewModel = approvedFarmersViewModel
        )
        return
    }

    if (section == "Users") {
        AdminGeneralUsersScreen(
            onBack = { section = "Tools" },
            viewModel = generalUsersViewModel
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF2F5FA))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (section != "Tools") item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(onClick = { section = "Tools" }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                    Column {
                        Text("Administration", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF66716A))
                        Text(
                            text = when (section) {
                                "Products" -> stringResource(R.string.admin_tools_products_title)
                                "Orders" -> stringResource(R.string.orders_title)
                                "Categories" -> stringResource(R.string.admin_tab_categories)
                                "Advisory" -> stringResource(R.string.admin_tab_advisory)
                                else -> stringResource(R.string.admin_navigation_tools)
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFF124B34),
                            fontWeight = FontWeight.Bold
                        )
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
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.admin_loading), style = MaterialTheme.typography.bodyMedium, color = Color(0xFF555555))
                        }
                    }
                }
            }

            when (section) {
                "Tools" -> item {
                    AdminToolsLanding(
                        summary = state.dashboard,
                        pendingFarmersState = verificationState,
                        approvedFarmersState = approvedFarmersState,
                        generalUsersState = generalUsersState,
                        onOpenSection = { section = it },
                        onOpenPendingFarmers = { section = "NewFarmers" },
                        onOpenApprovedFarmers = { section = "ApprovedFarmers" },
                        onOpenGeneralUsers = { section = "Users" },
                        onRetryPendingFarmers = { verificationViewModel.loadPendingApplications() },
                        onRetryApprovedFarmers = { approvedFarmersViewModel.loadFarmers() },
                        onRetryGeneralUsers = { generalUsersViewModel.loadUsers() },
                        onOpenOrders = onOpenOrders
                    )
                }
                "Products" -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.admin_tools_products_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.admin_tools_products_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = productSearch,
                            onValueChange = { productSearch = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.admin_search_products)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                    item { Text(stringResource(R.string.admin_products_count, publishedProducts.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (!state.isLoading && filteredProducts.isEmpty()) item {
                        EmptyStateCard(stringResource(R.string.admin_no_products_title), stringResource(R.string.admin_no_products_hint), Icons.Default.Inventory2)
                    }
                    items(filteredProducts, key = { "admin-product-${it.id}" }) { product ->
                        AdminProductOverviewCard(product) { onOpenProduct(product) }
                    }
                }
                "Orders" -> item {
                    AdminOrdersToolCard(
                        orders = state.orders,
                        onOpenOrders = onOpenOrders
                    )
                }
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
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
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
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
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
                                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.padding(11.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E1E1E))
                                    Text(category.description.ifBlank { stringResource(R.string.admin_category_no_description) },
                                        style = MaterialTheme.typography.bodySmall, color = Color(0xFF666666))
                                }
                                IconButton(onClick = { editCategory = category; showCategoryDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.common_edit), tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { categoryToDeleteId = category.id }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.common_delete), tint = Color(0xFFC62828))
                                }
                            }
                        }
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
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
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
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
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
                            onDelete = { articleToDeleteId = article.id }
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
    categoryToDeleteId?.let { id ->
        val category = state.categories.firstOrNull { it.id == id }
        if (category != null) AlertDialog(
            onDismissRequest = { if (!state.isSaving) categoryToDeleteId = null },
            title = { Text("Delete category?", fontWeight = FontWeight.Bold) },
            text = { Text("‘${category.name}’ will be removed from the marketplace category list. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteCategory(id); categoryToDeleteId = null },
                    enabled = !state.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { categoryToDeleteId = null }, enabled = !state.isSaving) { Text(stringResource(R.string.common_cancel)) } },
            shape = RoundedCornerShape(24.dp)
        )
    }
    articleToDeleteId?.let { id ->
        val article = state.advisories.firstOrNull { it.id == id }
        if (article != null) AlertDialog(
            onDismissRequest = { if (!state.isSaving) articleToDeleteId = null },
            title = { Text("Delete advisory article?", fontWeight = FontWeight.Bold) },
            text = { Text("‘${article.title}’ will be removed from the farmer advisory feed. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteAdvisory(id); articleToDeleteId = null },
                    enabled = !state.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { articleToDeleteId = null }, enabled = !state.isSaving) { Text(stringResource(R.string.common_cancel)) } },
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
fun AdminDashboardScreen(
    displayName: String,
    onOpenInsights: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenOrders: () -> Unit,
    viewModel: ManagementViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadAdmin() }
    val summary = state.dashboard
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.admin_navigation_overview), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(R.string.admin_welcome, displayName.ifBlank { stringResource(R.string.admin_fallback_name) }), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { viewModel.loadAdmin() }, enabled = !state.isLoading) {
                    Icon(Icons.Default.Refresh, stringResource(R.string.common_refresh), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (state.isLoading && summary == null) item {
            Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(23.dp)); Text(stringResource(R.string.admin_loading))
            }
        }
        if (summary != null) {
            val data = summary
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                    Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Completed farmer order value", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .9f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val orderValue = state.orderValueSummary
                        if (orderValue != null) {
                            Text("ETB " + String.format(Locale.US, "%,.2f", orderValue.completedOrderValueETB), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                            Text("Across all farmers · completed order totals only. Payments are arranged directly and aren't verified in SAMA.", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall)
                        } else if (state.orderValueError != null) {
                            Text("Completed order value couldn't be loaded.", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { viewModel.loadAdmin() }, enabled = !state.isLoading) { Text("Try again", color = MaterialTheme.colorScheme.onPrimary) }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Text("Loading completed order totals…", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AdminStatTile(stringResource(R.string.admin_metric_users), data.totalUsers.toString(), stringResource(R.string.admin_accounts_role_split, data.buyerAccounts, data.farmerAccounts, data.adminAccounts, data.inactiveAccounts), Icons.Default.Groups, Modifier.weight(1f))
                    AdminStatTile(stringResource(R.string.admin_metric_products), data.totalProducts.toString(), stringResource(R.string.admin_listings_detail, data.totalListings, data.draftListings, (data.totalProducts - data.outOfStockListings).coerceAtLeast(0)), Icons.Default.Inventory2, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AdminStatTile(stringResource(R.string.admin_metric_orders), data.totalOrders.toString(), stringResource(R.string.admin_orders_pending_detail, data.pendingOrders, data.acceptedOrders), Icons.Default.ShoppingCart, Modifier.weight(1f))
                    AdminStatTile(stringResource(R.string.admin_verified_paid_orders), data.verifiedPaidOrders.toString(), stringResource(R.string.admin_payment_review_detail, data.pendingPayments, data.legacyUnverifiedOrders), Icons.Default.AdminPanelSettings, Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenInsights, modifier = Modifier.weight(1f)) { Icon(Icons.AutoMirrored.Filled.TrendingUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.admin_see_insights)) }
                    OutlinedButton(onClick = onOpenTools, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Build, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.admin_navigation_tools)) }
                }
            }
            item { AdminBreakdownCard(stringResource(R.string.admin_products_by_category), data.productsByCategory.filter { it.count > 0 }.map { it.category to it.count.toString() }) }
            item {
                val orderRows = listOf(
                    stringResource(R.string.orders_filter_pending) to data.pendingOrders,
                    stringResource(R.string.orders_filter_accepted) to data.acceptedOrders,
                    stringResource(R.string.orders_filter_completed) to data.completedOrders,
                    stringResource(R.string.admin_closed_orders) to data.closedOrders
                ).filter { it.second > 0 }.map { it.first to it.second.toString() }
                AdminBreakdownCard(stringResource(R.string.admin_orders_by_status), orderRows)
            }
            item {
                Card(Modifier.fillMaxWidth().clickable(onClick = onOpenOrders), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Receipt, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.admin_tools_orders_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.admin_tools_orders_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("›", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        } else if (!state.isLoading) {
            item {
                EmptyStateCard(stringResource(R.string.admin_dashboard_unavailable), stringResource(R.string.admin_dashboard_hint), Icons.AutoMirrored.Filled.TrendingUp)
            }
        }
    }
}

@Composable
private fun AdminStatTile(title: String, value: String, detail: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AdminInsightsScreen(onBack: () -> Unit, viewModel: ManagementViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var selectedPeriod by rememberSaveable { mutableStateOf("30 days") }
    val periods = listOf("7 days", "30 days", "90 days", "All")
    val days = when (selectedPeriod) { "7 days" -> 7L; "90 days" -> 90L; else -> 30L }
    val cutoff = remember(selectedPeriod) { if (selectedPeriod == "All") null else Instant.now().minus(Duration.ofDays(days)) }
    val periodOrders = if (cutoff == null) state.orders else state.orders.filter { order -> order.createdAt.toAdminInstant()?.let { !it.isBefore(cutoff) } == true }
    val periodProducts = if (cutoff == null) state.products else state.products.filter { product -> product.createdAt.toAdminInstant()?.let { !it.isBefore(cutoff) } == true }
    val paidOrders = periodOrders.filter { it.paymentStatus.equals("success", true) }
    val paidValue = paidOrders.filterNot { it.refundStatus.equals("success", true) }.sumOf { it.totalETB }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        item {
            Column {
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.common_back))
                }
                Text(stringResource(R.string.admin_insights_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.admin_insights_period_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                periods.forEach { period -> FilterChip(selectedPeriod == period, onClick = { selectedPeriod = period }, label = { Text(period) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) }
            }
        }
        if (state.isLoading && state.dashboard == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AdminStatTile(stringResource(R.string.admin_metric_orders), periodOrders.size.toString(), stringResource(R.string.admin_insights_selected_period, selectedPeriod), Icons.Default.Receipt, Modifier.weight(1f))
                AdminStatTile(stringResource(R.string.admin_label_new_listings), periodProducts.size.toString(), stringResource(R.string.admin_insights_selected_period, selectedPeriod), Icons.Default.Inventory2, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AdminStatTile(stringResource(R.string.admin_verified_paid_orders), paidOrders.size.toString(), stringResource(R.string.admin_insight_payment_note), Icons.Default.AdminPanelSettings, Modifier.weight(1f))
                AdminStatTile(stringResource(R.string.admin_insight_verified_sales), "ETB " + String.format(Locale.US, "%,.2f", paidValue), stringResource(R.string.admin_insights_selected_period, selectedPeriod), Icons.AutoMirrored.Filled.TrendingUp, Modifier.weight(1f))
            }
        }
        item {
            val rows = periodProducts.groupingBy { it.category.ifBlank { "Other" } }.eachCount().toList().sortedByDescending { it.second }.map { it.first to it.second.toString() }
            AdminBreakdownCard(stringResource(R.string.admin_products_by_category), rows)
        }
        item {
            val rows = periodOrders.groupingBy { it.status.replaceFirstChar { ch -> ch.uppercase() } }.eachCount().toList().sortedByDescending { it.second }.map { it.first to it.second.toString() }
            AdminBreakdownCard(stringResource(R.string.admin_orders_by_status), rows)
        }
        item {
            val soldUnits = periodOrders.asSequence().filter {
                it.paymentStatus.equals("success", true) && (it.status.equals("accepted", true) || it.status.equals("completed", true))
            }.flatMap { it.items.asSequence() }.groupBy { it.productId }.mapValues { (_, lines) -> lines.sumOf { it.quantity } }
            val leaders = state.products.mapNotNull { product -> soldUnits[product.id]?.let { product to it } }.sortedByDescending { it.second }.take(5)
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.admin_top_products), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (leaders.isEmpty()) Text(stringResource(R.string.admin_no_breakdown_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    leaders.forEachIndexed { index, entry ->
                        val product = entry.first
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text((index + 1).toString(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Column(Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.SemiBold)
                                Text(product.sellerName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(entry.second.prettyAdminQuantity() + " " + product.unit, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private fun String.toAdminInstant(): Instant? =
    runCatching { Instant.parse(this) }.getOrNull() ?: runCatching { OffsetDateTime.parse(this).toInstant() }.getOrNull()

private fun Double.prettyAdminQuantity(): String =
    if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.US, "%.1f", this)

@Composable
fun AdminSettingsScreen(
    authViewModel: com.example.agrimarket.viewmodel.AuthViewModel = viewModel(),
    onOpenNotifications: () -> Unit,
    managementViewModel: ManagementViewModel = viewModel()
) {
    val auth by authViewModel.uiState.collectAsState()
    val management by managementViewModel.uiState.collectAsState()
    var editing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(auth.displayName) { name = auth.displayName }
    LaunchedEffect(management.users.isEmpty()) { if (management.users.isEmpty()) managementViewModel.loadAdmin() }
    val admins = management.users.filter {
        it.role.equals("admin", ignoreCase = true) && it.id != auth.userId
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        item {
            Column {
                Text(stringResource(R.string.admin_navigation_settings), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.admin_settings_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.admin_settings_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(auth.displayName.firstOrNull()?.uppercase() ?: "A", Modifier.padding(15.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(auth.displayName.ifBlank { stringResource(R.string.profile_no_name) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(auth.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.admin_role_admin), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (editing) {
                        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_display_name)) }, singleLine = true, enabled = !auth.isSavingProfile)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { authViewModel.saveDisplayName(name) }, enabled = !auth.isSavingProfile && name.isNotBlank(), modifier = Modifier.weight(1f)) { Text(stringResource(R.string.common_save)) }
                            TextButton(onClick = { name = auth.displayName; editing = false }) { Text(stringResource(R.string.common_cancel)) }
                        }
                    } else {
                        OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Edit, null); Spacer(Modifier.width(7.dp)); Text(stringResource(R.string.profile_edit)) }
                    }
                }
            }
        }
        item {
            AdminCalendarCard()
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable {
                    authViewModel.clearPasswordChangeState()
                    showPasswordDialog = true
                },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Change password", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Replace your temporary password or update your current one.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("›", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(stringResource(R.string.admin_directory_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.admin_directory_count, admins.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(Icons.Default.AdminPanelSettings, null, Modifier.padding(10.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                when {
                    management.isLoading && admins.isEmpty() -> Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.admin_directory_loading), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    admins.isEmpty() -> Text("Administrator accounts could not be loaded. Return to Home and refresh to try again.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    else -> admins.forEach { admin ->
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(admin.displayName.firstOrNull()?.uppercase() ?: "A", Modifier.padding(12.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(admin.displayName.ifBlank { stringResource(R.string.admin_role_admin) }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(admin.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(shape = CircleShape, color = if (admin.isActive) Color(0xFFE5F5EC) else Color(0xFFFFE8E8)) {
                                    Text(stringResource(if (admin.isActive) R.string.admin_user_active else R.string.admin_user_inactive), Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = if (admin.isActive) Color(0xFF17633B) else Color(0xFFB42332))
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().clickable(onClick = onOpenNotifications), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Default.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.admin_settings_notifications), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.admin_settings_notifications_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("›", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        item { OutlinedButton(onClick = { confirmSignOut = true }, Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.admin_settings_sign_out)) } }
    }
    if (confirmSignOut) AlertDialog(
        onDismissRequest = { confirmSignOut = false },
        title = { Text(stringResource(R.string.admin_sign_out_title)) },
        text = { Text(stringResource(R.string.admin_sign_out_message)) },
        confirmButton = { Button(onClick = { confirmSignOut = false; authViewModel.signOut() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.admin_settings_sign_out)) } },
        dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.common_cancel)) } }
    )
    if (showPasswordDialog) ChangePasswordDialog(
        isSaving = auth.isChangingPassword,
        message = auth.passwordChangeMessage,
        isError = auth.passwordChangeIsError,
        isSuccess = auth.passwordChangeSucceeded,
        onDismiss = {
            showPasswordDialog = false
            authViewModel.clearPasswordChangeState()
        },
        onInputChanged = authViewModel::clearPasswordChangeState,
        onSubmit = authViewModel::changePassword
    )
}

@Composable
private fun AdminCalendarCard() {
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val baseline = LocalDate.of(2026, 11, 21)
    val elapsedDays = ChronoUnit.DAYS.between(baseline, today).coerceAtLeast(0)
    val cells = List(month.atDay(1).dayOfWeek.value - 1) { 0 } + (1..month.lengthOfMonth()).toList()
    val weeks = cells.chunked(7)
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.admin_calendar_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(today.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(stringResource(R.string.admin_days_since_baseline, elapsedDays.toInt()), Modifier.padding(horizontal = 11.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { day ->
                    Text(day, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                }
            }
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    (week + List(7 - week.size) { 0 }).forEach { day ->
                        Box(Modifier.weight(1f).height(36.dp), contentAlignment = Alignment.Center) {
                            if (day > 0) {
                                val isToday = day == today.dayOfMonth
                                Surface(shape = CircleShape, color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent) {
                                    Text(day.toString(), Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = if (isToday) Color.White else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.admin_calendar_baseline_note, baseline.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminToolsLanding(
    summary: DashboardSummary?,
    pendingFarmersState: com.example.agrimarket.viewmodel.AdminFarmerVerificationUiState,
    approvedFarmersState: com.example.agrimarket.viewmodel.AdminApprovedFarmersUiState,
    generalUsersState: com.example.agrimarket.viewmodel.AdminGeneralUsersUiState,
    onOpenSection: (String) -> Unit,
    onOpenPendingFarmers: () -> Unit,
    onOpenApprovedFarmers: () -> Unit,
    onOpenGeneralUsers: () -> Unit,
    onRetryPendingFarmers: () -> Unit,
    onRetryApprovedFarmers: () -> Unit,
    onRetryGeneralUsers: () -> Unit,
    onOpenOrders: () -> Unit
) {
    val buyers = generalUsersState.users.count { it.role.equals("BUYER", ignoreCase = true) }
    val experts = generalUsersState.users.count { it.role.equals("EXPERT", ignoreCase = true) }
    val activeGeneralUsers = generalUsersState.users.count { it.isActive }
    val adminBlue = MaterialTheme.colorScheme.primary
    val adminDeepBlue = Color(0xFF123C5D)
    val adminPaleBlue = Color(0xFFDFF1FF)
    val adminMidBlue = Color(0xFF287CB9)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Administration", style = MaterialTheme.typography.titleMedium, color = Color(0xFF667788))
                Text(
                    "Admin tools",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = adminDeepBlue
                )
            }
            Surface(shape = CircleShape, color = adminBlue, modifier = Modifier.size(56.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("AD", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = adminBlue)
        ) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "New farmers · Pending verification",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Surface(shape = CircleShape, color = adminPaleBlue, modifier = Modifier.size(54.dp)) {
                        Icon(Icons.Default.PendingActions, "Pending Farmer reviews", Modifier.padding(14.dp), tint = adminDeepBlue)
                    }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        when {
                            !pendingFarmersState.hasLoadedPending && pendingFarmersState.message != null -> "—"
                            pendingFarmersState.isLoading && !pendingFarmersState.hasLoadedPending -> "…"
                            else -> pendingFarmersState.pendingApplications.size.toString()
                        },
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "applications waiting for review",
                        modifier = Modifier.padding(bottom = 9.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFEAF6FF)
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    when {
                        pendingFarmersState.isLoading && !pendingFarmersState.hasLoadedPending -> {
                            Surface(shape = CircleShape, color = adminMidBlue) {
                                Row(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                    Text("Loading applications", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        !pendingFarmersState.hasLoadedPending && pendingFarmersState.message != null -> {
                            TextButton(onClick = onRetryPendingFarmers) {
                                Text("Retry loading", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        pendingFarmersState.pendingApplications.isEmpty() -> {
                            Surface(shape = CircleShape, color = adminMidBlue) {
                                Row(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = Color.White)
                                    Text("All caught up", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        else -> {
                            Surface(shape = CircleShape, color = adminMidBlue) {
                                Text("Needs review", Modifier.padding(horizontal = 13.dp, vertical = 9.dp), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Button(
                        onClick = onOpenPendingFarmers,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = adminPaleBlue, contentColor = adminDeepBlue)
                    ) {
                        Text("Review", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("→", style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminDashboardTile(
                icon = Icons.Default.VerifiedUser,
                value = when {
                    approvedFarmersState.hasLoadedFarmers -> approvedFarmersState.farmers.size.toString()
                    approvedFarmersState.isLoadingFarmers -> "…"
                    approvedFarmersState.listError != null -> "—"
                    else -> "0"
                },
                title = "Approved farmers",
                subtitle = if (approvedFarmersState.hasLoadedFarmers) {
                    "${approvedFarmersState.farmers.count { it.isActive }} active · ${approvedFarmersState.farmers.count { !it.isActive }} deactivated"
                } else approvedFarmersState.listError ?: "Loading approved farmers…",
                modifier = Modifier.weight(1f),
                onClick = onOpenApprovedFarmers,
                onRetry = if (approvedFarmersState.listError != null) onRetryApprovedFarmers else null
            )
            AdminDashboardTile(
                icon = Icons.Default.Groups,
                value = when {
                    generalUsersState.hasLoaded -> generalUsersState.users.size.toString()
                    generalUsersState.isLoading -> "…"
                    generalUsersState.listError != null -> "—"
                    else -> "0"
                },
                title = "General users",
                subtitle = if (generalUsersState.hasLoaded) "$buyers buyers · $experts experts · $activeGeneralUsers active"
                else generalUsersState.listError ?: "Loading user accounts…",
                modifier = Modifier.weight(1f),
                onClick = onOpenGeneralUsers,
                onRetry = if (generalUsersState.listError != null) onRetryGeneralUsers else null
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminDashboardTile(
                icon = Icons.Default.Inventory2,
                value = summary?.totalListings?.toString() ?: "…",
                title = "Product oversight",
                subtitle = "${summary?.totalListings ?: 0} listings · ${summary?.draftListings ?: 0} drafts · ${summary?.outOfStockListings ?: 0} out of stock",
                modifier = Modifier.weight(1f),
                onClick = { onOpenSection("Products") }
            )
            AdminDashboardTile(
                icon = Icons.Default.Receipt,
                value = summary?.totalOrders?.toString() ?: if (summary == null) "…" else "0",
                title = "Order records",
                subtitle = "${summary?.pendingOrders ?: 0} pending · ${summary?.acceptedOrders ?: 0} accepted",
                modifier = Modifier.weight(1f),
                onClick = onOpenOrders
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AdminDashboardTile(
                icon = Icons.Default.Category,
                value = null,
                title = "Categories",
                subtitle = "Organize products for easy browsing",
                modifier = Modifier.weight(1f),
                onClick = { onOpenSection("Categories") },
                showArrow = true
            )
            AdminDashboardTile(
                icon = Icons.AutoMirrored.Filled.Article,
                value = null,
                title = "Advisory",
                subtitle = "Create and manage farming guidance",
                modifier = Modifier.weight(1f),
                onClick = { onOpenSection("Advisory") },
                showArrow = true
            )
        }
    }
}

@Composable
private fun AdminDashboardTile(
    icon: ImageVector,
    value: String?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    showArrow: Boolean = false,
    onRetry: (() -> Unit)? = null
) {
    val adminDeepBlue = Color(0xFF123C5D)
    Card(
        modifier = modifier.heightIn(min = 142.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(25.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(icon, contentDescription = null, modifier = Modifier.padding(11.dp).size(24.dp), tint = MaterialTheme.colorScheme.primary)
                }
                when {
                    value != null -> Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = adminDeepBlue)
                    showArrow -> Text("↗", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = adminDeepBlue)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF617282), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (onRetry != null) {
                TextButton(onClick = onRetry, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("Retry loading", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun AdminOrdersToolCard(orders: List<com.example.agrimarket.data.remote.MarketplaceOrder>, onOpenOrders: () -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.admin_tools_orders_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.admin_tools_orders_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            AdminBreakdownCard(stringResource(R.string.admin_orders_by_status), orders.groupingBy { it.status.replaceFirstChar { ch -> ch.uppercase() } }.eachCount().toList().sortedByDescending { it.second }.map { it.first to it.second.toString() })
            Button(onClick = onOpenOrders, Modifier.fillMaxWidth()) { Text(stringResource(R.string.admin_open_orders)) }
        }
    }
}

@Composable
private fun AdminProductOverviewCard(product: Product, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            ProductImage(
                imageUrl = product.imageUrl,
                productName = product.name,
                modifier = Modifier.fillMaxWidth().height(164.dp)
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(product.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) { Text(product.status.replaceFirstChar { it.uppercase() }, Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall) }
            }
            Text(product.sellerName.ifBlank { stringResource(R.string.admin_farmer_name_unavailable) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("ETB " + String.format(Locale.US, "%,.2f", product.priceETB) + " / " + product.unit + " · " + product.quantity.prettyAdminQuantity() + " " + product.unit, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.admin_product_open_details), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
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
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var description by rememberSaveable(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var price by rememberSaveable(initial?.id) { mutableStateOf(initial?.priceETB?.toString().orEmpty()) }
    var quantity by rememberSaveable(initial?.id) { mutableStateOf(initial?.quantity?.toString().orEmpty()) }
    var unit by rememberSaveable(initial?.id) { mutableStateOf(initial?.unit ?: "kg") }
    var imageUrl by rememberSaveable(initial?.id) { mutableStateOf(initial?.imageUrl.orEmpty()) }
    var selectedPhoto by rememberSaveable(initial?.id) { mutableStateOf<Uri?>(null) }
    var status by rememberSaveable(initial?.id) { mutableStateOf(initial?.status ?: "draft") }
    var categoryId by rememberSaveable(initial?.id) { mutableStateOf(initial?.categoryId ?: categories.firstOrNull()?.id.orEmpty()) }
    var error by rememberSaveable(initial?.id) { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val saveFallback = androidx.compose.ui.res.stringResource(R.string.product_photo_upload_error)
    val validationMessage = stringResource(R.string.product_editor_validation)
    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 10.dp).imePadding(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            stringResource(if (initial == null) R.string.product_editor_add_title else R.string.product_editor_edit_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Add clear details so buyers know what is ready to buy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_cancel))
                    }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    Text(stringResource(R.string.product_editor_photo_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ProductPhotoPicker(
                        currentImageUrl = imageUrl,
                        productName = name,
                        selectedPhoto = selectedPhoto,
                        onPhotoSelected = { selectedPhoto = it },
                        onRemovePhoto = { imageUrl = "" },
                        enabled = !isSaving
                    )
                    Text(stringResource(R.string.product_editor_trust_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.product_editor_name)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.common_category), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        if (categories.isEmpty()) {
                            Text("Product categories are unavailable right now. Try again after reconnecting.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        } else {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                categories.forEach { category ->
                                    FilterChip(selected = categoryId == category.id, onClick = { categoryId = category.id }, label = { Text(category.name) }, shape = RoundedCornerShape(13.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(description, { description = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_description)) }, minLines = 3, shape = RoundedCornerShape(14.dp))
                    OutlinedTextField(price, { price = it }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.product_editor_price)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(quantity, { quantity = it }, modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.product_editor_quantity)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp))
                        OutlinedTextField(unit, { unit = it }, modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.product_editor_unit)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Listing status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = status == "draft", onClick = { status = "draft" }, label = { Text(stringResource(R.string.product_editor_draft)) }, shape = RoundedCornerShape(13.dp))
                            FilterChip(selected = status == "published", onClick = { status = "published" }, label = { Text(stringResource(R.string.product_editor_publish)) }, shape = RoundedCornerShape(13.dp))
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                }
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss, enabled = !isSaving, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.common_cancel))
                    }
                    Button(enabled = !isSaving && categoryId.isNotBlank(), modifier = Modifier.weight(1.2f), shape = RoundedCornerShape(14.dp), onClick = {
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
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                        Text(
                            if (isSaving) stringResource(R.string.product_photo_uploading)
                            else if (status == "published") "Publish product" else "Save draft"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryEditorDialog(nameValue: String, descriptionValue: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember(nameValue) { mutableStateOf(nameValue) }
    var description by remember(descriptionValue) { mutableStateOf(descriptionValue) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(Icons.Default.Category, null, Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text(stringResource(R.string.category_editor_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.admin_category_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_name)) }, singleLine = true, shape = RoundedCornerShape(15.dp))
                OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_description)) }, minLines = 3, shape = RoundedCornerShape(15.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), description.trim()) }, shape = RoundedCornerShape(14.dp)) {
                        Text(stringResource(R.string.common_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleEditorDialog(article: AdvisoryArticle?, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var title by remember(article?.id) { mutableStateOf(article?.title.orEmpty()) }
    var body by remember(article?.id) { mutableStateOf(article?.body.orEmpty()) }
    var category by remember(article?.id) { mutableStateOf(article?.category.orEmpty()) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).heightIn(max = 700.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(Icons.AutoMirrored.Filled.Article, null, Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text(stringResource(if (article == null) R.string.admin_write_article else R.string.article_editor_edit), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.admin_article_editor_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_title)) }, singleLine = true, shape = RoundedCornerShape(15.dp))
                    OutlinedTextField(category, { category = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_category)) }, singleLine = true, shape = RoundedCornerShape(15.dp))
                    OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.common_article)) }, minLines = 6, shape = RoundedCornerShape(15.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = title.isNotBlank() && category.isNotBlank() && body.isNotBlank(), onClick = { onSave(title.trim(), body.trim(), category.trim()) }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Default.Check, null, Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.common_publish))
                    }
                }
            }
        }
    }
}
