package com.alumniconnect.ai.core.di

import android.content.Context
import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.common.DefaultAppDispatchers
import com.alumniconnect.ai.core.common.SystemAppClock
import com.alumniconnect.ai.core.localization.LanguagePreferences
import com.alumniconnect.ai.core.localization.SharedPreferencesLanguagePreferences
import com.alumniconnect.ai.core.network.AccessTokenProvider
import com.alumniconnect.ai.core.network.ApiClient
import com.alumniconnect.ai.core.network.SupabaseConfig
import com.alumniconnect.ai.core.security.EncryptedTokenStore
import com.alumniconnect.ai.core.security.KeystoreSecretCipher
import com.alumniconnect.ai.core.security.SharedPreferencesSecureKeyValueStore
import com.alumniconnect.ai.core.security.TokenStore
import com.alumniconnect.ai.data.remote.SupabaseHttpClientFactory
import com.alumniconnect.ai.data.repository.DefaultSessionRepository
import com.alumniconnect.ai.domain.repository.SessionRepository

/**
 * جذر التركيب اليدوي.
 *
 * ليه مش Hilt؟ التطبيق لسه في المرحلة صفر وعدد الاعتماديات محدود؛ إضافة
 * معالج تعليقات توضيحية وkapt/KSP كاملين دلوقتي بتزيد وقت البناء والتعقيد
 * بدون فايدة. لما عدد الاعتماديات يكبر، الحد ده هو المكان الوحيد اللي
 * هيتغيّر.
 *
 * كل شيء `lazy` عشان بدء التطبيق لا يفتح Keystore ولا ينشئ عميل HTTP
 * إلا عند أول استخدام فعلي.
 */
interface AppContainer {
    /** مصدر الوقت الوحيد لقرارات انتهاء التوكن — بيتبدّل في الاختبارات بس. */
    val clock: AppClock

    val supabaseConfig: SupabaseConfig
    val sessionRepository: SessionRepository
    val languagePreferences: LanguagePreferences
    val apiClient: ApiClient
}

class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext: Context = context.applicationContext
    private val dispatchers = DefaultAppDispatchers()

    override val clock: AppClock = SystemAppClock()

    override val supabaseConfig: SupabaseConfig by lazy { SupabaseConfig.fromBuildConfig() }

    private val tokenStore: TokenStore by lazy {
        EncryptedTokenStore(
            storage = SharedPreferencesSecureKeyValueStore(
                appContext.getSharedPreferences(SECURE_PREFERENCES, Context.MODE_PRIVATE)
            ),
            cipher = KeystoreSecretCipher(),
            dispatchers = dispatchers
        )
    }

    override val sessionRepository: SessionRepository by lazy {
        DefaultSessionRepository(tokenStore = tokenStore, clock = clock)
    }

    override val languagePreferences: LanguagePreferences by lazy {
        SharedPreferencesLanguagePreferences(
            appContext.getSharedPreferences(USER_PREFERENCES, Context.MODE_PRIVATE)
        )
    }

    override val apiClient: ApiClient by lazy {
        ApiClient(
            httpClient = SupabaseHttpClientFactory.create(
                config = supabaseConfig,
                accessTokenProvider = AccessTokenProvider { sessionRepository.currentAccessToken() }
            ),
            json = SupabaseHttpClientFactory.json
        )
    }

    private companion object {
        /** مخزن التوكن المشفّر — منفصل عن التفضيلات العادية. */
        const val SECURE_PREFERENCES = "alumni_connect_secure"

        /** تفضيلات عادية غير حساسة (اللغة، إلخ). */
        const val USER_PREFERENCES = "alumni_connect_user"
    }
}
