package com.alumniconnect.ai

import android.app.Application
import com.alumniconnect.ai.core.di.AppContainer
import com.alumniconnect.ai.core.di.DefaultAppContainer

/**
 * نقطة بداية التطبيق، ومالك جذر التركيب الوحيد.
 *
 * مش بنعمل أي تهيئة ثقيلة هنا: لا Keystore ولا HTTP ولا قراءة ملفات،
 * عشان زمن الإقلاع يفضل قصير، والاعتماديات تتبني عند أول استخدام.
 */
class AlumniConnectApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
