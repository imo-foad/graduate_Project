package com.alumniconnect.ai.core.common.error

import com.alumniconnect.ai.core.security.SecureStorageException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.serialization.ContentConvertException
import kotlinx.serialization.SerializationException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * تحويل استثناءات الشبكة والتخزين إلى [AppError].
 *
 * الترتيب هنا مهم: [ConnectException] و[UnknownHostException] بيورثوا من [java.io.IOException]،
 * فلازم نفحصهم الأول قبل الفحص العام، وإلا كل الأخطاء هتتحول لـ "لا يوجد اتصال".
 */
object ErrorMapper {
    fun map(throwable: Throwable): AppError = when (throwable) {
        is AppErrorException -> throwable.error
        is SecureStorageException -> AppError.SecureStorage
        is HttpRequestTimeoutException -> AppError.ConnectionTimeout
        is SocketTimeoutException -> AppError.ConnectionTimeout
        is UnknownHostException -> AppError.DnsFailure
        is ConnectException -> AppError.ServerUnavailable
        is SerializationException -> AppError.MalformedResponse
        is ContentConvertException -> AppError.MalformedResponse
        is java.io.IOException -> AppError.NoInternet
        else -> AppError.Unknown
    }
}

/** يغلّف [AppError] كاستثناء لما نحتاج نمرّره عبر حدود الـ coroutines. */
class AppErrorException(val error: AppError) : Exception(error.toString())
