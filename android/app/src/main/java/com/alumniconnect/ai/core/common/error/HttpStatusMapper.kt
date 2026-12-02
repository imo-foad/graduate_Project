package com.alumniconnect.ai.core.common.error

import com.alumniconnect.ai.data.dto.ApiErrorBody
import com.alumniconnect.ai.data.dto.retryAfterSecondsValue
import com.alumniconnect.ai.data.dto.stableCode
import io.ktor.http.HttpStatusCode

object HttpStatusMapper {
    fun map(status: HttpStatusCode, errorBody: ApiErrorBody? = null): AppError {
        val code = errorBody.stableCode()
        return when (status.value) {
            400, 422 -> AppError.Validation(code)
            401 -> AppError.Unauthorized
            403 -> AppError.Forbidden(code)
            404 -> AppError.NotFound(code)
            408 -> AppError.ConnectionTimeout
            409 -> AppError.Conflict(code)
            429 -> AppError.RateLimited(errorBody.retryAfterSecondsValue(), code)
            in 500..599 -> AppError.ServerError(
                statusCode = status.value,
                code = code,
                retryAfterSeconds = errorBody.retryAfterSecondsValue()
            )
            else -> AppError.Unknown
        }
    }

    fun map(
        status: HttpStatusCode,
        errorBody: ApiErrorBody?,
        retryAfterHeaderSeconds: Long?
    ): AppError {
        val mapped = map(status, errorBody)
        return when {
            mapped is AppError.RateLimited && retryAfterHeaderSeconds != null ->
                mapped.copy(retryAfterSeconds = retryAfterHeaderSeconds)
            mapped is AppError.ServerError && retryAfterHeaderSeconds != null ->
                mapped.copy(retryAfterSeconds = retryAfterHeaderSeconds)
            else -> mapped
        }
    }
}
