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
import com.example.agrimarket.data.remote.TopProduct
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.UserUpdateRequest
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.validateProductInput
import com.example.agrimarket.data.repository.ProfileResult
import com.example.agrimarket.R
import kotlinx.coroutines.CancellationException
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
    val products: List<Product> = emptyList(),
    val categories: List<Category> = emptyList(),
    val orders: List<MarketplaceOrder> = emptyList(),
    val advisories: List<AdvisoryArticle> = emptyList(),
    val users: List<UserAccount> = emptyList(),
    val dashboard: DashboardSummary? = null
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

    fun loadFarmerTools() = load {
        val productList = supabaseProducts.getMyProducts()
        val categoryList = supabaseCategories.getCategories()
        val orderList = runCatching { supabaseOrders.getFarmerOrders() }.getOrDefault(emptyList())
        _uiState.value = _uiState.value.copy(products = productList, orders = orderList, categories = categoryList)
    }

    fun loadOrders() = load {
        val profileResult = supabaseAuthRepo.fetchAuthenticatedProfile()
        val role = (profileResult as? ProfileResult.Success)?.user?.role?.lowercase(Locale.ROOT)
        val orderList = when (role) {
            "farmer" -> supabaseOrders.getFarmerOrders()
            "admin" -> supabaseOrders.getAdminOrders()
            else -> supabaseOrders.getBuyerOrders()
        }
        _uiState.value = _uiState.value.copy(orders = orderList)
    }

    fun loadAdvisories(search: String = "") = load {
        _uiState.value = _uiState.value.copy(advisories = supabaseAdvisories.getPublishedAdvisories(search))
    }

    fun loadAdmin() = viewModelScope.launch {
        _uiState.value = _uiState.value.copy(isLoading = true, message = null, isError = false)
        try {
            val categories = async { supabaseCategories.getCategories() }
            val users = async { supabaseAuthRepo.getAllUserProfiles() }
            val products = async { supabaseProducts.getAdminProducts() }
            val orders = async { supabaseOrders.getAdminOrders() }
            val advisories = async { runCatching { supabaseAdvisories.getManageableAdvisories() }.getOrDefault(emptyList()) }
            val loadedCategories = categories.await()
            val loadedUsers = users.await()
            val loadedProducts = products.await()
            val loadedOrders = orders.await()
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                dashboard = buildDashboard(loadedUsers.size, loadedCategories, loadedProducts, loadedOrders),
                categories = loadedCategories,
                users = loadedUsers,
                advisories = advisories.await()
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            showError(exception)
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

    fun updateOrder(id: String, status: String) = mutate(
        if (status.equals("rejected", ignoreCase = true)) {
            "Refund requested. The order will be rejected after Chapa confirms it."
        } else {
            getApplication<Application>().getString(R.string.management_order_updated)
        }
    ) {
        if (status.equals("rejected", ignoreCase = true)) {
            supabaseOrders.rejectOrderWithRefund(id)
        } else {
            supabaseOrders.updateOrderStatus(id, status)
        }
        _uiState.value = _uiState.value.copy(orders = loadCurrentOrders())
    }

    fun cancelOrder(id: String) = mutate(
        "Cancellation requested. The order will be cancelled after Chapa confirms the refund."
    ) {
        supabaseOrders.cancelOrderWithRefund(id)
        _uiState.value = _uiState.value.copy(orders = loadCurrentOrders())
    }

    fun verifyPayment(paymentId: String) = load {
        val payment = supabaseOrders.verifyPayment(paymentId)
        val statusMessage = when (payment.status) {
            "success" -> "Payment verified. The farmer can now process this order."
            "failed", "cancelled", "incomplete" -> "Checkout ended and the reserved items were returned to the cart."
            else -> "Payment is still being confirmed by Chapa."
        }
        _uiState.value = _uiState.value.copy(
            orders = loadCurrentOrders(),
            message = statusMessage,
            isError = false
        )
    }

    fun verifyRefund(orderId: String) = load {
        val refund = supabaseOrders.verifyRefund(orderId)
        val statusMessage = if (refund.status == "success" && refund.orderAction == "cancelled") {
            "Refund verified. The order was cancelled and inventory restored."
        } else if (refund.status == "success") {
            "Refund verified. The order was rejected and inventory restored."
        } else if (refund.status == "failed") {
            "Chapa could not complete the refund. The order remains pending for review."
        } else {
            "Refund is still being processed by Chapa."
        }
        _uiState.value = _uiState.value.copy(
            orders = loadCurrentOrders(),
            message = statusMessage,
            isError = false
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
        totalUsers: Int,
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
            .filter { it.status.equals("accepted", ignoreCase = true) || it.status.equals("completed", ignoreCase = true) }
            .flatMap { it.items.asSequence() }
            .groupBy { it.productId }
            .mapValues { (_, items) -> items.sumOf { it.quantity } }
        val topProducts = products
            .map { product ->
                TopProduct(
                    productId = product.id,
                    productName = product.name,
                    quantity = unitsByProduct[product.id] ?: 0.0
                )
            }
            .sortedByDescending { it.quantity }
            .take(5)

        return DashboardSummary(
            totalUsers = totalUsers,
            totalProducts = publishedProducts.size,
            totalOrders = orders.size,
            pendingOrders = orders.count { it.status.equals("pending", ignoreCase = true) },
            productsByCategory = productCounts,
            ordersByCategory = ordersPerCategory,
            topProducts = topProducts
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
