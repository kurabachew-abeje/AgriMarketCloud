package com.example.agrimarket.data.remote

data class ExpertConsultation(
    val id: String,
    val requesterId: String,
    val expertId: String?,
    val topic: String,
    val question: String,
    val answer: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String
)
