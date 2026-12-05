package com.example.agrimarket.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.CartItem
import com.example.agrimarket.data.Product
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.FarmerCartContactDto
import com.example.agrimarket.data.remote.supabase.FarmerOrderRequestItem
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class CartViewModel(application: Application) : AndroidViewModel(application) {
    private val _items = mutableStateListOf<CartItem>()
    private val supabaseCartRepo = AppContainer.supabaseCartRepository
    private val supabaseOrderRepo = AppContainer.supabaseOrderRepository
    private val requestPrefs = application.getSharedPreferences("farmer_order_request_attempts", Context.MODE_PRIVATE)
    val items: List<CartItem> get() = _items.toList()
    val farmerContacts = mutableStateMapOf<String, FarmerCartContactDto>()
    val pendingOrderRequests = mutableStateMapOf<String, PendingFarmerRequest>()

    var message by mutableStateOf<String?>(null)
        private set
    var isSubmitting by mutableStateOf(false)
        private set
    var isLoadingCart by mutableStateOf(false)
        private set
    var isLoadingFarmerContacts by mutableStateOf(false)
        private set
    val totalETB: Double get() = _items.sumOf { it.product.priceETB * it.quantity }

    init {
        viewModelScope.launch {
            supabaseClient.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        loadCart()
                    }
                    is SessionStatus.NotAuthenticated -> {
                        _items.clear()
                        message = null
                        farmerContacts.clear()
                        pendingOrderRequests.clear()
                    }
                    else -> Unit
                }
            }
        }
    }

    fun loadCart() {
        val activeUserId = supabaseClient.auth.currentUserOrNull()?.id
        if (activeUserId == null) {
            _items.clear()
            return
        }
        viewModelScope.launch {
            isLoadingCart = true
            try {
                val loadedItems = supabaseCartRepo.getCartItems()
                if (supabaseClient.auth.currentUserOrNull()?.id == activeUserId) {
                    _items.clear()
                    _items.addAll(loadedItems)
                    loadPendingRequests(activeUserId)
                    reconcilePendingRequests(activeUserId)
                    reconcileLegacyPendingRequests(activeUserId)
                    loadFarmerContacts(activeUserId, loadedItems)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                message = e.apiMessage(getApplication<Application>().getString(R.string.cart_order_error))
            } finally {
                isLoadingCart = false
            }
        }
    }

    private suspend fun loadFarmerContacts(userId: String, cartItems: List<CartItem>) {
        val farmerIds = cartItems.map { it.product.sellerId }.filter(String::isNotBlank).distinct()
        farmerContacts.keys.toList().filterNot(farmerIds::contains).forEach(farmerContacts::remove)
        if (farmerIds.isEmpty()) return
        isLoadingFarmerContacts = true
        try {
            for (farmerId in farmerIds) {
                try {
                    val contact = AppContainer.farmerPaymentRepository.getCartContact(farmerId)
                    if (supabaseClient.auth.currentUserOrNull()?.id == userId) {
                        farmerContacts[farmerId] = contact
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (_: Exception) {
                    farmerContacts.remove(farmerId)
                }
            }
        } finally {
            isLoadingFarmerContacts = false
        }
    }

    private fun loadPendingRequests(userId: String) {
        pendingOrderRequests.clear()
        val namespace = "$userId.product."
        val suffix = ".request_id"
        requestPrefs.all.keys
            .filter { it.startsWith(namespace) && it.endsWith(suffix) }
            .map { it.removePrefix(namespace).removeSuffix(suffix) }
            .forEach { productId -> readPendingFarmerRequest(userId, productId)?.let { pendingOrderRequests[productId] = it } }
    }

    private suspend fun reconcilePendingRequests(userId: String) {
        pendingOrderRequests.toMap().forEach { (productId, request) ->
            if (supabaseClient.auth.currentUserOrNull()?.id != userId) return
            try {
                val status = AppContainer.supabaseOrderRepository.getFarmerOrderRequestStatus(request.requestId)
                // The request transaction is atomic. Clear rolled-back keys, but
                // retain committed IDs so the buyer can resume the correct chat.
                if (!status.found) {
                    clearPendingFarmerRequest(userId, productId)
                    pendingOrderRequests.remove(productId)
                } else if (status.committed && !status.conversationId.isNullOrBlank()) {
                    val recovered = request.copy(
                        orderId = status.orderId,
                        farmerId = status.farmerId ?: request.farmerId,
                        conversationId = status.conversationId
                    )
                    persistPendingFarmerRequest(userId, productId, recovered)
                    pendingOrderRequests[productId] = recovered
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Keep the retry record when the network cannot establish its status.
            }
        }
    }

    private suspend fun reconcileLegacyPendingRequests(userId: String) {
        val namespace = "$userId.product."
        val suffix = ".request_id"
        val legacyOwners = requestPrefs.all.keys
            .filter { it.startsWith("$userId.") && it.endsWith(suffix) && !it.startsWith(namespace) }
            .map { it.removePrefix("$userId.").removeSuffix(suffix) }
            .distinct()
        for (legacyOwner in legacyOwners) {
            if (supabaseClient.auth.currentUserOrNull()?.id != userId) return
            val requestId = requestPrefs.getString(legacyPrefix(userId, legacyOwner) + ".request_id", null) ?: continue
            try {
                val status = AppContainer.supabaseOrderRepository.getFarmerOrderRequestStatus(requestId)
                if (!status.found || status.committed) clearLegacyPendingFarmerRequest(userId, legacyOwner)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Leave legacy retry data intact until its server status is reachable.
            }
        }
    }

    fun hasPendingRequest(productId: String): Boolean =
        pendingOrderRequests.containsKey(productId) ||
            supabaseClient.auth.currentUserOrNull()?.id?.let { readPendingFarmerRequest(it, productId) } != null

    fun addToCart(product: Product, quantity: Double = 1.0) {
        message = null
        if (product.status != "published") { message = getApplication<Application>().getString(R.string.cart_product_unavailable); return }
        if (product.quantity <= 0.0) { message = getApplication<Application>().getString(R.string.cart_product_out_of_stock); return }
        if (quantity <= 0.0) { message = getApplication<Application>().getString(R.string.cart_quantity_positive); return }
        val existingItem = _items.find { it.product.id == product.id }
        val newQuantity = (existingItem?.quantity ?: 0.0) + quantity
        if (newQuantity > product.quantity) { message = getApplication<Application>().getString(R.string.cart_stock_exceeded); return }

        viewModelScope.launch {
            isSubmitting = true
            try {
                supabaseCartRepo.addItem(product.id, quantity)
                loadCart()
                message = getApplication<Application>().getString(R.string.cart_added_message)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                message = e.apiMessage("Could not add item to cart.")
            } finally {
                isSubmitting = false
            }
        }
    }

    fun removeFromCart(productId: String) {
        viewModelScope.launch {
            isSubmitting = true
            try {
                supabaseCartRepo.removeItem(productId)
                loadCart()
                message = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                message = e.apiMessage("Could not remove item from cart.")
            } finally {
                isSubmitting = false
            }
        }
    }

    fun updateQuantity(productId: String, newQuantity: Double) {
        message = null
        val index = _items.indexOfFirst { it.product.id == productId }
        if (index == -1) { message = getApplication<Application>().getString(R.string.cart_product_missing); return }
        if (newQuantity <= 0.0) { removeFromCart(productId); return }
        val item = _items[index]
        if (newQuantity > item.product.quantity) { message = getApplication<Application>().getString(R.string.cart_stock_exceeded); return }

        viewModelScope.launch {
            isSubmitting = true
            try {
                supabaseCartRepo.updateItemQuantity(productId, newQuantity)
                loadCart()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                message = e.apiMessage("Could not update quantity.")
            } finally {
                isSubmitting = false
            }
        }
    }

    fun submitFarmerOrderRequest(farmerId: String, productId: String, onConversationReady: (String) -> Unit) {
        if (isSubmitting) return
        val userId = supabaseClient.auth.currentUserOrNull()?.id ?: run {
            message = "Sign in as a buyer to send an order request."
            return
        }
        val request = pendingOrderRequests[productId] ?: readPendingFarmerRequest(userId, productId) ?: run {
            val item = _items.firstOrNull { it.product.id == productId && it.product.sellerId == farmerId }
            if (item == null) {
                message = "This product is no longer in your cart."
                return
            }
            PendingFarmerRequest(
                requestId = UUID.randomUUID().toString(),
                farmerId = farmerId,
                items = listOf(FarmerOrderRequestItem(item.product.id, item.quantity))
            ).also {
                if (!persistPendingFarmerRequest(userId, productId, it)) {
                    message = "Could not safely save this order request. Please try again."
                    return
                }
                pendingOrderRequests[productId] = it
            }
        }
        executeFarmerOrderRequest(userId, productId, request, onConversationReady)
    }

    fun retryFarmerOrderRequest(productId: String, onConversationReady: (String) -> Unit) {
        if (isSubmitting) return
        val userId = supabaseClient.auth.currentUserOrNull()?.id ?: return
        val request = pendingOrderRequests[productId] ?: readPendingFarmerRequest(userId, productId)
        if (request == null) {
            message = "No earlier request could be found. Please send it again."
            return
        }
        if (!request.conversationId.isNullOrBlank()) {
            executeOpenExistingConversation(userId, productId, request, onConversationReady)
            return
        }
        executeFarmerOrderRequest(userId, productId, request, onConversationReady)
    }

    private fun executeOpenExistingConversation(
        userId: String,
        productId: String,
        request: PendingFarmerRequest,
        onConversationReady: (String) -> Unit
    ) {
        if (isSubmitting) return
        isSubmitting = true
        viewModelScope.launch {
            try {
                if (supabaseClient.auth.currentUserOrNull()?.id != userId) return@launch
                onConversationReady(request.conversationId.orEmpty())
                clearPendingFarmerRequest(userId, productId)
                pendingOrderRequests.remove(productId)
                message = "Order request already sent. Continue the discussion with the farmer in chat."
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                message = "Your request is already sent. Open Messages to continue with the farmer."
            } finally {
                isSubmitting = false
            }
        }
    }

    private fun executeFarmerOrderRequest(
        userId: String,
        productId: String,
        request: PendingFarmerRequest,
        onConversationReady: (String) -> Unit
    ) {
        if (isSubmitting) return
        isSubmitting = true
        viewModelScope.launch {
            message = null
            try {
                val result = try {
                    supabaseOrderRepo.createFarmerOrderRequest(request.items, request.requestId)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    val recoveredStatus = try {
                        supabaseOrderRepo.getFarmerOrderRequestStatus(request.requestId)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        null
                    }
                    if (recoveredStatus?.committed == true &&
                        !recoveredStatus.orderId.isNullOrBlank() &&
                        !recoveredStatus.farmerId.isNullOrBlank() &&
                        !recoveredStatus.conversationId.isNullOrBlank()
                    ) {
                        com.example.agrimarket.data.remote.supabase.FarmerOrderRequestDto(
                            orderId = recoveredStatus.orderId,
                            farmerId = recoveredStatus.farmerId,
                            conversationId = recoveredStatus.conversationId
                        )
                    } else {
                        throw failure
                    }
                }
                if (supabaseClient.auth.currentUserOrNull()?.id == userId) {
                    val savedRequest = request.copy(
                        orderId = result.orderId,
                        farmerId = result.farmerId,
                        conversationId = result.conversationId
                    )
                    persistPendingFarmerRequest(userId, productId, savedRequest)
                    pendingOrderRequests[productId] = savedRequest
                    onConversationReady(result.conversationId)
                    clearPendingFarmerRequest(userId, productId)
                    pendingOrderRequests.remove(productId)
                    _items.removeAll { item -> request.items.any { it.productId == item.product.id } }
                    message = "Order request sent. Continue the payment and delivery discussion in chat."
                    loadCart()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                val requestIsCommitted = pendingOrderRequests[productId]?.conversationId?.isNotBlank() == true
                message = if (requestIsCommitted) {
                    "Your request was sent, but chat did not open. Tap Send Request and Message to open it."
                } else {
                    e.apiMessage("Could not send the order request. Check your connection and try again.")
                }
            } finally {
                isSubmitting = false
            }
        }
    }

    private fun persistPendingFarmerRequest(userId: String, productId: String, request: PendingFarmerRequest): Boolean {
        val encodedItems = JSONArray().apply {
            request.items.forEach { item ->
                put(JSONObject().put("product_id", item.productId).put("quantity", item.quantity))
            }
        }.toString()
        val prefix = requestPrefix(userId, productId)
        return requestPrefs.edit()
            .putString("$prefix.request_id", request.requestId)
            .putString("$prefix.items", encodedItems)
            .putString("$prefix.farmer_id", request.farmerId)
            .putString("$prefix.order_id", request.orderId)
            .putString("$prefix.conversation_id", request.conversationId)
            .commit()
    }

    private fun readPendingFarmerRequest(userId: String, productId: String): PendingFarmerRequest? = try {
        val prefix = requestPrefix(userId, productId)
        val requestId = requestPrefs.getString("$prefix.request_id", null) ?: return null
        val farmerId = requestPrefs.getString("$prefix.farmer_id", null) ?: return null
        val rawItems = requestPrefs.getString("$prefix.items", null) ?: return null
        val jsonItems = JSONArray(rawItems)
        val requestItems = (0 until jsonItems.length()).map { index ->
            val item = jsonItems.getJSONObject(index)
            FarmerOrderRequestItem(item.getString("product_id"), item.getDouble("quantity"))
        }
        if (requestItems.size != 1 || requestItems.single().productId != productId) null
        else PendingFarmerRequest(
            requestId = requestId,
            farmerId = farmerId,
            items = requestItems,
            orderId = requestPrefs.getString("$prefix.order_id", null),
            conversationId = requestPrefs.getString("$prefix.conversation_id", null)
        )
    } catch (_: Exception) {
        null
    }

    private fun requestPrefix(userId: String, productId: String) = "$userId.product.$productId"

    private fun legacyPrefix(userId: String, legacyOwner: String) = "$userId.$legacyOwner"

    private fun clearPendingFarmerRequest(userId: String, productId: String) {
        val prefix = requestPrefix(userId, productId)
        requestPrefs.edit()
            .remove("$prefix.request_id")
            .remove("$prefix.items")
            .remove("$prefix.farmer_id")
            .remove("$prefix.order_id")
            .remove("$prefix.conversation_id")
            .apply()
    }

    private fun clearLegacyPendingFarmerRequest(userId: String, legacyOwner: String) {
        val prefix = legacyPrefix(userId, legacyOwner)
        requestPrefs.edit().remove("$prefix.request_id").remove("$prefix.items").apply()
    }

    fun clearCart() {
        viewModelScope.launch {
            try {
                supabaseCartRepo.clearCart()
                _items.clear()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) { }
        }
    }

    fun clearMessage() { message = null }

    data class PendingFarmerRequest(
        val requestId: String,
        val farmerId: String,
        val items: List<FarmerOrderRequestItem>,
        val orderId: String? = null,
        val conversationId: String? = null
    )
}
