package com.alumniconnect.ai.core.network

import com.alumniconnect.ai.data.remote.SupabaseHttpClientFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupabaseHttpClientTest {

    private val config = SupabaseConfig(
        projectUrl = "https://demo.supabase.co/",
        anonKey = "public-anon-key"
    )

    @Test
    fun relativePathsResolveAgainstTheConfiguredProjectUrl() = runTest {
        var requestedUrl: String? = null
        val engine = MockEngine { request ->
            requestedUrl = request.url.toString()
            respond("{}", HttpStatusCode.OK, jsonHeaders())
        }

        val client = SupabaseHttpClientFactory.create(config = config, engine = engine)
        client.get("rest/v1/profiles")

        assertEquals("https://demo.supabase.co/rest/v1/profiles", requestedUrl)
    }

    @Test
    fun everyRequestCarriesThePublicApiKey() = runTest {
        var apiKey: String? = null
        val engine = MockEngine { request ->
            apiKey = request.headers[ApiHeaders.API_KEY]
            respond("{}", HttpStatusCode.OK, jsonHeaders())
        }

        SupabaseHttpClientFactory.create(config = config, engine = engine).get("rest/v1/feed")

        assertEquals("public-anon-key", apiKey)
    }

    @Test
    fun bearerTokenIsAttachedWhenTheSessionProvidesOne() = runTest {
        var authorization: String? = null
        val engine = MockEngine { request ->
            authorization = request.headers[HttpHeaders.Authorization]
            respond("{}", HttpStatusCode.OK, jsonHeaders())
        }

        SupabaseHttpClientFactory.create(
            config = config,
            accessTokenProvider = AccessTokenProvider { "access-token" },
            engine = engine
        ).get("rest/v1/profiles")

        assertEquals("Bearer access-token", authorization)
    }

    @Test
    fun signedOutRequestsCarryNoAuthorizationHeader() = runTest {
        var authorization: String? = "not-set"
        val engine = MockEngine { request ->
            authorization = request.headers[HttpHeaders.Authorization]
            respond("{}", HttpStatusCode.OK, jsonHeaders())
        }

        SupabaseHttpClientFactory.create(
            config = config,
            accessTokenProvider = AccessTokenProvider { null },
            engine = engine
        ).get("rest/v1/feed")

        assertNull(authorization)
    }

    @Test
    fun explicitAuthorizationHeaderIsNotOverwritten() = runTest {
        var authorization: String? = null
        val engine = MockEngine { request ->
            authorization = request.headers[HttpHeaders.Authorization]
            respond("{}", HttpStatusCode.OK, jsonHeaders())
        }

        SupabaseHttpClientFactory.create(
            config = config,
            accessTokenProvider = AccessTokenProvider { "session-token" },
            engine = engine
        ).get("rest/v1/rpc/apply_for_job") {
            header(HttpHeaders.Authorization, "Bearer explicit-token")
        }

        assertEquals("Bearer explicit-token", authorization)
    }

    @Test
    fun tokenProviderIsReadForEachRequest() = runTest {
        val seen = mutableListOf<String?>()
        var currentToken: String? = "first-token"
        val engine = MockEngine { request ->
            seen.add(request.headers[HttpHeaders.Authorization])
            respond("{}", HttpStatusCode.OK, jsonHeaders())
        }

        val client = SupabaseHttpClientFactory.create(
            config = config,
            accessTokenProvider = AccessTokenProvider { currentToken },
            engine = engine
        )
        client.get("rest/v1/feed")
        currentToken = "second-token"
        client.get("rest/v1/feed")

        assertEquals(listOf("Bearer first-token", "Bearer second-token"), seen)
    }

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
}
