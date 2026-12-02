package com.alumniconnect.ai.core.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.AlumniConnectApplication
import com.alumniconnect.ai.MainActivity
import com.alumniconnect.ai.core.localization.AppLanguage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * اختبارات التنقّل الحقيقية من داخل النشاط الوحيد [MainActivity].
 *
 * Phase 1 يبدأ بالخروج إلى شاشة تسجيل الدخول؛ لذلك نختبر انتقال إنشاء الحساب
 * والرجوع بدلًا من افتراض أن شاشة Feed متاحة قبل المصادقة.
 */
@RunWith(AndroidJUnit4::class)
class NavigationFlowInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val application: AlumniConnectApplication
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun resetLanguageToEnglish() {
        application.container.languagePreferences.setLanguage(AppLanguage.ENGLISH)
        composeRule.waitForIdle()
    }

    @Test
    fun launchStartsOnTheSignInScreen() {
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun openingRegistrationAndNavigatingBackRestoresSignIn() {
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()

        composeRule.onNodeWithText("Create an account").performClick()
        composeRule.onNodeWithText("Create account").assertIsDisplayed()

        // The approved HTML mock-up uses a left-arrow glyph for the back affordance.
        composeRule.onNodeWithText("←").performClick()
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun systemBackReturnsFromRegistrationToSignIn() {
        composeRule.onNodeWithText("Create an account").performClick()
        composeRule.onNodeWithText("Create account").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
    }
}
