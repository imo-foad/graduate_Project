package com.alumniconnect.ai

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.net.URI

/**
 * Single activity.
 *
 * External callback intents are ignored unless the exact redirect origin/path is
 * explicitly configured via SUPABASE_AUTH_REDIRECT_URL. No speculative scheme
 * or intent-filter is added while the Supabase redirect remains unconfigured.
 */
class MainActivity : ComponentActivity() {
    private var confirmationUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        confirmationUri = approvedCallbackUri(intent)
        setContent {
            AlumniConnectApp(
                confirmationUri = confirmationUri,
                onConfirmationUriConsumed = { confirmationUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        confirmationUri = approvedCallbackUri(intent)
    }

    private fun approvedCallbackUri(intent: Intent?): String? {
        val rawUri = intent?.dataString?.takeIf(String::isNotBlank) ?: return null
        val redirectValue = BuildConfig.SUPABASE_AUTH_REDIRECT_URL
            .trim()
            .takeIf(String::isNotBlank)
            ?: return null

        val incoming = runCatching { URI(rawUri) }.getOrNull() ?: return null
        val configured = runCatching { URI(redirectValue) }.getOrNull() ?: return null

        if (configured.scheme.isNullOrBlank() ||
            configured.host.isNullOrBlank() ||
            configured.rawQuery != null ||
            configured.rawFragment != null ||
            configured.userInfo != null ||
            incoming.userInfo != null
        ) return null

        val sameOriginAndPath =
            configured.scheme.equals(incoming.scheme, ignoreCase = true) &&
            configured.host.equals(incoming.host, ignoreCase = true) &&
            configured.port == incoming.port &&
            normalizedPath(configured) == normalizedPath(incoming)

        return rawUri.takeIf { sameOriginAndPath }
    }

    private fun normalizedPath(uri: URI): String =
        uri.rawPath.orEmpty().ifEmpty { "/" }
}
