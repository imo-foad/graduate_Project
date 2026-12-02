package com.alumniconnect.ai.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.feature.auth.domain.AuthInputValidator
import com.alumniconnect.ai.feature.auth.domain.AuthRepository
import com.alumniconnect.ai.feature.auth.domain.AuthValidationResult
import com.alumniconnect.ai.feature.auth.domain.ConfirmationCallbackParser
import com.alumniconnect.ai.feature.auth.domain.ConfirmationCallbackResult
import com.alumniconnect.ai.feature.auth.domain.RegistrationDraft
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val clock: AppClock
) : ViewModel() {
    private val callbackParser = ConfirmationCallbackParser()
    private val mutableState = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = mutableState.asStateFlow()
    private val eventChannel = Channel<AuthUiEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    // Kept in memory only so an explicit resend can repeat the idempotent registration tuple.
    private var pendingRegistration: RegistrationDraft? = null
    private var cooldownJob: Job? = null
    private var inFlightCallbackFingerprint: String? = null
    private var finalizedCallbackFingerprint: String? = null

    fun updateLoginIdentifier(value: String) = update { copy(loginIdentifier = value, invalidField = null) }
    fun updateLoginPassword(value: String) = update { copy(loginPassword = value, invalidField = null) }
    fun updateFullName(value: String) = update { copy(fullName = value, invalidField = null) }
    fun updateEmail(value: String) = update { copy(email = value, invalidField = null) }
    fun updatePhone(value: String) = update { copy(phone = value, invalidField = null) }
    fun updateRegistrationPassword(value: String) =
        update { copy(registrationPassword = value, invalidField = null) }
    fun updateSyntheticId(value: String) = update { copy(syntheticId = value.uppercase(), invalidField = null) }

    fun toggleLoginPasswordVisibility() =
        update { copy(loginPasswordVisible = !loginPasswordVisible) }

    fun toggleRegistrationPasswordVisibility() =
        update { copy(registrationPasswordVisible = !registrationPasswordVisible) }

    fun signIn() {
        val current = mutableState.value
        if (current.isLoading) return
        when (val validation = AuthInputValidator.validateLogin(
            current.loginIdentifier,
            current.loginPassword
        )) {
            AuthValidationResult.Valid -> Unit
            is AuthValidationResult.Invalid -> {
                update { copy(invalidField = validation.field, error = null) }
                return
            }
        }

        viewModelScope.launch {
            update { copy(isLoading = true, error = null, invalidField = null) }
            when (val result = authRepository.signIn(current.loginIdentifier.trim(), current.loginPassword)) {
                is AppResult.Success -> update {
                    copy(isLoading = false, identities = result.value, loginPassword = "")
                }
                is AppResult.Failure -> update {
                    copy(isLoading = false, error = mapError(result.error))
                }
            }
        }
    }

    fun register() {
        val current = mutableState.value
        if (current.isLoading) return
        val draft = RegistrationDraft(
            fullName = current.fullName,
            email = current.email,
            phone = current.phone.trim().takeIf(String::isNotEmpty),
            password = current.registrationPassword,
            syntheticId = current.syntheticId
        )
        when (val validation = AuthInputValidator.validateRegistration(draft)) {
            AuthValidationResult.Valid -> Unit
            is AuthValidationResult.Invalid -> {
                update { copy(invalidField = validation.field, error = null) }
                return
            }
        }

        pendingRegistration = draft
        viewModelScope.launch {
            update { copy(isLoading = true, error = null, invalidField = null) }
            when (val result = authRepository.register(draft)) {
                is AppResult.Success -> {
                    if (result.value.emailConfirmation ==
                        com.alumniconnect.ai.feature.auth.domain.EmailConfirmationState.AlreadyConfirmed
                    ) {
                        pendingRegistration = null
                        update {
                            copy(
                                isLoading = false,
                                loginIdentifier = draft.email,
                                registrationPassword = "",
                                syntheticId = "",
                                pendingEmail = "",
                                notice = AuthUiNotice.AccountAlreadyConfirmed,
                                error = null
                            )
                        }
                        eventChannel.trySend(AuthUiEvent.AccountAlreadyConfirmed)
                    } else {
                        update {
                            copy(
                                isLoading = false,
                                pendingEmail = maskEmail(draft.email),
                                registrationPassword = "",
                                syntheticId = "",
                                resendAttemptsRemaining = INITIAL_RESEND_BUDGET - 1
                            )
                        }
                        eventChannel.trySend(AuthUiEvent.RegistrationSubmitted)
                        startCooldown(result.value.resendAfterSeconds.toCooldownSeconds())
                    }
                }
                is AppResult.Failure -> {
                    if ((result.error as? AppError.ServerError)?.code ==
                        "EMAIL_CONFIRMATION_REQUEST_FAILED"
                    ) {
                        update {
                            copy(
                                isLoading = false,
                                pendingEmail = maskEmail(draft.email),
                                registrationPassword = "",
                                resendAttemptsRemaining = INITIAL_RESEND_BUDGET - 1,
                                error = mapError(result.error)
                            )
                        }
                        eventChannel.trySend(AuthUiEvent.RegistrationSubmitted)
                        val retryAfter = (result.error as? AppError.ServerError)?.retryAfterSeconds
                        startCooldown(retryAfter.toCooldownSeconds())
                    } else {
                        update { copy(isLoading = false, error = mapError(result.error)) }
                    }
                }
            }
        }
    }

    fun resendConfirmation() {
        val draft = pendingRegistration ?: run {
            update { copy(error = AuthUiError.Unexpected) }
            return
        }
        val current = mutableState.value
        if (current.isLoading || current.resendSecondsRemaining > 0 ||
            current.resendAttemptsRemaining <= 0
        ) return

        viewModelScope.launch {
            update { copy(isLoading = true, error = null) }
            when (val result = authRepository.resendConfirmation(draft)) {
                is AppResult.Success -> {
                    if (result.value.emailConfirmation ==
                        com.alumniconnect.ai.feature.auth.domain.EmailConfirmationState.AlreadyConfirmed
                    ) {
                        pendingRegistration = null
                        cooldownJob?.cancel()
                        update {
                            copy(
                                isLoading = false,
                                loginIdentifier = draft.email,
                                pendingEmail = "",
                                resendAttemptsRemaining = 0,
                                resendSecondsRemaining = 0,
                                notice = AuthUiNotice.AccountAlreadyConfirmed
                            )
                        }
                        eventChannel.trySend(AuthUiEvent.AccountAlreadyConfirmed)
                    } else {
                        val remaining = (mutableState.value.resendAttemptsRemaining - 1).coerceAtLeast(0)
                        update { copy(isLoading = false, resendAttemptsRemaining = remaining) }
                        startCooldown(result.value.resendAfterSeconds.toCooldownSeconds())
                    }
                }
                is AppResult.Failure -> {
                    val seconds = when (val error = result.error) {
                        is AppError.RateLimited -> error.retryAfterSeconds
                        is AppError.ServerError -> error.retryAfterSeconds
                        else -> null
                    }
                    val remainingBudget = when {
                        (result.error as? AppError.RateLimited)?.code == "EMAIL_RESEND_MAX_ATTEMPTS" ->
                            0
                        (result.error as? AppError.ServerError)?.code ==
                            "EMAIL_CONFIRMATION_REQUEST_FAILED" ->
                            (mutableState.value.resendAttemptsRemaining - 1).coerceAtLeast(0)
                        else -> mutableState.value.resendAttemptsRemaining
                    }
                    update {
                        copy(
                            isLoading = false,
                            error = mapError(result.error),
                            resendAttemptsRemaining = remainingBudget
                        )
                    }
                    val cooldownRequired = when (val error = result.error) {
                        is AppError.RateLimited -> error.code != "EMAIL_RESEND_MAX_ATTEMPTS"
                        is AppError.ServerError -> error.code == "EMAIL_CONFIRMATION_REQUEST_FAILED"
                        else -> false
                    }
                    if (cooldownRequired) startCooldown(seconds.toCooldownSeconds())
                }
            }
        }
    }

    fun handleConfirmationCallback(rawUri: String?) {
        if (mutableState.value.isLoading) return
        when (val callback = callbackParser.parse(rawUri)) {
            is ConfirmationCallbackResult.TokenSession -> {
                val fingerprint = callback.accessToken.fingerprint()
                if (fingerprint == finalizedCallbackFingerprint ||
                    fingerprint == inFlightCallbackFingerprint
                ) return
                if (!callback.confirmationType.equals("signup", ignoreCase = true)) {
                    update { copy(error = AuthUiError.ConfirmationNotVerified) }
                    return
                }

                val tokens = AccountTokens(
                    accessToken = callback.accessToken,
                    refreshToken = callback.refreshToken,
                    expiresAtEpochSeconds = AccountTokens.absoluteExpiry(
                        expiresAtEpochSeconds = callback.expiresAtEpochSeconds,
                        expiresInSeconds = callback.expiresInSeconds,
                        receivedAtEpochSeconds = clock.nowEpochSeconds()
                    ),
                    tokenType = callback.tokenType
                )
                inFlightCallbackFingerprint = fingerprint
                viewModelScope.launch {
                    update { copy(isLoading = true, error = null) }
                    when (val result = authRepository.finalizeRegistration(tokens)) {
                        is AppResult.Success -> {
                            val confirmedEmail = mutableState.value.pendingEmail
                            finalizedCallbackFingerprint = fingerprint
                            inFlightCallbackFingerprint = null
                            pendingRegistration = null
                            cooldownJob?.cancel()
                            update {
                                copy(
                                    isLoading = false,
                                    identities = result.value,
                                    pendingEmail = "",
                                    resendAttemptsRemaining = 0,
                                    resendSecondsRemaining = 0
                                )
                            }
                            eventChannel.trySend(AuthUiEvent.RegistrationConfirmed(confirmedEmail))
                        }
                        is AppResult.Failure -> {
                            inFlightCallbackFingerprint = null
                            update {
                                copy(isLoading = false, error = mapError(result.error))
                            }
                        }
                    }
                }
            }
            is ConfirmationCallbackResult.PkceAuthorizationCode ->
                update { copy(error = AuthUiError.PkceNotConfigured) }
            ConfirmationCallbackResult.Invalid ->
                update { copy(error = AuthUiError.ConfirmationNotVerified) }
        }
    }

    fun retrySessionRestore() {
        viewModelScope.launch {
            update { copy(isLoading = true, error = null) }
            when (val result = authRepository.restoreSession()) {
                is AppResult.Success -> update { copy(isLoading = false) }
                is AppResult.Failure -> update {
                    copy(isLoading = false, error = mapError(result.error))
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            update { copy(isLoading = true, error = null) }
            when (val result = authRepository.logout()) {
                is AppResult.Success -> {
                    pendingRegistration = null
                    cooldownJob?.cancel()
                    inFlightCallbackFingerprint = null
                    finalizedCallbackFingerprint = null
                    mutableState.value = AuthUiState()
                }
                is AppResult.Failure -> update {
                    copy(isLoading = false, error = mapError(result.error))
                }
            }
        }
    }

    private fun startCooldown(seconds: Int) {
        cooldownJob?.cancel()
        val duration = seconds.coerceAtLeast(0)
        update { copy(resendSecondsRemaining = duration) }
        if (duration == 0) return

        cooldownJob = viewModelScope.launch {
            while (mutableState.value.resendSecondsRemaining > 0) {
                delay(MILLIS_PER_SECOND)
                update {
                    copy(resendSecondsRemaining = (resendSecondsRemaining - 1).coerceAtLeast(0))
                }
            }
        }
    }

    private fun mapError(error: AppError): AuthUiError = when (error) {
        is AppError.Conflict -> when (error.code) {
            "EMAIL_ALREADY_REGISTERED" -> AuthUiError.EmailAlreadyRegistered
            "PHONE_ALREADY_REGISTERED" -> AuthUiError.PhoneAlreadyRegistered
            "IDENTITY_ALREADY_LINKED" -> AuthUiError.IdentityAlreadyLinked
            "EMAIL_NOT_VERIFIED", "IDENTITY_NOT_VERIFIED" -> AuthUiError.ConfirmationNotVerified
            else -> AuthUiError.Unexpected
        }
        is AppError.Validation -> when (error.code) {
            "invalid_credentials", "invalid_grant" -> AuthUiError.InvalidCredentials
            "email_not_confirmed", "EMAIL_NOT_VERIFIED" -> AuthUiError.ConfirmationNotVerified
            "INVALID_SYNTHETIC_ID" -> AuthUiError.InvalidSyntheticId
            "SYNTHETIC_IDENTITY_NOT_FOUND" -> AuthUiError.SyntheticIdentityNotFound
            else -> AuthUiError.Unexpected
        }
        is AppError.RateLimited -> when (error.code) {
            "EMAIL_RESEND_MAX_ATTEMPTS" -> AuthUiError.ResendAttemptsExhausted
            "EMAIL_RESEND_COOLDOWN" -> AuthUiError.ResendCooldown
            else -> AuthUiError.ResendCooldown
        }
        is AppError.Forbidden -> if (error.code == "ACCOUNT_UNAVAILABLE") {
            AuthUiError.AccountUnavailable
        } else AuthUiError.Unexpected
        is AppError.ServerError -> when (error.code) {
            "EMAIL_CONFIRMATION_REQUEST_FAILED" -> AuthUiError.ConfirmationRequestFailed
            "SYNTHETIC_REGISTRY_UNAVAILABLE",
            "REGISTRATION_RETRY_UNAVAILABLE",
            "REGISTRATION_EMAIL_STATE_UNAVAILABLE" -> AuthUiError.RegistrationServiceUnavailable
            else -> AuthUiError.Server
        }
        AppError.SecureStorage -> AuthUiError.SecureStorage
        AppError.NoInternet, AppError.DnsFailure, AppError.ConnectionTimeout,
        AppError.ServerUnavailable -> AuthUiError.Network
        AppError.Unauthorized -> AuthUiError.InvalidCredentials
        else -> AuthUiError.Unexpected
    }

    private fun String.fingerprint(): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private fun maskEmail(value: String): String {
        val parts = value.split('@', limit = 2)
        if (parts.size != 2) return value
        return "${parts[0].take(1)}••••@${parts[1]}"
    }

    private inline fun update(transform: AuthUiState.() -> AuthUiState) {
        mutableState.update(transform)
    }

    override fun onCleared() {
        cooldownJob?.cancel()
        pendingRegistration = null
        inFlightCallbackFingerprint = null
        finalizedCallbackFingerprint = null
        eventChannel.close()
        super.onCleared()
    }

    private companion object {
        const val INITIAL_RESEND_BUDGET = 5
        const val RESEND_COOLDOWN_SECONDS = 60
        const val MILLIS_PER_SECOND = 1_000L
    }

    private fun Long?.toCooldownSeconds(): Int =
        this?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt()
            ?: RESEND_COOLDOWN_SECONDS
}
