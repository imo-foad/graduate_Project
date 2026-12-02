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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthHeaderSecurityTest {

    @Test
    fun publicAuthenticationAndRegistrationRequestsNeverInheritTheStoredBearerToken() = runTest {
        val seen = mutableListOf<Pair<String, String?>>()
        val engine = MockEngine { request ->
            seen += request.url.encodedPath to request.headers[HttpHeaders.Authorization]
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
        seen.forEach { (_, authorization) -> assertNull(authorization) }
    }

    @Test
    fun protectedRequestsStillReceiveTheCurrentBearerToken() = runTest {
        var authorization: String? = null
        val engine = MockEngine { request ->
            authorization = request.headers[HttpHeaders.Authorization]
            respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val client = SupabaseHttpClientFactory.create(
            config = SupabaseConfig("https://demo.supabase.co", "public-anon-key"),
            accessTokenProvider = AccessTokenProvider { "current-user-token" },
            engine = engine
        )

        client.get("rest/v1/rpc/list_my_identities")

        assertEquals("Bearer current-user-token", authorization)
    }
}
