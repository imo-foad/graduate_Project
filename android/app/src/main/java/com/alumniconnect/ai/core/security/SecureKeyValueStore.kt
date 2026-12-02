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
    fun write(key: String, value: String)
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
        preferences.edit().remove(key).apply()
    }
}
