package com.example.agrimarket.viewmodel

import android.net.Uri
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.Product
import com.example.agrimarket.data.prepareProductPhotoBytes
import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.data.remote.Category
import com.example.agrimarket.data.remote.CategoryCount
import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.DashboardSummary
import com.example.agrimarket.data.remote.MarketplaceOrder
import com.example.agrimarket.data.remote.OrderValueSummary
import com.example.agrimarket.data.remote.TopProduct
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.UserUpdateRequest
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.validateProductInput
import com.example.agrimarket.data.repository.ProfileResult
import com.example.agrimarket.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class ManagementUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val farmerDataError: String? = null,
    val ordersError: String? = null,
    val products: List<Product> = emptyList(),
    val categories: List<Category> = emptyList(),
    val orders: List<MarketplaceOrder> = emptyList(),
    val advisories: List<AdvisoryArticle> = emptyList(),
    val users: List<UserAccount> = emptyList(),
    val dashboard: DashboardSummary? = null,
    val orderValueSummary: OrderValueSummary? = null,
    val orderValueError: String? = null
)

class ManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val supabaseAuthRepo = AppContainer.supabaseAuthRepository
    private val supabaseAdminRepo = AppContainer.supabaseAdminRepository
    private val supabaseProducts = AppContainer.supabaseProductRepository
    private val supabaseCategories = AppContainer.supabaseCategoryRepository
    private val supabaseAdvisories = AppContainer.supabaseAdvisoryRepository
    private val supabaseOrders = AppContainer.supabaseOrderRepository
    private val _uiState = MutableStateFlow(ManagementUiState())
    val uiState: StateFlow<ManagementUiState> = _uiState.asStateFlow()
    private var ordersLoadJob: Job? = null

    fun loadFarmerTools() = viewModelScope.launch {
        _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false, farmerDataError = null)
        try {
            val productList = supabaseProducts.getMyProducts()
            val categoryList = supabaseCategories.getCategories()
            _uiState.value = _uiState.value.copy(products = productList, categories = categoryList, farmerDataError = null)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            val message = exception.apiMessage(getApplication<Application>().getString(R.string.management_request_error))
            _uiState.value = _uiState.value.copy(message = message, isError = true, farmerDataError = message)
        } finally {
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun loadFarmerDashboard() = viewModelScope.launch {
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            message = null,
            isError = false,
            farmerDataError = null,
            ordersError = null,
            orderValueSummary = null,
            orderValueError = null
        )
        try {
            val productList = supabaseProducts.getMyProducts()
            val categoryList = supabaseCategories.getCategories()
            _uiState.value = _uiState.value.copy(products = productList, categories = categoryList)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            val message = exception.apiMessage(getApplication<Application>().getString(R.string.management_request_error))
            _uiState.value = _uiState.value.copy(message = message, isError = true, farmerDataError = message)
        }
        try {
            try {
                val orderList = supabaseOrders.getFarmerOrders()
                _uiState.value = _uiState.value.copy(orders = orderList, ordersError = null)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                val message = exception.apiMessage(getApplication<Application>().getString(R.string.management_request_error))
                _uiState.value = _uiState.value.copy(message = message, isError = true, ordersError = message)
            }
            try {
                val orderValue = supabaseOrders.getFarmerOrderValueSummary()
                _uiState.value = _uiState.value.copy(orderValueSummary = orderValue, orderValueError = null)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                val message = exception.apiMessage(getApplication<Application>().getString(R.string.management_request_error))
                _uiState.value = _uiState.value.copy(orderValueSummary = null, orderValueError = message)
            }
        } finally {
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun loadOrders() {
        ordersLoadJob?.cancel()
        ordersLoadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false, ordersError = null)
            try {
                val profileResult = supabaseAuthRepo.fetchAuthenticatedProfile()
                val role = (profileResult as? ProfileResult.Success)?.user?.role?.lowercase(Locale.ROOT)
                val orderList = when (role) {
                    "farmer" -> supabaseOrders.getFarmerOrders()
                    "admin" -> supabaseOrders.getAdminOrders()
                    else -> supabaseOrders.getBuyerOrders()
                }
                _uiState.value = _uiState.value.copy(orders = orderList, isLoading = false, ordersError = null)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                val message = exception.apiMessage(getApplication<Application>().getString(R.string.management_request_error))
                _uiState.value = _uiState.value.copy(isLoading = false, message = message, isError = true, ordersError = message)
            }
        }
    }

    fun clearOrdersForAccountChange() {
        ordersLoadJob?.cancel()
        ordersLoadJob = null
        _uiState.value = _uiState.value.copy(
            orders = emptyList(),
            ordersError = null,
            orderValueSummary = null,
            orderValueError = null
        )
    }

    fun loadAdvisories(search: String = "") = load {
        _uiState.value = _uiState.value.copy(advisories = supabaseAdvisories.getPublishedAdvisories(search))
    }

    fun loadAdmin() = viewModelScope.launch {
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            message = null,
            isError = false,
            orderValueSummary = null,
            orderValueError = null
        )
        try {
            val categories = async { supabaseCategories.getCategories() }
            val users = async { supabaseAuthRepo.getAllUserProfiles() }
            val products = async { supabaseProducts.getAdminProducts() }
            val orders = async { supabaseOrders.getAdminOrders() }
            val orderValue = async {
                try {
                    Result.success(supabaseOrders.getAdminOrderValueSummary())
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (exception: Exception) {
                    Result.failure(exception)
                }
            }
            val advisories = async { runCatching { supabaseAdvisories.getManageableAdvisories() }.getOrDefault(emptyList()) }
            val loadedCategories = categories.await()
            val loadedUsers = users.await()
            val loadedProducts = products.await()
            val loadedOrders = orders.await()
            val loadedOrderValue = orderValue.await()
            val orderValueError = loadedOrderValue.exceptionOrNull()?.apiMessage(
                getApplication<Application>().getString(R.string.management_request_error)
            )
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                dashboard = buildDashboard(loadedUsers, loadedCategories, loadedProducts, loadedOrders),
                categories = loadedCategories,
                products = loadedProducts,
                orders = loadedOrders,
                users = loadedUsers,
                advisories = advisories.await(),
                orderValueSummary = loadedOrderValue.getOrNull(),
                orderValueError = orderValueError
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            showError(exception)
            _uiState.value = _uiState.value.copy(orderValueError = _uiState.value.message)
        }
    }

    suspend fun saveProduct(product: Product, photoUri: Uri?): Product {
        val verified = validateProductInput(
            name = product.name,
            categoryId = product.categoryId,
            priceStr = product.priceETB.toString(),
            quantityStr = product.quantity.toString(),
            unit = product.unit,
            status = product.status
        )
        val photoBytes = photoUri?.let { prepareProductPhotoBytes(getApplication(), it) }
        val saved = if (product.id.isBlank()) {
            supabaseProducts.createProduct(verified, product.description, product.imageUrl, photoBytes)
        } else {
            supabaseProducts.updateProduct(product.id, verified, product.description, product.imageUrl, photoBytes)
        }
        val updatedList = supabaseProducts.getMyProducts()
        _uiState.value = _uiState.value.copy(
            products = updatedList,
            message = null
        )
        return saved
    }

    fun deleteProduct(id: String) = mutate(getApplication<Application>().getString(R.string.management_product_deleted)) {
        supabaseProducts.deleteProduct(id)
        _uiState.value = _uiState.value.copy(products = supabaseProducts.getMyProducts())
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null, isError = false)
    }

    fun updateOrder(id: String, status: String) {
        val order = _uiState.value.orders.firstOrNull { it.id == id }
        val action = status.lowercase(Locale.ROOT)
        val demo = order?.paymentStatus?.equals("simulated", ignoreCase = true) == true
        val farmerMediated = order?.paymentStatus?.equals("manual_unverified", ignoreCase = true) == true
        val successMessage = when {
            action == "accepted" && farmerMediated -> "Order request accepted. Arrange payment and delivery directly with the buyer."
            action == "completed" && farmerMediated -> "Order marked fulfilled. SAMA records the completed order value, but does not verify payment."
            action == "rejected" && farmerMediated -> "Request declined and reserved stock restored."
            action == "accepted" && demo -> "Demo order accepted. No payment was taken."
            action == "completed" && demo -> "Demo order completed. No payment was taken."
            action == "rejected" && demo -> "Demo order rejected and reserved stock restored."
            action == "rejected" -> "This historic order cannot be rejected here because its external payment cannot be refunded from the demo app. Contact support."
            else -> getApplication<Application>().getString(R.string.management_order_updated)
        }
        mutate(successMessage) {
            if (farmerMediated) {
                val rpcAction = when (action) {
                    "accepted" -> "accept"
                    "completed" -> "complete"
                    "rejected" -> "decline"
                    else -> error("Unsupported farmer order action.")
                }
                performOrderStatusChange(id, action) {
                    supabaseOrders.resolveFarmerOrderRequest(id, rpcAction)
                }
            } else if (demo) {
                check(action in setOf("accepted", "completed", "rejected")) { "Unsupported demo order action." }
                val rpcAction = when (action) {
                    "accepted" -> "accept"
                    "completed" -> "complete"
                    else -> "reject"
                }
                performOrderStatusChange(id, action) {
                    supabaseOrders.resolveDemoOrder(id, rpcAction)
                }
            } else {
                check(action != "rejected") { successMessage }
                performOrderStatusChange(id, action) {
                    supabaseOrders.updateOrderStatus(id, action)
                    Unit
                }
            }
        }
    }

    fun cancelOrder(id: String) {
        val order = _uiState.value.orders.firstOrNull { it.id == id }
        val farmerMediated = order?.paymentStatus?.equals("manual_unverified", ignoreCase = true) == true
        mutate(
            if (farmerMediated) {
                "Order request cancelled and reserved stock restored. Payment, if any, is settled directly with the farmer."
            } else if (order?.paymentStatus?.equals("simulated", ignoreCase = true) == true) {
                "Demo order cancelled and reserved stock restored. No money was charged."
            } else {
                "This historic order cannot be cancelled here because its external payment cannot be refunded from the demo app. Contact support."
            }
        ) {
            if (farmerMediated) {
                performOrderStatusChange(id, "cancelled") {
                    supabaseOrders.resolveFarmerOrderRequest(id, "cancel")
                }
                return@mutate
            }
            check(order?.paymentStatus?.equals("simulated", ignoreCase = true) == true) {
                "This historic order cannot be cancelled here. Contact support before changing it."
            }
            performOrderStatusChange(id, "cancelled") {
                supabaseOrders.resolveDemoOrder(id, "cancel")
            }
        }
    }

    private suspend fun performOrderStatusChange(
        id: String,
        expectedStatus: String,
        action: suspend () -> Unit
    ) {
        try {
            action()
        } catch (writeError: Exception) {
            if (writeError is CancellationException) throw writeError
            // If the server committed the button action but its response was
            // lost, confirm through the caller's RLS-protected order listing.
            val actualStatus = try {
                loadCurrentOrders().firstOrNull { it.id == id }?.status
            } catch (readError: Exception) {
                if (readError is CancellationException) throw readError
                null
            }
            if (!actualStatus.equals(expectedStatus, ignoreCase = true)) throw writeError
        }
        updateOrderStatusLocally(id, expectedStatus)
    }

    private fun updateOrderStatusLocally(id: String, status: String) {
        _uiState.value = _uiState.value.copy(
            orders = _uiState.value.orders.map { order ->
                if (order.id == id) order.copy(status = status) else order
            }
        )
    }

    fun saveCategory(id: String?, name: String, description: String) = mutate(getApplication<Application>().getString(R.string.management_category_saved)) {
        supabaseCategories.saveCategory(id, name, description)
        _uiState.value = _uiState.value.copy(categories = supabaseCategories.getCategories())
    }

    fun deleteCategory(id: String) = mutate(getApplication<Application>().getString(R.string.management_category_deleted)) {
        supabaseCategories.deleteCategory(id)
        _uiState.value = _uiState.value.copy(categories = supabaseCategories.getCategories())
    }

    fun saveAdvisory(id: String?, title: String, body: String, category: String) = mutate(getApplication<Application>().getString(R.string.management_article_saved)) {
        supabaseAdvisories.saveAdvisory(id, title, body, category)
        _uiState.value = _uiState.value.copy(advisories = supabaseAdvisories.getManageableAdvisories())
    }

    fun deleteAdvisory(id: String) = mutate(getApplication<Application>().getString(R.string.management_article_deleted)) {
        supabaseAdvisories.deleteAdvisory(id)
        _uiState.value = _uiState.value.copy(advisories = supabaseAdvisories.getManageableAdvisories())
    }

    fun createUser(request: CreateUserRequest) = mutate(getApplication<Application>().getString(R.string.management_user_created)) {
        supabaseAdminRepo.createUser(request)
        _uiState.value = _uiState.value.copy(users = supabaseAuthRepo.getAllUserProfiles())
    }

    fun updateUser(id: String, request: UserUpdateRequest) = mutate(getApplication<Application>().getString(R.string.management_user_updated)) {
        val currentUsers = _uiState.value.users
        val currentUser = currentUsers.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Target user account not found.")

        val targetRole = request.role?.trim()?.uppercase(Locale.ROOT) ?: currentUser.role.trim().uppercase(Locale.ROOT)
        val targetActive = request.isActive ?: currentUser.isActive

        supabaseAuthRepo.setProfileAccess(
            userId = id,
            role = targetRole,
            isActive = targetActive
        )

        val updatedUsers = supabaseAuthRepo.getAllUserProfiles()
        _uiState.value = _uiState.value.copy(users = updatedUsers)
    }

    private fun load(action: suspend () -> Unit) = viewModelScope.launch {
        _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
        try { action(); _uiState.value = _uiState.value.copy(isLoading = false) }
        catch (cancellation: CancellationException) { throw cancellation }
        catch (exception: Exception) { showError(exception) }
    }

    private suspend fun loadCurrentOrders(): List<MarketplaceOrder> {
        val profileResult = supabaseAuthRepo.fetchAuthenticatedProfile()
        val role = (profileResult as? ProfileResult.Success)?.user?.role?.lowercase(Locale.ROOT)
        return when (role) {
            "farmer" -> supabaseOrders.getFarmerOrders()
            "admin" -> supabaseOrders.getAdminOrders()
            else -> supabaseOrders.getBuyerOrders()
        }
    }

    private fun buildDashboard(
        users: List<UserAccount>,
        categories: List<Category>,
        products: List<Product>,
        orders: List<MarketplaceOrder>
    ): DashboardSummary {
        val publishedProducts = products.filter { it.status.equals("published", ignoreCase = true) }
        val productCounts = categories.map { category ->
            CategoryCount(category.name, products.count { it.categoryId == category.id })
        }
        val ordersPerCategory = categories.map { category ->
            val categoryProductIds = products.filter { it.categoryId == category.id }.map { it.id }.toSet()
            CategoryCount(
                category.name,
                orders.count { order -> order.items.any { it.productId in categoryProductIds } }
            )
        }
        val unitsByProduct = orders.asSequence()
            .filter {
                it.paymentStatus.equals("success", ignoreCase = true) &&
                    (it.status.equals("accepted", ignoreCase = true) || it.status.equals("completed", ignoreCase = true))
            }
            .flatMap { it.items.asSequence() }
            .groupBy { it.productId }
            .mapValues { (_, items) -> items.sumOf { it.quantity } }
        val topProducts = products
            .map { product ->
                TopProduct(
                    productId = product.id,
                    productName = product.name,
                    quantity = unitsByProduct[product.id] ?: 0.0,
                    unit = product.unit,
                    farmerName = product.sellerName
                )
            }
            .sortedByDescending { it.quantity }
            .take(5)

        val verifiedPaidOrders = orders.filter { it.paymentStatus.equals("success", ignoreCase = true) }
        val closedStatuses = setOf("rejected", "cancelled", "canceled")

        return DashboardSummary(
            totalUsers = users.size,
            totalProducts = publishedProducts.size,
            totalOrders = orders.size,
            pendingOrders = orders.count { it.status.equals("pending", ignoreCase = true) },
            productsByCategory = productCounts,
            ordersByCategory = ordersPerCategory,
            topProducts = topProducts,
            buyerAccounts = users.count { it.role.equals("buyer", ignoreCase = true) },
            farmerAccounts = users.count { it.role.equals("farmer", ignoreCase = true) },
            adminAccounts = users.count { it.role.equals("admin", ignoreCase = true) },
            inactiveAccounts = users.count { !it.isActive },
            totalListings = products.size,
            draftListings = products.count { it.status.equals("draft", ignoreCase = true) },
            outOfStockListings = publishedProducts.count { it.quantity <= 0.0 },
            acceptedOrders = orders.count { it.status.equals("accepted", ignoreCase = true) },
            completedOrders = orders.count { it.status.equals("completed", ignoreCase = true) },
            closedOrders = orders.count { order -> order.status.lowercase(Locale.ROOT) in closedStatuses },
            verifiedPaidOrders = verifiedPaidOrders.size,
            pendingPayments = orders.count { it.paymentStatus.equals("pending", ignoreCase = true) || it.paymentStatus.equals("initializing", ignoreCase = true) },
            legacyUnverifiedOrders = orders.count { it.paymentStatus.equals("legacy_unverified", ignoreCase = true) },
            verifiedPaidValueETB = verifiedPaidOrders
                .filterNot { it.refundStatus.equals("success", ignoreCase = true) }
                .sumOf { it.totalETB }
        )
    }

    private fun mutate(successMessage: String, action: suspend () -> Unit) = viewModelScope.launch {
        _uiState.value = _uiState.value.copy(isSaving = true, message = null, isError = false)
        try {
            action()
            _uiState.value = _uiState.value.copy(isSaving = false, message = successMessage)
        } catch (cancellation: CancellationException) { throw cancellation }
        catch (exception: Exception) { showError(exception) }
    }

    private fun showError(exception: Exception) {
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            isSaving = false,
            message = exception.apiMessage(getApplication<Application>().getString(R.string.management_request_error)),
            isError = true
        )
    }
}
