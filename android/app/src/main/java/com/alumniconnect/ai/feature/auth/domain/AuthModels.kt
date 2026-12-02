package com.alumniconnect.ai.feature.auth.domain

data class RegistrationDraft(
    val fullName: String,
    val email: String,
    val phone: String?,
    val password: String,
    val syntheticId: String
)

data class RegistrationReceipt(
    val emailConfirmation: EmailConfirmationState,
    val emailDelivery: EmailDeliveryState,
    val resendAfterSeconds: Long? = null
)

enum class EmailConfirmationState {
    Requested,
    Resent,
    AlreadyRequested,
    AlreadyConfirmed
}

enum class EmailDeliveryState {
    Unconfirmed,
    NotRequested
}

data class HumanIdentity(
    val identityType: HumanIdentityType,
    val status: HumanIdentityStatus,
    val verificationSource: String?,
    val verifiedAt: String?
)

enum class HumanIdentityType {
    Student,
    Graduate,
    Faculty,
    Unknown
}

enum class HumanIdentityStatus {
    Pending,
    Verified,
    Revoked,
    Unknown
}
