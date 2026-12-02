package com.alumniconnect.ai.core.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
 * ليه بنضبط اللغة في البداية؟ لأن لغة التطبيق محفوظة في التفضيلات، واختبار
 * سابق ممكن يسيب العربية — فبنبدأ من حالة معروفة قبل أي تحقق من النص.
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
    fun launchStartsOnTheFeedDestination() {
        composeRule.onNodeWithText("Feed").assertIsDisplayed()
    }

    @Test
    fun navigatingToAnotherDestinationAndBackRestoresTheFeed() {
        composeRule.onNodeWithText("Feed").assertIsDisplayed()

        composeRule.onNodeWithText("Open opportunities placeholder").performClick()
        composeRule.onNodeWithText("Opportunities").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Feed").assertIsDisplayed()
    }

    @Test
    fun systemBackReturnsFromOpportunitiesToTheFeed() {
        composeRule.onNodeWithText("Open opportunities placeholder").performClick()
        composeRule.onNodeWithText("Opportunities").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Feed").assertIsDisplayed()
    }
}
