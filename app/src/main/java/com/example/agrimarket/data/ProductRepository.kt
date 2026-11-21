package com.example.agrimarket.data

import android.content.Context
import android.net.Uri
import com.example.agrimarket.data.remote.ApiService
import com.example.agrimarket.data.remote.ProductRequest
import com.example.agrimarket.data.remote.requireData
import com.example.agrimarket.data.remote.requireSuccess
import com.example.agrimarket.data.remote.toRequest
import okhttp3.RequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class ProductRepository(
    private val api: ApiService,
    private val context: Context
) {
    suspend fun getPublishedProducts(search: String = "", category: String? = null): List<Product> =
        api.products(search = search.trim().ifBlank { null }, category = category?.trim()?.ifBlank { null }).requireData()

    suspend fun getMyProducts(): List<Product> = api.products(mine = true).requireData()

    suspend fun saveProduct(product: Product, photoUri: Uri? = null): Product {
        val request = product.toRequest()
        if (photoUri == null) {
            return if (product.id.isBlank()) {
                api.createProduct(request).requireData()
            } else {
                api.updateProduct(product.id, request).requireData()
            }
        }

        val imagePart = prepareProductPhotoPart(context, photoUri)
        val fields = request.asMultipartFields(methodOverride = if (product.id.isBlank()) null else "PUT")
        return if (product.id.isBlank()) {
            api.createProductWithImage(fields, imagePart).requireData()
        } else {
            api.updateProductWithImage(product.id, fields, imagePart).requireData()
        }
    }

    suspend fun deleteProduct(id: String) = api.deleteProduct(id).requireSuccess()
}

private fun ProductRequest.asMultipartFields(methodOverride: String?): Map<String, RequestBody> {
    val textType = "text/plain; charset=utf-8".toMediaType()
    return buildMap {
        put("name", name.toRequestBody(textType))
        put("categoryId", categoryId.toRequestBody(textType))
        put("description", description.toRequestBody(textType))
        put("priceETB", priceETB.toString().toRequestBody(textType))
        put("quantity", quantity.toString().toRequestBody(textType))
        put("unit", unit.toRequestBody(textType))
        put("imageUrl", imageUrl.toRequestBody(textType))
        put("status", status.toRequestBody(textType))
        if (methodOverride != null) put("_method", methodOverride.toRequestBody(textType))
    }
}
