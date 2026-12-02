package com.alumniconnect.ai.feature.auth.domain

object AuthInputValidator {
    private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
    private val e164Pattern = Regex("^\\+[1-9][0-9]{7,14}$")
    private val syntheticIdPattern = Regex("^SYNTH-[A-Z0-9]+(?:-[A-Z0-9]+)*$")

    fun validateLogin(identifier: String, password: String): AuthValidationResult {
        val normalized = identifier.trim()
        val validIdentifier = if (normalized.contains("@")) {
            isValidEmail(normalized)
        } else {
            isValidPhone(normalized)
        }

        return when {
            !validIdentifier -> AuthValidationResult.Invalid(AuthField.Identifier)
            password.isEmpty() -> AuthValidationResult.Invalid(AuthField.Password)
            else -> AuthValidationResult.Valid
        }
    }

    fun validateRegistration(draft: RegistrationDraft): AuthValidationResult = when {
        draft.fullName.trim().length !in 2..200 ->
            AuthValidationResult.Invalid(AuthField.FullName)
        !isValidEmail(draft.email.trim()) ->
            AuthValidationResult.Invalid(AuthField.Email)
        draft.phone != null && !isValidPhone(draft.phone) ->
            AuthValidationResult.Invalid(AuthField.Phone)
        draft.password.length !in 10..128 ->
            AuthValidationResult.Invalid(AuthField.Password)
        !isValidSyntheticId(draft.syntheticId.trim()) ->
            AuthValidationResult.Invalid(AuthField.SyntheticId)
        else -> AuthValidationResult.Valid
    }

    fun isValidEmail(value: String): Boolean =
        value.length <= MAX_EMAIL_LENGTH && emailPattern.matches(value)

    fun isValidPhone(value: String): Boolean = e164Pattern.matches(value)

    fun isValidSyntheticId(value: String): Boolean =
        value.length <= MAX_SYNTHETIC_ID_LENGTH && syntheticIdPattern.matches(value)

    private const val MAX_EMAIL_LENGTH = 254
    private const val MAX_SYNTHETIC_ID_LENGTH = 48
}

sealed interface AuthValidationResult {
    data object Valid : AuthValidationResult
    data class Invalid(val field: AuthField) : AuthValidationResult
}

enum class AuthField {
    Identifier,
    FullName,
    Email,
    Phone,
    Password,
    SyntheticId
}
