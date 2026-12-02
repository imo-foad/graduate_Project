package com.alumniconnect.ai.core.common

import com.alumniconnect.ai.core.common.error.AppError

/**
 * نتيجة موحّدة لكل عمليات الإدخال/الإخراج.
 *
 * استخدمنا `out T` مع [Failure] من نوع `AppResult<Nothing>` عشان السطر اللي بيتعامل
 * مع النتيجة يقدر يرجّع أي نوع فرعي بدون تحويلات يدوية.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}

fun <T> AppResult<T>.valueOrNull(): T? = (this as? AppResult.Success)?.value

fun <T> AppResult<T>.errorOrNull(): AppError? = (this as? AppResult.Failure)?.error

inline fun <T, R> AppResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (AppError) -> R
): R = when (this) {
    is AppResult.Success -> onSuccess(value)
    is AppResult.Failure -> onFailure(error)
}
