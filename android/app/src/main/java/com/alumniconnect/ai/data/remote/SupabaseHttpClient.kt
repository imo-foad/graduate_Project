package com.alumniconnect.ai.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Shared HTTP client foundation for Supabase Auth, REST/RPC and Edge Function data sources.
 *
 * Authentication headers are intentionally not global. Authenticated repositories must attach
 * the current access token per request and must never log authorization headers or credentials.
 */
object SupabaseHttpClientFactory {
    fun create(): HttpClient = HttpClient(OkHttp) {
        expectSuccess = false

        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                }
            )
        }
    }
}
