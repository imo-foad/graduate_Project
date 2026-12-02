package com.alumniconnect.ai.core.localization

import java.util.Locale

/**
 * ترتيب حسم اللغة:
 * 1. تفضيل المستخدم المحفوظ (أعلى أولوية وبيفضل ثابت).
 * 2. أول لغة مدعومة من قائمة لغات النظام.
 * 3. الإنجليزية كاحتياطي.
 *
 * الدالة نقية وبدون Android، فبتتختبر على JVM مباشرة.
 */
object LanguageResolver {
    fun resolve(persisted: AppLanguage?, systemLocales: List<Locale>): AppLanguage {
        if (persisted != null) return persisted
        return systemLocales.firstNotNullOfOrNull { AppLanguage.fromLocale(it) } ?: AppLanguage.DEFAULT
    }
}
