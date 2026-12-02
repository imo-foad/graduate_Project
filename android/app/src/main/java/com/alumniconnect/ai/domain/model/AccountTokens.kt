package com.alumniconnect.ai.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * أزواج التوكن الناتجة عن Supabase Auth.
 *
 * عقد الباك إند بيرجّع `access_token` و`refresh_token` و`expires_in` (ثواني) و`token_type`.
 * بنخزّن وقت الانتهاء المطلق لأن التوكن بيفضل صالح عبر إعادة تشغيل التطبيق،
 * فحساب `expires_in` لحظة القراءة هيكون غلط.
 */
@Serializable
data class AccountTokens(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_at_epoch_seconds") val expiresAtEpochSeconds: Long? = null,
    @SerialName("token_type") val tokenType: String? = null
) {
    /** التوكن من غير نص فعلي مرفوض، لأنه مش هيفيد أي طلب. */
    fun isUsable(): Boolean = accessToken.isNotBlank()

    /**
     * هل انتهى التوكن؟ بنعتبره منتهي قبل وقته بـ [clockSkewSeconds]
     * عشان نقلل الطلبات اللي بتفشل بـ 401 أثناء التجديد.
     */
    fun isExpired(nowEpochSeconds: Long, clockSkewSeconds: Long = DEFAULT_CLOCK_SKEW_SECONDS): Boolean {
        val expiresAt = expiresAtEpochSeconds ?: return false
        return nowEpochSeconds >= expiresAt - clockSkewSeconds
    }

    companion object {
        const val DEFAULT_CLOCK_SKEW_SECONDS: Long = 30
    }
}
