package com.alumniconnect.ai

import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.localization.LanguageResolver
import com.alumniconnect.ai.core.navigation.AppNavHost
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import java.util.Locale

/**
 * نقطة الدخول الوحيدة للواجهة.
 *
 * الترتيب مقصود:
 * 1. حسم اللغة (تفضيل محفوظ ← لغة النظام ← الإنجليزية).
 * 2. توفير اللغة والاتجاه لكل الشجرة قبل أي نص.
 * 3. الثيم من التصميم المعتمد.
 * 4. الرسم البياني للتنقّل.
 *
 * استعادة الجلسة بتحصل مرة واحدة عند الإقلاع، وبتقرأ التخزين على IO
 * (مش على الـ main thread) لأن فك التشفير عبر Keystore عملية مكلفة.
 */
@Composable
fun AlumniConnectApp() {
    val application = LocalContext.current.applicationContext as AlumniConnectApplication
    val container = remember(application) { application.container }

    val persistedLanguage by container.languagePreferences.language.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val systemLocales = remember(configuration) { configuration.locales.toLocaleList() }
    val language = remember(persistedLanguage, systemLocales) {
        LanguageResolver.resolve(persistedLanguage, systemLocales)
    }

    LaunchedEffect(container) {
        container.sessionRepository.restore()
    }

    AppLocalization(language = language) {
        AlumniConnectTheme {
            AppNavHost(
                language = language,
                onLanguageSelected = container.languagePreferences::setLanguage
            )
        }
    }
}

/** `LocaleList` مش `Iterable`، فبنحوّله لقائمة عادية للاستخدام في الحسم. */
private fun LocaleList.toLocaleList(): List<Locale> = (0 until size()).map { get(it) }
