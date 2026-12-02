package com.alumniconnect.ai.core.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
 * Phase 1 يبدأ بشاشة تسجيل الدخول، لذلك نختبر إنشاء الحساب والرجوع إليها.
 */
@RunWith(AndroidJUnit4::class)
class NavigationFlowInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val application: AlumniConnectApplication
        get() = ApplicationProvider.getApplicationContext()

    private fun awaitSignInScreen() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Sign in").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Before
    fun resetLanguageToEnglish() {
        application.container.languagePreferences.setLanguage(AppLanguage.ENGLISH)
        composeRule.waitForIdle()
    }

    @Test
    fun launchStartsOnTheSignInScreen() {
        awaitSignInScreen()
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun openingRegistrationAndNavigatingBackRestoresSignIn() {
        awaitSignInScreen()
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
        composeRule.onNodeWithText("Create a new account").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create your account").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun systemBackReturnsFromRegistrationToSignIn() {
        awaitSignInScreen()
        composeRule.onNodeWithText("Create a new account").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create your account").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
    }
}
