package com.alumniconnect.ai.core.navigation

/**
 * Stable route identifiers reserved for the upcoming Compose navigation graph.
 * Product destinations and visual implementations are intentionally deferred.
 */
object AppRoutes {
    const val SIGN_IN = "auth/sign-in"
    const val REGISTER = "auth/register"
    const val EMAIL_CONFIRMATION = "auth/email-confirmation"
    const val FEED = "feed"
    const val BOOKMARKS = "bookmarks"
    const val OPPORTUNITIES = "opportunities"
    const val PROFILE = "profile"
    const val COMPANY = "company"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"

    val all: Set<String> = setOf(
        SIGN_IN,
        REGISTER,
        EMAIL_CONFIRMATION,
        FEED,
        BOOKMARKS,
        OPPORTUNITIES,
        PROFILE,
        COMPANY,
        NOTIFICATIONS,
        ADMIN
    )
}
