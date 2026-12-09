package com.example.agrimarket.data.remote.supabase

import com.example.agrimarket.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

/**
 * Centralized Application-Level Singleton Supabase Client.
 * Configured with SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY.
 * Instantiates Auth, PostgREST, Storage, and Realtime plugins.
 */
object SupabaseClientConfig {
    val url: String
        get() {
            val raw = BuildConfig.SUPABASE_URL
            check(raw.isNotBlank() && !raw.contains("your-supabase-project")) {
                "SUPABASE_URL is not configured in local.properties (key: supabase.url)"
            }
            return raw
        }

    val publishableKey: String
        get() {
            val raw = BuildConfig.SUPABASE_PUBLISHABLE_KEY
            check(raw.isNotBlank() && !raw.contains("your-supabase-publishable-key")) {
                "SUPABASE_PUBLISHABLE_KEY is not configured in local.properties (key: supabase.publishableKey)"
            }
            return raw
        }

    /** Safe diagnostic identity derived from the public project URL. */
    val projectReference: String
        get() = url.substringAfter("://", "").substringBefore('.').takeIf { it.isNotBlank() }
            ?: "unknown"

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
                BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank() &&
                !BuildConfig.SUPABASE_URL.contains("your-supabase-project")
}

/** Farmer email-confirmation links return through this app-owned PKCE callback. */
object SupabaseAuthRedirect {
    const val SCHEME = "com.example.agrimarketcloud"
    const val HOST = "auth-callback"
    const val URL = "$SCHEME://$HOST"
}

val supabaseClient: SupabaseClient by lazy {
    createSupabaseClient(
        supabaseUrl = SupabaseClientConfig.url,
        supabaseKey = SupabaseClientConfig.publishableKey
    ) {
        install(Auth) {
            scheme = SupabaseAuthRedirect.SCHEME
            host = SupabaseAuthRedirect.HOST
            flowType = FlowType.PKCE
            autoLoadFromStorage = true
            autoSaveToStorage = true
            alwaysAutoRefresh = true
        }
        install(Functions)
        install(Postgrest)
        install(Storage)
        install(Realtime)
    }
}
