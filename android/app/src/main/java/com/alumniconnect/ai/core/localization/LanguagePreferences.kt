package com.alumniconnect.ai.core.localization

import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * تفضيل اللغة المحفوظ.
 *
 * التخزين ده عادي (غير مشفّر) لأنه ليس سراً، ومنفصل تماماً عن مخزن التوكن
 * عشان التفضيلات ما تختلطش بالاعتماد.
 */
interface LanguagePreferences {
    /** `null` معناها "اتبع لغة النظام". */
    val language: StateFlow<AppLanguage?>

    fun setLanguage(language: AppLanguage?)
}

class SharedPreferencesLanguagePreferences(
    private val preferences: SharedPreferences
) : LanguagePreferences {

    private val _language = MutableStateFlow(readPersisted())
    override val language: StateFlow<AppLanguage?> = _language.asStateFlow()

    override fun setLanguage(language: AppLanguage?) {
        preferences.edit()
            .apply {
                if (language == null) remove(KEY_LANGUAGE) else putString(KEY_LANGUAGE, language.tag)
            }
            .apply()
        _language.value = language
    }

    private fun readPersisted(): AppLanguage? {
        val tag = preferences.getString(KEY_LANGUAGE, null) ?: return null
        return AppLanguage.fromTag(tag)
    }

    private companion object {
        const val KEY_LANGUAGE = "app_language"
    }
}
