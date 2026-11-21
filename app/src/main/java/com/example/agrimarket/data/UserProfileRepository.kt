package com.example.agrimarket.data

import com.example.agrimarket.data.remote.ApiService
import com.example.agrimarket.data.remote.DisplayNameRequest
import com.example.agrimarket.data.remote.SessionUser
import com.example.agrimarket.data.remote.requireData

class UserProfileRepository(private val api: ApiService) {
    suspend fun getProfile(): SessionUser = api.profile().requireData()

    suspend fun updateDisplayName(displayName: String): SessionUser =
        api.updateProfile(DisplayNameRequest(displayName.trim())).requireData()
}
