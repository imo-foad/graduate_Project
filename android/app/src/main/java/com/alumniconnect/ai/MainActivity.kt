package com.alumniconnect.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.alumniconnect.ai.core.theme.AlumniConnectTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            AlumniConnectTheme {
                AlumniConnectApp()
            }
        }
    }
}
