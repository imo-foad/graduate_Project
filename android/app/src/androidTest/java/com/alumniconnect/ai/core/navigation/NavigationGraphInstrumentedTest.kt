package com.alumniconnect.ai.core.navigation

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.AlumniConnectApplication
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
 * الاختبارات تستخدم حاوية التطبيق نفسها حتى يحصل الرسم البياني على
 * AuthRepository وAppClock المطلوبين في Phase 1.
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
            val container = (activity.application as AlumniConnectApplication).container
            activity.setContent {
                AppLocalization(language = AppLanguage.ENGLISH) {
                    AlumniConnectTheme {
                        AppNavHost(
                            authRepository = container.authRepository,
                            clock = container.clock,
                            navController = navController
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
        composeRule.runOnIdle { navController.navigate(AppRoutes.FEED) }
        composeRule.waitForIdle()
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
    fun signInIsThePrimaryStartDestinationInEitherVariant() {
        composeRule.onNodeWithText("Sign in").assertIsDisplayed()

        composeRule.runOnIdle {
            assertEquals(AppRoutes.SIGN_IN, navController.currentDestination?.route)
        }
    }
}
