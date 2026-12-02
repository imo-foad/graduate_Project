package com.alumniconnect.ai.data.dto

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiErrorBodyTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun edgeFunctionErrorKeepsStableCode() {
        val body = parseApiErrorBody(
            """{"code":"SYNTHETIC_IDENTITY_NOT_FOUND","message":"unknown identity"}""",
            json
        )

        assertEquals("SYNTHETIC_IDENTITY_NOT_FOUND", body.stableCode())
    }

    @Test
    fun postgrestShapeKeepsCodeAndIgnoresDetails() {
        val body = parseApiErrorBody(
            """{"code":"42501","message":"permission denied","details":null,"hint":"RLS"}""",
            json
        )

        assertEquals("42501", body.stableCode())
    }

    @Test
    fun gotrueShapeFallsBackToErrorField() {
        val body = parseApiErrorBody("""{"error":"invalid_grant","error_description":"expired"}""", json)

        assertEquals("invalid_grant", body.stableCode())
    }

    @Test
    fun explicitGoTrueErrorCodeWinsOverNumericStatusCode() {
        val body = parseApiErrorBody(
            """{"code":400,"error_code":"refresh_token_not_found","msg":"Invalid Refresh Token"}""",
            json
        )

        assertEquals("refresh_token_not_found", body.stableCode())
    }

    @Test
    fun retryAfterSecondsIsReadFromTheBody() {
        val body = parseApiErrorBody(
            """{"code":"EMAIL_RESEND_COOLDOWN","retry_after_seconds":42}""",
            json
        )

        assertEquals(42L, body.retryAfterSecondsValue())
    }

    @Test
    fun blankOrNonJsonBodiesAreIgnoredInsteadOfCrashing() {
        assertNull(parseApiErrorBody(null, json))
        assertNull(parseApiErrorBody("   ", json))
        assertNull(parseApiErrorBody("<html>502</html>", json))
    }

    @Test
    fun bodyWithoutCodeReportsNoStableCode() {
        val body = parseApiErrorBody("""{"message":"something"}""", json)

        assertNull(body.stableCode())
    }
}
