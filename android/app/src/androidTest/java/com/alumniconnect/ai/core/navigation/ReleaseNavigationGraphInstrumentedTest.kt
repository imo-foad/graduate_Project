package com.alumniconnect.ai.core.navigation

import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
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
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * يختبر إصدار Release الحقيقي، وليس مجرد تمرير `false` يدويًا إلى الرسم البياني.
 * يتم تشغيله ضمن `connectedReleaseAndroidTest`؛ وفي Debug يتم تخطيه لأن هناك
 * اختبارًا منفصلًا يثبت أن الوجهة موجودة في نسخة التطوير.
 */
@RunWith(AndroidJUnit4::class)
class ReleaseNavigationGraphInstrumentedTest {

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
    fun releaseBuildDoesNotRegisterTheDesignSystemShowcase() {
        assumeFalse("This assertion must run against the actual Release variant", BuildConfig.DEBUG)
        var failure: Throwable? = null

        composeRule.runOnIdle {
            failure = runCatching {
                navController.navigate(AppRoutes.DESIGN_SYSTEM_SHOWCASE)
            }.exceptionOrNull()
        }

        assertTrue(failure is IllegalArgumentException)
    }
}
