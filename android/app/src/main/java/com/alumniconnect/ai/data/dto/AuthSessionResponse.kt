package com.alumniconnect.ai.data.dto

import com.alumniconnect.ai.domain.model.AccountTokens
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * استجابة Supabase Auth (`POST /auth/v1/token`) كما هي في العقد الموثّق.
 *
 * `expires_in` **مدة** بالثواني، و`expires_at` **وقت مطلق**. الاعتماد على
 * `expires_in` وحده وتخزينه كما هو غلط، لأن قيمته بتفضل ثابتة بعد إعادة تشغيل
 * التطبيق بينما التوكن بيفضل صالح. عشان كده بنحوّلها لوقت مطلق لحظة الاستلام.
 */
@Serializable
data class AuthSessionResponse(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresInSeconds: Long? = null,
    @SerialName("expires_at") val expiresAtEpochSeconds: Long? = null,
    @SerialName("token_type") val tokenType: String? = null
) {
    /**
     * يرجّع `null` لو مفيش access token فعلي، عشان ما نحفظش جلسة ناقصة.
     *
     * [receivedAtEpochSeconds] هي لحظة استلام الاستجابة من الساعة المحقونة،
     * ومستخدمة فقط لما الباك إند ميرجّعش `expires_at`.
     */
    fun toAccountTokens(receivedAtEpochSeconds: Long): AccountTokens? {
        if (accessToken.isBlank()) return null
        return AccountTokens(
            accessToken = accessToken,
            refreshToken = refreshToken?.takeIf { it.isNotBlank() },
            expiresAtEpochSeconds = AccountTokens.absoluteExpiry(
                expiresAtEpochSeconds = expiresAtEpochSeconds,
                expiresInSeconds = expiresInSeconds,
                receivedAtEpochSeconds = receivedAtEpochSeconds
            ),
            tokenType = tokenType
        )
    }
}
