package com.alumniconnect.ai.feature.auth.data

import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.data.remote.SupabaseHttpClientFactory
import com.alumniconnect.ai.feature.auth.domain.EmailConfirmationState
import com.alumniconnect.ai.feature.auth.domain.EmailDeliveryState
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityStatus
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityType
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthDtoSerializationTest {

    @Test
    fun firstRegistrationRequestOmitsTheExplicitResendFlag() {
        val request = RegisterRequest(
            email = "graduate@example.test",
            password = "secure-pass-10",
            fullName = "Synthetic Graduate",
            syntheticId = "SYNTH-2026-001"
        )

        val json = SupabaseHttpClientFactory.json.encodeToString(request)

        assertTrue(json.contains("\"email\""))
        assertTrue(json.contains("\"synthetic_id\":\"SYNTH-2026-001\""))
        assertFalse(json.contains("resend_confirmation"))
    }

    @Test
    fun explicitResendIsTheOnlyRequestThatSendsResendTrue() {
        val request = RegisterRequest(
            email = "graduate@example.test",
            password = "secure-pass-10",
            fullName = "Synthetic Graduate",
            syntheticId = "SYNTH-2026-001",
            resendConfirmation = true
        )

        val json = SupabaseHttpClientFactory.json.encodeToString(request)

        assertTrue(json.contains("\"resend_confirmation\":true"))
    }

    @Test
    fun registrationResponseDoesNotClaimEmailDelivery() {
        val response = SupabaseHttpClientFactory.json.decodeFromString<RegisterResponse>(
            """
            {
              "status":"PENDING_EMAIL_VERIFICATION",
              "email_confirmation":"REQUESTED",
              "email_delivery":"UNCONFIRMED",
              "resend_after_seconds":60
            }
            """.trimIndent()
        )

        val receipt = response.toDomain()

        assertEquals(EmailConfirmationState.Requested, receipt.emailConfirmation)
        assertEquals(EmailDeliveryState.Unconfirmed, receipt.emailDelivery)
        assertEquals(60L, receipt.resendAfterSeconds)
    }

    @Test
    fun identityMappingPreservesMultipleServerDerivedTypesAndStatuses() {
        val response = SupabaseHttpClientFactory.json.decodeFromString<List<IdentityResponse>>(
            """
            [
              {"identity_type":"STUDENT","status":"VERIFIED","verification_source":"SYNTHETIC_SEED"},
              {"identity_type":"GRADUATE","status":"PENDING","verification_source":"SYNTHETIC_SEED"},
              {"identity_type":"FACULTY","status":"REVOKED","verification_source":"MANUAL_ADMIN"},
              {"identity_type":"SOMETHING_NEW","status":"FUTURE_STATUS"}
            ]
            """.trimIndent()
        ).map(IdentityResponse::toDomain)

        assertEquals(
            listOf(
                HumanIdentityType.Student,
                HumanIdentityType.Graduate,
                HumanIdentityType.Faculty,
                HumanIdentityType.Unknown
            ),
            response.map { it.identityType }
        )
        assertEquals(
            listOf(
                HumanIdentityStatus.Verified,
                HumanIdentityStatus.Pending,
                HumanIdentityStatus.Revoked,
                HumanIdentityStatus.Unknown
            ),
            response.map { it.status }
        )
    }

    @Test
    fun alreadyConfirmedAndNotRequestedAreRepresentedExplicitly() {
        val response = SupabaseHttpClientFactory.json.decodeFromString<RegisterResponse>(
            """
            {
              "status":"PENDING_EMAIL_VERIFICATION",
              "email_confirmation":"ALREADY_CONFIRMED",
              "email_delivery":"NOT_REQUESTED"
            }
            """.trimIndent()
        )

        val receipt = response.toDomain()

        assertEquals(EmailConfirmationState.AlreadyConfirmed, receipt.emailConfirmation)
        assertEquals(EmailDeliveryState.NotRequested, receipt.emailDelivery)
    }
}
