package com.alumniconnect.ai.core.common

/**
 * مصدر الوقت الموحّد لكل قرارات انتهاء التوكن.
 *
 * ليه واجهة بدل `System.currentTimeMillis` مباشرة؟ عشان اختبارات الانتهاء
 * تشتغل بوقت محدّد وحتمي، وعشان ساعة الجهاز تتغيّر لأي سبب (تصحيح تلقائي،
 * تغيير المستخدم للوقت) بدون ما نعيد كتابة منطق الجلسة.
 */
fun interface AppClock {
    /** الوقت الحالي بالثواني منذ epoch — نفس وحدة `expires_at` في Supabase. */
    fun nowEpochSeconds(): Long
}

/** الساعة الحقيقية المستخدمة في الإنتاج. */
class SystemAppClock : AppClock {
    override fun nowEpochSeconds(): Long = System.currentTimeMillis() / MILLIS_PER_SECOND

    private companion object {
        const val MILLIS_PER_SECOND = 1_000L
    }
}
