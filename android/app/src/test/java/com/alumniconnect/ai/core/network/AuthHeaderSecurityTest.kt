package com.alumniconnect.ai.core.network

import com.alumniconnect.ai.data.remote.SupabaseHttpClientFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import io.ktor.client.request.header
import com.alumniconnect.ai.core.network.ApiHeaders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthHeaderSecurityTest {

    @Test
    fun publicAuthenticationAndRegistrationRequestsNeverInheritTheStoredBearerToken() = runTest {
        val seen = mutableListOf<Triple<String, String?, String?>>()
        val engine = MockEngine { request ->
            seen += Triple(
                request.url.encodedPath,
                request.headers[HttpHeaders.Authorization],
                request.headers[ApiHeaders.API_KEY]
            )
            respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val client = SupabaseHttpClientFactory.create(
            config = SupabaseConfig("https://demo.supabase.co", "public-anon-key"),
            accessTokenProvider = AccessTokenProvider { "must-not-leak" },
            engine = engine
        )

        client.post("auth/v1/token?grant_type=password")
        client.post("auth/v1/token?grant_type=refresh_token")
        client.post("functions/v1/register")

        assertEquals(3, seen.size)
        seen.forEach { (_, authorization, apiKey) ->
            assertNull(authorization)
            assertEquals("public-anon-key", apiKey)
        }
    }

    @Test
    fun protectedRequestsStillReceiveTheCurrentBearerToken() = runTest {
        var authorization: String? = null
        var apiKey: String? = null
        val engine = MockEngine { request ->
            authorization = request.headers[HttpHeaders.Authorization]
            apiKey = request.headers[ApiHeaders.API_KEY]
            respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val client = SupabaseHttpClientFactory.create(
            config = SupabaseConfig("https://demo.supabase.co", "public-anon-key"),
            accessTokenProvider = AccessTokenProvider { "current-user-token" },
            engine = engine
        )

        client.get("rest/v1/rpc/list_my_identities")

        assertEquals("Bearer current-user-token", authorization)
        assertEquals("public-anon-key", apiKey)
    }

    @Test
    fun explicitConfirmedUserAuthorizationIsNotReplacedByTheStoredToken() = runTest {
        var authorization: String? = null
        val engine = MockEngine { request ->
            authorization = request.headers[HttpHeaders.Authorization]
            respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val client = SupabaseHttpClientFactory.create(
            config = SupabaseConfig("https://demo.supabase.co", "public-anon-key"),
            accessTokenProvider = AccessTokenProvider { "stale-session-token" },
            engine = engine
        )

        client.get("functions/v1/finalize-registration") {
            header(HttpHeaders.Authorization, "Bearer confirmed-callback-token")
        }

        assertEquals("Bearer confirmed-callback-token", authorization)
    }
}
