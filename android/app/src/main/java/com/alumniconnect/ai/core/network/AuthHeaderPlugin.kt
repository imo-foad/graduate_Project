package com.alumniconnect.ai.core.network

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders

object ApiHeaders {
    const val API_KEY = "apikey"
}

class AuthHeaderConfig {
    var anonKey: String = ""
    var accessTokenProvider: AccessTokenProvider? = null
    var overrideAuthorizationHeader: Boolean = false
}

/**
 * Public Auth and registration requests never inherit an old account JWT.
 * Explicit Authorization (finalization) is preserved; protected calls use the latest token.
 */
val AuthHeaderPlugin = createClientPlugin("AuthHeaderPlugin", ::AuthHeaderConfig) {
    val anonKey = pluginConfig.anonKey
    val tokenProvider = pluginConfig.accessTokenProvider
    val overrideAuthorization = pluginConfig.overrideAuthorizationHeader

    onRequest { request, _ ->
        if (anonKey.isNotBlank() && request.headers[ApiHeaders.API_KEY] == null) {
            request.headers.append(ApiHeaders.API_KEY, anonKey)
        }

        val path = request.url.build().encodedPath.trimStart('/')
        if (path == AUTH_TOKEN_PATH || path == REGISTRATION_PATH) return@onRequest
        if (!overrideAuthorization && request.headers[HttpHeaders.Authorization] != null) {
            return@onRequest
        }

        val token = tokenProvider?.accessToken()?.takeIf(String::isNotBlank) ?: return@onRequest
        request.headers.append(HttpHeaders.Authorization, "Bearer $token")
    }
}

private const val AUTH_TOKEN_PATH = "auth/v1/token"
private const val REGISTRATION_PATH = "functions/v1/register"
