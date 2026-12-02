package com.alumniconnect.ai.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * The backend emits several error shapes:
 * - Edge Functions: { "code": "SYNTHETIC_IDENTITY_NOT_FOUND" }
 * - PostgREST: { "code": "42501", "message": ... }
 * - GoTrue: { "code": 400, "error_code": "refresh_token_not_found", "msg": ... }
 *
 * Numeric transport codes remain available as a final fallback for legacy callers, but the
 * explicit string error_code is preferred so GoTrue's numeric code cannot hide the real error.
 */
@Serializable
data class ApiErrorBody(
    val code: JsonElement? = null,
    val error: JsonElement? = null,
    @SerialName("error_code") val errorCode: JsonElement? = null,
    val message: String? = null,
    val msg: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    @SerialName("retry_after_seconds") val retryAfterSeconds: JsonElement? = null
)

fun ApiErrorBody?.stableCode(): String? =
    this?.errorCode.asTrimmedText()
        ?: this?.error.asTrimmedText()
        ?: this?.code.asTrimmedText()

fun ApiErrorBody?.retryAfterSecondsValue(): Long? =
    (this?.retryAfterSeconds as? JsonPrimitive)?.content?.toLongOrNull()

private fun JsonElement?.asTrimmedText(): String? =
    (this as? JsonPrimitive)?.content?.trim()?.takeIf(String::isNotEmpty)

fun parseApiErrorBody(rawBody: String?, json: Json): ApiErrorBody? {
    val body = rawBody?.trim().orEmpty()
    if (body.isEmpty() || body == "null") return null
    return runCatching { json.decodeFromString<ApiErrorBody>(body) }.getOrNull()
}
