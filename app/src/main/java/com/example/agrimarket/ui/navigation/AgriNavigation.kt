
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Inventory2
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.channels.Channel
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.Product
import com.example.agrimarket.ui.screens.AuthScreen
import com.example.agrimarket.ui.screens.AuthScreenEntry
import com.example.agrimarket.ui.components.SamaBrandMark
import com.example.agrimarket.ui.components.SmartAgriLogo
import com.example.agrimarket.ui.screens.FarmerApplicationStatusScreen
import com.example.agrimarket.ui.screens.ProductDetailsScreen
import com.example.agrimarket.viewmodel.AuthViewModel
import com.example.agrimarket.viewmodel.ProductViewModel
import androidx.compose.foundation.layout.PaddingValues
import com.example.agrimarket.ui.components.ProductImage
import com.example.agrimarket.ui.components.ChangePasswordDialog
import com.example.agrimarket.viewmodel.CartViewModel
import com.example.agrimarket.ui.screens.FarmerMediatedCartScreen
import com.example.agrimarket.ui.screens.FarmerPaymentDetailsScreen
import com.example.agrimarket.ui.screens.AdvisoryFeedScreen
import com.example.agrimarket.ui.screens.AdminScreen
import com.example.agrimarket.ui.screens.AdminDashboardScreen
import com.example.agrimarket.ui.screens.AdminInsightsScreen
import com.example.agrimarket.ui.screens.AdminSettingsScreen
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
import com.example.agrimarket.ui.screens.SupportInboxScreen
import com.example.agrimarket.ui.screens.SupportChatScreen
import com.example.agrimarket.ui.screens.NotificationsScreen
import com.example.agrimarket.ui.screens.BuyerMarketplaceScreen
import com.example.agrimarket.ui.screens.onboarding.OnboardingScreen
import com.example.agrimarket.ui.screens.onboarding.WelcomeLandingScreen
import com.example.agrimarket.ui.screens.ExpertConsultationsScreen
import com.example.agrimarket.ui.screens.ExpertDashboardScreen
import com.example.agrimarket.ui.screens.ExpertAdvisoryManagementScreen
import com.example.agrimarket.ui.screens.FarmerDashboardScreen
import com.example.agrimarket.viewmodel.CommunicationViewModel
import com.example.agrimarket.viewmodel.ManagementViewModel
import com.example.agrimarket.viewmodel.SupportViewModel
import com.example.agrimarket.viewmodel.AccountAccessState
import com.example.agrimarket.viewmodel.ExpertConsultationViewModel

private data class NavDestination(
    val route: String,
    val labelResource: Int,
    val icon: ImageVector
)

private fun destinationsFor(
    role: String?,
    isProfileVerified: Boolean,
    accountAccess: AccountAccessState?
): List<NavDestination> = buildList {
    if (accountAccess is AccountAccessState.FarmerApplicant ||
        accountAccess == AccountAccessState.FarmerApprovedAwaitingSignIn ||
        accountAccess is AccountAccessState.Unavailable || accountAccess == null
    ) return@buildList
    val normalizedRole = if (isProfileVerified) role?.lowercase(Locale.ROOT) else null
    add(NavDestination("home", if (normalizedRole == "admin") R.string.admin_navigation_overview else R.string.navigation_home, Icons.Default.Home))
    when (normalizedRole) {
        "buyer" -> {
            add(NavDestination("cart", R.string.navigation_cart, Icons.Default.ShoppingCart))
            add(NavDestination("messages", R.string.feature_messages, Icons.Default.ChatBubbleOutline))
            add(NavDestination("advisory", R.string.navigation_advisory, Icons.AutoMirrored.Filled.Article))
        }
        "farmer" -> {
            add(NavDestination("farmerTools", R.string.farmer_navigation_products, Icons.Default.Inventory2))
            add(NavDestination("messages", R.string.feature_messages, Icons.Default.ChatBubbleOutline))
            add(NavDestination("advisory", R.string.farmer_navigation_advisor, Icons.AutoMirrored.Filled.Article))
        }
        "admin" -> {
            add(NavDestination("admin", R.string.admin_navigation_tools, Icons.Default.Build))
            add(NavDestination("messages", R.string.feature_messages, Icons.Default.ChatBubbleOutline))
            add(NavDestination("adminSettings", R.string.admin_navigation_settings, Icons.Default.Settings))
        }
        "expert" -> {
            add(NavDestination("expertConsultations", R.string.expert_navigation_questions, Icons.Default.ChatBubbleOutline))
            add(NavDestination("advisory", R.string.navigation_advisory, Icons.AutoMirrored.Filled.Article))
            add(NavDestination("weather", R.string.navigation_weather, Icons.Default.WbSunny))
        }
        else -> {
            add(NavDestination("advisory", R.string.navigation_advisory, Icons.AutoMirrored.Filled.Article))
            add(NavDestination("weather", R.string.navigation_weather, Icons.Default.WbSunny))
        }
    }
    if (normalizedRole != "admin") {
        add(NavDestination("profile", R.string.navigation_profile, Icons.Default.Person))
    }
}

@Composable
fun AgriNavigation() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()
    val onboardingCompleted by AppContainer.sessionStore.isOnboardingCompleted.collectAsState(initial = null as Boolean?)
    val farmerRegistrationDraft by authViewModel.farmerRegistrationDraft.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestAuthState by rememberUpdatedState(authState)
    val cartViewModel: CartViewModel = viewModel()
    val communicationViewModel: CommunicationViewModel = viewModel()
    val communicationState by communicationViewModel.state.collectAsState()
    val supportViewModel: SupportViewModel = viewModel()
    val supportState by supportViewModel.state.collectAsState()
    val managementViewModel: ManagementViewModel = viewModel()
    val managementState by managementViewModel.uiState.collectAsState()
    val expertConsultationViewModel: ExpertConsultationViewModel = viewModel()
    LaunchedEffect(authState.userId) {
        expertConsultationViewModel.onAccountChanged(authState.userId)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarQueue = remember { Channel<String>(Channel.UNLIMITED) }
    var openFarmerProductEditor by rememberSaveable { mutableStateOf(false) }
    var selectedProduct by remember {
        mutableStateOf<Product?>(null)
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val returnToWelcome: () -> Unit = {
        if (!navController.popBackStack("welcome", inclusive = false)) {
            navController.navigate("welcome") {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }
    val isAuthRoute = currentRoute?.startsWith("auth") == true
    val isPublicEntryRoute = currentRoute in setOf("launch", "onboarding", "welcome") || isAuthRoute
    val hasMatchingFarmerRegistrationDraft = farmerRegistrationDraft?.email
        ?.equals(authState.email, ignoreCase = true) == true
    val destinations = destinationsFor(authState.role, authState.isProfileVerified, authState.accountAccess)
    val isBuyer = authState.isProfileVerified && authState.accountAccess == AccountAccessState.Buyer
    val isFarmer = authState.isProfileVerified && authState.accountAccess == AccountAccessState.ApprovedFarmer &&
        authState.role.equals("farmer", ignoreCase = true)
    val isAdmin = authState.isProfileVerified && authState.accountAccess == AccountAccessState.Admin
    val isOtherRole = authState.accountAccess is AccountAccessState.OtherRole
    val isExpert = isOtherRole && authState.role.equals("expert", ignoreCase = true)
    val isResolvedAppAccount = isBuyer || isFarmer || isAdmin || isOtherRole
    val baseColorScheme = MaterialTheme.colorScheme
    val roleColorScheme = when {
        isBuyer -> baseColorScheme.copy(
            primary = Color(0xFF256B8A),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDDECF3),
            onPrimaryContainer = Color(0xFF183448),
            secondary = Color(0xFFC08A3D),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFF7EBD8),
            onSecondaryContainer = Color(0xFF4A3516)
        )
        isFarmer -> baseColorScheme.copy(
            primary = Color(0xFF1B7047),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDDEBDD),
            onPrimaryContainer = Color(0xFF173D29),
            secondary = Color(0xFFB1CE55),
            onSecondary = Color(0xFF20330F),
            secondaryContainer = Color(0xFFEAF2C9),
            onSecondaryContainer = Color(0xFF33461B)
        )
        isAdmin -> baseColorScheme.copy(
            primary = Color(0xFF3BA7F2),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDFF1FF),
            onPrimaryContainer = Color(0xFF123C5D),
            secondary = Color(0xFF287CB9),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEAF6FF),
            onSecondaryContainer = Color(0xFF173B56),
            tertiary = Color(0xFF3C748F),
            onTertiary = Color.White
        )
        else -> baseColorScheme
    }

    DisposableEffect(lifecycleOwner, authViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            val state = latestAuthState
            if (event == Lifecycle.Event.ON_RESUME && state.isAuthenticated &&
                !state.isLoading && !state.isAccountStateLoading
            ) {
                authViewModel.refreshAccountState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(snackbarQueue) {
        for (message in snackbarQueue) {
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }
    LaunchedEffect(authState.message) {
        authState.message?.let { message ->
            snackbarQueue.trySend(message)
            authViewModel.clearMessage()
        }
    }
    LaunchedEffect(cartViewModel.message) {
        cartViewModel.message?.let { message ->
            snackbarQueue.trySend(message)
            cartViewModel.clearMessage()
        }
    }
    LaunchedEffect(managementState.message) {
        managementState.message?.let { message ->
            snackbarQueue.trySend(message)
            managementViewModel.clearMessage()
        }
    }

    LaunchedEffect(authState.userId, authState.isAuthenticated, authState.isProfileVerified, authState.accountAccess) {
        supportViewModel.clearForAccountChange()
        managementViewModel.clearOrdersForAccountChange()
        if (authState.isAuthenticated && authState.isProfileVerified && isResolvedAppAccount) {
            communicationViewModel.refreshUnreadCount()
            supportViewModel.refreshUnreadCount()
            while (true) {
                kotlinx.coroutines.delay(15_000)
                communicationViewModel.refreshUnreadCount()
                supportViewModel.refreshUnreadCount()
            }
        }
    }

    LaunchedEffect(currentRoute, authState.userId, isBuyer) {
        if (currentRoute == "profile" && isBuyer) {
            managementViewModel.loadOrders()
        }
    }

    LaunchedEffect(currentRoute, authState.userId, isFarmer) {
        if (currentRoute == "orders" && isFarmer) {
            communicationViewModel.markOrderNotificationsRead()
        }
    }

    LaunchedEffect(currentRoute, authState.userId, authState.isAuthenticated, authState.isProfileVerified) {
        if (currentRoute == "messages" && authState.isAuthenticated && authState.isProfileVerified && !authState.role.equals("admin", ignoreCase = true)) {
            communicationViewModel.loadConversations(includeAdminConversations = false)
        }
    }

    LaunchedEffect(
        currentRoute,
        onboardingCompleted,
        authState.isLoading,
        authState.isAuthenticated,
        authState.isAccountStateLoading,
        authState.accountAccess,
        hasMatchingFarmerRegistrationDraft
    ) {
        if (currentRoute != "launch" || onboardingCompleted == null || authState.isLoading ||
            (authState.isAuthenticated && authState.isAccountStateLoading)
        ) return@LaunchedEffect

        val destination = when {
            authState.isAuthenticated -> when (val access = authState.accountAccess) {
                is AccountAccessState.FarmerApplicant -> {
                    if (access.status == com.example.agrimarket.viewmodel.FarmerApplicationStatus.DRAFT &&
                        hasMatchingFarmerRegistrationDraft
                    ) "auth" else "farmerApplicationStatus"
                }
                AccountAccessState.FarmerApprovedAwaitingSignIn -> "farmerApplicationStatus"
                is AccountAccessState.Unavailable -> "accountStatusUnavailable"
                AccountAccessState.Admin,
                AccountAccessState.Buyer,
                AccountAccessState.ApprovedFarmer,
                is AccountAccessState.OtherRole -> "home"
                else -> "auth"
            }
            onboardingCompleted == false -> "onboarding"
            else -> "welcome"
        }

        if (authState.isAuthenticated && onboardingCompleted == false) {
            AppContainer.sessionStore.setOnboardingCompleted(true)
        }
        navController.navigate(destination) {
            popUpTo("launch") { inclusive = true }
            launchSingleTop = true
        }
    }

    LaunchedEffect(
        authState.isAuthenticated,
        authState.isProfileVerified,
        authState.isLoading,
        authState.isAccountStateLoading,
        authState.accountAccess,
        authState.message,
        currentRoute,
        hasMatchingFarmerRegistrationDraft
    ) {
        val access = authState.accountAccess
        when {
            !authState.isLoading && !authState.isAuthenticated && currentRoute != null && !isPublicEntryRoute -> {
                navController.navigate("auth") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            authState.isAuthenticated && access == AccountAccessState.FarmerApprovedAwaitingSignIn &&
                currentRoute != "farmerApplicationStatus" -> {
                navController.navigate("farmerApplicationStatus") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            authState.isAuthenticated && authState.isProfileVerified && !authState.isAccountStateLoading &&
                access is AccountAccessState.FarmerApplicant &&
                access.status == com.example.agrimarket.viewmodel.FarmerApplicationStatus.DRAFT &&
                hasMatchingFarmerRegistrationDraft && !isAuthRoute -> {
                navController.navigate("auth") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            authState.isAuthenticated && authState.isProfileVerified && !authState.isAccountStateLoading &&
                access is AccountAccessState.FarmerApplicant &&
                !(access.status == com.example.agrimarket.viewmodel.FarmerApplicationStatus.DRAFT &&
                    hasMatchingFarmerRegistrationDraft) && currentRoute != "farmerApplicationStatus" -> {
                navController.navigate("farmerApplicationStatus") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            authState.isAuthenticated && access is AccountAccessState.Unavailable &&
                !authState.isFarmerRegistrationActive && currentRoute != "accountStatusUnavailable" -> {
                navController.navigate("accountStatusUnavailable") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            authState.isAuthenticated && authState.isProfileVerified && !authState.isAccountStateLoading &&
                (isResolvedAppAccount || access is AccountAccessState.OtherRole) &&
                (currentRoute == "farmerApplicationStatus" || currentRoute == "accountStatusUnavailable" ||
                    (isAuthRoute && authState.message == null)) -> {
                navController.navigate("home") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    val onAuthenticationComplete: () -> Unit = {
        val destination = when (authState.accountAccess) {
            is AccountAccessState.FarmerApplicant -> "farmerApplicationStatus"
            is AccountAccessState.Unavailable -> "accountStatusUnavailable"
            else -> "home"
        }
        navController.navigate(destination) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    MaterialTheme(colorScheme = roleColorScheme) {
    Scaffold(
        containerColor = when {
            isBuyer -> Color(0xFFF3F7FA)
            isFarmer -> Color(0xFFF2F6EF)
            isAdmin -> Color(0xFFF2F5FA)
            else -> MaterialTheme.colorScheme.background
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (authState.isAuthenticated && authState.isProfileVerified && isResolvedAppAccount && !isPublicEntryRoute && currentRoute != "farmerApplicationStatus" && currentRoute != "accountStatusUnavailable" && currentRoute != "productDetails" && currentRoute != "adminProductDetails" && currentRoute?.startsWith("chat/") != true && currentRoute?.startsWith("supportChat/") != true) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route ||
                                (isExpert && currentRoute == "expertArticles" && destination.route == "advisory") ||
                                (isAdmin && currentRoute == "adminInsights" && destination.route == "home") ||
                                (isAdmin && currentRoute == "adminSettings" && destination.route == "adminSettings") ||
                                (isAdmin && currentRoute == "orders" && destination.route == "admin"),
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                val unreadMessages = destination.route == "messages" &&
                                    (communicationState.hasUnreadMessages || supportState.hasUnreadMessages)
                                val cartItemCount = if (destination.route == "cart") cartViewModel.items.size else 0
                                val profileBadgeCount = if (destination.route == "profile" && isFarmer) {
                                    communicationState.unreadNotificationCount
                                } else 0
                                if (unreadMessages || cartItemCount > 0 || profileBadgeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = Color(0xFFD92D3A)) {
                                                when {
                                                    destination.route == "cart" -> Text(cartItemCount.coerceAtMost(99).toString())
                                                    profileBadgeCount > 0 -> Text(profileBadgeCount.coerceAtMost(99).toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            destination.icon,
                                            contentDescription = when {
                                                unreadMessages -> "Messages, unread messages"
                                                destination.route == "cart" -> "Cart, $cartItemCount items"
                                                profileBadgeCount > 0 -> "Profile, $profileBadgeCount unread updates"
                                                else -> stringResource(destination.labelResource)
                                            }
                                        )
                                    }
                                } else Icon(destination.icon, contentDescription = stringResource(destination.labelResource))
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
            startDestination = "launch",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("launch") {
                AccountStateLoadingScreen("Preparing SAMA…")
            }
            composable("onboarding") {
                OnboardingScreen(
                    onFinishOnboarding = {
                        navController.navigate("welcome") {
                            popUpTo("onboarding") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable("welcome") {
                if (authState.isLoading || (authState.isAuthenticated && authState.isAccountStateLoading)) {
                    AccountStateLoadingScreen("Preparing your account…")
                } else {
                    WelcomeLandingScreen(
                        onRegister = { navController.navigate("authRegister") { launchSingleTop = true } },
                        onSignIn = { navController.navigate("authSignIn") { launchSingleTop = true } }
                    )
                }
            }
            composable("farmerApplicationStatus") {
                if (authState.isAuthenticated && authState.isProfileVerified) {
                    FarmerApplicationStatusScreen(
                        state = authState,
                        onRefresh = { authViewModel.refreshAccountState() },
                        onSignOut = { authViewModel.signOut() },
                        onContinueApproved = { authViewModel.continueAfterFarmerApproval() },
                        onDocumentChanged = { document -> authViewModel.clearFarmerDocumentStatus(document) },
                        onSubmitDocuments = { documents -> authViewModel.submitFarmerApplicationDocuments(documents) }
                    )
                } else AccountStateLoadingScreen("Sign in to check your Farmer application.")
            }
            composable("accountStatusUnavailable") {
                FarmerApplicationStatusScreen(
                    state = authState,
                    onRefresh = { authViewModel.refreshAccountState() },
                    onSignOut = { authViewModel.signOut() },
                    onContinueApproved = { authViewModel.continueAfterFarmerApproval() },
                    onDocumentChanged = { document -> authViewModel.clearFarmerDocumentStatus(document) },
                    onSubmitDocuments = { documents -> authViewModel.submitFarmerApplicationDocuments(documents) }
                )
            }
            composable("home") {
                if (authState.isAuthenticated && authState.isProfileVerified && !authState.isAccountStateLoading) {
                    when {
                    authState.accountAccess is AccountAccessState.FarmerApplicant -> FarmerApplicationStatusScreen(
                        state = authState,
                        onRefresh = { authViewModel.refreshAccountState() },
                        onSignOut = { authViewModel.signOut() },
                        onContinueApproved = { authViewModel.continueAfterFarmerApproval() },
                        onDocumentChanged = { document -> authViewModel.clearFarmerDocumentStatus(document) },
                        onSubmitDocuments = { documents -> authViewModel.submitFarmerApplicationDocuments(documents) }
                    )
                    authState.accountAccess == AccountAccessState.FarmerApprovedAwaitingSignIn -> FarmerApplicationStatusScreen(
                        state = authState,
                        onRefresh = { authViewModel.refreshAccountState() },
                        onSignOut = { authViewModel.signOut() },
                        onContinueApproved = { authViewModel.continueAfterFarmerApproval() },
                        onDocumentChanged = { document -> authViewModel.clearFarmerDocumentStatus(document) },
                        onSubmitDocuments = { documents -> authViewModel.submitFarmerApplicationDocuments(documents) }
                    )
                    authState.accountAccess is AccountAccessState.Unavailable -> FarmerApplicationStatusScreen(
                        state = authState,
                        onRefresh = { authViewModel.refreshAccountState() },
                        onSignOut = { authViewModel.signOut() },
                        onContinueApproved = { authViewModel.continueAfterFarmerApproval() },
                        onDocumentChanged = { document -> authViewModel.clearFarmerDocumentStatus(document) },
                        onSubmitDocuments = { documents -> authViewModel.submitFarmerApplicationDocuments(documents) }
                    )
                    isFarmer -> {
                        FarmerDashboardScreen(
                            displayName = authState.displayName,
                            onOpenProducts = { navController.navigate("farmerTools") { launchSingleTop = true } },
                            onNewProduct = {
                                openFarmerProductEditor = true
                                navController.navigate("farmerTools") { launchSingleTop = true }
                            },
                            onOpenOrders = { navController.navigate("orders") { launchSingleTop = true } },
                            onOpenAdvisory = { navController.navigate("advisory") { launchSingleTop = true } },
                            onOpenWeather = { navController.navigate("weather") { launchSingleTop = true } },
                            viewModel = managementViewModel
                        )
                    }
                    isAdmin -> {
                        AdminDashboardScreen(
                            displayName = authState.displayName,
                            onOpenInsights = { navController.navigate("adminInsights") },
                            onOpenTools = { navController.navigate("admin") { launchSingleTop = true } },
                            onOpenOrders = { navController.navigate("orders") { launchSingleTop = true } },
                            viewModel = managementViewModel
                        )
                    }
                    isBuyer -> {
                        BuyerMarketplaceScreen(
                            displayName = authState.displayName,
                            onProductClick = { product -> selectedProduct = product; navController.navigate("productDetails") }
                        )
                    }
                    isOtherRole && authState.role.equals("expert", ignoreCase = true) -> ExpertDashboardScreen(
                        displayName = authState.displayName,
                        onOpenQuestions = { navController.navigate("expertConsultations") { launchSingleTop = true } },
                        onOpenAdvisory = { navController.navigate("advisory") { launchSingleTop = true } },
                        onOpenArticleManagement = { navController.navigate("expertArticles") { launchSingleTop = true } },
                        viewModel = expertConsultationViewModel
                    )
                    isOtherRole -> AdvisoryFeedScreen()
                    else -> AccountStateLoadingScreen("Checking your account access…")
                    }
                } else if (authState.isAccountStateLoading) AccountStateLoadingScreen("Checking your account access…")
                else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("advisory") {
                if (authState.isAuthenticated && authState.isProfileVerified && isResolvedAppAccount) {
                    AdvisoryFeedScreen(
                        viewModel = managementViewModel,
                        canAskExpert = isBuyer || isFarmer,
                        consultationViewModel = if (isBuyer || isFarmer) expertConsultationViewModel else null
                    )
                }
                else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("expertConsultations") {
                if (authState.isAuthenticated && authState.isProfileVerified &&
                    authState.role.equals("expert", ignoreCase = true) && isOtherRole
                ) ExpertConsultationsScreen(viewModel = expertConsultationViewModel)
                else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("expertArticles") {
                if (authState.isAuthenticated && authState.isProfileVerified &&
                    authState.role.equals("expert", ignoreCase = true) && isOtherRole
                ) ExpertAdvisoryManagementScreen()
                else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("weather") {
                if (authState.isAuthenticated && authState.isProfileVerified && isResolvedAppAccount) WeatherScreen(onBack = { navController.popBackStack() })
                else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("cart") {
                if (isBuyer) {
                    val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                    FarmerMediatedCartScreen(
                        cartViewModel = cartViewModel,
                        isBuyer = normalizedRole == "buyer",
                        userRole = authState.role,
                        onSignInClick = { navController.navigate("auth") },
                        onOpenConversation = { id ->
                            managementViewModel.loadOrders()
                            navController.navigate("chat/$id")
                        }
                    )
                } else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("orders") {
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (isBuyer || isFarmer || isAdmin)) {
                    OrdersScreen(
                        role = normalizedRole.orEmpty(),
                        onBack = { navController.popBackStack() },
                        onContactSupport = { navController.navigate("supportInbox") { launchSingleTop = true } },
                        viewModel = managementViewModel
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("farmerPaymentDetails") {
                if (isFarmer) {
                    FarmerPaymentDetailsScreen(onBack = { navController.popBackStack() })
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("messages") {
                if (isResolvedAppAccount) {
                    if (isAdmin) {
                        SupportInboxScreen(isAdmin = true, onOpenConversation = { id -> navController.navigate("supportChat/$id") }, viewModel = supportViewModel)
                    } else MessagesScreen(
                        onOpenConversation = { id -> navController.navigate("chat/$id") },
                        onContactSupport = { navController.navigate("supportInbox") { launchSingleTop = true } },
                        viewModel = communicationViewModel
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("supportInbox") {
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (isBuyer || isFarmer || isAdmin || isExpert)) {
                    SupportInboxScreen(
                        isAdmin = normalizedRole == "admin",
                        onOpenConversation = { id -> navController.navigate("supportChat/$id") },
                        onBack = { navController.popBackStack() },
                        viewModel = supportViewModel
                    )
                } else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable(
                route = "supportChat/{conversationId}",
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (isBuyer || isFarmer || isAdmin || isExpert)) {
                    SupportChatScreen(
                        conversationId = entry.arguments?.getString("conversationId").orEmpty(),
                        isAdmin = normalizedRole == "admin",
                        onBack = { navController.popBackStack() },
                        viewModel = supportViewModel
                    )
                } else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("notifications") {
                if (isResolvedAppAccount) {
                    NotificationsScreen(onBack = { navController.popBackStack() })
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable(
                route = "chat/product/{productId}",
                arguments = listOf(navArgument("productId") { type = NavType.StringType })
            ) { entry ->
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (isBuyer) {
                    ChatScreen(productId = entry.arguments?.getString("productId"), conversationId = null, onBack = { navController.popBackStack() })
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable(
                route = "chat/{conversationId}",
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { entry ->
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (isBuyer || isFarmer)) {
                    ChatScreen(
                        productId = null,
                        conversationId = entry.arguments?.getString("conversationId"),
                        onBack = { navController.popBackStack() }
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("home") })
                }
            }
            composable("farmerTools") {
                val normalizedRole = authState.role?.lowercase(Locale.ROOT)
                if (authState.isAuthenticated && authState.isProfileVerified && (isFarmer || isAdmin)) {
                    FarmerToolsScreen(
                        viewModel = managementViewModel,
                        initiallyCreateProduct = openFarmerProductEditor,
                        onCreateProductHandled = { openFarmerProductEditor = false }
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("admin") {
                if (isAdmin) {
                    AdminScreen(
                        onOpenOrders = { navController.navigate("orders") { launchSingleTop = true } },
                        onOpenProduct = { product ->
                            selectedProduct = product
                            navController.navigate("adminProductDetails")
                        },
                        viewModel = managementViewModel
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("adminInsights") {
                if (isAdmin) {
                    AdminInsightsScreen(onBack = { navController.popBackStack() }, viewModel = managementViewModel)
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("adminSettings") {
                if (isAdmin) {
                    AdminSettingsScreen(
                        authViewModel = authViewModel,
                        managementViewModel = managementViewModel,
                        onOpenNotifications = { navController.navigate("notifications") { launchSingleTop = true } }
                    )
                } else {
                    SignInRequired(onSignIn = { navController.navigate("auth") })
                }
            }
            composable("profile") {
                when {
                    authState.isLoading || authState.isAccountStateLoading ->
                        AccountStateLoadingScreen("Loading your profile…")
                    isResolvedAppAccount -> ProfileScreen(
                        onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                        authViewModel = authViewModel,
                        pendingOrderCount = managementState.orders.count { order ->
                            order.status.equals("pending", ignoreCase = true) &&
                                order.paymentStatus.equals("manual_unverified", ignoreCase = true)
                        },
                        unreadNotificationCount = communicationState.unreadNotificationCount,
                        unreadOrderCount = communicationState.unreadOrderCount
                    )
                    !authState.isAuthenticated -> SignInRequired(onSignIn = { navController.navigate("auth") })
                    else -> AccountStateRecoveryScreen(
                        onRefresh = { authViewModel.refreshAccountState() },
                        onSignOut = { authViewModel.signOut() }
                    )
                }
            }
            composable("auth") {
                AuthEntryDestination(
                    initialEntry = AuthScreenEntry.SIGN_IN,
                    isResolvingAccount = authState.isAuthenticated && authState.isAccountStateLoading,
                    authViewModel = authViewModel,
                    onAuthenticated = onAuthenticationComplete,
                    onBackToWelcome = returnToWelcome
                )
            }
            composable("authRegister") {
                AuthEntryDestination(
                    initialEntry = AuthScreenEntry.REGISTER,
                    isResolvingAccount = authState.isAuthenticated && authState.isAccountStateLoading,
                    authViewModel = authViewModel,
                    onAuthenticated = onAuthenticationComplete,
                    onBackToWelcome = returnToWelcome
                )
            }
            composable("authSignIn") {
                AuthEntryDestination(
                    initialEntry = AuthScreenEntry.SIGN_IN,
                    isResolvingAccount = authState.isAuthenticated && authState.isAccountStateLoading,
                    authViewModel = authViewModel,
                    onAuthenticated = onAuthenticationComplete,
                    onBackToWelcome = returnToWelcome
                )
            }
            composable("productDetails") {
                if (isBuyer) selectedProduct?.let { product ->
                    val normalizedRole = if (authState.isProfileVerified) authState.role?.lowercase(Locale.ROOT) else null
                    val canMessage = isBuyer
                    ProductDetailsScreen(
                        product = product,
                        onBack = { selectedProduct = null; navController.popBackStack() },
                        onMessageSeller = if (canMessage) {
                            { navController.navigate("chat/product/${product.id}") }
                        } else null,
                        cartViewModel = cartViewModel
                    )
                } else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
            composable("adminProductDetails") {
                if (isAdmin) {
                    selectedProduct?.let { product ->
                        ProductDetailsScreen(
                            product = product,
                            onBack = { selectedProduct = null; navController.popBackStack() },
                            cartViewModel = cartViewModel,
                            adminReadOnly = true
                        )
                    } ?: AdminScreen(viewModel = managementViewModel)
                } else SignInRequired(onSignIn = { navController.navigate("auth") })
            }
        }
    }
    }
}

@Composable
private fun AuthEntryDestination(
    initialEntry: AuthScreenEntry,
    isResolvingAccount: Boolean,
    authViewModel: AuthViewModel,
    onAuthenticated: () -> Unit,
    onBackToWelcome: () -> Unit
) {
    if (isResolvingAccount) {
        AccountStateLoadingScreen("Checking your account and Farmer application…")
    } else {
        AuthScreen(
            onAuthenticated = onAuthenticated,
            onBackToWelcome = onBackToWelcome,
            initialEntry = initialEntry,
            authViewModel = authViewModel
        )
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
                        color = Color.Transparent,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            SamaBrandMark(modifier = Modifier.fillMaxSize())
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
private fun AccountStateLoadingScreen(message: String) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF2F6EF)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun AccountStateRecoveryScreen(
    onRefresh: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF2F6EF)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Your session is active",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    "We could not confirm your account profile yet. Refresh to try again. Protected account features stay unavailable until your role is verified.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Refresh account")
                }
                TextButton(onClick = onSignOut) {
                    Text("Sign out")
                }
            }
        }
    }
}


@Composable
private fun WeatherScreen(onBack: () -> Unit) {
    WeatherDashboardScreen(onBack = onBack)
}


@Composable
private fun ProfileScreen(
    onNavigate: (String) -> Unit,
    pendingOrderCount: Int = 0,
    unreadNotificationCount: Int = 0,
    unreadOrderCount: Int = 0,
    authViewModel: AuthViewModel = viewModel()
) {
    val uiState by authViewModel.uiState.collectAsState()
    val profileUpdatedMessage = stringResource(R.string.auth_profile_updated)
    var editedName by rememberSaveable { mutableStateOf("") }
    var isEditingName by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirmation by rememberSaveable { mutableStateOf(false) }
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.displayName) { editedName = uiState.displayName }
    LaunchedEffect(uiState.message, uiState.isError) {
        if (uiState.message == profileUpdatedMessage && !uiState.isError) isEditingName = false
    }

    if (uiState.isAuthenticated && uiState.isProfileVerified) {
        val displayName = uiState.displayName.ifBlank { stringResource(R.string.profile_no_name) }
        val email = uiState.email ?: stringResource(R.string.profile_email_unavailable)
        val role = uiState.role.orEmpty()
        val isBuyer = role.equals("buyer", ignoreCase = true)
        val isFarmer = role.equals("farmer", ignoreCase = true)
        val profileHeaderColor = if (isBuyer) Color(0xFF183448) else Color(0xFF0C3823)
        val profileAccentColor = if (isBuyer) Color(0xFF256B8A) else Color(0xFF1B7A4C)
        val roleLabel = when (role.lowercase(Locale.ROOT)) {
            "farmer" -> "Farmer 🌾"
            "admin" -> "Administrator 🛡️"
            "expert" -> "Expert 🎓"
            else -> "Buyer 🛒"
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isBuyer) Color(0xFFF3F7FA) else Color(0xFFF4F5EE))
                .verticalScroll(rememberScrollState())
        ) {
            // Dark Green Curved Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = profileHeaderColor,
                        shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                    )
                    .padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 80.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmartAgriLogo(
                            modifier = Modifier.width(200.dp).height(42.dp),
                            onDarkBackground = true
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
                            color = if (isBuyer) Color(0xFFD7E8F0) else Color(0xFFD0E6D8)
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
                                    color = if (isBuyer) Color(0xFFDDECF3) else Color(0xFFF5B027),
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = displayName.firstOrNull()?.uppercase() ?: "A",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                        color = profileHeaderColor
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
                                color = if (isBuyer) Color(0xFFDDECF3) else Color(0xFFE8F5E9)
                            ) {
                                Text(
                                    text = roleLabel,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = profileAccentColor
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
                                    focusedBorderColor = profileAccentColor,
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
                                    colors = ButtonDefaults.buttonColors(containerColor = profileAccentColor)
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
                                    border = androidx.compose.foundation.BorderStroke(1.dp, profileAccentColor)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp), tint = profileAccentColor)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.profile_edit), color = profileAccentColor, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                ProfileQuickAction(
                    title = "Change password",
                    description = "Replace your temporary password or update your current one.",
                    icon = Icons.Default.Lock,
                    onClick = {
                        authViewModel.clearPasswordChangeState()
                        showPasswordDialog = true
                    }
                )

                if (isBuyer) {
                    ProfileQuickAction(
                        title = stringResource(R.string.profile_my_orders),
                        description = "Review your purchases, payment progress and order updates.",
                        icon = Icons.Default.Receipt,
                        badgeCount = pendingOrderCount,
                        onClick = { onNavigate("orders") }
                    )
                } else if (isFarmer) {
                    Text(
                        text = "Farm management",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E1E1E)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileQuickAction(
                            title = "Payment & contact details",
                            description = "Set the details buyers use to arrange payment with you.",
                            icon = Icons.Default.AccountBalance,
                            onClick = { onNavigate("farmerPaymentDetails") }
                        )
                        ProfileQuickAction(
                            title = stringResource(R.string.farmer_tools_title),
                            description = "Update your products, photos, prices and stock.",
                            icon = Icons.Default.Inventory2,
                            onClick = { onNavigate("farmerTools") }
                        )
                        ProfileQuickAction(
                            title = stringResource(R.string.orders_title),
                            description = "Review paid orders and update their progress.",
                            icon = Icons.Default.Receipt,
                            badgeCount = unreadOrderCount,
                            onClick = { onNavigate("orders") }
                        )
                        ProfileQuickAction(
                            title = stringResource(R.string.feature_notifications),
                            description = "Order, payment, and message updates.",
                            icon = Icons.Default.Notifications,
                            badgeCount = unreadNotificationCount,
                            onClick = { onNavigate("notifications") }
                        )
                    }
                } else if (role.equals("expert", ignoreCase = true)) {
                    Text(
                        text = "Communication",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E1E1E)
                    )
                    ProfileQuickAction(
                        title = "Contact support",
                        description = "Choose an Admin and send a private support message.",
                        icon = Icons.Default.SupportAgent,
                        onClick = { onNavigate("supportInbox") }
                    )
                } else {
                    Text(
                        text = "Account shortcuts",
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
                        "farmer" -> Unit
                        else -> ProfileQuickAction(
                            title = stringResource(R.string.navigation_orders),
                            description = stringResource(R.string.profile_buyer_access),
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
                }

                Spacer(Modifier.height(8.dp))

                // Sign Out Button
                Button(
                    onClick = {
                        if (isBuyer || isFarmer) showSignOutConfirmation = true else authViewModel.signOut()
                    },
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
                if (!isBuyer) Text(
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
        if (showPasswordDialog) {
            ChangePasswordDialog(
                isSaving = uiState.isChangingPassword,
                message = uiState.passwordChangeMessage,
                isError = uiState.passwordChangeIsError,
                isSuccess = uiState.passwordChangeSucceeded,
                onDismiss = {
                    showPasswordDialog = false
                    authViewModel.clearPasswordChangeState()
                },
                onInputChanged = authViewModel::clearPasswordChangeState,
                onSubmit = authViewModel::changePassword
            )
        }
        if (showSignOutConfirmation) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showSignOutConfirmation = false },
                title = { Text("Sign out of SAMA?") },
                text = {
                    Text(
                        if (isFarmer) "Your products and orders will be here when you sign back in."
                        else "You can sign back in any time to view your orders and messages."
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showSignOutConfirmation = false
                            authViewModel.signOut()
                        }
                    ) { Text("Sign out", color = Color(0xFFC62828), fontWeight = FontWeight.SemiBold) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showSignOutConfirmation = false }) { Text("Stay signed in", color = profileAccentColor) }
                },
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}

@Composable
private fun ProfileQuickAction(
    title: String,
    description: String,
    icon: ImageVector,
    badgeCount: Int = 0,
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
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.primary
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (badgeCount > 0) {
                Badge(containerColor = Color(0xFFD92D3A), contentColor = Color.White) {
                    Text(badgeCount.coerceAtMost(99).toString())
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
