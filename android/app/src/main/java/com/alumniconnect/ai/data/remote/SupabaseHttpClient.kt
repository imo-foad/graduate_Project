package com.alumniconnect.ai.data.remote

import com.alumniconnect.ai.core.network.AccessTokenProvider
import com.alumniconnect.ai.core.network.AuthHeaderPlugin
import com.alumniconnect.ai.core.network.SupabaseConfig
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * مصنع عميل HTTP الموحّد لكل عقود Supabase (Auth، REST/RPC، Edge Functions).
 *
 * قرارات مقصودة:
 * - `expectSuccess = false`: بنتعامل مع حالات HTTP بأنفسنا في [ApiClient] عشان
 *   كل خطأ يتحوّل لـ [com.alumniconnect.ai.core.common.error.AppError] واحد.
 * - مهلات صريحة: بدونها ممكن طلب يفشل يعلّق الواجهة لدقائق.
 * - مفيش Logging plugin نهائياً: أي تسجيل للهيدرات بيسرّب التوكن.
 * - `ignoreUnknownKeys`: الباك إند ممكن يضيف حقول جديدة بدون كسر العميل.
 */
object SupabaseHttpClientFactory {
    const val CONNECT_TIMEOUT_MILLIS: Long = 15_000
    const val REQUEST_TIMEOUT_MILLIS: Long = 30_000
    const val SOCKET_TIMEOUT_MILLIS: Long = 30_000

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    /**
     * ينشئ العميل. [engine] موجود للاختبارات (MockEngine) وليس للاستخدام الإنتاجي،
     * والإنتاج بيستخدم OkHttp دائماً.
     */
    fun create(
        config: SupabaseConfig = SupabaseConfig.fromBuildConfig(),
        accessTokenProvider: AccessTokenProvider? = null,
        engine: HttpClientEngine? = null
    ): HttpClient {
        val configure: HttpClientConfig<*>.() -> Unit = {
            configureSupabaseClient(config, accessTokenProvider)
        }
        return if (engine != null) HttpClient(engine, configure) else HttpClient(OkHttp, configure)
    }

    /** الإعداد المشترك، مكشوف عشان الاختبارات تتأكد من نفس السلوك المستخدم في الإنتاج. */
    fun HttpClientConfig<*>.configureSupabaseClient(
        config: SupabaseConfig,
        accessTokenProvider: AccessTokenProvider?
    ) {
        expectSuccess = false

        install(ContentNegotiation) {
            json(json)
        }

        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
            socketTimeoutMillis = SOCKET_TIMEOUT_MILLIS
        }

        install(AuthHeaderPlugin) {
            anonKey = config.anonKey
            this.accessTokenProvider = accessTokenProvider
        }

        // بدون عنوان أساس لا معنى لأي طلب؛ الإعداد الناقص بيتم الإبلاغ عنه في الطبقة الأعلى.
        if (config.isConfigured) {
            defaultRequest {
                url(config.normalizedProjectUrl + "/")
            }
        }
    }
}
