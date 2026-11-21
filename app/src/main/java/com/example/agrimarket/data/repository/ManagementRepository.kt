package com.example.agrimarket.data.repository

import com.example.agrimarket.data.remote.AdvisoryArticle
import com.example.agrimarket.data.remote.AdvisoryRequest
import com.example.agrimarket.data.remote.ApiService
import com.example.agrimarket.data.remote.Category
import com.example.agrimarket.data.remote.CategoryRequest
import com.example.agrimarket.data.remote.CreateUserRequest
import com.example.agrimarket.data.remote.DashboardSummary
import com.example.agrimarket.data.remote.MarketplaceOrder
import com.example.agrimarket.data.remote.OrderStatusRequest
import com.example.agrimarket.data.remote.OrderItemRequest
import com.example.agrimarket.data.remote.PaymentCheckoutRequest
import com.example.agrimarket.data.remote.PaymentPayload
import com.example.agrimarket.data.remote.UserAccount
import com.example.agrimarket.data.remote.UserUpdateRequest
import com.example.agrimarket.data.remote.requireData
import com.example.agrimarket.data.remote.requireSuccess

class ManagementRepository(private val api: ApiService) {
    suspend fun categories() = api.categories().requireData()
    suspend fun saveCategory(id: String?, name: String, description: String): Category =
        if (id == null) api.createCategory(CategoryRequest(name, description)).requireData()
        else api.updateCategory(id, CategoryRequest(name, description)).requireData()
    suspend fun deleteCategory(id: String) = api.deleteCategory(id).requireSuccess()

    suspend fun orders(): List<MarketplaceOrder> = api.orders().requireData()
    suspend fun createCheckout(items: List<OrderItemRequest>, requestId: String): PaymentPayload =
        api.createCheckout(PaymentCheckoutRequest(items, requestId)).requireData()
    suspend fun verifyPayment(paymentId: String): PaymentPayload =
        api.verifyPayment(paymentId).requireData()
    suspend fun verifyRefund(orderId: String): MarketplaceOrder =
        api.verifyRefund(orderId).requireData()
    suspend fun updateOrder(id: String, status: String) =
        api.updateOrder(id, OrderStatusRequest(status)).requireData()

    suspend fun advisories(search: String = "") = api.advisories(search = search.ifBlank { null }).requireData()
    suspend fun saveAdvisory(id: String?, title: String, body: String, category: String): AdvisoryArticle {
        val request = AdvisoryRequest(title, body, category)
        return if (id == null) api.createAdvisory(request).requireData()
        else api.updateAdvisory(id, request).requireData()
    }
    suspend fun deleteAdvisory(id: String) = api.deleteAdvisory(id).requireSuccess()

    suspend fun dashboard(): DashboardSummary = api.dashboard().requireData()
    suspend fun users(): List<UserAccount> = api.users().requireData()
    suspend fun createUser(request: CreateUserRequest): UserAccount = api.createUser(request).requireData()
    suspend fun updateUser(id: String, request: UserUpdateRequest): UserAccount = api.updateUser(id, request).requireData()
}
