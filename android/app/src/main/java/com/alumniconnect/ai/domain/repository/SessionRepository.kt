package com.alumniconnect.ai.domain.repository

import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import kotlinx.coroutines.flow.StateFlow

/**
 * عقد إدارة الجلسة.
 *
 * المرحلة صفر بتوفر التخزين والاستعادة والتنظيف فقط. طلبات تسجيل الدخول والتجديد
 * مش جزء من الطبقة دي في الوقت الحالي، لكن أي تنفيذ مستقبلي هيكتب فوق نفس العقد
 * من غير ما نغيّر الشاشات.
 *
 * قواعد ثابتة:
 * - [currentAccessToken] ما بترجّعش توكن منتهي أبداً؛ بترجّع `null` بدل ما تبعث
 *   توكن غير صالح للباك إند.
 * - access token منتهي مع refresh token صالح بيتحوّل لحالة
 *   [SessionState.RefreshRequired]، مش لجلسة مسجّلة خروج.
 * - [clear] بترمي `SecureStorageException` لو الحذف الدائم فشل، والحالة بتفضل
 *   مسجّلة خروج في كل الأحوال.
 */
interface SessionRepository {
    val state: StateFlow<SessionState>

    /** يقرأ الجلسة المحفوظة مرة واحدة عند بداية التطبيق. */
    suspend fun restore()

    /** يحفظ جلسة جديدة بعد نجاح المصادقة. */
    suspend fun save(tokens: AccountTokens)

    /**
     * يمسح بيانات الجلسة (تسجيل خروج / جلسة تالفة).
     *
     * @throws com.alumniconnect.ai.core.security.SecureStorageException لو الحذف
     * الدائم فشل؛ وقتها الحالة مسجّلة خروج لكن البيانات القديمة لسه على الجهاز
     * وممكن تحتاج محاولة تانية.
     */
    suspend fun clear()

    /**
     * التوكن الصالح للطلبات المحمية، أو `null` لو مفيش جلسة أو التجديد مطلوب.
     * ممنوع ترجّع توكن منتهي أو توكن من غير وقت انتهاء موثوق.
     */
    suspend fun currentAccessToken(): String?
}
