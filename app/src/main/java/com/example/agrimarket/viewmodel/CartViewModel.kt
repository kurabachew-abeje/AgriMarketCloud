package com.example.agrimarket.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.agrimarket.R
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.data.CartItem
import com.example.agrimarket.data.Product
import com.example.agrimarket.data.remote.apiMessage
import com.example.agrimarket.data.remote.supabase.supabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

class CartViewModel(application: Application) : AndroidViewModel(application) {
    private val _items = mutableStateListOf<CartItem>()
    private val supabaseCartRepo = AppContainer.supabaseCartRepository
    private val supabaseOrderRepo = AppContainer.supabaseOrderRepository
    val items: List<CartItem> get() = _items.toList()

    var message by mutableStateOf<String?>(null)
        private set
    var isSubmitting by mutableStateOf(false)
        private set
    var isLoadingCart by mutableStateOf(false)
        private set
    var checkoutUrl by mutableStateOf<String?>(null)
        private set
    var paymentId by mutableStateOf<String?>(null)
        private set
    var paymentStatus by mutableStateOf<String?>(null)
        private set
    var paymentAmountMinor by mutableStateOf(0L)
        private set
    private var checkoutRequestId: String? = null

    val totalETB: Double get() = _items.sumOf { it.product.priceETB * it.quantity }

    init {
        // Observe Supabase Auth session changes to clear or load cart for active user
        viewModelScope.launch {
            supabaseClient.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        loadCart()
                    }
                    is SessionStatus.NotAuthenticated -> {
                        _items.clear()
                        message = null
                        checkoutUrl = null
                        paymentId = null
                        paymentStatus = null
                        paymentAmountMinor = 0L
                        checkoutRequestId = null
                    }
                    else -> {}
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
                var paymentLookupFailed = false
                val openPayment = try {
                    supabaseOrderRepo.getOpenCheckoutPayment()
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (e: Exception) {
                    paymentLookupFailed = true
                    message = e.apiMessage("Could not restore your secure checkout. Try again when connected.")
                    null
                }
                val loadedItems = supabaseCartRepo.getCartItems()
                // Stale response check: verify active user hasn't changed during in-flight network call
                val currentUserId = supabaseClient.auth.currentUserOrNull()?.id
                if (currentUserId == activeUserId) {
                    if (!paymentLookupFailed) {
                        if (openPayment == null) {
                            clearPaymentState()
                        } else {
                            paymentId = openPayment.id
                            checkoutRequestId = openPayment.requestId
                            paymentStatus = openPayment.status
                            paymentAmountMinor = openPayment.amountMinor
                            checkoutUrl = openPayment.checkoutUrl
                        }
                    }
                    _items.clear()
                    _items.addAll(loadedItems)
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

    fun addToCart(product: Product, quantity: Double = 1.0) {
        message = null
        if (paymentId != null || checkoutRequestId != null) { message = "Finish or verify your current checkout before changing the cart."; return }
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
        if (paymentId != null || checkoutRequestId != null) { message = "Finish or verify your current checkout before changing the cart."; return }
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
        if (paymentId != null || checkoutRequestId != null) { message = "Finish or verify your current checkout before changing the cart."; return }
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

    fun clearCart() {
        viewModelScope.launch {
            try {
                supabaseCartRepo.clearCart()
                _items.clear()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {}
        }
    }

    fun startCheckout(openCheckout: (String) -> Unit = {}) {
        if (paymentId != null) {
            resumeCheckout(openCheckout)
            return
        }
        if (_items.isEmpty() || isSubmitting) return
        if (checkoutRequestId == null) checkoutRequestId = UUID.randomUUID().toString()
        val requestId = checkoutRequestId ?: return
        val checkoutItems = _items.toList()
        viewModelScope.launch {
            isSubmitting = true
            message = null
            try {
                val payment = supabaseOrderRepo.startCheckoutPayment(checkoutItems, requestId)
                applyPaymentResult(payment.paymentId, payment.requestId, payment.status, payment.checkoutUrl, payment.amountMinor)
                when (payment.status) {
                    "success" -> message = "Payment verified. Your order is now with the farmer."
                    "pending" -> {
                        message = "Your order is reserved. Complete payment with Chapa, then verify it here."
                        payment.checkoutUrl?.let(openCheckout)
                    }
                    else -> message = "Your secure checkout is being prepared. Resume it here in a moment."
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                message = exception.apiMessage(getApplication<Application>().getString(R.string.cart_order_error))
                refreshOpenCheckoutAfterFailure()
            } finally {
                isSubmitting = false
            }
        }
    }

    fun cancelCheckout() {
        val currentPaymentId = paymentId ?: return
        if (isSubmitting) return
        viewModelScope.launch {
            isSubmitting = true
            message = null
            try {
                val payment = supabaseOrderRepo.cancelPayment(currentPaymentId)
                applyPaymentResult(payment.paymentId, payment.requestId, payment.status, payment.checkoutUrl, payment.amountMinor)
                when (payment.status) {
                    "success" -> message = "Payment completed before cancellation. Your order is now with the farmer."
                    "cancelled", "failed", "incomplete" -> {
                        message = "Checkout ended. Your reserved items have been returned to your cart."
                        loadCart()
                    }
                    else -> message = "Chapa has not confirmed the checkout ended yet. Your items remain reserved."
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                message = exception.apiMessage("Could not confirm cancellation. Your items remain reserved; verify the checkout before trying again.")
            } finally {
                isSubmitting = false
            }
        }
    }

    private fun resumeCheckout(openCheckout: (String) -> Unit) {
        val currentPaymentId = paymentId ?: return
        if (isSubmitting) return
        viewModelScope.launch {
            isSubmitting = true
            message = null
            try {
                val payment = supabaseOrderRepo.resumeCheckout(currentPaymentId)
                applyPaymentResult(payment.paymentId, payment.requestId, payment.status, payment.checkoutUrl, payment.amountMinor)
                when (payment.status) {
                    "success" -> message = "Payment verified. Your order is now with the farmer."
                    "pending" -> payment.checkoutUrl?.let(openCheckout)
                    else -> message = "Checkout status: ${payment.status}. Verify the payment or cancel it before restarting."
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                message = exception.apiMessage("Could not resume secure checkout. Try again when connected.")
            } finally {
                isSubmitting = false
            }
        }
    }

    fun verifyPayment() {
        val currentPaymentId = paymentId ?: return
        if (isSubmitting) return
        viewModelScope.launch {
            isSubmitting = true
            message = null
            try {
                val payment = supabaseOrderRepo.verifyPayment(currentPaymentId)
                applyPaymentResult(payment.paymentId, payment.requestId, payment.status, payment.checkoutUrl, payment.amountMinor)
                if (payment.status == "success") {
                    _items.clear()
                    message = "Payment verified. Your order is now with the farmer."
                } else if (payment.status in setOf("failed", "cancelled", "incomplete")) {
                    message = "That checkout ended. Your cart is ready for a new secure payment attempt."
                    loadCart()
                } else {
                    message = "Payment status: ${payment.status}. If you just paid, check again in a moment."
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                message = exception.apiMessage("Could not verify payment. Try again when connected.")
            } finally {
                isSubmitting = false
            }
        }
    }

    private fun applyPaymentResult(
        id: String,
        requestId: String,
        status: String,
        url: String?,
        amountMinor: Long
    ) {
        if (status == "success") {
            paymentId = null
            checkoutUrl = null
            paymentStatus = "success"
            checkoutRequestId = null
            _items.clear()
            return
        }
        if (status in setOf("failed", "cancelled", "incomplete")) {
            clearPaymentState()
            return
        }
        paymentId = id.takeIf(String::isNotBlank)
        checkoutRequestId = requestId.takeIf(String::isNotBlank) ?: checkoutRequestId
        paymentStatus = status
        paymentAmountMinor = amountMinor
        checkoutUrl = url
        _items.clear()
    }

    private fun clearPaymentState() {
        paymentId = null
        checkoutUrl = null
        paymentStatus = null
        paymentAmountMinor = 0L
        checkoutRequestId = null
    }

    private suspend fun refreshOpenCheckoutAfterFailure() {
        try {
            val openPayment = supabaseOrderRepo.getOpenCheckoutPayment()
            if (openPayment != null) {
                paymentId = openPayment.id
                checkoutRequestId = openPayment.requestId
                paymentStatus = openPayment.status
                paymentAmountMinor = openPayment.amountMinor
                checkoutUrl = openPayment.checkoutUrl
                _items.clear()
            } else {
                clearPaymentState()
                val activeUserId = supabaseClient.auth.currentUserOrNull()?.id
                val loadedItems = supabaseCartRepo.getCartItems()
                if (supabaseClient.auth.currentUserOrNull()?.id == activeUserId) {
                    _items.clear()
                    _items.addAll(loadedItems)
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Keep the idempotency key so a retry cannot create duplicate orders.
        }
    }

    fun clearMessage() { message = null }
}
