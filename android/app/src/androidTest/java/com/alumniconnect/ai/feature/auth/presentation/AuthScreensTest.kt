package com.alumniconnect.ai.feature.auth.presentation

import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.Composable
import com.alumniconnect.ai.MainActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.feature.auth.domain.AuthRepository
import com.alumniconnect.ai.feature.auth.domain.EmailConfirmationState
import com.alumniconnect.ai.feature.auth.domain.EmailDeliveryState
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityStatus
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityType
import com.alumniconnect.ai.feature.auth.domain.RegistrationDraft
import com.alumniconnect.ai.feature.auth.domain.RegistrationReceipt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class AuthScreensTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun loginScreenDisplaysTheApprovedArabicLabels() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        setAuthContent {
            AppLocalization(language = AppLanguage.ARABIC) {
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }

        composeRule.onNodeWithText("تسجيل الدخول").assertIsDisplayed()
        composeRule.onAllNodesWithText("كلمة المرور").assertCountEquals(2)
        composeRule.onNodeWithText("إنشاء حساب جديد").assertIsDisplayed()
    }

    @Test
    fun loginScreenDisplaysTheApprovedEnglishLabels() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        setAuthContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }

        composeRule.onNodeWithText("Sign in").assertIsDisplayed()
        composeRule.onNodeWithText("Password").assertIsDisplayed()
        composeRule.onNodeWithText("Create a new account").assertIsDisplayed()
    }

    @Test
    fun selectedLanguageControlsTheScreenLayoutDirection() {
        val direction = AtomicReference(LayoutDirection.Ltr)
        val language = mutableStateOf(AppLanguage.ARABIC)
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        setAuthContent {
            AppLocalization(language = language.value) {
                val currentDirection = LocalLayoutDirection.current
                SideEffect { direction.set(currentDirection) }
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(LayoutDirection.Rtl, direction.get())
            language.value = AppLanguage.ENGLISH
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(LayoutDirection.Ltr, direction.get())
        }
    }

    @Test
    fun registrationScreenRendersItsApprovedFieldsAndHeading() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        setAuthContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    RegistrationScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        composeRule.onNodeWithText("Create your account").assertIsDisplayed()
        composeRule.onNodeWithText("Full name").assertIsDisplayed()
        composeRule.onNodeWithText("Email address").assertIsDisplayed()
        composeRule.onNodeWithText("Demo identity code").assertIsDisplayed()
    }

    @Test
    fun emailConfirmationScreenRendersItsApprovedHeadingAndResendAction() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        setAuthContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    EmailConfirmationScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        composeRule.onNodeWithText("Check your email").assertIsDisplayed()
        composeRule.onNodeWithText("Resend confirmation email")
            .performScrollTo()
            .assertIsDisplayed()
    }



    @Test
    fun confirmedScreenDisplaysOnlyTheServerConfirmedIdentityState() {
        val openedRoutes = mutableListOf<String>()
        setAuthContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    EmailConfirmedScreen(
                        maskedEmail = "s••••@example.com",
                        identities = listOf(
                            HumanIdentity(
                                identityType = HumanIdentityType.Graduate,
                                status = HumanIdentityStatus.Verified,
                                verificationSource = "synthetic_registry",
                                verifiedAt = null
                            )
                        ),
                        identitiesUnavailable = false,
                        onDismiss = {},
                        onCompleteProfile = { openedRoutes += "profile" },
                        onContinueToCommunity = { openedRoutes += "community" }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Your email is confirmed").assertIsDisplayed()
        composeRule.onNodeWithText("s••••@example.com").assertIsDisplayed()
        composeRule.onNodeWithText("Demo identity linked").assertIsDisplayed()
        composeRule.onNodeWithText("Complete your professional profile").assertIsDisplayed()
        composeRule.onNodeWithText("Continue to community").assertIsDisplayed()
    }

    private fun setAuthContent(content: @Composable () -> Unit) {
        composeRule.runOnUiThread {
            val contentRoot = composeRule.activity.findViewById<ViewGroup>(android.R.id.content)
            val composeView = contentRoot.getChildAt(0) as? ComposeView
                ?: error("MainActivity must host its ComposeView in android.R.id.content")
            composeView.setContent(content)
        }
        composeRule.waitForIdle()
    }

    private class FakeAuthRepository : AuthRepository {
        private val mutableSession = MutableStateFlow<SessionState>(SessionState.SignedOut)
        private val mutableIdentities = MutableStateFlow<List<HumanIdentity>>(emptyList())
        private val mutableIdentitiesUnavailable = MutableStateFlow(false)

        override val sessionState: StateFlow<SessionState> = mutableSession
        override val identities: StateFlow<List<HumanIdentity>> = mutableIdentities
        override val identitiesUnavailable: StateFlow<Boolean> = mutableIdentitiesUnavailable

        override suspend fun restoreSession(): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun signIn(
            identifier: String,
            password: String
        ): AppResult<List<HumanIdentity>> = AppResult.Success(emptyList())

        override suspend fun register(
            draft: RegistrationDraft
        ): AppResult<RegistrationReceipt> = AppResult.Success(
            RegistrationReceipt(
                emailConfirmation = EmailConfirmationState.Requested,
                emailDelivery = EmailDeliveryState.Unconfirmed
            )
        )

        override suspend fun resendConfirmation(
            draft: RegistrationDraft
        ): AppResult<RegistrationReceipt> = register(draft)

        override suspend fun finalizeRegistration(
            tokens: AccountTokens
        ): AppResult<List<HumanIdentity>> = AppResult.Success(emptyList())

        override suspend fun currentAccessToken(): String? = null

        override suspend fun logout(): AppResult<Unit> {
            mutableSession.value = SessionState.SignedOut
            return AppResult.Success(Unit)
        }
    }
}
