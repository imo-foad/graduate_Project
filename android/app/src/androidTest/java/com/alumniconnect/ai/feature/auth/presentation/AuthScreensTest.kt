package com.alumniconnect.ai.feature.auth.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.test.onNodeWithText
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.theme.AlumniConnectTheme
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.feature.auth.domain.AuthRepository
import com.alumniconnect.ai.feature.auth.domain.EmailConfirmationState
import com.alumniconnect.ai.feature.auth.domain.EmailDeliveryState
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.RegistrationDraft
import com.alumniconnect.ai.feature.auth.domain.RegistrationReceipt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.domain.model.AccountTokens

@RunWith(AndroidJUnit4::class)
class AuthScreensTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loginScreenDisplaysApprovedArabicLabels() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        composeRule.setContent {
            AppLocalization(language = AppLanguage.ARABIC) {
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }

        composeRule.onNodeWithText("سجّل الدخول إلى حسابك").assertExists()
        composeRule.onNodeWithText("كلمة المرور").assertExists()
        composeRule.onNodeWithText("إنشاء حساب جديد").assertExists()
    }

    @Test
    fun loginScreenDisplaysApprovedEnglishLabels() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        composeRule.setContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }

        composeRule.onNodeWithText("Sign in").assertExists()
        composeRule.onNodeWithText("Password").assertExists()
        composeRule.onNodeWithText("Create account").assertExists()
    }

    @Test
    fun selectedLanguageControlsTheScreenLayoutDirection() {
        val direction = AtomicReference(LayoutDirection.Ltr)
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        composeRule.setContent {
            AppLocalization(language = AppLanguage.ARABIC) {
                SideEffect { direction.set(LocalLayoutDirection.current) }
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }
        composeRule.runOnIdle {
            org.junit.Assert.assertEquals(LayoutDirection.Rtl, direction.get())
        }

        composeRule.setContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                SideEffect { direction.set(LocalLayoutDirection.current) }
                AlumniConnectTheme {
                    LoginScreen(viewModel = viewModel, onCreateAccount = {})
                }
            }
        }
        composeRule.runOnIdle {
            org.junit.Assert.assertEquals(LayoutDirection.Ltr, direction.get())
        }
    }

    @Test
    fun registrationAndEmailConfirmationScreensRenderTheirRequiredFields() {
        val viewModel = AuthViewModel(FakeAuthRepository(), AppClock { 1_000 })

        composeRule.setContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    RegistrationScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        composeRule.onNodeWithText("Create account").assertExists()
        composeRule.onNodeWithText("Full name").assertExists()
        composeRule.onNodeWithText("Email address").assertExists()
        composeRule.onNodeWithText("Demo identity code").assertExists()

        composeRule.setContent {
            AppLocalization(language = AppLanguage.ENGLISH) {
                AlumniConnectTheme {
                    EmailConfirmationScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        composeRule.onNodeWithText("Check your email").assertExists()
        composeRule.onNodeWithText("Resend confirmation email").assertExists()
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
