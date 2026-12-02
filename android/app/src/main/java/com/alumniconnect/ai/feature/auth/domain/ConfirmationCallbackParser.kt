package com.alumniconnect.ai.feature.auth.domain

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Parses Supabase confirmation return data without logging the URI or secrets.
 * The app does not register an intent filter until the actual redirect URL is approved.
 */
class ConfirmationCallbackParser {
    fun parse(rawUri: String?): ConfirmationCallbackResult {
        if (rawUri.isNullOrBlank()) return ConfirmationCallbackResult.Invalid

        val uri = runCatching { URI(rawUri) }.getOrNull()
            ?: return ConfirmationCallbackResult.Invalid

        val values = runCatching {
            decodeParameters(uri.rawQuery.orEmpty()) + decodeParameters(uri.rawFragment.orEmpty())
        }.getOrNull() ?: return ConfirmationCallbackResult.Invalid

        val accessToken = values["access_token"].orEmpty()
        val refreshToken = values["refresh_token"].orEmpty()
        if (accessToken.isNotBlank() && refreshToken.isNotBlank()) {
            return ConfirmationCallbackResult.TokenSession(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochSeconds = values["expires_at"]?.toLongOrNull(),
                expiresInSeconds = values["expires_in"]?.toLongOrNull(),
                tokenType = values["token_type"],
                confirmationType = values["type"].orEmpty()
            )
        }

        values["code"]?.takeIf(String::isNotBlank)?.let {
            return ConfirmationCallbackResult.PkceAuthorizationCode(it)
        }
        return ConfirmationCallbackResult.Invalid
    }

    private fun decodeParameters(raw: String): Map<String, String> =
        raw.split('&')
            .mapNotNull { pair ->
                if (pair.isBlank()) return@mapNotNull null
                val separator = pair.indexOf('=')
                val key = URLDecoder.decode(
                    if (separator < 0) pair else pair.substring(0, separator),
                    StandardCharsets.UTF_8.name()
                )
                val value = URLDecoder.decode(
                    if (separator < 0) "" else pair.substring(separator + 1),
                    StandardCharsets.UTF_8.name()
                )
                key.takeIf(String::isNotBlank)?.let { it to value }
            }
            .toMap()
}

sealed interface ConfirmationCallbackResult {
    data class TokenSession(
        val accessToken: String,
        val refreshToken: String,
        val expiresAtEpochSeconds: Long?,
        val expiresInSeconds: Long?,
        val tokenType: String?,
        val confirmationType: String
    ) : ConfirmationCallbackResult

    data class PkceAuthorizationCode(val code: String) : ConfirmationCallbackResult
    data object Invalid : ConfirmationCallbackResult
}
