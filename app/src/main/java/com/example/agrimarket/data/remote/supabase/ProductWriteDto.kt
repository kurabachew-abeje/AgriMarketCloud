package com.example.agrimarket.data.remote.supabase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Validated, decimal-safe domain input structure for product create/update operations.
 */
data class VerifiedProductInput(
    val name: String,
    val categoryId: String,
    val price: BigDecimal,
    val quantity: BigDecimal,
    val unit: String,
    val status: String
)

/**
 * Strict DTO for PostgreSQL public.products INSERT and UPDATE operations.
 * Uses BigDecimalSerializer to write exact NUMERIC(12,2) values to Supabase PostgREST.
 */
@Serializable
data class ProductWriteDto(
    val id: String? = null,
    @SerialName("seller_id") val sellerId: String,
    @SerialName("category_id") val categoryId: String,
    val name: String,
    val description: String = "",
    @Serializable(with = BigDecimalSerializer::class) val quantity: BigDecimal,
    val unit: String = "kg",
    @SerialName("price_etb") @Serializable(with = BigDecimalSerializer::class) val priceEtb: BigDecimal,
    @SerialName("image_url") val imageUrl: String = "",
    val status: String = "draft"
)

/**
 * Validates and converts user text input into a VerifiedProductInput instance.
 * Rejects negative numbers, invalid formats, scale > 2, and values exceeding NUMERIC(12,2).
 */
fun validateProductInput(
    name: String,
    categoryId: String,
    priceStr: String,
    quantityStr: String,
    unit: String,
    status: String
): VerifiedProductInput {
    val cleanName = name.trim()
    require(cleanName.isNotBlank() && cleanName.length <= 120) { "Product name must be between 1 and 120 characters." }
    require(categoryId.trim().isNotBlank()) { "Please select a product category." }

    val cleanPrice = priceStr.trim()
    val price = try {
        BigDecimal(cleanPrice)
    } catch (e: Exception) {
        throw IllegalArgumentException("Invalid price format. Please enter a valid number.")
    }
    require(price.scale() <= 2) { "Price cannot have more than 2 decimal places." }
    require(price >= BigDecimal.ZERO) { "Price cannot be negative." }
    require(price <= BigDecimal("9999999999.99")) { "Price exceeds maximum supported amount." }

    val cleanQuantity = quantityStr.trim()
    val quantity = try {
        BigDecimal(cleanQuantity)
    } catch (e: Exception) {
        throw IllegalArgumentException("Invalid quantity format. Please enter a valid number.")
    }
    require(quantity.scale() <= 2) { "Quantity cannot have more than 2 decimal places." }
    require(quantity >= BigDecimal.ZERO) { "Quantity cannot be negative." }
    require(quantity <= BigDecimal("9999999999.99")) { "Quantity exceeds maximum supported amount." }

    val cleanUnit = unit.trim()
    require(cleanUnit.isNotBlank() && cleanUnit.length <= 30) { "Unit must be between 1 and 30 characters." }

    val cleanStatus = status.trim().lowercase()
    require(cleanStatus in setOf("draft", "published", "unavailable")) { "Invalid product status." }

    return VerifiedProductInput(
        name = cleanName,
        categoryId = categoryId.trim(),
        price = price.setScale(2, RoundingMode.HALF_UP),
        quantity = quantity.setScale(2, RoundingMode.HALF_UP),
        unit = cleanUnit,
        status = cleanStatus
    )
}
