package com.alumniconnect.ai.core.common.error

import com.alumniconnect.ai.data.dto.ApiErrorBody
import kotlinx.serialization.json.JsonPrimitive
import io.ktor.http.HttpStatusCode
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpStatusMapperAuthTest {

    @Test
    fun confirmationConflictPreservesItsStableCode() {
        val error = HttpStatusMapper.map(
            HttpStatusCode.Conflict,
            ApiErrorBody(code = JsonPrimitive("EMAIL_NOT_VERIFIED"))
        )

        assertEquals(AppError.Conflict("EMAIL_NOT_VERIFIED"), error)
    }

    @Test
    fun resendCooldownPreservesBackendRetryTime() {
        val error = HttpStatusMapper.map(
            HttpStatusCode.TooManyRequests,
            ApiErrorBody(
                code = JsonPrimitive("EMAIL_RESEND_COOLDOWN"),
                retryAfterSeconds = JsonPrimitive("60")
            )
        )

        assertEquals(AppError.RateLimited(60, "EMAIL_RESEND_COOLDOWN"), error)
    }

    @Test
    fun confirmationServiceFailurePreservesItsStableCodeAndRetryWindow() {
        val error = HttpStatusMapper.map(
            HttpStatusCode.ServiceUnavailable,
            ApiErrorBody(
                error = JsonPrimitive("EMAIL_CONFIRMATION_REQUEST_FAILED"),
                retryAfterSeconds = JsonPrimitive("60")
            )
        )

        assertEquals(
            AppError.ServerError(503, "EMAIL_CONFIRMATION_REQUEST_FAILED", 60),
            error
        )
    }

    @Test
    fun confirmationServiceFailurePreservesItsStableCode() {
        val error = HttpStatusMapper.map(
            HttpStatusCode.ServiceUnavailable,
            ApiErrorBody(error = JsonPrimitive("EMAIL_CONFIRMATION_REQUEST_FAILED"))
        )

        assertEquals(
            AppError.ServerError(503, "EMAIL_CONFIRMATION_REQUEST_FAILED"),
            error
        )
    }
}
