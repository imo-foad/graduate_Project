package com.alumniconnect.ai.domain.model

/**
 * حالة الجلسة اللي الواجهة بتستمع لها.
 *
 * [RefreshRequired] معناها: access token انتهى، لكن فيه refresh token لسه صالح،
 * فالجلسة مش ميتة وممنوع تمسحها. طلب التجديد نفسه مسؤولية المرحلة الأولى؛
 * لحد ما يتنفّذ، مفيش access token منتهي بيوصل للشبكة.
 */
sealed interface SessionState {
    data object SignedOut : SessionState

    data class Authenticated(val tokens: AccountTokens) : SessionState

    /** access token منتهي (أو غير موثوق) مع refresh token صالح للتجديد. */
    data class RefreshRequired(val tokens: AccountTokens) : SessionState
}

/** التوكن الصالح للطلبات المحمية فقط؛ `null` لو مفيش جلسة أو التجديد مطلوب. */
fun SessionState.accessTokenOrNull(): String? =
    (this as? SessionState.Authenticated)?.tokens?.accessToken?.takeIf { it.isNotBlank() }

/**
 * التوكنات المحفوظة في الذاكرة لأي حالة فيها جلسة، بما فيها [SessionState.RefreshRequired].
 * المرحلة الأولى هتستخدمها في طلب التجديد، وممنوع أي كود تاني يستخدمها كتوكن للطلبات.
 */
fun SessionState.tokensOrNull(): AccountTokens? = when (this) {
    SessionState.SignedOut -> null
    is SessionState.Authenticated -> tokens
    is SessionState.RefreshRequired -> tokens
}
