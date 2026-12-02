package com.alumniconnect.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

/**
 * النشاط الوحيد في التطبيق.
 *
 * الثيم والتعريب والتنقّل كلهم في [AlumniConnectApp]، عشان يكون مصدراً واحداً
 * للحقيقة ويسهل اختبارهم كـ Composable مستقل.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            AlumniConnectApp()
        }
    }
}
