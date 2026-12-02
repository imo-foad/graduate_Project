package com.alumniconnect.ai.core.localization

import java.util.Locale

/**
 * اللغات المدعومة في التطبيق.
 *
 * [isRtl] مشتق من اللغة نفسها وليس من إعداد الجهاز: عشان لما المستخدم يختار عربي
 * في جهاز إنجليزي، الاتجاه لازم يبقى RTL والعكس.
 */
enum class AppLanguage(val tag: String, val isRtl: Boolean) {
    ENGLISH(tag = "en", isRtl = false),
    ARABIC(tag = "ar", isRtl = true);

    /** اللغة الافتراضية عند عدم وجود تفضيل أو لغة نظام مدعومة. */
    companion object {
        val DEFAULT: AppLanguage = ENGLISH

        /** يطابق الوسم الكامل أو البادئة، لأن مثل `ar-EG` لازم يتحسب عربي. */
        fun fromTag(tag: String?): AppLanguage? {
            val normalized = tag?.trim()?.lowercase(Locale.ROOT) ?: return null
            if (normalized.isEmpty()) return null
            return entries.firstOrNull { language ->
                normalized == language.tag || normalized.startsWith("${language.tag}-")
            }
        }

        fun fromLocale(locale: Locale?): AppLanguage? = fromTag(locale?.toLanguageTag())
    }
}
