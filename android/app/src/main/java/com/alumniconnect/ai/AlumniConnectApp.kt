package com.alumniconnect.ai

import android.os.LocaleList
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.common.error.messageRes
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.localization.LanguageResolver
import com.alumniconnect.ai.core.navigation.AppNavHost
import com.alumniconnect.ai.core.navigation.AppRoutes
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.feature.auth.presentation.AuthenticatedPlaceholderScreen
import com.alumniconnect.ai.feature.auth.presentation.EmailConfirmedScreen
import com.alumniconnect.ai.feature.auth.presentation.SessionRecoveryScreen
import com.alumniconnect.ai.feature.auth.presentation.StartupScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AlumniConnectApp(
    confirmationUri: String? = null,
    onConfirmationUriConsumed: () -> Unit = {}
) {
    val application = LocalContext.current.applicationContext as AlumniConnectApplication
    val container = remember(application) { application.container }
    val persistedLanguage by container.languagePreferences.language.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val systemLocales = remember(configuration) { configuration.locales.toLocaleList() }
    val language = remember(persistedLanguage, systemLocales) {
        LanguageResolver.resolve(persistedLanguage, systemLocales)
    }

    val session by container.sessionRepository.state.collectAsStateWithLifecycle()
    val identities by container.authRepository.identities.collectAsStateWithLifecycle()
    val identitiesUnavailable by container.authRepository.identitiesUnavailable.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var startupFinished by remember(container) { mutableStateOf(false) }
    var isRecovering by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var recoveryMessageRes by remember { mutableStateOf<Int?>(null) }
    var logoutMessageRes by remember { mutableStateOf<Int?>(null) }
    var confirmedEmail by remember { mutableStateOf<String?>(null) }
    var navigationRequest by remember { mutableStateOf<String?>(null) }
    var authenticatedLandingDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(container) {
        val splashStartedAt = SystemClock.elapsedRealtime()
        when (val result = container.authRepository.restoreSession()) {
            is AppResult.Success -> recoveryMessageRes = null
            is AppResult.Failure -> recoveryMessageRes = result.error.messageRes()
        }
        val elapsed = SystemClock.elapsedRealtime() - splashStartedAt
        val remainingSplashMillis = MINIMUM_SPLASH_MILLIS - elapsed
        if (remainingSplashMillis > 0L) delay(remainingSplashMillis)
        startupFinished = true
    }

    AppLocalization(language = language) {
        AlumniConnectTheme {
            if (!startupFinished) {
                StartupScreen()
            } else {
                Box(Modifier.fillMaxSize()) {
                    // Keep the authentication NavHost alive after the session becomes authenticated.
                    // Its event collector must receive RegistrationConfirmed before any root overlay
                    // replaces the email-confirmation route.
                    AppNavHost(
                        authRepository = container.authRepository,
                        clock = container.clock,
                        confirmationUri = confirmationUri,
                        onConfirmationUriConsumed = onConfirmationUriConsumed,
                        onRegistrationConfirmed = { email ->
                            confirmedEmail = email
                            authenticatedLandingDismissed = false
                        },
                        navigationRequest = navigationRequest,
                        onNavigationRequestConsumed = { navigationRequest = null },
                        language = language,
                        onLanguageSelected = container.languagePreferences::setLanguage
                    )

                    when {
                        logoutMessageRes != null -> SessionRecoveryScreen(
                            onRetry = {
                                if (isLoggingOut) return@SessionRecoveryScreen
                                scope.launch {
                                    isLoggingOut = true
                                    when (val result = container.authRepository.logout()) {
                                        is AppResult.Success -> {
                                            logoutMessageRes = null
                                            confirmedEmail = null
                                            authenticatedLandingDismissed = false
                                            navigationRequest = AppRoutes.SIGN_IN
                                        }
                                        is AppResult.Failure -> logoutMessageRes = result.error.messageRes()
                                    }
                                    isLoggingOut = false
                                }
                            },
                            onLogout = {},
                            isLoading = isLoggingOut,
                            errorMessageRes = logoutMessageRes,
                            titleRes = R.string.auth_logout_failed_title,
                            bodyRes = R.string.auth_logout_failed_body,
                            primaryActionLabelRes = R.string.auth_retry_logout,
                            showLogoutAction = false
                        )

                        session is SessionState.Authenticated && confirmedEmail != null ->
                            EmailConfirmedScreen(
                                maskedEmail = confirmedEmail.orEmpty(),
                                identities = identities,
                                identitiesUnavailable = identitiesUnavailable,
                                onDismiss = {
                                    confirmedEmail = null
                                    authenticatedLandingDismissed = false
                                    navigationRequest = AppRoutes.SIGN_IN
                                },
                                onCompleteProfile = {
                                    confirmedEmail = null
                                    authenticatedLandingDismissed = true
                                    navigationRequest = AppRoutes.PROFILE
                                },
                                onContinueToCommunity = {
                                    confirmedEmail = null
                                    authenticatedLandingDismissed = true
                                    navigationRequest = AppRoutes.FEED
                                }
                            )

                        session is SessionState.Authenticated && !authenticatedLandingDismissed ->
                            AuthenticatedPlaceholderScreen(
                                identities = identities,
                                identitiesUnavailable = identitiesUnavailable,
                                isLoading = isLoggingOut,
                                errorMessageRes = recoveryMessageRes,
                                onLogout = {
                                    if (isLoggingOut) return@AuthenticatedPlaceholderScreen
                                    scope.launch {
                                        isLoggingOut = true
                                        logoutMessageRes = null
                                        when (val result = container.authRepository.logout()) {
                                            is AppResult.Success -> {
                                                logoutMessageRes = null
                                                confirmedEmail = null
                                                authenticatedLandingDismissed = false
                                                navigationRequest = AppRoutes.SIGN_IN
                                            }
                                            is AppResult.Failure -> logoutMessageRes = result.error.messageRes()
                                        }
                                        isLoggingOut = false
                                    }
                                }
                            )

                        session is SessionState.RefreshRequired ->
                            SessionRecoveryScreen(
                                isLoading = isRecovering,
                                errorMessageRes = recoveryMessageRes,
                                onRetry = {
                                    if (isRecovering) return@SessionRecoveryScreen
                                    scope.launch {
                                        isRecovering = true
                                        when (val result = container.authRepository.restoreSession()) {
                                            is AppResult.Success -> recoveryMessageRes = null
                                            is AppResult.Failure -> recoveryMessageRes = result.error.messageRes()
                                        }
                                        isRecovering = false
                                    }
                                },
                                onLogout = {
                                    if (isRecovering) return@SessionRecoveryScreen
                                    scope.launch {
                                        isRecovering = true
                                        when (val result = container.authRepository.logout()) {
                                            is AppResult.Success -> {
                                                recoveryMessageRes = null
                                                logoutMessageRes = null
                                                confirmedEmail = null
                                                authenticatedLandingDismissed = false
                                                navigationRequest = AppRoutes.SIGN_IN
                                            }
                                            is AppResult.Failure -> logoutMessageRes = result.error.messageRes()
                                        }
                                        isRecovering = false
                                    }
                                }
                            )
                    }
                }
            }
        }
    }

}

private fun LocaleList.toLocaleList(): List<Locale> =
    (0 until size()).map { get(it) }

private const val MINIMUM_SPLASH_MILLIS = 1_800L
