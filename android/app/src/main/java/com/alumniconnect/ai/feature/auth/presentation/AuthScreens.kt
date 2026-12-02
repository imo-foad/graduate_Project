package com.alumniconnect.ai.feature.auth.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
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
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppFontFamily
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.feature.auth.domain.AuthField
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityStatus

@Composable
fun StartupScreen() {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF18426B), Color(0xFF133355))
                )
            )
    ) {
        Image(
            painter = painterResource(R.drawable.alumni_connect_campus),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.BottomCenter)
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenGutter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.alumni_connect_logo),
                contentDescription = stringResource(R.string.auth_institute_name),
                modifier = Modifier.width(120.dp)
            )
            Text(
                text = "ALUMNI NETWORK",
                color = Color.White,
                fontFamily = AppFontFamily.mono,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                modifier = Modifier.padding(top = AppSpacing.md)
            )
            Text(
                text = "Alumni Connect AI",
                color = Color.White,
                fontFamily = AppFontFamily.sans,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                modifier = Modifier.padding(top = AppSpacing.xs)
            )
            Box(
                Modifier
                    .padding(vertical = AppSpacing.md)
                    .width(90.dp)
                    .height(2.dp)
                    .background(Color(0xFFB0822C))
            )
            Text(
                text = stringResource(R.string.auth_institute_name),
                color = Color.White,
                fontFamily = AppFontFamily.sans,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenGutter, vertical = AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0xFF2E86CE))
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = AppSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "M.E.T", color = Color.White, fontFamily = AppFontFamily.mono, fontSize = 10.sp)
                Text(text = "PREPARING YOUR PROFILE", color = Color.White, fontFamily = AppFontFamily.mono, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onCreateAccount: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    val isError = state.error == AuthUiError.InvalidCredentials
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppSpacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(AppSpacing.xl))
        Image(
            painter = painterResource(R.drawable.alumni_connect_logo),
            contentDescription = stringResource(R.string.auth_institute_name),
            modifier = Modifier.size(104.dp)
        )
        Spacer(Modifier.height(AppSpacing.md))
        Text(
            text = stringResource(R.string.auth_login_title),
            style = MaterialTheme.typography.headlineSmall,
            color = palette.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.auth_login_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = AppSpacing.xs)
        )
        if (isError) {
            Spacer(Modifier.height(AppSpacing.md))
            ErrorBanner(text = stringResource(R.string.auth_error_login_banner))
        }
        Spacer(Modifier.height(AppSpacing.lg))
        // identifier field label row
        AppTextField(
            value = state.loginIdentifier,
            onValueChange = viewModel::updateLoginIdentifier,
            label = stringResource(R.string.auth_identifier_label),
            optionalLabel = stringResource(R.string.auth_tag_required),
            placeholder = "sara@example.com",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            trailingIcon = { Text("✉", color = palette.inkTertiary) },
            errorMessage = if (state.invalidField == AuthField.Identifier || isError) " " else null
        )
        Text(
            text = stringResource(R.string.auth_identifier_helper),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkQuaternary,
            modifier = Modifier.padding(top = AppSpacing.xs)
        )
        Spacer(Modifier.height(AppSpacing.md))
        AppTextField(
            value = state.loginPassword,
            onValueChange = viewModel::updateLoginPassword,
            label = stringResource(R.string.auth_password),
            placeholder = stringResource(R.string.auth_password),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (state.loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Text(
                    text = if (state.loginPasswordVisible) "◉" else "◎",
                    modifier = Modifier.clickable { viewModel.toggleLoginPasswordVisibility() },
                    color = palette.inkTertiary
                )
            },
            errorMessage = if (state.invalidField == AuthField.Password || isError) " " else null
        )
        Spacer(Modifier.height(AppSpacing.lg))
        AppButton(
            text = if (state.isLoading) "" else stringResource(R.string.auth_sign_in),
            onClick = viewModel::signIn,
            enabled = !state.isLoading,
            fillMaxWidth = true,
            leadingIcon = if (state.isLoading) {
                { CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) }
            } else null
        )
        Spacer(Modifier.height(AppSpacing.md))
        if (!isError) {
            OrDivider()
            Spacer(Modifier.height(AppSpacing.md))
            OutlinedAuthButton(
                text = stringResource(R.string.auth_create_account_link),
                onClick = onCreateAccount
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.auth_no_account),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(AppSpacing.xs))
                Text(
                    text = stringResource(R.string.auth_create_account_link),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onCreateAccount)
                )
            }
        }
        Spacer(Modifier.height(AppSpacing.lg))
        Text(
            text = stringResource(R.string.auth_login_footer),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkQuaternary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(AppSpacing.xl))
    }
}

@Composable
fun RegistrationScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .verticalScroll(rememberScrollState())
    ) {
        AppTopBar(
            title = stringResource(R.string.auth_register_title),
            onBack = onBack,
            showDivider = true,
            actions = {
                Text(
                    text = stringResource(R.string.auth_register_help),
                    color = palette.primary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenGutter, vertical = AppSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Image(
                painter = painterResource(R.drawable.alumni_connect_logo),
                contentDescription = stringResource(R.string.auth_institute_name),
                modifier = Modifier.size(80.dp)
            )
            Stepper()
            if (state.error != null) {
                ErrorBanner(text = stringResource(errorMessageResource(state.error!!)))
            }
            AppTextField(
                value = state.fullName,
                onValueChange = viewModel::updateFullName,
                label = stringResource(R.string.auth_full_name),
                optionalLabel = stringResource(R.string.auth_tag_required),
                placeholder = "مثال: سارة محمود",
                errorMessage = if (state.invalidField == AuthField.FullName) " " else null
            )
            AppTextField(
                value = state.email,
                onValueChange = viewModel::updateEmail,
                label = stringResource(R.string.auth_email),
                optionalLabel = stringResource(R.string.auth_tag_required),
                placeholder = "name@example.com",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                errorMessage = if (state.invalidField == AuthField.Email) " " else null
            )
            AppTextField(
                value = state.phone,
                onValueChange = viewModel::updatePhone,
                label = stringResource(R.string.auth_phone_optional),
                optionalLabel = stringResource(R.string.auth_tag_optional),
                placeholder = "01xxxxxxxxx",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                errorMessage = if (state.invalidField == AuthField.Phone) " " else null
            )
            AppTextField(
                value = state.registrationPassword,
                onValueChange = viewModel::updateRegistrationPassword,
                label = stringResource(R.string.auth_password),
                optionalLabel = stringResource(R.string.auth_password_hint),
                placeholder = stringResource(R.string.auth_password_hint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (state.registrationPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Text(
                        text = if (state.registrationPasswordVisible) "◉" else "◎",
                        modifier = Modifier.clickable { viewModel.toggleRegistrationPasswordVisibility() },
                        color = palette.inkTertiary
                    )
                },
                errorMessage = if (state.invalidField == AuthField.Password) " " else null
            )
            AppTextField(
                value = state.syntheticId,
                onValueChange = viewModel::updateSyntheticId,
                label = stringResource(R.string.auth_synthetic_id),
                optionalLabel = stringResource(R.string.auth_tag_required),
                placeholder = "SYNTH-…",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                errorMessage = if (state.invalidField == AuthField.SyntheticId) " " else null
            )
            Text(
                text = stringResource(R.string.auth_synthetic_id_helper),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(AppSpacing.xs))
            AppButton(
                text = if (state.isLoading) "" else stringResource(R.string.auth_register_submit),
                onClick = viewModel::register,
                enabled = !state.isLoading,
                fillMaxWidth = true,
                leadingIcon = if (state.isLoading) {
                    { CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) }
                } else null
            )
            Spacer(Modifier.height(AppSpacing.xl))
        }
    }
}

@Composable
fun EmailConfirmationScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .verticalScroll(rememberScrollState())
    ) {
        AppTopBar(
            title = stringResource(R.string.auth_confirmation_title),
            onBack = onBack,
            showDivider = true
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenGutter, vertical = AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(AppRadius.medium))
                    .background(palette.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✉", color = palette.primary, fontSize = 40.sp)
            }
            Text(
                text = stringResource(R.string.auth_confirmation_heading),
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.auth_confirmation_body_masked, state.pendingEmail.ifBlank { stringResource(R.string.auth_confirmation_email_fallback) }),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center
            )
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(text = "⏰", color = palette.inkTertiary)
                    Column(Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.auth_status_pending_title), style = MaterialTheme.typography.titleSmall, color = palette.ink)
                        AppStatusChip(text = stringResource(R.string.auth_status_pending_chip), tone = AppStatusTone.Warning)
                        Text(text = stringResource(R.string.auth_status_pending_subtitle), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                    }
                }
            }
            Text(
                text = stringResource(R.string.auth_steps_section),
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = palette.lineSubtle)
            StepRow(number = "01", title = stringResource(R.string.auth_step1_title), subtitle = stringResource(R.string.auth_step1_subtitle))
            StepRow(number = "02", title = stringResource(R.string.auth_step2_title), subtitle = stringResource(R.string.auth_step2_subtitle))
            StepRow(number = "03", title = stringResource(R.string.auth_step3_title), subtitle = stringResource(R.string.auth_step3_subtitle))
            AppButton(
                text = if (state.isLoading) "" else stringResource(R.string.auth_verify_button),
                onClick = { viewModel.handleConfirmationCallback(null) },
                enabled = !state.isLoading,
                fillMaxWidth = true,
                leadingIcon = if (state.isLoading) {
                    { CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) }
                } else null
            )
            Text(
                text = stringResource(R.string.auth_no_link_received),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary
            )
            Text(
                text = stringResource(R.string.auth_cooldown_remaining, state.resendSecondsRemaining),
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkTertiary,
                fontFamily = AppFontFamily.mono
            )
            AppButton(
                text = if (state.resendSecondsRemaining > 0) stringResource(R.string.auth_resend_link_disabled) else stringResource(R.string.auth_resend_link),
                onClick = viewModel::resendConfirmation,
                enabled = !state.isLoading && state.resendSecondsRemaining == 0 && state.resendAttemptsRemaining > 0,
                variant = AppButtonVariant.Secondary,
                fillMaxWidth = true
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadius.small))
                    .background(palette.primaryContainer)
                    .padding(AppSpacing.md)
            ) {
                Text(
                    text = stringResource(R.string.auth_resend_info_box),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary
                )
            }
            Spacer(Modifier.height(AppSpacing.xl))
        }
    }
}

@Composable
fun EmailConfirmedScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit = {},
    onContinue: () -> Unit = onBack,
    onProfile: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .verticalScroll(rememberScrollState())
    ) {
        AppTopBar(
            title = stringResource(R.string.auth_confirmation_title),
            onBack = onBack,
            showDivider = true,
            actions = {
                Text(
                    text = stringResource(R.string.auth_close),
                    color = palette.primary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable(onClick = onBack)
                )
            }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenGutter, vertical = AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(palette.success.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✓", color = palette.success, fontSize = 48.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = stringResource(R.string.auth_confirmed_heading),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.ink,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.auth_confirmed_body),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center
            )
            // dashed card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AppRadius.medium))
                    .border(
                        width = AppDimens.borderWidth,
                        color = palette.line,
                        shape = RoundedCornerShape(AppRadius.medium)
                    )
                    .padding(AppSpacing.lg)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(text = "✉", color = palette.inkTertiary)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = state.pendingEmail.ifBlank { stringResource(R.string.auth_confirmation_email_fallback) },
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = AppFontFamily.mono,
                            color = palette.ink
                        )
                        AppStatusChip(text = stringResource(R.string.auth_confirmed_chip), tone = AppStatusTone.Success)
                        Text(
                            text = stringResource(R.string.auth_confirmed_card_subtitle, "2026-01-01"),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkTertiary
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.auth_next_section),
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink,
                modifier = Modifier.fillMaxWidth()
            )
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Text(text = "🪪", color = palette.inkTertiary)
                        Column(Modifier.weight(1f)) {
                            Text(text = stringResource(R.string.auth_identity_linked_title), style = MaterialTheme.typography.titleSmall, color = palette.ink)
                            Text(text = stringResource(R.string.auth_identity_linked_subtitle), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                        modifier = Modifier.clickable(onClick = onProfile)
                    ) {
                        Text(text = "👤", color = palette.inkTertiary)
                        Column(Modifier.weight(1f)) {
                            Text(text = stringResource(R.string.auth_complete_profile_title), style = MaterialTheme.typography.titleSmall, color = palette.ink)
                            Text(text = stringResource(R.string.auth_complete_profile_subtitle), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                        }
                        Text(text = "‹", color = palette.inkTertiary)
                    }
                }
            }
            AppButton(
                text = stringResource(R.string.auth_continue_to_community),
                onClick = onContinue,
                fillMaxWidth = true
            )
            Spacer(Modifier.height(AppSpacing.xl))
        }
    }
}

@Composable
fun AuthenticatedPlaceholderScreen(
    identities: List<HumanIdentity>,
    identitiesUnavailable: Boolean,
    isLoading: Boolean,
    errorMessageRes: Int?,
    onLogout: () -> Unit
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .padding(AppSpacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.alumni_connect_logo),
            contentDescription = stringResource(R.string.auth_institute_name),
            modifier = Modifier.size(104.dp)
        )
        Text(
            text = stringResource(R.string.auth_authenticated_title),
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = AppSpacing.lg)
        )
        Text(
            text = stringResource(R.string.auth_authenticated_body),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = AppSpacing.xs)
        )
        if (identitiesUnavailable) {
            Text(
                text = stringResource(R.string.auth_identity_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = AppSpacing.xs)
            )
        }
        identities.forEach { identity ->
            Text(
                text = stringResource(
                    when (identity.identityType) {
                        com.alumniconnect.ai.feature.auth.domain.HumanIdentityType.Student -> R.string.auth_identity_student
                        com.alumniconnect.ai.feature.auth.domain.HumanIdentityType.Graduate -> R.string.auth_identity_graduate
                        com.alumniconnect.ai.feature.auth.domain.HumanIdentityType.Faculty -> R.string.auth_identity_faculty
                        com.alumniconnect.ai.feature.auth.domain.HumanIdentityType.Unknown -> R.string.auth_identity_unknown
                    }
                ) + " · " + stringResource(
                    when (identity.status) {
                        HumanIdentityStatus.Verified -> R.string.auth_identity_verified
                        HumanIdentityStatus.Pending -> R.string.auth_identity_pending
                        HumanIdentityStatus.Revoked -> R.string.auth_identity_revoked
                        HumanIdentityStatus.Unknown -> R.string.auth_identity_unknown_status
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AppSpacing.xs)
                    .clip(RoundedCornerShape(AppRadius.small))
                    .background(palette.primaryContainer)
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm)
            )
        }
        if (errorMessageRes != null) {
            Text(
                text = stringResource(errorMessageRes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = AppSpacing.md)
            )
        }
        AppButton(
            text = if (isLoading) "" else stringResource(R.string.auth_logout),
            onClick = onLogout,
            enabled = !isLoading,
            fillMaxWidth = true,
            leadingIcon = if (isLoading) {
                { CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) }
            } else null
        )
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            .padding(AppSpacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink
        )
        Text(
            text = stringResource(bodyRes),
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = AppSpacing.md)
        )
        if (errorMessageRes != null) {
            Text(
                text = stringResource(errorMessageRes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = AppSpacing.md)
            )
        }
        AppButton(
            text = if (isLoading) "" else stringResource(primaryActionLabelRes),
            onClick = onRetry,
            enabled = !isLoading,
            fillMaxWidth = true,
            leadingIcon = if (isLoading) {
                { CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) }
            } else null
        )
        if (showLogoutAction) {
            Spacer(Modifier.height(AppSpacing.md))
            AppButton(
                text = stringResource(R.string.auth_logout),
                onClick = onLogout,
                enabled = !isLoading,
                variant = AppButtonVariant.Ghost,
                fillMaxWidth = true
            )
        }
    }
}

// helpers
@Composable
private fun ErrorBanner(text: String) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadius.small))
            .background(palette.error.copy(alpha = 0.06f))
            .border(AppDimens.borderWidth, palette.error.copy(alpha = 0.28f), RoundedCornerShape(AppRadius.small))
            .padding(AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Text(text = "ℹ", color = palette.error)
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = palette.error)
    }
}

@Composable
private fun LabelRow(label: String, tag: String) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
        Text(text = tag, style = MaterialTheme.typography.bodySmall, color = palette.inkQuaternary)
    }
}

@Composable
private fun LoginInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    password: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    invalid: Boolean = false
) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(AppRadius.small)
    val border = if (invalid) palette.error else palette.line
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppDimens.inputHeight)
            .clip(shape)
            .background(palette.card)
            .border(AppDimens.borderWidth, border, shape)
            .padding(horizontal = AppSpacing.mdPlus),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(text = placeholder, style = MaterialTheme.typography.bodyMedium, color = palette.inkQuaternary)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = AppFontFamily.sans,
                        fontSize = 13.sp,
                        color = palette.ink,
                        textDirection = if (keyboardType == KeyboardType.Email || keyboardType == KeyboardType.Phone || keyboardType == KeyboardType.Password) TextDirection.Ltr else TextDirection.Content
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    visualTransformation = if (password && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
                    cursorBrush = SolidColor(palette.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailingIcon != null) {
                Spacer(Modifier.width(AppSpacing.sm))
                trailingIcon()
            }
        }
    }
}

@Composable
private fun OrDivider() {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = palette.line)
        Text(text = stringResource(R.string.auth_or), style = MaterialTheme.typography.labelSmall, color = palette.inkQuaternary, fontFamily = AppFontFamily.mono)
        HorizontalDivider(modifier = Modifier.weight(1f), color = palette.line)
    }
}

@Composable
private fun OutlinedAuthButton(text: String, onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppDimens.buttonHeight)
            .clip(RoundedCornerShape(AppRadius.small))
            .background(palette.card)
            .border(AppDimens.borderWidth, palette.line, RoundedCornerShape(AppRadius.small))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = palette.ink)
    }
}

@Composable
private fun Stepper() {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepCircle(number = "1", active = true, label = stringResource(R.string.auth_step_data), palette = palette)
        Box(Modifier.width(24.dp).height(1.dp).background(palette.line))
        StepCircle(number = "2", active = false, label = stringResource(R.string.auth_step_email), palette = palette)
        Box(Modifier.width(24.dp).height(1.dp).background(palette.line))
        StepCircle(number = "3", active = false, label = stringResource(R.string.auth_step_identity), palette = palette)
    }
}

@Composable
private fun StepCircle(number: String, active: Boolean, label: String, palette: com.alumniconnect.ai.core.designsystem.token.AppPalette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (active) palette.primary else palette.card)
                .border(AppDimens.borderWidth, if (active) palette.primary else palette.inkQuaternary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = number, color = if (active) Color.White else palette.inkQuaternary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = if (active) palette.primary else palette.inkQuaternary, modifier = Modifier.padding(top = AppSpacing.xxs))
    }
}

@Composable
private fun StepRow(number: String, title: String, subtitle: String) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Text(text = number, color = palette.brassOnContainer, fontFamily = AppFontFamily.mono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = palette.ink)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
        }
    }
}

private fun errorMessageResource(error: AuthUiError): Int = when (error) {
    AuthUiError.InvalidCredentials -> R.string.auth_error_login_banner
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