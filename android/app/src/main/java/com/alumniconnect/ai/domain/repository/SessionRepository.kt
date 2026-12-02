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
 */
interface SessionRepository {
    val state: StateFlow<SessionState>

    /** يقرأ الجلسة المحفوظة مرة واحدة عند بداية التطبيق. */
    suspend fun restore()

    /** يحفظ جلسة جديدة بعد نجاح المصادقة. */
    suspend fun save(tokens: AccountTokens)

    /** يمسح كل بيانات الجلسة (تسجيل خروج / جلسة تالفة). */
    suspend fun clear()

    /** التوكن الصالح للطلبات المحمية، أو `null` لو مفيش جلسة. */
    suspend fun currentAccessToken(): String?
}
