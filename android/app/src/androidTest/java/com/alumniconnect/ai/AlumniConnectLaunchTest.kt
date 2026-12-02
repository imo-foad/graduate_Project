package com.alumniconnect.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.core.localization.AppLanguage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlumniConnectLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetLanguageToEnglish() {
        // اسم التطبيق متعرب؛ بنضبط اللغة عشان الاختبار ما يعتمدش على اختبار سابق.
        ApplicationProvider.getApplicationContext<AlumniConnectApplication>()
            .container.languagePreferences.setLanguage(AppLanguage.ENGLISH)
        composeRule.waitForIdle()
    }

    @Test
    fun launchShowsTheTemporaryAppNameSmokeTest() {
        composeRule
            .onNodeWithText("Alumni Connect AI")
            .assertIsDisplayed()
    }
}
