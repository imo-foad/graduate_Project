package com.alumniconnect.ai.core.security

import android.content.SharedPreferences

/**
 * مخزن مفتاح/قيمة نصي منفصل عن التفضيلات العادية.
 *
 * ليه واجهة؟ عشان الاختبارات تشتغل على JVM بدون Android، وعشان نمنع أي كود
 * من استخدام [SharedPreferences] الخاص بالاعتماد لأي غرض آخر.
 *
 * القيمة المخزّنة هنا هي الحمولة المشفّرة بعد ترميز Base64، وممنوع تحتوي نص صريح.
 */
interface SecureKeyValueStore {
    fun read(key: String): String?

    /**
     * يكتب القيمة ويتأكد إن الكتابة اتحفظت فعلاً قبل الرجوع.
     *
     * @throws SecureStorageException لو الكتابة اترفضت من النظام.
     */
    fun write(key: String, value: String)

    /**
     * يحذف القيمة ويأكد الحذف الدائم، مش "يرسل طلب حذف" بس.
     *
     * @throws SecureStorageException لو الحذف اترفض من النظام؛ وقتها ممنوع
     * الكود الأعلى يعتبر تسجيل الخروج ناجح.
     */
    fun remove(key: String)
}

class SharedPreferencesSecureKeyValueStore(
    private val preferences: SharedPreferences
) : SecureKeyValueStore {

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) {
        // commit مش apply: لازم نتأكد إن التوكن اتكتب فعلاً قبل ما نعتبر الجلسة محفوظة.
        val written = preferences.edit().putString(key, value).commit()
        if (!written) throw SecureStorageException("Failed to persist encrypted credentials")
    }

    override fun remove(key: String) {
        // commit مش apply: لازم نتأكد إن الحذف اتكتب فعلاً قبل ما نرجّع نجاح،
        // وإلا ممكن نعلن تسجيل خروج والاعتماد القديم لسه موجود على الجهاز.
        val removed = preferences.edit().remove(key).commit()
        if (!removed) throw SecureStorageException("Failed to remove encrypted credentials")
    }
}
