package com.alumniconnect.ai.data.dto

import com.alumniconnect.ai.domain.model.TokenExpiry
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSessionResponseTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val receivedAt = 1_800_000_000L

    @Test
    fun parsesTheSupabaseTokenResponseContract() {
        val response = json.decodeFromString<AuthSessionResponse>(
            """
            {
              "access_token": "header.payload.signature",
              "token_type": "bearer",
              "expires_in": 3600,
              "expires_at": 1800003600,
              "refresh_token": "refresh-value",
              "user": { "id": "ignored-because-unknown-keys-are-ignored" }
            }
            """.trimIndent()
        )

        assertEquals("header.payload.signature", response.accessToken)
        assertEquals("bearer", response.tokenType)
        assertEquals(3600L, response.expiresInSeconds)
        assertEquals(1_800_003_600L, response.expiresAtEpochSeconds)
        assertEquals("refresh-value", response.refreshToken)
    }

    @Test
    fun absoluteExpiresAtIsUsedAsIs() {
        val tokens = AuthSessionResponse(
            accessToken = "access",
            expiresInSeconds = 60,
            expiresAtEpochSeconds = receivedAt + 3_600
        ).toAccountTokens(receivedAtEpochSeconds = receivedAt)!!

        assertEquals(receivedAt + 3_600, tokens.expiresAtEpochSeconds)
        assertEquals(TokenExpiry.Valid, tokens.expiryState(receivedAt))
    }

    @Test
    fun expiresInIsConvertedToAnAbsoluteDeadlineUsingReceiptTime() {
        val tokens = AuthSessionResponse(
            accessToken = "access",
            expiresInSeconds = 3_600,
            expiresAtEpochSeconds = null
        ).toAccountTokens(receivedAtEpochSeconds = receivedAt)!!

        assertEquals(receivedAt + 3_600, tokens.expiresAtEpochSeconds)
    }

    @Test
    fun missingExpiryDataBecomesUnknownStateNotAnInventedDeadline() {
        val tokens = AuthSessionResponse(accessToken = "access")
            .toAccountTokens(receivedAtEpochSeconds = receivedAt)!!

        assertNull(tokens.expiresAtEpochSeconds)
        assertEquals(TokenExpiry.Unknown, tokens.expiryState(receivedAt))
    }

    @Test
    fun blankAccessTokenDoesNotProduceTokens() {
        assertNull(
            AuthSessionResponse(accessToken = " ", refreshToken = "refresh")
                .toAccountTokens(receivedAtEpochSeconds = receivedAt)
        )
        assertNull(
            AuthSessionResponse(accessToken = "")
                .toAccountTokens(receivedAtEpochSeconds = receivedAt)
        )
    }

    @Test
    fun blankRefreshTokenIsNormalisedToNull() {
        val tokens = AuthSessionResponse(accessToken = "access", refreshToken = " ")
            .toAccountTokens(receivedAtEpochSeconds = receivedAt)!!

        assertTrue(tokens.refreshToken == null)
        assertTrue(!tokens.hasRefreshToken())
    }
}
