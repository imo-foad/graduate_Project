package com.alumniconnect.ai.core.network

import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.common.error.ErrorMapper
import com.alumniconnect.ai.core.common.error.HttpStatusMapper
import com.alumniconnect.ai.data.dto.parseApiErrorBody
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.contentType
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/**
 * ينفّذ طلب ويحوّل أي فشل إلى [AppResult.Failure].
 *
 * ملاحظة مهمة عن `CancellationException`: لازم تتنشر لأعلى ولا تتحول لخطأ،
 * وإلا إلغاء شاشة أثناء تحميلها هيظهر كرسالة خطأ للمستخدم.
 */
suspend fun <T> executeApiCall(
    json: Json,
    request: suspend () -> HttpResponse,
    decode: suspend (HttpResponse) -> T
): AppResult<T> {
    return try {
        val response = request()
        if (response.status.isSuccess()) {
            AppResult.Success(decode(response))
        } else {
            AppResult.Failure(response.toAppError(json))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Failure(ErrorMapper.map(e))
    }
}

/** يحوّل استجابة فاشلة إلى خطأ مركزي، مع قراءة كود الباك إند و`Retry-After` فقط. */
suspend fun HttpResponse.toAppError(json: Json): AppError {
    val rawBody = runCatching { bodyAsText() }.getOrNull()
    val errorBody = parseApiErrorBody(rawBody, json)
    val retryAfterSeconds = headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull()
    return HttpStatusMapper.map(status, errorBody, retryAfterSeconds)
}

/**
 * واجهة صغيرة حول [HttpClient] لإزالة تكرار المحاولة/التحويل في كل repository.
 *
 * كل الدوال `inline reified` عشان نوع الاستجابة يتحدد وقت الترجمة، وده اللي
 * بيسمح لـ kotlinx.serialization يفك الجسم بدون وسائط نوع إضافية.
 */
class ApiClient(
    val httpClient: HttpClient,
    val json: Json
) {
    suspend inline fun <reified T> get(
        path: String,
        crossinline configure: HttpRequestBuilder.() -> Unit = {}
    ): AppResult<T> = executeApiCall(
        json = json,
        request = { httpClient.get(path) { configure() } },
        decode = { response -> json.decodeFromString<T>(response.bodyAsText()) }
    )

    suspend inline fun <reified B, reified T> post(
        path: String,
        body: B,
        crossinline configure: HttpRequestBuilder.() -> Unit = {}
    ): AppResult<T> = executeApiCall(
        json = json,
        request = {
            httpClient.post(path) {
                contentType(ContentType.Application.Json)
                setBody(body)
                configure()
            }
        },
        decode = { response -> json.decodeFromString<T>(response.bodyAsText()) }
    )

    suspend inline fun <reified B, reified T> put(
        path: String,
        body: B,
        crossinline configure: HttpRequestBuilder.() -> Unit = {}
    ): AppResult<T> = executeApiCall(
        json = json,
        request = {
            httpClient.put(path) {
                contentType(ContentType.Application.Json)
                setBody(body)
                configure()
            }
        },
        decode = { response -> json.decodeFromString<T>(response.bodyAsText()) }
    )

    suspend inline fun <reified B, reified T> patch(
        path: String,
        body: B,
        crossinline configure: HttpRequestBuilder.() -> Unit = {}
    ): AppResult<T> = executeApiCall(
        json = json,
        request = {
            httpClient.patch(path) {
                contentType(ContentType.Application.Json)
                setBody(body)
                configure()
            }
        },
        decode = { response -> json.decodeFromString<T>(response.bodyAsText()) }
    )

    suspend inline fun <reified T> delete(
        path: String,
        crossinline configure: HttpRequestBuilder.() -> Unit = {}
    ): AppResult<T> = executeApiCall(
        json = json,
        request = { httpClient.delete(path) { configure() } },
        decode = { response -> json.decodeFromString<T>(response.bodyAsText()) }
    )
}
