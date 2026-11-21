
package com.example.agrimarket.ui.navigation

import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.agrimarket.R
import com.example.agrimarket.data.Product
import com.example.agrimarket.ui.screens.AuthScreen
import com.example.agrimarket.ui.screens.ProductDetailsScreen
import com.example.agrimarket.viewmodel.AuthViewModel
import com.example.agrimarket.viewmodel.ProductViewModel
import androidx.compose.foundation.layout.PaddingValues
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.viewmodel.CartViewModel
import com.example.agrimarket.ui.screens.CartScreen
import com.example.agrimarket.ui.screens.AdvisoryFeedScreen
import com.example.agrimarket.ui.screens.AdminScreen
import com.example.agrimarket.ui.screens.FarmerToolsScreen
import com.example.agrimarket.ui.screens.OrdersScreen
import com.example.agrimarket.ui.screens.WeatherScreen as WeatherDashboardScreen
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.agrimarket.ui.screens.MessagesScreen
import com.example.agrimarket.ui.screens.ChatScreen
import com.example.agrimarket.ui.screens.NotificationsScreen
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.ui.screens.onboarding.OnboardingScreen

private data class NavDestination(
    val route: String,
    val labelResource: Int,
    val icon: ImageVector
)

private fun destinationsFor(role: String?, isProfileVerified: Boolean): List<NavDestination> = buildList {
    val normalizedRole = if (isProfileVerified) role?.lowercase(Locale.ROOT) else null
    add(NavDestination("home", R.string.navigation_home, Icons.Default.Home))
    add(NavDestination("advisory", R.string.navigation_advisory, Icons.AutoMirrored.Filled.Article))
    add(NavDestination("weather", R.string.navigation_weather, Icons.Default.WbSunny))
    when (normalizedRole) {
        "admin" -> add(NavDestination("admin", R.string.navigation_admin, Icons.Default.AdminPanelSettings))
        "farmer" -> add(NavDestination("farmerTools", R.string.navigation_farm, Icons.Default.Build))
    }
    if (normalizedRole == null || normalizedRole == "buyer") add(NavDestination("cart", R.string.navigation_cart, Icons.Default.ShoppingCart))
    add(NavDestination("profile", R.string.navigation_profile, Icons.Default.Person))
}

@Composable
fun AgriNavigation() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()
    val cartViewModel: CartViewModel = viewModel()
    val isOnboardingCompleted by AppContainer.sessionStore.isOnboardingCompleted.collectAsState(initial = true)
    val startDestination = if (isOnboardingCompleted) "home" else "onboarding"
    var selectedProduct by remember {
        mutableStateOf<Product?>(null)
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val destinations = destinationsFor(authState.role, authState.isProfileVerified)

    LaunchedEffect(authState.isAuthenticated) {
        if (!authState.isAuthenticated && currentRoute != null && currentRoute != "onboarding" && currentRoute != "auth" && currentRoute != "home") {
            navController.navigate("auth") {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute != "onboarding" && currentRoute != "auth" && currentRoute != "productDetails" && currentRoute?.startsWith("chat/") != true) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = stringResource(destination.labelResource)
                                )
                            },
                            label = {
                                Text(stringResource(destination.labelResource))
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onFinishOnboarding = {
                        navController.navigate("auth") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }
            composable("home") {
                HomeScreen(
                    onProductClick = { product -> selectedProduct = product; navController.navigate("productDetails") },
                    onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } }
                )
            }
            composable("advisory") { AdvisoryFeedScreen() }
            composable("weather") { WeatherScreen() }
            composable("cart") {
                val normalizedRole = if (authState.isProfileVerified) authState.role?.lowercase(Locale.ROOT) else null
                val isVerifiedBuyer = authState.isAuthenticated && authState.isProfileVerified && normalizedRole == "buyer"
                CartScreen(
                    cartViewModel = cartViewModel,
                    isBuyer = isVerifiedBuyer,
                    userRole = if (authState.isProfileVerified) authState.role else null,
                    onSignInClick = { navController.navigate("auth") }
                )
            }
            composable("orders") {
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (normalizedRole == "buyer" || normalizedRole == "farmer" || normalizedRole == "admin")) {
                    OrdersScreen(role = normalizedRole.orEmpty())
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("messages") {
                if (authState.isAuthenticated && authState.isProfileVerified) {
                    MessagesScreen(
                        onOpenConversation = { id -> navController.navigate("chat/$id") }
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("notifications") {
                if (authState.isAuthenticated && authState.isProfileVerified) {
                    NotificationsScreen()
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable(
                route = "chat/product/{productId}",
                arguments = listOf(navArgument("productId") { type = NavType.StringType })
            ) { entry ->
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && normalizedRole == "buyer") {
                    ChatScreen(productId = entry.arguments?.getString("productId"), conversationId = null, onBack = { navController.popBackStack() })
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable(
                route = "chat/{conversationId}",
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                if (authState.isAuthenticated && authState.isProfileVerified) {
                    ChatScreen(productId = null, conversationId = entry.arguments?.getString("conversationId"), onBack = { navController.popBackStack() })
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("farmerTools") {
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (normalizedRole == "farmer" || normalizedRole == "admin")) {
                    FarmerToolsScreen()
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("admin") {
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && normalizedRole == "admin") {
                    AdminScreen()
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("profile") {
                ProfileScreen(
                    onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                    authViewModel = authViewModel
                )
            }
            composable("auth") {
                AuthScreen(
                    onGuestContinue = {
                        navController.navigate("home") {
                            popUpTo("auth") { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onAuthenticated = {
                        navController.navigate("home") {
                            popUpTo("auth") { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    authViewModel = authViewModel
                )
            }
            composable("productDetails") {
                selectedProduct?.let { product ->
                    val normalizedRole = if (authState.isProfileVerified) authState.role?.lowercase(Locale.ROOT) else null
                    val canMessage = authState.isAuthenticated && authState.isProfileVerified && normalizedRole == "buyer"
                    ProductDetailsScreen(
                        product = product,
                        onBack = { selectedProduct = null; navController.popBackStack() },
                        onMessageSeller = if (canMessage) {
                            { navController.navigate("chat/product/${product.id}") }
                        } else null,
                        cartViewModel = cartViewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun SignInRequired(onSignIn: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5EE)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFF5B027),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Eco,
                                contentDescription = null,
                                tint = Color(0xFF0C3823),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.auth_sign_in_required),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E1E1E),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Sign in to access your orders, messaging, and account tools.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666),
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = onSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7A4C))
                    ) {
                        Text(
                            text = stringResource(R.string.auth_sign_in),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun HomeScreen(
    onProductClick: (Product) -> Unit,
    onNavigate: (String) -> Unit,
    productViewModel: ProductViewModel = viewModel()
) {
    val uiState by productViewModel.uiState.collectAsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val allCategoriesLabel = stringResource(R.string.home_all_categories)
    var selectedCategoryId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(searchQuery, selectedCategoryId) {
        productViewModel.loadProducts(searchQuery, selectedCategoryId.takeUnless(String::isBlank))
    }
    LaunchedEffect(Unit) { productViewModel.loadCategories() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5EE))
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: "Fresh listings" / "Marketplace" + User Avatar "BU"
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Fresh listings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF666666),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Marketplace",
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
                                text = "BU",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Search Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Search produce by name", color = Color(0xFFA0A0A0))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color(0xFF666666)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    tint = Color(0xFF666666)
                                )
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
            }

            // Category Filter Pills Row
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isAllSelected = selectedCategoryId.isBlank()
                    FilterChip(
                        selected = isAllSelected,
                        onClick = { selectedCategoryId = "" },
                        label = {
                            Text(
                                text = allCategoriesLabel,
                                fontSize = 14.sp,
                                fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFF1B7A4C),
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = Color(0xFF333333)
                        )
                    )
                    uiState.categories.forEach { category ->
                        val isSelected = selectedCategoryId == category.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategoryId = category.id },
                            label = {
                                Text(
                                    text = category.name,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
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

            // Subheader: Listings count & Sort: Newest
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${uiState.products.size} listings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF666666)
                    )
                    Text(
                        text = "Sort: Newest",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF666666)
                    )
                }
            }

            if (uiState.isLoading && uiState.products.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp, color = Color(0xFF1B7A4C))
                        Text(stringResource(R.string.home_loading_products), color = Color(0xFF555555))
                    }
                }
            }

            if (uiState.message != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (uiState.isError) Color(0xFFFDE8E8) else Color(0xFFE8F5E9)
                        )
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = uiState.message!!,
                                color = if (uiState.isError) Color(0xFFC62828) else Color(0xFF2E7D32),
                                style = MaterialTheme.typography.bodyMedium
                            )

                            if (uiState.isError) {
                                OutlinedButton(
                                    onClick = {
                                        productViewModel.loadProducts(searchQuery, selectedCategoryId.takeUnless(String::isBlank))
                                    },
                                    enabled = !uiState.isLoading
                                ) {
                                    Text(stringResource(R.string.home_retry))
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.isLoading && uiState.isError.not() && uiState.products.isEmpty() && searchQuery.isNotBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.home_no_matches),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666)
                    )
                }
            }

            if (!uiState.isLoading && !uiState.isError && uiState.products.isEmpty() && searchQuery.isBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.home_no_products), color = Color(0xFF666666))
                }
            }

            items(
                items = uiState.products,
                key = { it.id }
            ) { product ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onProductClick(product) },
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column {
                        val pastelColor = getPastelColorForCategory(product.category, product.name)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(125.dp)
                                .background(
                                    color = pastelColor,
                                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (product.imageUrl.isNotBlank()) {
                                ProductImage(
                                    imageUrl = product.imageUrl,
                                    productName = product.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = getCircleColorForCategory(product.category, product.name),
                                    modifier = Modifier.size(56.dp)
                                ) {}
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = product.name.ifBlank { "Produce Item" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = product.sellerName.ifBlank { "Local Farm" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF777777),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(Modifier.height(2.dp))

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.getDefault(), "%.2f", product.priceETB),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E1E1E)
                                )
                                Text(
                                    text = "/ ${product.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF666666)
                                )
                            }

                            Text(
                                text = "${product.quantity.toInt()} ${product.unit} left",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF888888)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun getPastelColorForCategory(category: String, name: String): Color {
    val key = (category + " " + name).lowercase()
    return when {
        key.contains("tomato") || key.contains("red") || key.contains("pepper") -> Color(0xFFFDE2D6)
        key.contains("teff") || key.contains("cereal") || key.contains("wheat") || key.contains("grain") || key.contains("maize") -> Color(0xFFF9E8C9)
        key.contains("mango") || key.contains("fruit") || key.contains("orange") || key.contains("banana") -> Color(0xFFFDE3B8)
        key.contains("onion") || key.contains("purple") || key.contains("berry") -> Color(0xFFEBD2E8)
        key.contains("livestock") || key.contains("meat") || key.contains("animal") -> Color(0xFFE2EAD8)
        else -> Color(0xFFE0F2E9)
    }
}

private fun getCircleColorForCategory(category: String, name: String): Color {
    val key = (category + " " + name).lowercase()
    return when {
        key.contains("tomato") || key.contains("red") || key.contains("pepper") -> Color(0xFFE85A3F)
        key.contains("teff") || key.contains("cereal") || key.contains("wheat") || key.contains("grain") -> Color(0xFFD99A35)
        key.contains("mango") || key.contains("fruit") || key.contains("orange") -> Color(0xFFF5B027)
        key.contains("onion") || key.contains("purple") -> Color(0xFFA55095)
        key.contains("livestock") || key.contains("meat") -> Color(0xFF5A8050)
        else -> Color(0xFF1B7A4C)
    }
}


@Composable
private fun AdvisoryScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeading(
            title = stringResource(R.string.screen_advisory_title),
            subtitle = stringResource(R.string.screen_advisory_subtitle)
        )

        InfoCard(
            title = "🌱 " + stringResource(R.string.screen_advisory_crop_management),
            description = stringResource(R.string.screen_advisory_crop_description)
        )

        InfoCard(
            title = "🌍 " + stringResource(R.string.screen_advisory_soil_health),
            description = stringResource(R.string.screen_advisory_soil_description)
        )

        InfoCard(
            title = "💧 " + stringResource(R.string.screen_advisory_water_management),
            description = stringResource(R.string.screen_advisory_water_description)
        )

        Text(
            text = stringResource(R.string.screen_advisory_content_future),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun WeatherScreen() {
    WeatherDashboardScreen()
}


@Composable
private fun ProfileScreen(
    onNavigate: (String) -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    val uiState by authViewModel.uiState.collectAsState()
    val profileUpdatedMessage = stringResource(R.string.auth_profile_updated)
    var editedName by rememberSaveable { mutableStateOf("") }
    var isEditingName by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { authViewModel.refreshAuthState() }
    LaunchedEffect(uiState.displayName) { editedName = uiState.displayName }
    LaunchedEffect(uiState.message, uiState.isError) {
        if (uiState.message == profileUpdatedMessage && !uiState.isError) isEditingName = false
    }

    if (!uiState.isAuthenticated) {
        AuthScreen(
            onGuestContinue = { onNavigate("home") },
            onAuthenticated = {},
            authViewModel = authViewModel
        )
    } else {
        val displayName = uiState.displayName.ifBlank { stringResource(R.string.profile_no_name) }
        val email = uiState.email ?: stringResource(R.string.profile_email_unavailable)
        val role = uiState.role.orEmpty()
        val roleLabel = when (role.lowercase(Locale.ROOT)) {
            "farmer" -> "Farmer 🌾"
            "admin" -> "Administrator 🛡️"
            "expert" -> "Expert 🎓"
            else -> "Buyer 🛒"
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF4F5EE))
                .verticalScroll(rememberScrollState())
        ) {
            // Dark Green Curved Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = Color(0xFF0C3823),
                        shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                    )
                    .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 80.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF5B027),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Eco,
                                    contentDescription = null,
                                    tint = Color(0xFF0C3823),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Text(
                            text = "SAMA",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    Column {
                        Text(
                            text = "Welcome, $displayName",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD0E6D8)
                        )
                    }
                }
            }

            // Floating Main Content Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 180.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Profile Avatar Summary Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF5B027),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = displayName.firstOrNull()?.uppercase() ?: "A",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0C3823)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E1E1E)
                            )
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF666666)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFFE8F5E9)
                            ) {
                                Text(
                                    text = roleLabel,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1B7A4C)
                                )
                            }
                        }
                    }
                }

                // Display Name & Editing Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.profile_account),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )
                        Text(
                            text = stringResource(R.string.common_display_name),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF666666)
                        )

                        if (isEditingName) {
                            OutlinedTextField(
                                value = editedName,
                                onValueChange = { editedName = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Enter display name", color = Color(0xFFA0A0A0)) },
                                singleLine = true,
                                enabled = !uiState.isSavingProfile,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF1B7A4C),
                                    unfocusedBorderColor = Color(0xFFE0E0E0),
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { authViewModel.saveDisplayName(editedName) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    enabled = !uiState.isSavingProfile && editedName.trim().isNotBlank() && editedName.trim().length <= 50,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B7A4C))
                                ) {
                                    if (uiState.isSavingProfile) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                                    } else {
                                        Text(stringResource(R.string.common_save), fontWeight = FontWeight.Bold)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { editedName = uiState.displayName; isEditingName = false },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    enabled = !uiState.isSavingProfile,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.common_cancel))
                                }
                            }
                        } else {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF222222)
                            )
                            OutlinedButton(
                                onClick = {
                                    editedName = uiState.displayName
                                    isEditingName = true
                                    authViewModel.clearMessage()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1B7A4C))
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF1B7A4C))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.profile_edit), color = Color(0xFF1B7A4C), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                uiState.message?.let { message ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (uiState.isError) Color(0xFFFDE8E8) else Color(0xFFE8F5E9)
                        )
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (uiState.isError) Color(0xFFC62828) else Color(0xFF2E7D32)
                        )
                    }
                }

                Text(
                    text = "Marketplace Features",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E1E1E)
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (role) {
                        "admin" -> ProfileQuickAction(
                            title = stringResource(R.string.navigation_admin),
                            description = stringResource(R.string.profile_admin_access),
                            icon = Icons.Default.AdminPanelSettings,
                            onClick = { onNavigate("admin") }
                        )
                        "farmer" -> ProfileQuickAction(
                            title = stringResource(R.string.navigation_farm),
                            description = stringResource(R.string.profile_farmer_access),
                            icon = Icons.Default.Build,
                            onClick = { onNavigate("farmerTools") }
                        )
                        else -> ProfileQuickAction(
                            title = stringResource(R.string.navigation_orders),
                            description = stringResource(R.string.profile_buyer_access),
                            icon = Icons.Default.Receipt,
                            onClick = { onNavigate("orders") }
                        )
                    }

                    if (role == "farmer") {
                        ProfileQuickAction(
                            title = stringResource(R.string.navigation_orders),
                            description = stringResource(R.string.profile_farmer_orders_access),
                            icon = Icons.Default.Receipt,
                            onClick = { onNavigate("orders") }
                        )
                    }

                    ProfileQuickAction(
                        title = stringResource(R.string.navigation_advisory),
                        description = stringResource(R.string.screen_advisory_subtitle),
                        icon = Icons.AutoMirrored.Filled.Article,
                        onClick = { onNavigate("advisory") }
                    )

                    ProfileQuickAction(
                        title = stringResource(R.string.feature_messages),
                        description = stringResource(R.string.feature_chat_hint),
                        icon = Icons.Default.ChatBubbleOutline,
                        onClick = { onNavigate("messages") }
                    )

                    ProfileQuickAction(
                        title = stringResource(R.string.feature_notifications),
                        description = "Order, payment, and message updates",
                        icon = Icons.Default.Notifications,
                        onClick = { onNavigate("notifications") }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Sign Out Button
                Button(
                    onClick = { authViewModel.signOut() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !uiState.isSavingProfile,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFDE8E8),
                        contentColor = Color(0xFFC62828)
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = Color(0xFFC62828),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.profile_sign_out),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC62828),
                        fontSize = 15.sp
                    )
                }

                // Footer Text
                Text(
                    text = "Your session stays secure on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF777777),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileQuickAction(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFE8F5E9)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = Color(0xFF1B7A4C)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E1E1E)
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF888888)
            )
        }
    }
}

@Composable
private fun ProfileScreenLegacy(
    onSignInClick: () -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    val uiState by authViewModel.uiState.collectAsState()
    val profileUpdatedMessage = stringResource(R.string.auth_profile_updated)
    var editedName by rememberSaveable {
        mutableStateOf("")
    }
    var isEditingName by rememberSaveable {
        mutableStateOf(false)
    }

    LaunchedEffect(Unit) {
        authViewModel.refreshAuthState()
    }

    LaunchedEffect(uiState.displayName) {
        editedName = uiState.displayName
    }
    LaunchedEffect(uiState.message, uiState.isError) {
        if (
            uiState.message == profileUpdatedMessage &&
            !uiState.isError
        ) {
            isEditingName = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ScreenHeading(
            title = stringResource(R.string.profile_title),
            subtitle = stringResource(R.string.profile_subtitle)
        )

        if (uiState.isAuthenticated) {
            Text(
                text = stringResource(R.string.profile_account),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = uiState.email ?: stringResource(R.string.profile_email_unavailable),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.profile_role, uiState.role?.replaceFirstChar(Char::uppercase).orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )


            if (isEditingName) {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.common_display_name)) },
                    placeholder = { Text(stringResource(R.string.profile_enter_name)) },
                    singleLine = true,
                    enabled = !uiState.isSavingProfile
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            authViewModel.saveDisplayName(editedName)
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !uiState.isSavingProfile &&
                                editedName.trim().isNotBlank() &&
                                editedName.trim().length <= 50
                    ) {
                        if (uiState.isSavingProfile) {
                            CircularProgressIndicator()
                        } else {
                            Text(stringResource(R.string.common_save))
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            editedName = uiState.displayName
                            isEditingName = false
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !uiState.isSavingProfile
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.common_display_name),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = uiState.displayName.ifBlank {
                        stringResource(R.string.profile_no_name)
                    },
                    style = MaterialTheme.typography.bodyLarge
                )

                OutlinedButton(
                    onClick = {
                        editedName = uiState.displayName
                        isEditingName = true
                        authViewModel.clearMessage()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.profile_edit))
                }
            }


            if (uiState.message != null) {
                Text(
                    text = uiState.message!!,
                    color = if (uiState.isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = {
                    authViewModel.signOut()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isSavingProfile
            ) {
                Text(stringResource(R.string.profile_sign_out))
            }
        } else {
            Text(
                text = stringResource(R.string.profile_guest),
                style = MaterialTheme.typography.bodyMedium
            )

            Button(
                onClick = onSignInClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.profile_sign_in_create))
            }
        }

        InfoCard(
            title = "👤 " + stringResource(R.string.navigation_profile),
            description = stringResource(R.string.profile_account_info)
        )

        InfoCard(
            title = "🛍️ " + stringResource(R.string.navigation_orders),
            description = stringResource(R.string.profile_orders_info)
        )

        InfoCard(
            title = "🌾 " + stringResource(R.string.navigation_farm),
            description = stringResource(R.string.profile_farmer_info)
        )

        InfoCard(
            title = "🛡️ " + stringResource(R.string.navigation_admin),
            description = stringResource(R.string.profile_admin_info)
        )

        Text(
            text = stringResource(R.string.profile_permissions_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


@Composable
private fun ScreenHeading(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun InfoCard(
    title: String,
    description: String,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
