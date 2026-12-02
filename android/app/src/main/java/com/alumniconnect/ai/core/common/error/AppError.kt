package com.alumniconnect.ai.core.common.error

sealed class AppError {
    data object NoInternet : AppError()
    data object DnsFailure : AppError()
    data object ConnectionTimeout : AppError()
    data object ServerUnavailable : AppError()
    data class Validation(val code: String? = null) : AppError()
    data object Unauthorized : AppError()
    data class Forbidden(val code: String? = null) : AppError()
    data class NotFound(val code: String? = null) : AppError()
    data class Conflict(val code: String? = null) : AppError()
    data class RateLimited(
        val retryAfterSeconds: Long? = null,
        val code: String? = null
    ) : AppError()
    data class ServerError(
        val statusCode: Int,
        val code: String? = null,
        val retryAfterSeconds: Long? = null
    ) : AppError()
    data object MalformedResponse : AppError()
    data object SecureStorage : AppError()
    data object Unknown : AppError()
}
