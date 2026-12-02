package com.alumniconnect.ai.domain.model

/**
 * حالة الجلسة اللي الواجهة بتستمع لها.
 *
 * مفيش حالة "منتهي" منفصلة: التوكن المنتهي معناه إن الجلسة محتاجة تجديد، وده شغل
 * المرحلة الأولى. لحد ما التجديد يتنفّذ، أي 401 بيوصل من الشبكة كـ
 * [com.alumniconnect.ai.core.common.error.AppError.Unauthorized].
 */
sealed interface SessionState {
    data object SignedOut : SessionState

    data class Authenticated(val tokens: AccountTokens) : SessionState
}

/** التوكن الحالي لو فيه جلسة نشطة. */
fun SessionState.accessTokenOrNull(): String? =
    (this as? SessionState.Authenticated)?.tokens?.accessToken?.takeIf { it.isNotBlank() }
