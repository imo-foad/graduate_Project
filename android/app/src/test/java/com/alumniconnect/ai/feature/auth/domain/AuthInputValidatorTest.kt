package com.alumniconnect.ai.feature.auth.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthInputValidatorTest {

    @Test
    fun loginAcceptsEmailAndLegacyE164PhoneOnly() {
        assertEquals(
            AuthValidationResult.Valid,
            AuthInputValidator.validateLogin("graduate@example.com", "password")
        )
        assertEquals(
            AuthValidationResult.Valid,
            AuthInputValidator.validateLogin("+201001234567", "password")
        )
    }

    @Test
    fun loginRejectsSyntheticIdAsAnIdentifier() {
        assertEquals(
            AuthValidationResult.Invalid(AuthField.Identifier),
            AuthInputValidator.validateLogin("SYNTH-2026-001", "password")
        )
    }

    @Test
    fun registrationAcceptsTheDocumentedDemoIdentityFormat() {
        val result = AuthInputValidator.validateRegistration(
            RegistrationDraft(
                fullName = "Graduate Student",
                email = "graduate@example.com",
                phone = "+201001234567",
                password = "secure-pass-10",
                syntheticId = "SYNTH-2026-CS-001"
            )
        )

        assertEquals(AuthValidationResult.Valid, result)
    }

    @Test
    fun registrationAcceptsAnOmittedOptionalPhone() {
        val result = AuthInputValidator.validateRegistration(
            RegistrationDraft(
                fullName = "Graduate Student",
                email = "graduate@example.com",
                phone = null,
                password = "secure-pass-10",
                syntheticId = "SYNTH-2026-001"
            )
        )

        assertEquals(AuthValidationResult.Valid, result)
    }

    @Test
    fun registrationEnforcesFullNameLength() {
        val draft = validDraft().copy(fullName = "A")
        assertEquals(
            AuthValidationResult.Invalid(AuthField.FullName),
            AuthInputValidator.validateRegistration(draft)
        )
    }

    @Test
    fun registrationEnforcesEmailLengthAndSyntax() {
        assertTrue(!AuthInputValidator.isValidEmail("not-an-email"))
        assertTrue(!AuthInputValidator.isValidEmail("a".repeat(250) + "@example.com"))
    }

    @Test
    fun registrationEnforcesPasswordLength() {
        assertEquals(
            AuthValidationResult.Invalid(AuthField.Password),
            AuthInputValidator.validateRegistration(validDraft().copy(password = "short"))
        )
        assertEquals(
            AuthValidationResult.Invalid(AuthField.Password),
            AuthInputValidator.validateRegistration(validDraft().copy(password = "x".repeat(129)))
        )
    }

    @Test
    fun registrationEnforcesE164PhoneWhenProvided() {
        assertEquals(
            AuthValidationResult.Invalid(AuthField.Phone),
            AuthInputValidator.validateRegistration(validDraft().copy(phone = "01001234567"))
        )
    }

    @Test
    fun registrationRejectsRealIdLikeValuesAndMalformedSyntheticIds() {
        assertEquals(
            AuthValidationResult.Invalid(AuthField.SyntheticId),
            AuthInputValidator.validateRegistration(validDraft().copy(syntheticId = "12345678901234"))
        )
        assertEquals(
            AuthValidationResult.Invalid(AuthField.SyntheticId),
            AuthInputValidator.validateRegistration(validDraft().copy(syntheticId = "SYNTH--001"))
        )
    }

    private fun validDraft() = RegistrationDraft(
        fullName = "Graduate Student",
        email = "graduate@example.com",
        phone = null,
        password = "secure-pass-10",
        syntheticId = "SYNTH-2026-001"
    )
}
