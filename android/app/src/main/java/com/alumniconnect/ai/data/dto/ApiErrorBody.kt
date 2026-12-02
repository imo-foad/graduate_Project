package com.alumniconnect.ai.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * الجسم الموحّد لأخطاء الباك إند.
 *
 * عقد الباك إند بيرجّع أشكال مختلفة حسب المصدر:
 * - Edge Functions: `{ "code": "SYNTHETIC_IDENTITY_NOT_FOUND", ... }`
 * - PostgREST: `{ "code": "42501", "message": ..., "hint": ... }`
 * - GoTrue: `{ "code": 401, "msg": ... }` أو `{ "error": "...", "error_description": ... }`
 *
 * عشان كده [code] و[error] من نوع [JsonElement]: نفس الحقل بييجي نص أو رقم.
 * بنستخدم الأكواد فقط للتفريع، ومش بنعرض [message] الخام للمستخدم.
 */
@Serializable
data class ApiErrorBody(
    val code: JsonElement? = null,
    val error: JsonElement? = null,
    val message: String? = null,
    val msg: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
    @SerialName("retry_after_seconds") val retryAfterSeconds: JsonElement? = null
)

/** كود الخطأ الثابت، أو `null` لو الجسم مش فيه كود صالح. */
fun ApiErrorBody?.stableCode(): String? =
    this?.code?.asTrimmedText() ?: this?.error?.asTrimmedText()

/** مدة الانتظار المعلنة من الباك إند لحد الطلبات (429). */
fun ApiErrorBody?.retryAfterSecondsValue(): Long? =
    (this?.retryAfterSeconds as? JsonPrimitive)?.content?.toLongOrNull()

/** يحوّل [JsonPrimitive] لنص منزوع المسافات، ويرجّع `null` للقيم الفارغة أو غير البدائية. */
private fun JsonElement?.asTrimmedText(): String? {
    val primitive = this as? JsonPrimitive ?: return null
    if (!primitive.isString && primitive.content.isBlank()) return null
    return primitive.content.trim().takeIf { it.isNotEmpty() }
}

/** يقرأ جسم الخطأ دون أن يفشل الطلب لو الجسم غير متوافق. */
fun parseApiErrorBody(rawBody: String?, json: Json): ApiErrorBody? {
    val body = rawBody?.trim().orEmpty()
    if (body.isEmpty() || body == "null") return null
    return runCatching { json.decodeFromString<ApiErrorBody>(body) }.getOrNull()
}
