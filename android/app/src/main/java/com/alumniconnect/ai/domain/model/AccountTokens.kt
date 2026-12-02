package com.alumniconnect.ai.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * نتيجة فحص صلاحية التوكن.
 *
 * [Unknown] مش معناها "صالح": معناها معندناش وقت انتهاء موثوق (مفقود أو غير صالح)،
 * وبنعاملها زي [Expired] عند الاستخدام عشان ممنوع نبعت توكن مش متأكدين منه.
 */
enum class TokenExpiry { Valid, Expired, Unknown }

/**
 * أزواج التوكن الناتجة عن Supabase Auth.
 *
 * عقد الباك إند بيرجّع `access_token` و`refresh_token` و`expires_in` (مدة بالثواني)
 * و`expires_at` (وقت مطلق). بنخزّن وقت الانتهاء المطلق فقط، لأن التوكن بيفضل صالح
 * عبر إعادة تشغيل التطبيق، فحساب `expires_in` لحظة القراءة هيكون غلط.
 *
 * [expiresAtEpochSeconds] بتتحوّل من الاستجابة في
 * [com.alumniconnect.ai.data.dto.AuthSessionResponse] باستخدام ساعة قابلة للحقن.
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

    /** هل فيه refresh token صالح للتجديد؟ (التجديد نفسه مسؤولية المرحلة الأولى). */
    fun hasRefreshToken(): Boolean = !refreshToken.isNullOrBlank()

    /**
     * حالة الصلاحية عند لحظة [nowEpochSeconds].
     *
     * بنعتبر التوكن منتهي قبل وقته بـ [clockSkewSeconds] عشان نقلل الطلبات اللي
     * بتفشل بـ 401 أثناء التجديد بسبب فرق بسيط بين ساعة الجهاز والباك إند.
     */
    fun expiryState(
        nowEpochSeconds: Long,
        clockSkewSeconds: Long = DEFAULT_CLOCK_SKEW_SECONDS
    ): TokenExpiry {
        val expiresAt = expiresAtEpochSeconds?.takeIf { it > 0 } ?: return TokenExpiry.Unknown
        return if (nowEpochSeconds >= expiresAt - clockSkewSeconds) {
            TokenExpiry.Expired
        } else {
            TokenExpiry.Valid
        }
    }

    /** مش صالح للاستخدام: منتهي، أو معندناش وقت انتهاء موثوق. */
    fun isExpired(
        nowEpochSeconds: Long,
        clockSkewSeconds: Long = DEFAULT_CLOCK_SKEW_SECONDS
    ): Boolean = expiryState(nowEpochSeconds, clockSkewSeconds) != TokenExpiry.Valid

    companion object {
        const val DEFAULT_CLOCK_SKEW_SECONDS: Long = 30

        /**
         * يحوّل بيانات انتهاء الصلاحية لوقت مطلق.
         *
         * `expires_at` مطلق أصلاً فبنستخدمه كما هو، و`expires_in` مدة فبتتحوّل
         * بالنسبة لوقت استلام الاستجابة. أي قيمة غير موجبة أو مفقودة بتترجع `null`
         * (يعني [TokenExpiry.Unknown]) بدل ما نخترع وقت انتهاء.
         */
        fun absoluteExpiry(
            expiresAtEpochSeconds: Long?,
            expiresInSeconds: Long?,
            receivedAtEpochSeconds: Long
        ): Long? = expiresAtEpochSeconds?.takeIf { it > 0 }
            ?: expiresInSeconds?.takeIf { it > 0 }?.let { receivedAtEpochSeconds + it }
    }
}
