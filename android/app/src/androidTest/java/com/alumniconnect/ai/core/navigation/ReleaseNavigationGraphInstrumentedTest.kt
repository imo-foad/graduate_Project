package com.alumniconnect.ai.core.navigation

import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.MainActivity
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * يثبت إن مسار شاشة العرض التقني مش موجود أصلاً لما حارس الإصدار مقفول.
 *
 * ليه الاختبار ده موجود في debug؟ لأن اختبار الـ release محتاج بناء release موقّع
 * ومحاكي، والاختبار ده بيثبت نفس شرط الحارس (`showDesignSystemShowcase = false`)
 * اللي بيوصل من `BuildConfig.DEBUG` في الإنتاج. لو سجّلناه في release كان هيثبت
 * نفس السلوك بلا أي فرق.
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
            activity.setContent {
                AppLocalization(language = AppLanguage.ENGLISH) {
                    AlumniConnectTheme {
                        AppNavHost(
                            navController = navController,
                            showDesignSystemShowcase = false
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
    fun showcaseRouteIsNotRegisteredWhenTheVariantGuardIsDisabled() {
        var failure: Throwable? = null

        composeRule.runOnIdle {
            failure = runCatching {
                navController.navigate(AppRoutes.DESIGN_SYSTEM_SHOWCASE)
            }.exceptionOrNull()
        }

        assertTrue(failure is IllegalArgumentException)
    }
}
