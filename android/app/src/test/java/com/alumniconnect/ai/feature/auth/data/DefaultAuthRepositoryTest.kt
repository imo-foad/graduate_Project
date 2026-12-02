package com.alumniconnect.ai.feature.auth.data

import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.network.SupabaseConfig
import com.alumniconnect.ai.data.remote.SupabaseHttpClientFactory
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.domain.repository.SessionRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultAuthRepositoryTest {

    @Test
    fun concurrentRefreshesUseOneRequestAndPersistTheRotatedPair() = runTest {
        val oldTokens = AccountTokens(
            accessToken = "expired-access",
            refreshToken = "latest-refresh",
            expiresAtEpochSeconds = 900
        )
        val session = FakeSessionRepository(SessionState.RefreshRequired(oldTokens))
        var refreshCalls = 0
        var observedAuthorization: String? = null
        var observedContentType: String? = null
        var observedPath: String? = null
        val engine = MockEngine { request ->
            refreshCalls += 1
            observedAuthorization = request.headers[HttpHeaders.Authorization]
            val outgoingContentType = (request.body as? OutgoingContent)?.contentType?.toString()
            observedContentType = request.headers[HttpHeaders.ContentType] ?: outgoingContentType
            observedPath = request.url.encodedPath
            respond(
                """
                {
                  "access_token": "rotated-access",
                  "refresh_token": "rotated-refresh",
                  "token_type": "bearer",
                  "expires_in": 3600,
                  "expires_at": 5000
                }
                """.trimIndent(),
                HttpStatusCode.OK,
                jsonHeaders()
            )
        }
        val repository = repository(session, engine)

        val first = async { repository.currentAccessToken() }
        val second = async { repository.currentAccessToken() }

        val firstToken = first.await()
        val secondToken = second.await()
        if (firstToken != "rotated-access" || secondToken != "rotated-access") {
            val recovery = repository.restoreSession()
            throw AssertionError(
                "Concurrent token refresh returned no usable access token. " +
                    "firstPresent=${firstToken != null}, secondPresent=${secondToken != null}, " +
                    "refreshCalls=$refreshCalls, path=$observedPath, " +
                    "contentType=$observedContentType, authorizationPresent=${observedAuthorization != null}, " +
                    "savedPairPresent=${session.savedTokens != null}, " +
                    "sessionState=${session.state.value::class.simpleName}, recovery=$recovery"
            )
        }

        check(refreshCalls == 1) {
            "Expected exactly one refresh request; observed=$refreshCalls, path=$observedPath"
        }
        check(observedAuthorization == null) {
            "Refresh grant inherited an Authorization header unexpectedly"
        }
        check(observedContentType?.substringBefore(';') == ContentType.Application.Json.toString()) {
            "Refresh request Content-Type mismatch: observed=$observedContentType"
        }
        check(observedPath == "/auth/v1/token") {
            "Refresh endpoint path mismatch: observed=$observedPath"
        }
        check(session.savedTokens?.refreshToken == "rotated-refresh") {
            "Rotated refresh token was not persisted in the fake session repository"
        }
    }

    @Test
    fun revokedRefreshTokenClearsTheStoredSession() = runTest {
        val oldTokens = AccountTokens(
            accessToken = "expired-access",
            refreshToken = "revoked-refresh",
            expiresAtEpochSeconds = 900
        )
        val session = FakeSessionRepository(SessionState.RefreshRequired(oldTokens))
        var refreshCalls = 0
        val engine = MockEngine {
            refreshCalls += 1
            respond(
                """{"code":400,"error_code":"refresh_token_not_found","msg":"Invalid Refresh Token"}""",
                HttpStatusCode.BadRequest,
                jsonHeaders()
            )
        }
        val repository = repository(session, engine)

        assertNull(repository.currentAccessToken())
        assertEquals(1, refreshCalls)
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    @Test
    fun failedEmailFinalizationNeverPersistsCallbackTokens() = runTest {
        val session = FakeSessionRepository(SessionState.SignedOut)
        val engine = MockEngine {
            respond(
                """{"code":"EMAIL_NOT_VERIFIED"}""",
                HttpStatusCode.Conflict,
                jsonHeaders()
            )
        }
        val repository = repository(session, engine)
        val callbackTokens = AccountTokens(
            accessToken = "callback-access",
            refreshToken = "callback-refresh",
            expiresAtEpochSeconds = 5000
        )

        val result = repository.finalizeRegistration(callbackTokens)

        assertEquals(0, session.saveCount)
        assertEquals(false, result is AppResult.Success)
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    private fun repository(
        session: FakeSessionRepository,
        engine: MockEngine,
        accessTokenProvider: com.alumniconnect.ai.core.network.AccessTokenProvider? = null
    ): DefaultAuthRepository {
        val client = SupabaseHttpClientFactory.create(
            config = SupabaseConfig("https://demo.supabase.co", "public-anon-key"),
            accessTokenProvider = accessTokenProvider,
            engine = engine
        )
        return DefaultAuthRepository(
            apiClient = com.alumniconnect.ai.core.network.ApiClient(
                client,
                SupabaseHttpClientFactory.json
            ),
            sessionRepository = session,
            clock = AppClock { 1_000 }
        )
    }

    private fun jsonHeaders() = headersOf(
        HttpHeaders.ContentType,
        ContentType.Application.Json.toString()
    )

    private class FakeSessionRepository(initial: SessionState) : SessionRepository {
        private val mutableState = MutableStateFlow(initial)
        override val state: StateFlow<SessionState> = mutableState

        var savedTokens: AccountTokens? = null
            private set
        var saveCount: Int = 0
            private set

        override suspend fun restore() = Unit

        override suspend fun save(tokens: AccountTokens) {
            saveCount += 1
            savedTokens = tokens
            mutableState.value = SessionState.Authenticated(tokens)
        }

        override suspend fun clear() {
            mutableState.value = SessionState.SignedOut
        }

        override suspend fun currentAccessToken(): String? =
            (mutableState.value as? SessionState.Authenticated)?.tokens?.accessToken
    }
}
