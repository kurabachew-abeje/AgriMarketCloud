package com.example.agrimarket.data

import android.content.Context
import com.example.agrimarket.data.local.SessionStore
import com.example.agrimarket.data.local.WeatherLocationStore
import com.example.agrimarket.data.repository.SupabaseAdvisoryRepository
import com.example.agrimarket.data.repository.SupabaseAuthRepository
import com.example.agrimarket.data.repository.SupabaseAdminRepository
import com.example.agrimarket.data.repository.SupabaseCartRepository
import com.example.agrimarket.data.repository.SupabaseCategoryRepository
import com.example.agrimarket.data.repository.SupabaseOrderRepository
import com.example.agrimarket.data.repository.SupabaseProductRepository
import com.example.agrimarket.data.repository.SupabaseCommunicationRepository
import com.example.agrimarket.data.repository.SupabaseSupportRepository
import com.example.agrimarket.data.repository.SupabaseFarmerPaymentRepository
import com.example.agrimarket.data.repository.SupabaseFarmerVerificationRepository
import com.example.agrimarket.data.repository.SupabaseApprovedFarmerRepository
import com.example.agrimarket.data.repository.SupabaseGeneralUsersRepository
import com.example.agrimarket.data.repository.SupabaseExpertConsultationRepository
import com.example.agrimarket.data.weather.WeatherApiFactory
import com.example.agrimarket.data.weather.WeatherRepository

object AppContainer {
    lateinit var sessionStore: SessionStore
        private set
    lateinit var supabaseAuthRepository: SupabaseAuthRepository
        private set
    lateinit var supabaseAdminRepository: SupabaseAdminRepository
        private set
    lateinit var supabaseCategoryRepository: SupabaseCategoryRepository
        private set
    lateinit var supabaseProductRepository: SupabaseProductRepository
        private set
    lateinit var supabaseAdvisoryRepository: SupabaseAdvisoryRepository
        private set
    lateinit var supabaseCartRepository: SupabaseCartRepository
        private set
    lateinit var supabaseOrderRepository: SupabaseOrderRepository
        private set
    lateinit var communicationRepository: SupabaseCommunicationRepository
        private set
    lateinit var supportRepository: SupabaseSupportRepository
        private set
    lateinit var farmerPaymentRepository: SupabaseFarmerPaymentRepository
        private set
    lateinit var farmerVerificationRepository: SupabaseFarmerVerificationRepository
        private set
    lateinit var approvedFarmerRepository: SupabaseApprovedFarmerRepository
        private set
    lateinit var generalUsersRepository: SupabaseGeneralUsersRepository
        private set
    lateinit var expertConsultationRepository: SupabaseExpertConsultationRepository
        private set
    lateinit var weatherRepository: WeatherRepository
        private set
    lateinit var weatherLocationStore: WeatherLocationStore
        private set

    @Synchronized
    fun initialize(context: Context) {
        if (::sessionStore.isInitialized) return
        sessionStore = SessionStore(context.applicationContext)
        supabaseAuthRepository = SupabaseAuthRepository(sessionStore)
        supabaseAdminRepository = SupabaseAdminRepository()
        supabaseCategoryRepository = SupabaseCategoryRepository()
        supabaseProductRepository = SupabaseProductRepository()
        supabaseAdvisoryRepository = SupabaseAdvisoryRepository()
        supabaseCartRepository = SupabaseCartRepository()
        supabaseOrderRepository = SupabaseOrderRepository()
        communicationRepository = SupabaseCommunicationRepository()
        supportRepository = SupabaseSupportRepository()
        farmerPaymentRepository = SupabaseFarmerPaymentRepository()
        farmerVerificationRepository = SupabaseFarmerVerificationRepository()
        approvedFarmerRepository = SupabaseApprovedFarmerRepository()
        generalUsersRepository = SupabaseGeneralUsersRepository()
        expertConsultationRepository = SupabaseExpertConsultationRepository()
        weatherLocationStore = WeatherLocationStore(context.applicationContext)
        weatherRepository = WeatherApiFactory.createRepository()
    }
}
