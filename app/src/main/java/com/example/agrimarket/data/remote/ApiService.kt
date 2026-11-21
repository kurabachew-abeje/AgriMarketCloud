package com.example.agrimarket.data.remote

import com.example.agrimarket.data.Product
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiEnvelope<AuthPayload>

    @POST("api/auth/login")
    suspend fun login(@Body request: AuthRequest): ApiEnvelope<AuthPayload>

    @POST("api/auth/logout")
    suspend fun logout(): ApiEnvelope<Boolean>

    @GET("api/profile")
    suspend fun profile(): ApiEnvelope<SessionUser>

    @PATCH("api/profile")
    suspend fun updateProfile(@Body request: DisplayNameRequest): ApiEnvelope<SessionUser>

    @GET("api/products")
    suspend fun products(
        @Query("search") search: String? = null,
        @Query("category") category: String? = null,
        @Query("mine") mine: Boolean = false
    ): ApiEnvelope<List<Product>>

    @GET("api/products/{id}")
    suspend fun product(@Path("id") id: String): ApiEnvelope<Product>

    @POST("api/products")
    suspend fun createProduct(@Body request: ProductRequest): ApiEnvelope<Product>

    @Multipart
    @POST("api/products")
    suspend fun createProductWithImage(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part image: MultipartBody.Part
    ): ApiEnvelope<Product>

    @PUT("api/products/{id}")
    suspend fun updateProduct(@Path("id") id: String, @Body request: ProductRequest): ApiEnvelope<Product>

    @Multipart
    @POST("api/products/{id}")
    suspend fun updateProductWithImage(
        @Path("id") id: String,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part image: MultipartBody.Part
    ): ApiEnvelope<Product>

    @DELETE("api/products/{id}")
    suspend fun deleteProduct(@Path("id") id: String): ApiEnvelope<Boolean>

    @GET("api/categories")
    suspend fun categories(): ApiEnvelope<List<Category>>

    @POST("api/categories")
    suspend fun createCategory(@Body request: CategoryRequest): ApiEnvelope<Category>

    @PUT("api/categories/{id}")
    suspend fun updateCategory(@Path("id") id: String, @Body request: CategoryRequest): ApiEnvelope<Category>

    @DELETE("api/categories/{id}")
    suspend fun deleteCategory(@Path("id") id: String): ApiEnvelope<Boolean>

    @GET("api/orders")
    suspend fun orders(): ApiEnvelope<List<MarketplaceOrder>>

    @POST("api/payments/checkout")
    suspend fun createCheckout(@Body request: PaymentCheckoutRequest): ApiEnvelope<PaymentPayload>

    @POST("api/payments/{id}/verify")
    suspend fun verifyPayment(@Path("id") id: String): ApiEnvelope<PaymentPayload>

    @POST("api/orders/{id}/refund/verify")
    suspend fun verifyRefund(@Path("id") orderId: String): ApiEnvelope<MarketplaceOrder>

    @POST("api/notifications/token")
    suspend fun registerNotificationToken(@Body request: PushTokenRequest): ApiEnvelope<Boolean>

    @POST("api/notifications/token/remove")
    suspend fun removeNotificationToken(@Body request: PushTokenRequest): ApiEnvelope<Boolean>

    @GET("api/notifications")
    suspend fun notifications(): ApiEnvelope<List<AppNotification>>

    @PATCH("api/notifications/{id}")
    suspend fun markNotificationRead(@Path("id") id: String): ApiEnvelope<Boolean>

    @GET("api/conversations")
    suspend fun conversations(): ApiEnvelope<List<ChatConversation>>

    @POST("api/conversations")
    suspend fun createConversation(@Body request: CreateConversationRequest): ApiEnvelope<ChatConversation>

    @GET("api/conversations/{id}/messages")
    suspend fun messages(
        @Path("id") id: String,
        @Query("after_id") afterId: String = "0"
    ): ApiEnvelope<ChatMessagePage>

    @POST("api/conversations/{id}/messages")
    suspend fun sendMessage(@Path("id") id: String, @Body request: SendMessageRequest): ApiEnvelope<ChatMessage>

    @PATCH("api/orders/{id}")
    suspend fun updateOrder(@Path("id") id: String, @Body request: OrderStatusRequest): ApiEnvelope<MarketplaceOrder>

    @GET("api/advisory")
    suspend fun advisories(
        @Query("search") search: String? = null,
        @Query("category") category: String? = null
    ): ApiEnvelope<List<AdvisoryArticle>>

    @POST("api/advisory")
    suspend fun createAdvisory(@Body request: AdvisoryRequest): ApiEnvelope<AdvisoryArticle>

    @PUT("api/advisory/{id}")
    suspend fun updateAdvisory(@Path("id") id: String, @Body request: AdvisoryRequest): ApiEnvelope<AdvisoryArticle>

    @DELETE("api/advisory/{id}")
    suspend fun deleteAdvisory(@Path("id") id: String): ApiEnvelope<Boolean>

    @GET("api/dashboard")
    suspend fun dashboard(): ApiEnvelope<DashboardSummary>

    @GET("api/users")
    suspend fun users(): ApiEnvelope<List<UserAccount>>

    @POST("api/users")
    suspend fun createUser(@Body request: CreateUserRequest): ApiEnvelope<UserAccount>

    @PATCH("api/users/{id}")
    suspend fun updateUser(@Path("id") id: String, @Body request: UserUpdateRequest): ApiEnvelope<UserAccount>
}
