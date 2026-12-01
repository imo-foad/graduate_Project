package com.alumniconnect.ai.core.network

import com.alumniconnect.ai.BuildConfig

data class SupabaseConfig(
    val projectUrl: String,
    val anonKey: String
) {
    val normalizedProjectUrl: String
        get() = projectUrl.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = normalizedProjectUrl.isNotEmpty() && anonKey.isNotBlank()

    companion object {
        fun fromBuildConfig(): SupabaseConfig = SupabaseConfig(
            projectUrl = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY
        )
    }
}
