package com.alumniconnect.ai.feature.auth.data

import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.feature.auth.domain.EmailConfirmationState
import com.alumniconnect.ai.feature.auth.domain.EmailDeliveryState
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityStatus
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityType
import com.alumniconnect.ai.feature.auth.domain.RegistrationReceipt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
internal data class PasswordGrantRequest(
    val email: String? = null,
    val phone: String? = null,
    val password: String
)

@Serializable
internal data class RefreshTokenGrantRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
internal data class RegisterRequest(
    val email: String,
    val phone: String? = null,
    val password: String,
    @SerialName("full_name") val fullName: String,
    @SerialName("synthetic_id") val syntheticId: String,
    @SerialName("resend_confirmation") val resendConfirmation: Boolean? = null
)

@Serializable
internal data class EmptyRequest(
    val unused: String? = null
)

@Serializable
internal data class AuthUserResponse(
    @SerialName("app_metadata") val appMetadata: JsonObject = JsonObject(emptyMap())
)

@Serializable
internal data class AuthSessionResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Long,
    @SerialName("expires_at") val expiresAt: Long? = null,
    val user: AuthUserResponse? = null
) {
    fun requiresSyntheticRegistrationFinalization(): Boolean =
        (user?.appMetadata?.get("registration_synthetic_digest") as? JsonPrimitive)?.isString == true
    fun toAccountTokens(clock: AppClock): AccountTokens = AccountTokens(
        accessToken = accessToken,
        refreshToken = refreshToken,
        expiresAtEpochSeconds = AccountTokens.absoluteExpiry(
            expiresAtEpochSeconds = expiresAt,
            expiresInSeconds = expiresIn,
            receivedAtEpochSeconds = clock.nowEpochSeconds()
        ),
        tokenType = tokenType
    )
}

@Serializable
internal data class RegisterResponse(
    val status: String? = null,
    @SerialName("email_confirmation") val emailConfirmation: String? = null,
    @SerialName("email_delivery") val emailDelivery: String? = null,
    @SerialName("retry_after_seconds") val retryAfterSeconds: Long? = null,
    @SerialName("resend_after_seconds") val resendAfterSeconds: Long? = null
) {
    fun toDomain(): RegistrationReceipt = RegistrationReceipt(
        emailConfirmation = when (emailConfirmation?.uppercase()) {
            "RESENT" -> EmailConfirmationState.Resent
            "ALREADY_REQUESTED" -> EmailConfirmationState.AlreadyRequested
            "ALREADY_CONFIRMED" -> EmailConfirmationState.AlreadyConfirmed
            else -> EmailConfirmationState.Requested
        },
        emailDelivery = when (emailDelivery?.uppercase()) {
            "NOT_REQUESTED" -> EmailDeliveryState.NotRequested
            else -> EmailDeliveryState.Unconfirmed
        },
        resendAfterSeconds = resendAfterSeconds ?: retryAfterSeconds
    )
}

@Serializable
internal data class IdentityResponse(
    @SerialName("identity_type") val identityType: String,
    val status: String,
    @SerialName("verification_source") val verificationSource: String? = null,
    @SerialName("verified_at") val verifiedAt: String? = null
) {
    fun toDomain(): HumanIdentity = HumanIdentity(
        identityType = when (identityType.uppercase()) {
            "STUDENT" -> HumanIdentityType.Student
            "GRADUATE" -> HumanIdentityType.Graduate
            "FACULTY" -> HumanIdentityType.Faculty
            else -> HumanIdentityType.Unknown
        },
        status = when (status.uppercase()) {
            "PENDING" -> HumanIdentityStatus.Pending
            "VERIFIED" -> HumanIdentityStatus.Verified
            "REVOKED" -> HumanIdentityStatus.Revoked
            else -> HumanIdentityStatus.Unknown
        },
        verificationSource = verificationSource,
        verifiedAt = verifiedAt
    )
}

@Serializable
internal data class FinalizeRegistrationResponse(
    @SerialName("account_status") val accountStatus: String? = null,
    @SerialName("verified_identities") val verifiedIdentities: Int? = null,
    @SerialName("email_verified_at") val emailVerifiedAt: String? = null
)
