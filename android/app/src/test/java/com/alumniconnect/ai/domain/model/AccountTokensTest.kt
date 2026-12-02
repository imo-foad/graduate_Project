package com.alumniconnect.ai.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTokensTest {

    private val now = 1_800_000_000L

    @Test
    fun tokenWellBeforeItsDeadlineIsValid() {
        val tokens = AccountTokens(accessToken = "access", expiresAtEpochSeconds = now + 600)

        assertEquals(TokenExpiry.Valid, tokens.expiryState(now))
        assertFalse(tokens.isExpired(now))
    }

    @Test
    fun tokenPastItsDeadlineIsExpired() {
        val tokens = AccountTokens(accessToken = "access", expiresAtEpochSeconds = now - 1)

        assertEquals(TokenExpiry.Expired, tokens.expiryState(now))
        assertTrue(tokens.isExpired(now))
    }

    @Test
    fun tokenWithinTheClockSkewIsTreatedAsExpired() {
        val tokens = AccountTokens(
            accessToken = "access",
            expiresAtEpochSeconds = now + AccountTokens.DEFAULT_CLOCK_SKEW_SECONDS - 1
        )

        assertEquals(TokenExpiry.Expired, tokens.expiryState(now))
        assertTrue(tokens.isExpired(now))
    }

    @Test
    fun tokenExactlyAtTheSkewBoundaryIsAlreadyExpired() {
        val atBoundary = AccountTokens(
            accessToken = "access",
            expiresAtEpochSeconds = now + AccountTokens.DEFAULT_CLOCK_SKEW_SECONDS
        )

        assertEquals(TokenExpiry.Expired, atBoundary.expiryState(now))
    }

    @Test
    fun tokenJustOutsideTheSkewWindowIsStillValid() {
        val outsideSkew = AccountTokens(
            accessToken = "access",
            expiresAtEpochSeconds = now + AccountTokens.DEFAULT_CLOCK_SKEW_SECONDS + 1
        )

        assertEquals(TokenExpiry.Valid, outsideSkew.expiryState(now))
    }

    @Test
    fun missingExpiryIsExplicitlyUnknownNotValid() {
        val tokens = AccountTokens(accessToken = "access")

        assertEquals(TokenExpiry.Unknown, tokens.expiryState(now))
        assertTrue(tokens.isExpired(now))
    }

    @Test
    fun malformedExpiryIsExplicitlyUnknown() {
        val tokens = AccountTokens(accessToken = "access", expiresAtEpochSeconds = 0)

        assertEquals(TokenExpiry.Unknown, tokens.expiryState(now))
        assertTrue(tokens.isExpired(now))
    }

    @Test
    fun todayIsRequiredForRefreshDecision() {
        val usable = AccountTokens(accessToken = "access", refreshToken = "refresh")
        val unusable = AccountTokens(accessToken = "access", refreshToken = " ")

        assertTrue(usable.hasRefreshToken())
        assertFalse(unusable.hasRefreshToken())
    }

    @Test
    fun absoluteExpiryPrefersTheAbsoluteTimestamp() {
        val expiry = AccountTokens.absoluteExpiry(
            expiresAtEpochSeconds = now + 3_600,
            expiresInSeconds = 900,
            receivedAtEpochSeconds = now
        )

        assertEquals(now + 3_600, expiry)
    }

    @Test
    fun absoluteExpiryConvertsExpiresInAtReceiptTime() {
        val expiry = AccountTokens.absoluteExpiry(
            expiresAtEpochSeconds = null,
            expiresInSeconds = 900,
            receivedAtEpochSeconds = now
        )

        assertEquals(now + 900, expiry)
    }

    @Test
    fun invalidOrMissingExpiryInformationStaysNull() {
        assertNull(AccountTokens.absoluteExpiry(null, null, now))
        assertNull(AccountTokens.absoluteExpiry(0, 0, now))
        assertNull(AccountTokens.absoluteExpiry(-5, -900, now))
    }

    @Test
    fun blankAccessTokenIsNotUsable() {
        assertFalse(AccountTokens(accessToken = "  ").isUsable())
        assertTrue(AccountTokens(accessToken = "access").isUsable())
    }
}
