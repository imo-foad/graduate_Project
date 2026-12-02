package com.alumniconnect.ai.core.common.error

import com.alumniconnect.ai.data.dto.ApiErrorBody
import com.alumniconnect.ai.data.dto.stableCode
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HttpStatusMapperTest {

    @Test
    fun validationStatusesCarryTheBackendCode() {
        val error = HttpStatusMapper.map(
            HttpStatusCode.BadRequest,
            ApiErrorBody(code = JsonPrimitive("INVALID_SYNTHETIC_ID"))
        )

        assertEquals(AppError.Validation("INVALID_SYNTHETIC_ID"), error)
        assertEquals(AppError.Validation(null), HttpStatusMapper.map(HttpStatusCode.UnprocessableEntity))
    }

    @Test
    fun unauthorizedIsNotTiedToBackendCodes() {
        assertEquals(AppError.Unauthorized, HttpStatusMapper.map(HttpStatusCode.Unauthorized))
    }

    @Test
    fun forbiddenAndNotFoundKeepCodes() {
        assertEquals(
            AppError.Forbidden("GRADUATE_PROFILE_REQUIRED"),
            HttpStatusMapper.map(
                HttpStatusCode.Forbidden,
                ApiErrorBody(code = JsonPrimitive("GRADUATE_PROFILE_REQUIRED"))
            )
        )
        assertEquals(
            AppError.NotFound("NOT_FOUND"),
            HttpStatusMapper.map(HttpStatusCode.NotFound, ApiErrorBody(error = JsonPrimitive("NOT_FOUND")))
        )
    }

    @Test
    fun conflictIsReportedAsConflict() {
        assertEquals(
            AppError.Conflict("EMAIL_ALREADY_REGISTERED"),
            HttpStatusMapper.map(
                HttpStatusCode.Conflict,
                ApiErrorBody(code = JsonPrimitive("EMAIL_ALREADY_REGISTERED"))
            )
        )
    }

    @Test
    fun retryAfterHeaderWinsOverBodyValue() {
        val mapped = HttpStatusMapper.map(
            status = HttpStatusCode.TooManyRequests,
            errorBody = ApiErrorBody(retryAfterSeconds = JsonPrimitive(60)),
            retryAfterHeaderSeconds = 15
        )

        assertEquals(AppError.RateLimited(15), mapped)
    }

    @Test
    fun rateLimitWithoutRetryInformationStaysNullable() {
        assertEquals(
            AppError.RateLimited(null),
            HttpStatusMapper.map(HttpStatusCode.TooManyRequests)
        )
        assertNull((HttpStatusMapper.map(HttpStatusCode.TooManyRequests) as AppError.RateLimited).retryAfterSeconds)
    }

    @Test
    fun serverErrorsIncludeTheStatusCode() {
        assertEquals(AppError.ServerError(503), HttpStatusMapper.map(HttpStatusCode.ServiceUnavailable))
        assertEquals(AppError.ServerError(500), HttpStatusMapper.map(HttpStatusCode.InternalServerError))
    }

    @Test
    fun requestTimeoutMapsToConnectionTimeout() {
        assertEquals(AppError.ConnectionTimeout, HttpStatusMapper.map(HttpStatusCode.RequestTimeout))
    }

    @Test
    fun unexpectedSuccessOrRedirectStatusIsUnknown() {
        assertEquals(AppError.Unknown, HttpStatusMapper.map(HttpStatusCode.MultipleChoices))
    }

    @Test
    fun numericBackendCodesAreReadAsText() {
        val body = Json.decodeFromString<ApiErrorBody>("""{"code":401,"msg":"invalid claim"}""")

        assertEquals("401", body.stableCode())
    }
}
