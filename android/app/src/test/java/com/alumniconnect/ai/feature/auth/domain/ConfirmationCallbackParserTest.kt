package com.alumniconnect.ai.feature.auth.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfirmationCallbackParserTest {

    private val parser = ConfirmationCallbackParser()

    @Test
    fun parsesTheSupabaseTokenReturnFragment() {
        val result = parser.parse(
            "alumni-connect://callback#access_token=access%2Btoken&refresh_token=refresh-token&expires_in=3600&expires_at=4600&token_type=bearer&type=signup"
        )

        assertEquals(
            ConfirmationCallbackResult.TokenSession(
                accessToken = "access+token",
                refreshToken = "refresh-token",
                expiresAtEpochSeconds = 4600,
                expiresInSeconds = 3600,
                tokenType = "bearer",
                confirmationType = "signup"
            ),
            result
        )
    }

    @Test
    fun recognizesPkceAuthorizationCodeWithoutPretendingItWasFinalized() {
        assertEquals(
            ConfirmationCallbackResult.PkceAuthorizationCode("one-time-code"),
            parser.parse("alumni-connect://callback?code=one-time-code")
        )
    }

    @Test
    fun rejectsMissingOrMalformedCallbackData() {
        assertEquals(ConfirmationCallbackResult.Invalid, parser.parse(null))
        assertEquals(ConfirmationCallbackResult.Invalid, parser.parse("not a URI"))
        assertEquals(
            ConfirmationCallbackResult.Invalid,
            parser.parse("alumni-connect://callback#access_token=%E0%A4%A&refresh_token=x")
        )
    }

    @Test
    fun rejectsAnAccessTokenWithoutItsRefreshToken() {
        assertEquals(
            ConfirmationCallbackResult.Invalid,
            parser.parse("alumni-connect://callback#access_token=access&type=signup")
        )
    }
}
