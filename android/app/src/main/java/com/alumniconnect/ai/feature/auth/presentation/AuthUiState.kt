package com.alumniconnect.ai.feature.auth.presentation

import com.alumniconnect.ai.feature.auth.domain.AuthField
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity

data class AuthUiState(
    val loginIdentifier: String = "",
    val loginPassword: String = "",
    val loginPasswordVisible: Boolean = false,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val registrationPassword: String = "",
    val registrationPasswordVisible: Boolean = false,
    val syntheticId: String = "",
    val pendingEmail: String = "",
    val resendAttemptsRemaining: Int = 0,
    val resendSecondsRemaining: Int = 0,
    val identities: List<HumanIdentity> = emptyList(),
    val isLoading: Boolean = false,
    val invalidField: AuthField? = null,
    val error: AuthUiError? = null,
    val notice: AuthUiNotice? = null
)

enum class AuthUiNotice {
    AccountAlreadyConfirmed
}

enum class AuthUiError {
    InvalidCredentials,
    EmailAlreadyRegistered,
    PhoneAlreadyRegistered,
    IdentityAlreadyLinked,
    InvalidSyntheticId,
    SyntheticIdentityNotFound,
    ResendCooldown,
    ResendAttemptsExhausted,
    ConfirmationRequestFailed,
    RegistrationServiceUnavailable,
    AccountUnavailable,
    ConfirmationNotVerified,
    SecureStorage,
    Network,
    Server,
    Unexpected,
    PkceNotConfigured
}

sealed interface AuthUiEvent {
    data object RegistrationSubmitted : AuthUiEvent
    data object AccountAlreadyConfirmed : AuthUiEvent
    data class RegistrationConfirmed(val maskedEmail: String) : AuthUiEvent
}
