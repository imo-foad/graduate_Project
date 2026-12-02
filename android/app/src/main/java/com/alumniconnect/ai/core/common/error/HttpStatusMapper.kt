package com.alumniconnect.ai.core.common.error

import com.alumniconnect.ai.data.dto.ApiErrorBody
import com.alumniconnect.ai.data.dto.retryAfterSecondsValue
import com.alumniconnect.ai.data.dto.stableCode
import io.ktor.http.HttpStatusCode

/**
 * تحويل حالة HTTP إلى [AppError].
 *
 * بنعتمد على [ApiErrorBody] لالتقاط كود الباك إند الثابت فقط، ومش بنمرر رسالته الخام
 * لأي مكان في الواجهة، لأنها ممكن تحتوي تفاصيل داخلية.
 */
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
            429 -> AppError.RateLimited(errorBody.retryAfterSecondsValue())
            in 500..599 -> AppError.ServerError(status.value)
            else -> AppError.Unknown
        }
    }

    /**
     * يدمج مهلة الانتظار القادمة في هيدر `Retry-After` مع القيمة اللي في الجسم.
     * الهيدر بيعتبر الأدق لأنه جزء من بروتوكول HTTP.
     */
    fun map(
        status: HttpStatusCode,
        errorBody: ApiErrorBody?,
        retryAfterHeaderSeconds: Long?
    ): AppError {
        val mapped = map(status, errorBody)
        return if (mapped is AppError.RateLimited && retryAfterHeaderSeconds != null) {
            mapped.copy(retryAfterSeconds = retryAfterHeaderSeconds)
        } else {
            mapped
        }
    }
}
