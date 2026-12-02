package com.alumniconnect.ai.core.common.error

import androidx.annotation.StringRes
import com.alumniconnect.ai.R

/**
 * ربط كل خطأ برسالة عرض مترجمة.
 *
 * الفصل هنا مقصود: [AppError] بيانات تقنية فقط (وبتتختبر بدون Android)،
 * والرسالة للمستخدم بتتحوّل في طبقة العرض عن طريق الدالة دي.
 * أي رسالة جديدة لازم تتضاف في `values/strings.xml` و`values-ar/strings.xml` معاً.
 */
@StringRes
fun AppError.messageRes(): Int = when (this) {
    is AppError.NoInternet -> R.string.error_no_internet
    is AppError.DnsFailure -> R.string.error_dns
    is AppError.ConnectionTimeout -> R.string.error_timeout
    is AppError.ServerUnavailable -> R.string.error_server_unavailable
    is AppError.Validation -> R.string.error_validation
    is AppError.Unauthorized -> R.string.error_unauthorized
    is AppError.Forbidden -> R.string.error_forbidden
    is AppError.NotFound -> R.string.error_not_found
    is AppError.Conflict -> R.string.error_conflict
    is AppError.RateLimited -> R.string.error_rate_limited
    is AppError.ServerError -> R.string.error_server
    is AppError.MalformedResponse -> R.string.error_malformed_response
    is AppError.SecureStorage -> R.string.error_secure_storage
    is AppError.Unknown -> R.string.error_unknown
}
