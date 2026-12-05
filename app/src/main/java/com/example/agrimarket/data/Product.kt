package com.example.agrimarket.data

data class Product(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val priceETB: Double = 0.0,
    val quantity: Double = 0.0,
    val unit: String = "kg",
    val imageUrl: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val status: String = "draft",
    val categoryId: String = "",
    val createdAt: String = ""
)
