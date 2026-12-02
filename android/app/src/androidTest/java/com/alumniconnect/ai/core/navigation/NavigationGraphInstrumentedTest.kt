package com.alumniconnect.ai.core.navigation

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.BuildConfig
import com.alumniconnect.ai.MainActivity
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * اختبارات التنقّل على جهاز حقيقي باستخدام `TestNavHostController`.
 *
 * ليه مش `createAndroidComposeRule<MainActivity>` بس؟ لأن اختبار تمرير الوسائط
 * والتوجيه لمسار تفاصيل الفرصة محتاج تحكّماً مباشراً في الـ NavController.
 * الاختبار هنا بيستخدم الرسم البياني الحقيقي [AppNavHost]، وبيتحقق من مسار البداية
 * ومن تسجيل شاشة العرض التقني في Debug وغيابها في Release.
 */
@RunWith(AndroidJUnit4::class)
class NavigationGraphInstrumentedTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var navController: TestNavHostController

    @Before
    fun setUp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { activity ->
            navController = TestNavHostController(activity).apply {
                navigatorProvider.addNavigator(ComposeNavigator())
            }
            activity.setContent {
                AppLocalization(language = AppLanguage.ENGLISH) {
                    AlumniConnectTheme {
                        AppNavHost(navController = navController)
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @After
    fun tearDown() {
        scenario.close()
    }

    @Test
    fun opportunityDetailsReceivesTheDecodedPathArgument() {
        val rawId = "opp 42/الشركة"

        composeRule.runOnIdle {
            navController.navigate(AppRoutes.opportunityDetails(rawId))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(rawId).assertIsDisplayed()
    }

    @Test
    fun backFromDetailsReturnsToTheFeed() {
        composeRule.onNodeWithText("Feed").assertIsDisplayed()

        composeRule.runOnIdle {
            navController.navigate(AppRoutes.opportunityDetails("8d6f9b1c"))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Opportunity details").assertIsDisplayed()

        composeRule.runOnIdle { navController.navigateUp() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Feed").assertIsDisplayed()
    }

    @Test
    fun designSystemShowcaseIsRegisteredOnlyInDebugBuilds() {
        var navigationFailure: Throwable? = null
        composeRule.runOnIdle {
            navigationFailure = runCatching {
                navController.navigate(AppRoutes.DESIGN_SYSTEM_SHOWCASE)
            }.exceptionOrNull()
        }

        if (BuildConfig.DEBUG) {
            assertNull(navigationFailure)
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Design system").assertIsDisplayed()
        } else {
            assertTrue(navigationFailure is IllegalArgumentException)
        }
    }

    @Test
    fun showcaseIsNotThePrimaryStartDestinationInEitherVariant() {
        composeRule.onNodeWithText("Feed").assertIsDisplayed()

        composeRule.runOnIdle {
            assertEquals(AppRoutes.FEED, navController.currentDestination?.route)
        }
    }
}
