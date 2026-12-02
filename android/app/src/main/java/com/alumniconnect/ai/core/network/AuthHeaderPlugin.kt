package com.alumniconnect.ai.core.network

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders

/** أسماء الهيدرات المتفق عليها مع عقد الباك إند. */
object ApiHeaders {
    /** Supabase يطلب المفتاح العام مع كل طلب (Auth/REST/Functions). */
    const val API_KEY = "apikey"
}

class AuthHeaderConfig {
    /** المفتاح العام (anon) من إعدادات البناء، مش سر. */
    var anonKey: String = ""

    /** مصدر التوكن؛ لو `null` يبقى الطلبات هتفضل غير محمية. */
    var accessTokenProvider: AccessTokenProvider? = null

    /** لو الطلب فيه Authorization جاهز، مش بنضيف واحد تاني. */
    var overrideAuthorizationHeader: Boolean = false
}

/**
 * إضافة هيدرات المصادقة لكل طلب.
 *
 * ليه plugin وليس interceptor مخصص؟ لأن ده الـ API المدعوم في Ktor 3، وبيتنفّذ
 * قبل ما الطلب يخرج، فمفيش حاجة لكل repository إنها تكرر نفس الهيدرات.
 *
 * مهم: الهيدرات هنا بتتضاف على الطلب فقط، ومفيش أي تسجيل (logging) للتوكن.
 */
val AuthHeaderPlugin = createClientPlugin("AuthHeaderPlugin", ::AuthHeaderConfig) {
    val anonKey = pluginConfig.anonKey
    val tokenProvider = pluginConfig.accessTokenProvider
    val overrideAuthorization = pluginConfig.overrideAuthorizationHeader

    onRequest { request, _ ->
        if (anonKey.isNotBlank() && request.headers[ApiHeaders.API_KEY] == null) {
            request.headers.append(ApiHeaders.API_KEY, anonKey)
        }

        val provider = tokenProvider ?: return@onRequest
        if (!overrideAuthorization && request.headers[HttpHeaders.Authorization] != null) return@onRequest

        val token = provider.accessToken()?.takeIf { it.isNotBlank() } ?: return@onRequest
        request.headers.append(HttpHeaders.Authorization, "Bearer $token")
    }
}
