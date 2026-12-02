package com.alumniconnect.ai.core.localization

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.MainActivity
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.designsystem.component.AppTopBar
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * اختبارات اتجاh التخطيط واللغة على جهاز حقيقي.
 *
 * بيستخدم نفس آليات التطبيق: [LanguagePreferences] و[LanguageResolver] و
 * [AppLocalization]. تغيير اللغة هنا بيحصل عبر `StateFlow` الحقيقي لإعدادات
 * اللغة، فبيثبت إن النص والاتجاه بيتغيّروا وقت التشغيل بدون إعادة تثبيت.
 */
@RunWith(AndroidJUnit4::class)
class LocalizationDirectionInstrumentedTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferencesName = "test_language_${UUID.randomUUID()}"

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var languagePreferences: LanguagePreferences

    private var observedDirection: LayoutDirection = LayoutDirection.Ltr

    @Before
    fun setUp() {
        languagePreferences = SharedPreferencesLanguagePreferences(
            context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        )
        languagePreferences.setLanguage(AppLanguage.ENGLISH)

        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { activity ->
            activity.setContent {
                val persisted by languagePreferences.language.collectAsState()
                val language = LanguageResolver.resolve(persisted, systemLocales = emptyList())

                AppLocalization(language = language) {
                    AlumniConnectTheme {
                        observedDirection = LocalLayoutDirection.current
                        AppTopBar(
                            title = appString(R.string.nav_feed),
                            onBack = {},
                            showDivider = true
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @After
    fun tearDown() {
        scenario.close()
        context.deleteSharedPreferences(preferencesName)
    }

    @Test
    fun englishLanguageRendersLtrWithEnglishCopy() {
        composeRule.onNodeWithText("Feed").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        assertEquals(LayoutDirection.Ltr, observedDirection)
    }

    @Test
    fun arabicLanguageRendersRtlWithArabicCopy() {
        switchLanguage(AppLanguage.ARABIC)

        composeRule.onNodeWithText("المجتمع").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("رجوع").assertIsDisplayed()
        assertEquals(LayoutDirection.Rtl, observedDirection)
    }

    @Test
    fun switchingLanguageAtRuntimeUpdatesCopyAndDirectionWithoutReinstall() {
        composeRule.onNodeWithText("Feed").assertIsDisplayed()
        assertEquals(LayoutDirection.Ltr, observedDirection)

        switchLanguage(AppLanguage.ARABIC)

        composeRule.onNodeWithText("المجتمع").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("رجوع").assertIsDisplayed()
        assertEquals(LayoutDirection.Rtl, observedDirection)

        switchLanguage(AppLanguage.ENGLISH)

        composeRule.onNodeWithText("Feed").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        assertEquals(LayoutDirection.Ltr, observedDirection)
    }

    @Test
    fun backArrowVectorIsAutoMirrored() {
        val drawable = context.getDrawable(R.drawable.ic_arrow_back)

        assertTrue(drawable != null)
        assertTrue("Back arrow must flip in RTL layouts", drawable!!.isAutoMirrored)
    }

    private fun switchLanguage(language: AppLanguage) {
        composeRule.runOnIdle { languagePreferences.setLanguage(language) }
        composeRule.waitForIdle()
    }
}
