package com.alumniconnect.ai.feature.auth.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.designsystem.component.AppButton
import com.alumniconnect.ai.core.designsystem.component.AppButtonVariant
import com.alumniconnect.ai.core.designsystem.component.AppCard
import com.alumniconnect.ai.core.designsystem.component.AppStatusChip
import com.alumniconnect.ai.core.designsystem.component.AppStatusTone
import com.alumniconnect.ai.core.designsystem.component.AppTextField
import com.alumniconnect.ai.core.designsystem.component.AppTopBar
import com.alumniconnect.ai.core.designsystem.token.AppFontFamily
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppTextStyles
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.localization.appString
import com.alumniconnect.ai.feature.auth.domain.AuthField
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityStatus
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityType

/**
 * شاشة البداية كما في الشاشة 01 من Alumni_Connect_AI_redesign.html.
 *
 * لا يوجد مؤقت منفصل هنا: التطبيق يعرض الشاشة أثناء استعادة الجلسة الآمنة
 * في AlumniConnectApp، ثم ينتقل فقط بعد انتهاء الاستعادة.
 */
@Composable
fun StartupScreen() {
    val palette = LocalAppPalette.current
    val glowRadiusPx = with(LocalDensity.current) { 720.dp.toPx() }
    val monochrome = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ink)
    ) {
        Image(
            painter = painterResource(R.drawable.alumni_connect_campus),
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            colorFilter = monochrome,
            alpha = 0.18f,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.46f)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.primary.copy(alpha = 0.22f),
                            Color.Transparent,
                            palette.ink.copy(alpha = 0.18f)
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            palette.primaryBright.copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        radius = glowRadiusPx
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 30.dp, vertical = 104.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(104.dp),
                shape = CircleShape,
                color = palette.card,
                border = BorderStroke(1.dp, palette.onInk.copy(alpha = 0.45f)),
                shadowElevation = 8.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.alumni_connect_logo),
                        contentDescription = stringResource(R.string.auth_institute_name),
                        modifier = Modifier.size(64.dp)
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
            Text(
                text = "ALUMNI NETWORK",
                style = AppTextStyles.eyebrow.copy(
                    fontSize = 9.sp,
                    letterSpacing = 0.30.em,
                    textDirection = TextDirection.Ltr
                ),
                color = palette.onInk.copy(alpha = 0.52f)
            )

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Alumni Connect",
                    color = palette.onInk,
                    fontFamily = AppFontFamily.sans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 27.sp,
                    letterSpacing = (-0.02).em
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "AI",
                    color = palette.brassLight,
                    fontFamily = AppFontFamily.sans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp
                )
            }

            Box(
                modifier = Modifier
                    .padding(top = 22.dp, bottom = 18.dp)
                    .width(34.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.brassLight)
            )

            Text(
                text = stringResource(R.string.auth_institute_name),
                color = palette.onInk.copy(alpha = 0.82f),
                fontFamily = AppFontFamily.naskh,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 280.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 30.dp, vertical = 30.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "M.E.T",
                    style = AppTextStyles.eyebrow.copy(
                        fontSize = 8.5.sp,
                        letterSpacing = 0.16.em,
                        textDirection = TextDirection.Ltr
                    ),
                    color = palette.onInk.copy(alpha = 0.40f)
                )
                Text(
                    text = "PREPARING YOUR PROFILE",
                    style = AppTextStyles.eyebrow.copy(
                        fontSize = 8.5.sp,
                        letterSpacing = 0.16.sp,
                        textDirection = TextDirection.Ltr
                    ),
                    color = palette.onInk.copy(alpha = 0.40f)
                )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { 0.42f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = palette.primaryBright,
                trackColor = palette.onInk.copy(alpha = 0.14f)
            )
        }
    }
}

/** الشاشة 02، وتعرض حالة الخطأ للشاشة 03 من الحالة الفعلية للـ ViewModel. */
@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onCreateAccount: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    val hasError = state.error != null || state.invalidField != null
    val credentialsInvalid = state.error == AuthUiError.InvalidCredentials

    AuthScrollScreen {
        Spacer(Modifier.height(4.dp))
        BrandEntry(size = 58.dp)

        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.auth_login_title),
            style = MaterialTheme.typography.headlineLarge,
            color = palette.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.auth_login_subtitle),
            style = AppTextStyles.lede,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 5.dp)
        )

        if (state.error != null) {
            Spacer(Modifier.height(16.dp))
            AuthErrorBanner(state.error!!)
        } else if (state.invalidField != null) {
            Spacer(Modifier.height(16.dp))
            AuthInlineError(stringResource(R.string.auth_field_invalid))
        }

        Spacer(Modifier.height(20.dp))
        AppTextField(
            value = state.loginIdentifier,
            onValueChange = viewModel::updateLoginIdentifier,
            label = stringResource(R.string.auth_identifier_label),
            optionalLabel = if (!hasError) stringResource(R.string.auth_required) else null,
            placeholder = stringResource(R.string.auth_identifier_hint),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            textDirection = TextDirection.Ltr,
            errorMessage = if (credentialsInvalid || state.invalidField == AuthField.Identifier) {
                stringResource(R.string.auth_field_invalid)
            } else null
        )

        if (!hasError) {
            Text(
                text = stringResource(R.string.auth_login_identifier_helper),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                color = palette.inkTertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }

        Spacer(Modifier.height(14.dp))
        AppTextField(
            value = state.loginPassword,
            onValueChange = viewModel::updateLoginPassword,
            label = stringResource(R.string.auth_password),
            placeholder = stringResource(R.string.auth_password),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            visualTransformation = if (state.loginPasswordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            textDirection = TextDirection.Ltr,
            errorMessage = if (credentialsInvalid || state.invalidField == AuthField.Password) {
                stringResource(R.string.auth_field_invalid)
            } else null,
            trailingIcon = {
                Text(
                    text = stringResource(
                        if (state.loginPasswordVisible) {
                            R.string.auth_visibility_hide
                        } else {
                            R.string.auth_visibility_show
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    modifier = Modifier.clickable(
                        enabled = !state.isLoading,
                        onClick = viewModel::toggleLoginPasswordVisibility
                    )
                )
            }
        )

        Spacer(Modifier.height(20.dp))
        AppButton(
            text = stringResource(R.string.auth_sign_in),
            onClick = viewModel::signIn,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            fillMaxWidth = true,
            leadingIcon = if (state.isLoading) {
                {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = palette.onInk,
                        strokeWidth = 2.dp
                    )
                }
            } else null
        )

        Spacer(Modifier.height(16.dp))
        if (!hasError) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = palette.lineSubtle
                )
                Text(
                    text = "OR",
                    style = AppTextStyles.eyebrow.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 0.14.em,
                        textDirection = TextDirection.Ltr
                    ),
                    color = palette.inkQuaternary,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = palette.lineSubtle
                )
            }

            Spacer(Modifier.height(14.dp))
            AppButton(
                text = stringResource(R.string.auth_create_account_link),
                onClick = onCreateAccount,
                modifier = Modifier.fillMaxWidth(),
                variant = AppButtonVariant.Secondary,
                enabled = !state.isLoading,
                fillMaxWidth = true
            )

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.auth_login_audience),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.auth_no_account),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkTertiary
                )
                Text(
                    text = stringResource(R.string.auth_create_account_link),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.primary,
                    modifier = Modifier
                        .clickable(enabled = !state.isLoading, onClick = onCreateAccount)
                        .padding(start = 4.dp)
                )
            }
        }

        state.notice?.let {
            Spacer(Modifier.height(12.dp))
            AuthNoticeMessage(it)
        }
    }
}

/** الشاشة 04: التسجيل؛ جسم النموذج قابل للتمرير والزر يبقى فوق لوحة المفاتيح. */
@Composable
fun RegistrationScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    var showHelp by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                AppTopBar(
                    title = stringResource(R.string.auth_register_title),
                    onBack = onBack,
                    showDivider = true,
                    actions = {
                        Text(
                            text = stringResource(R.string.auth_help),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppRadius.extraSmall))
                                .clickable(onClick = { showHelp = true })
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                        )
                    }
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            RegistrationSteps()

            BrandEntry(size = 44.dp, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))

            RegistrationField(
                label = stringResource(R.string.auth_full_name),
                required = true,
                value = state.fullName,
                onValueChange = viewModel::updateFullName,
                placeholder = stringResource(R.string.auth_full_name_hint),
                invalid = state.invalidField == AuthField.FullName
            )
            RegistrationField(
                label = stringResource(R.string.auth_email),
                required = true,
                value = state.email,
                onValueChange = viewModel::updateEmail,
                placeholder = "name@example.com",
                keyboardType = KeyboardType.Email,
                textDirection = TextDirection.Ltr,
                invalid = state.invalidField == AuthField.Email
            )
            RegistrationField(
                label = stringResource(R.string.auth_phone_optional),
                required = false,
                value = state.phone,
                onValueChange = viewModel::updatePhone,
                placeholder = stringResource(R.string.auth_phone_hint),
                keyboardType = KeyboardType.Phone,
                textDirection = TextDirection.Ltr,
                invalid = state.invalidField == AuthField.Phone
            )
            RegistrationField(
                label = stringResource(R.string.auth_password),
                required = true,
                helper = stringResource(R.string.auth_password_hint),
                value = state.registrationPassword,
                onValueChange = viewModel::updateRegistrationPassword,
                placeholder = stringResource(R.string.auth_password_hint),
                keyboardType = KeyboardType.Password,
                passwordVisible = state.registrationPasswordVisible,
                onTogglePassword = viewModel::toggleRegistrationPasswordVisibility,
                textDirection = TextDirection.Ltr,
                invalid = state.invalidField == AuthField.Password
            )
            RegistrationField(
                label = stringResource(R.string.auth_synthetic_id),
                required = true,
                value = state.syntheticId,
                onValueChange = viewModel::updateSyntheticId,
                placeholder = "SYNTH-…",
                textDirection = TextDirection.Ltr,
                invalid = state.invalidField == AuthField.SyntheticId
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp),
                shape = RoundedCornerShape(AppRadius.small),
                color = palette.primaryContainer,
                border = BorderStroke(1.dp, palette.line)
            ) {
                Text(
                    text = stringResource(R.string.auth_synthetic_id_explanation),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }

            state.notice?.let {
                Spacer(Modifier.height(8.dp))
                AuthNoticeMessage(it)
            }
            state.error?.let {
                Spacer(Modifier.height(8.dp))
                AuthErrorBanner(it)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.card,
            border = BorderStroke(1.dp, palette.lineSubtle)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    AppButton(
                        text = stringResource(R.string.auth_register_submit),
                        onClick = viewModel::register,
                        enabled = !state.isLoading,
                        fillMaxWidth = true,
                        leadingIcon = if (state.isLoading) {
                            {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = palette.onInk,
                                    strokeWidth = 2.dp
                                )
                            }
                        } else null
                    )
                }
            }
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text(stringResource(R.string.auth_registration_help_title)) },
            text = { Text(stringResource(R.string.auth_registration_help_body)) },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text(stringResource(R.string.auth_dialog_dismiss))
                }
            }
        )
    }
}

/** الشاشة 05: الحالة تظل معلّقة حتى يصل callback وينجح finalize-registration. */
@Composable
fun EmailConfirmationScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    val canResend = !state.isLoading &&
        state.resendSecondsRemaining <= 0 &&
        state.resendAttemptsRemaining > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                AppTopBar(
                    title = stringResource(R.string.auth_confirmation_title),
                    onBack = onBack,
                    showDivider = true
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.auth_confirmation_heading),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.ink
            )
            Text(
                text = stringResource(
                    R.string.auth_confirmation_body,
                    state.pendingEmail.ifBlank {
                        stringResource(R.string.auth_confirmation_email_fallback)
                    }
                ),
                style = AppTextStyles.lede,
                color = palette.inkTertiary,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(Modifier.height(16.dp))
            AppCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auth_confirmation_waiting_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink
                        )
                        Text(
                            text = stringResource(R.string.auth_confirmation_unconfirmed_body),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                            color = palette.inkTertiary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    AppStatusChip(
                        text = stringResource(R.string.auth_confirmation_pending_chip),
                        tone = AppStatusTone.Warning
                    )
                }
            }

            Text(
                text = stringResource(R.string.auth_confirmation_steps_title),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkTertiary,
                modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)
            )
            AppCard {
                ConfirmationStep(
                    number = "01",
                    title = stringResource(R.string.auth_confirmation_step_one_title),
                    subtitle = stringResource(R.string.auth_confirmation_step_one_body)
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 11.dp),
                    color = palette.lineSubtle
                )
                ConfirmationStep(
                    number = "02",
                    title = stringResource(R.string.auth_confirmation_step_two_title),
                    subtitle = stringResource(R.string.auth_confirmation_step_two_body)
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 11.dp),
                    color = palette.lineSubtle
                )
                ConfirmationStep(
                    number = "03",
                    title = stringResource(R.string.auth_confirmation_step_three_title),
                    subtitle = stringResource(R.string.auth_confirmation_step_three_body)
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.auth_resend_question),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkTertiary
                )
                Text(
                    text = if (state.resendSecondsRemaining > 0) {
                        stringResource(
                            R.string.auth_resend_after,
                            state.resendSecondsRemaining
                        )
                    } else {
                        stringResource(R.string.auth_resend_available)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = palette.inkTertiary,
                    textAlign = TextAlign.End
                )
            }

            Spacer(Modifier.height(8.dp))
            AppButton(
                text = stringResource(R.string.auth_resend),
                onClick = viewModel::resendConfirmation,
                modifier = Modifier.fillMaxWidth(),
                variant = AppButtonVariant.Secondary,
                enabled = canResend,
                fillMaxWidth = true,
                leadingIcon = if (state.isLoading) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = palette.primary,
                            strokeWidth = 2.dp
                        )
                    }
                } else null
            )

            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(AppRadius.small),
                color = palette.primaryContainer,
                border = BorderStroke(1.dp, palette.line)
            ) {
                Text(
                    text = stringResource(
                        R.string.auth_confirmation_resend_policy,
                        state.resendAttemptsRemaining
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            state.error?.let {
                Spacer(Modifier.height(12.dp))
                AuthErrorBanner(it)
            }
        }
    }
}

/**
 * شاشة ما بعد المصادقة. لا نستنتج نوع الهوية من البريد أو المعرّف؛
 * تُعرض فقط الهويات التي أعادها list_my_identities من الخادم.
 */
@Composable
fun AuthenticatedPlaceholderScreen(
    identities: List<HumanIdentity>,
    identitiesUnavailable: Boolean,
    isLoading: Boolean,
    errorMessageRes: Int?,
    onLogout: () -> Unit
) {
    val palette = LocalAppPalette.current

    AuthScrollScreen {
        Spacer(Modifier.height(24.dp))
        BrandEntry(size = 66.dp)
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.auth_authenticated_title),
            style = MaterialTheme.typography.headlineLarge,
            color = palette.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.auth_authenticated_body),
            style = AppTextStyles.lede,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        )

        Spacer(Modifier.height(22.dp))
        if (identitiesUnavailable) {
            AuthInlineInfo(stringResource(R.string.auth_identity_unavailable))
        } else if (identities.isEmpty()) {
            AuthInlineInfo(stringResource(R.string.auth_identity_empty))
        } else {
            Text(
                text = stringResource(R.string.auth_identity_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkTertiary
            )
            Spacer(Modifier.height(8.dp))
            identities.forEach { identity ->
                IdentityCard(identity)
                Spacer(Modifier.height(8.dp))
            }
        }

        if (errorMessageRes != null) {
            Spacer(Modifier.height(12.dp))
            AuthInlineError(stringResource(errorMessageRes))
        }

        Spacer(Modifier.height(18.dp))
        AppButton(
            text = stringResource(R.string.auth_logout),
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading,
            variant = AppButtonVariant.Secondary,
            fillMaxWidth = true,
            leadingIcon = if (isLoading) {
                {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = palette.primary,
                        strokeWidth = 2.dp
                    )
                }
            } else null
        )
    }
}


/**
 * Screen 06 from the approved HTML redesign.
 *
 * This screen is rendered only after the ViewModel receives a successful
 * finalize-registration result, encrypted session persistence, and identity load.
 * No client-side action can mark an email as verified.
 */
@Composable
fun EmailConfirmedScreen(
    maskedEmail: String,
    identities: List<HumanIdentity>,
    identitiesUnavailable: Boolean,
    onDismiss: () -> Unit,
    onCompleteProfile: () -> Unit,
    onContinueToCommunity: () -> Unit
) {
    val palette = LocalAppPalette.current

    AuthScrollScreen {
        AppTopBar(
            title = stringResource(R.string.auth_confirmation_title),
            onBack = onDismiss,
            showDivider = true
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(82.dp),
                shape = CircleShape,
                color = palette.success.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, palette.success.copy(alpha = 0.26f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "✓",
                        color = palette.success,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.auth_confirmation_success_heading),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.auth_confirmation_success_body),
                style = AppTextStyles.lede,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                shape = RoundedCornerShape(AppRadius.medium),
                color = palette.paper,
                border = BorderStroke(1.dp, palette.line)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "✉",
                        color = palette.inkTertiary,
                        fontSize = 18.sp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = maskedEmail.ifBlank {
                                stringResource(R.string.auth_confirmation_email_fallback)
                            },
                            style = AppTextStyles.mono.copy(
                                fontSize = 11.sp,
                                textDirection = TextDirection.Ltr
                            ),
                            color = palette.ink
                        )
                        Text(
                            text = stringResource(R.string.auth_confirmation_success_email_status),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkTertiary,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                    AppStatusChip(
                        text = stringResource(R.string.auth_confirmation_success_chip),
                        tone = AppStatusTone.Success
                    )
                }
            }

            Text(
                text = stringResource(R.string.auth_confirmation_next_title),
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkTertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 8.dp)
            )

            AppCard {
                if (identitiesUnavailable) {
                    AuthInlineInfo(stringResource(R.string.auth_confirmation_identity_unavailable))
                } else if (identities.isEmpty()) {
                    AuthInlineInfo(stringResource(R.string.auth_confirmation_identity_unavailable))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.auth_confirmation_identity_linked),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink
                        )
                        Text(
                            text = stringResource(R.string.auth_confirmation_identity_linked_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkTertiary
                        )
                        identities.forEach { identity ->
                            IdentityCard(identity)
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = palette.lineSubtle
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadius.small))
                        .clickable(onClick = onCompleteProfile)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(34.dp),
                        shape = RoundedCornerShape(AppRadius.small),
                        color = palette.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "ID",
                                style = AppTextStyles.mono.copy(fontSize = 9.sp),
                                color = palette.primary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.auth_confirmation_complete_profile),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.ink
                        )
                        Text(
                            text = stringResource(R.string.auth_confirmation_complete_profile_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkTertiary
                        )
                    }
                    Text(
                        text = "›",
                        color = palette.inkQuaternary,
                        fontSize = 22.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            AppButton(
                text = stringResource(R.string.auth_confirmation_continue_community),
                onClick = onContinueToCommunity,
                modifier = Modifier.fillMaxWidth(),
                fillMaxWidth = true
            )

            Text(
                text = stringResource(R.string.auth_confirmation_success_contract_hint),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = palette.inkQuaternary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            )
        }
    }
}

@Composable
fun SessionRecoveryScreen(
    onRetry: () -> Unit,
    onLogout: () -> Unit,
    isLoading: Boolean,
    errorMessageRes: Int? = null,
    titleRes: Int = R.string.auth_session_recovery_title,
    bodyRes: Int = R.string.auth_session_recovery_body,
    primaryActionLabelRes: Int = R.string.auth_retry_session,
    showLogoutAction: Boolean = true
) {
    val palette = LocalAppPalette.current

    AuthScrollScreen {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(bodyRes),
                style = AppTextStyles.lede,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp)
            )
            if (errorMessageRes != null) {
                Spacer(Modifier.height(12.dp))
                AuthInlineError(stringResource(errorMessageRes))
            }
            Spacer(Modifier.height(24.dp))
            AppButton(
                text = stringResource(primaryActionLabelRes),
                onClick = onRetry,
                enabled = !isLoading,
                fillMaxWidth = true,
                leadingIcon = if (isLoading) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = palette.onInk,
                            strokeWidth = 2.dp
                        )
                    }
                } else null
            )
            if (showLogoutAction) {
                Spacer(Modifier.height(8.dp))
                AppButton(
                    text = stringResource(R.string.auth_logout),
                    onClick = onLogout,
                    variant = AppButtonVariant.Ghost,
                    enabled = !isLoading,
                    fillMaxWidth = true
                )
            }
        }
    }
}

@Composable
private fun AuthScrollScreen(
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            content = content
        )
    }
}

@Composable
private fun BrandEntry(
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(R.drawable.alumni_connect_logo),
        contentDescription = stringResource(R.string.auth_institute_name),
        modifier = modifier.size(size)
    )
}

@Composable
private fun RegistrationSteps() {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StepPill(
            number = "1",
            label = stringResource(R.string.auth_step_details),
            active = true,
            modifier = Modifier.weight(1f)
        )
        HorizontalDivider(
            modifier = Modifier.weight(0.18f),
            color = palette.line
        )
        StepPill(
            number = "2",
            label = stringResource(R.string.auth_step_email),
            active = false,
            modifier = Modifier.weight(1.18f)
        )
        HorizontalDivider(
            modifier = Modifier.weight(0.18f),
            color = palette.line
        )
        StepPill(
            number = "3",
            label = stringResource(R.string.auth_step_identity),
            active = false,
            modifier = Modifier.weight(0.9f)
        )
    }
}

@Composable
private fun StepPill(
    number: String,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (active) palette.primary else palette.paperSecondary)
                .border(
                    width = 1.dp,
                    color = if (active) palette.primary else palette.line,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                color = if (active) palette.card else palette.inkQuaternary,
                fontFamily = AppFontFamily.mono,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AppFontFamily.sans,
                fontSize = 10.sp,
                letterSpacing = 0.sp
            ),
            color = if (active) palette.ink else palette.inkQuaternary,
            maxLines = 1
        )
    }
}

@Composable
private fun RegistrationField(
    label: String,
    required: Boolean,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    helper: String? = null,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    textDirection: TextDirection = TextDirection.Content,
    invalid: Boolean = false
) {
    val palette = LocalAppPalette.current
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        optionalLabel = if (required) {
            stringResource(R.string.auth_required)
        } else {
            stringResource(R.string.auth_optional)
        },
        placeholder = placeholder,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = keyboardType
        ),
        textDirection = textDirection,
        visualTransformation = if (
            keyboardType == KeyboardType.Password && !passwordVisible
        ) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        errorMessage = if (invalid) stringResource(R.string.auth_field_invalid) else null,
        trailingIcon = if (onTogglePassword != null) {
            {
                Text(
                    text = stringResource(
                        if (passwordVisible) R.string.auth_visibility_hide
                        else R.string.auth_visibility_show
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    modifier = Modifier.clickable(onClick = onTogglePassword)
                )
            }
        } else null,
        modifier = Modifier.padding(bottom = if (helper == null) 13.dp else 4.dp)
    )

    if (helper != null) {
        Text(
            text = helper,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
            color = palette.inkTertiary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 9.dp)
        )
    }
}

@Composable
private fun ConfirmationStep(
    number: String,
    title: String,
    subtitle: String
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                color = palette.inkTertiary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = number,
            style = AppTextStyles.mono.copy(fontSize = 10.sp),
            color = palette.inkQuaternary
        )
    }
}

@Composable
private fun IdentityCard(identity: HumanIdentity) {
    val palette = LocalAppPalette.current
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        when (identity.identityType) {
                            HumanIdentityType.Student -> R.string.auth_identity_student
                            HumanIdentityType.Graduate -> R.string.auth_identity_graduate
                            HumanIdentityType.Faculty -> R.string.auth_identity_faculty
                            HumanIdentityType.Unknown -> R.string.auth_identity_unknown
                        }
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink
                )
                Text(
                    text = stringResource(
                        when (identity.status) {
                            HumanIdentityStatus.Verified -> R.string.auth_identity_verified
                            HumanIdentityStatus.Pending -> R.string.auth_identity_pending
                            HumanIdentityStatus.Revoked -> R.string.auth_identity_revoked
                            HumanIdentityStatus.Unknown -> R.string.auth_identity_unknown_status
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkTertiary,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            AppStatusChip(
                text = stringResource(
                    when (identity.status) {
                        HumanIdentityStatus.Verified -> R.string.auth_identity_verified
                        HumanIdentityStatus.Pending -> R.string.auth_identity_pending
                        HumanIdentityStatus.Revoked -> R.string.auth_identity_revoked
                        HumanIdentityStatus.Unknown -> R.string.auth_identity_unknown_status
                    }
                ),
                tone = when (identity.status) {
                    HumanIdentityStatus.Verified -> AppStatusTone.Success
                    HumanIdentityStatus.Pending -> AppStatusTone.Warning
                    HumanIdentityStatus.Revoked -> AppStatusTone.Error
                    HumanIdentityStatus.Unknown -> AppStatusTone.Neutral
                }
            )
        }
    }
}

@Composable
private fun AuthErrorBanner(error: AuthUiError) {
    val palette = LocalAppPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.small),
        color = palette.error.copy(alpha = 0.055f),
        border = BorderStroke(1.dp, palette.error.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(palette.error.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "!",
                    color = palette.error,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Text(
                text = stringResource(errorMessageResource(error)),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = palette.error,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AuthInlineError(message: String) {
    val palette = LocalAppPalette.current
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
        color = palette.error,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun AuthInlineInfo(message: String) {
    val palette = LocalAppPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.primaryContainer,
        shape = RoundedCornerShape(AppRadius.small),
        border = BorderStroke(1.dp, palette.line)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun AuthNoticeMessage(notice: AuthUiNotice) {
    val palette = LocalAppPalette.current
    val message = when (notice) {
        AuthUiNotice.AccountAlreadyConfirmed -> R.string.auth_notice_account_already_confirmed
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.primaryContainer,
        shape = RoundedCornerShape(AppRadius.small),
        border = BorderStroke(1.dp, palette.line)
    ) {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

private fun errorMessageResource(error: AuthUiError): Int = when (error) {
    AuthUiError.InvalidCredentials -> R.string.auth_error_invalid_credentials
    AuthUiError.EmailAlreadyRegistered -> R.string.auth_error_email_registered
    AuthUiError.PhoneAlreadyRegistered -> R.string.auth_error_phone_registered
    AuthUiError.IdentityAlreadyLinked -> R.string.auth_error_identity_linked
    AuthUiError.InvalidSyntheticId -> R.string.auth_error_invalid_synthetic_id
    AuthUiError.SyntheticIdentityNotFound -> R.string.auth_error_synthetic_not_found
    AuthUiError.ResendCooldown -> R.string.auth_error_resend_cooldown
    AuthUiError.ResendAttemptsExhausted -> R.string.auth_error_resend_limit
    AuthUiError.ConfirmationRequestFailed -> R.string.auth_error_confirmation_request
    AuthUiError.RegistrationServiceUnavailable -> R.string.auth_error_registry_unavailable
    AuthUiError.AccountUnavailable -> R.string.auth_error_account_unavailable
    AuthUiError.ConfirmationNotVerified -> R.string.auth_error_confirmation_not_verified
    AuthUiError.SecureStorage -> R.string.error_secure_storage
    AuthUiError.Network -> R.string.error_no_internet
    AuthUiError.Server -> R.string.error_server
    AuthUiError.PkceNotConfigured -> R.string.auth_error_pkce_not_configured
    AuthUiError.Unexpected -> R.string.error_unknown
}

private fun formatCountdown(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
