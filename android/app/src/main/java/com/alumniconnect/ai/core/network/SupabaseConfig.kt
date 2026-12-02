package com.alumniconnect.ai.core.network

import com.alumniconnect.ai.BuildConfig

/**
 * إعداد عميل Supabase العام.
 *
 * القيم دي مش أسرار: عنوان المشروع والمفتاح العام (anon) بيتبعتوا مع كل طلب.
 * ممنوع هنا أي مفتاح `service_role` أو كلمة مرور قاعدة بيانات أو مفتاح AI،
 * لأن كل ما في الـ APK قابل للاستخراج.
 */
data class SupabaseConfig(
    val projectUrl: String,
    val anonKey: String
) {
    val normalizedProjectUrl: String
        get() = projectUrl.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = normalizedProjectUrl.isNotEmpty() && anonKey.isNotBlank()

    /** جذر Auth (تسجيل الدخول والتجديد) حسب عقد الباك إند. */
    val authBasePath: String
        get() = "$normalizedProjectUrl/auth/v1"

    /** جذر PostgREST/RPC. */
    val restBasePath: String
        get() = "$normalizedProjectUrl/rest/v1"

    /** جذر Edge Functions. */
    val functionsBasePath: String
        get() = "$normalizedProjectUrl/functions/v1"

    companion object {
        fun fromBuildConfig(): SupabaseConfig = SupabaseConfig(
            projectUrl = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY
        )
    }
}
