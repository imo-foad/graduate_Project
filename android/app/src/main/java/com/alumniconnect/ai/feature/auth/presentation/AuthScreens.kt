package com.alumniconnect.ai.feature.auth.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alumniconnect.ai.R
import com.alumniconnect.ai.feature.auth.domain.AuthField
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.HumanIdentityStatus

private val AuthNavy = Color(0xFF12275C)
private val AuthGold = Color(0xFFF2B51F)
private val AuthCanvas = Color(0xFFFAFBFD)
private val AuthOuterCanvas = Color(0xFFFAF9F5)
private val AuthLabel = Color(0xFF6B7590)
private val AuthLine = Color(0xFFD5DBE8)
private val AuthInfoBackground = Color(0xFFE6ECF8)
private val AuthInfoText = Color(0xFF2A3A6A)
private val AuthFontFamily = FontFamily(
    Font(R.font.cairo_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal)
)

@Composable
fun StartupScreen() {
    AuthPage {
        Image(
            painter = painterResource(R.drawable.alumni_connect_campus),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(AuthNavy.copy(alpha = 0.69f), AuthNavy.copy(alpha = 0.90f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 150.dp, start = 18.dp, end = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.alumni_connect_logo),
                contentDescription = stringResource(R.string.auth_institute_name),
                modifier = Modifier.width(150.dp)
            )
            Text(
                text = stringResource(R.string.auth_institute_name),
                color = Color.White,
                textAlign = TextAlign.Center,
                fontSize = 19.sp,
                lineHeight = 28.sp,
                fontFamily = AuthFontFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp)
            )
            Box(
                Modifier
                    .padding(top = 14.dp, bottom = 14.dp)
                    .width(90.dp)
                    .height(2.dp)
                    .background(AuthGold)
            )
            Text(
                text = stringResource(R.string.app_name),
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = stringResource(R.string.auth_start_subtitle),
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontFamily = AuthFontFamily
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(topStartPercent = 60, topEndPercent = 40))
                .background(AuthCanvas)
                .border(
                    width = 6.dp,
                    color = AuthGold,
                    shape = RoundedCornerShape(topStartPercent = 60, topEndPercent = 40)
                )
        )
        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp)
                .size(40.dp),
            color = AuthGold,
            strokeWidth = 4.dp
        )
    }
}

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onCreateAccount: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthPage {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(48.dp).background(AuthNavy))
            HeaderWave()
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.alumni_connect_logo),
                    contentDescription = stringResource(R.string.auth_institute_name),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .width(104.dp)
                )
                Text(
                    text = stringResource(R.string.auth_institute_name),
                    color = AuthNavy,
                    fontFamily = AuthFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.auth_login_title),
                    color = AuthLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AuthFontFamily
                )
                AuthInput(
                    value = state.loginIdentifier,
                    onValueChange = viewModel::updateLoginIdentifier,
                    placeholder = stringResource(R.string.auth_identifier_hint),
                    keyboardType = KeyboardType.Email,
                    leadingSymbol = "✉",
                    invalid = state.invalidField == AuthField.Identifier
                )
                AuthInput(
                    value = state.loginPassword,
                    onValueChange = viewModel::updateLoginPassword,
                    placeholder = stringResource(R.string.auth_password),
                    keyboardType = KeyboardType.Password,
                    password = true,
                    passwordVisible = state.loginPasswordVisible,
                    onTogglePassword = viewModel::toggleLoginPasswordVisibility,
                    leadingSymbol = "▣",
                    invalid = state.invalidField == AuthField.Password
                )
                Button(
                    onClick = viewModel::signIn,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuthNavy,
                        contentColor = Color.White,
                        disabledContainerColor = AuthNavy.copy(alpha = 0.55f)
                    )
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.auth_sign_in),
                            fontFamily = AuthFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.auth_no_account),
                        color = AuthNavy,
                        fontFamily = AuthFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.auth_create_account_link),
                        color = AuthNavy,
                        fontFamily = AuthFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                        modifier = Modifier.clickable(onClick = onCreateAccount).padding(start = 3.dp)
                    )
                }
                state.notice?.let { AuthNoticeMessage(it) }
                state.error?.let { AuthErrorMessage(it) }
            }

            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(topStartPercent = 60, topEndPercent = 40))
                    .border(
                        BorderStroke(5.dp, AuthGold),
                        RoundedCornerShape(topStartPercent = 60, topEndPercent = 40)
                    )
            ) {
                Image(
                    painter = painterResource(R.drawable.alumni_connect_campus),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, AuthNavy.copy(alpha = 0.56f))
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun RegistrationScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthPage {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                AuthTopBar(
                    title = stringResource(R.string.auth_register_title),
                    onBack = onBack
                )
                HeaderWave()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    RegistrationInput(
                        label = stringResource(R.string.auth_full_name),
                        value = state.fullName,
                        onValueChange = viewModel::updateFullName,
                        placeholder = stringResource(R.string.auth_full_name_hint),
                        invalid = state.invalidField == AuthField.FullName
                    )
                    RegistrationInput(
                        label = stringResource(R.string.auth_email),
                        value = state.email,
                        onValueChange = viewModel::updateEmail,
                        placeholder = "name@example.com",
                        keyboardType = KeyboardType.Email,
                        invalid = state.invalidField == AuthField.Email
                    )
                    RegistrationInput(
                        label = stringResource(R.string.auth_phone_optional),
                        value = state.phone,
                        onValueChange = viewModel::updatePhone,
                        placeholder = stringResource(R.string.auth_phone_hint),
                        keyboardType = KeyboardType.Phone,
                        invalid = state.invalidField == AuthField.Phone
                    )
                    RegistrationInput(
                        label = stringResource(R.string.auth_password),
                        value = state.registrationPassword,
                        onValueChange = viewModel::updateRegistrationPassword,
                        placeholder = stringResource(R.string.auth_password_hint),
                        keyboardType = KeyboardType.Password,
                        password = true,
                        passwordVisible = state.registrationPasswordVisible,
                        onTogglePassword = viewModel::toggleRegistrationPasswordVisibility,
                        invalid = state.invalidField == AuthField.Password
                    )
                    RegistrationInput(
                        label = stringResource(R.string.auth_synthetic_id),
                        value = state.syntheticId,
                        onValueChange = viewModel::updateSyntheticId,
                        placeholder = "SYNTH-…",
                        forceLtr = true,
                        invalid = state.invalidField == AuthField.SyntheticId
                    )
                    Text(
                        text = stringResource(R.string.auth_synthetic_id_explanation),
                        color = AuthInfoText,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        fontFamily = AuthFontFamily,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AuthInfoBackground)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    state.error?.let { AuthErrorMessage(it) }
                }
            }

            Button(
                onClick = viewModel::register,
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .height(46.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuthGold,
                    contentColor = AuthNavy,
                    disabledContainerColor = AuthGold.copy(alpha = 0.55f)
                )
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = AuthNavy,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.auth_register_submit),
                        color = AuthNavy,
                        fontFamily = AuthFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun EmailConfirmationScreen(
    viewModel: AuthViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AuthPage {
        Column(Modifier.fillMaxSize()) {
            AuthTopBar(
                title = stringResource(R.string.auth_confirmation_title),
                onBack = onBack
            )
            HeaderWave()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(start = 14.dp, end = 14.dp, top = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFDF1D2)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "✉", color = AuthNavy, fontSize = 40.sp)
                }
                Text(
                    text = stringResource(R.string.auth_confirmation_heading),
                    color = AuthNavy,
                    fontSize = 17.sp,
                    fontFamily = AuthFontFamily,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(
                        R.string.auth_confirmation_body,
                        state.pendingEmail.ifBlank { stringResource(R.string.auth_confirmation_email_fallback) }
                    ),
                    color = AuthNavy,
                    fontSize = 12.sp,
                    lineHeight = 20.sp,
                    fontFamily = AuthFontFamily,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(
                        R.string.auth_resend_attempts,
                        state.resendAttemptsRemaining,
                        5
                    ),
                    color = AuthInfoText,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontFamily = AuthFontFamily,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AuthInfoBackground)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                state.error?.let { AuthErrorMessage(it) }
            }

            OutlinedButton(
                onClick = viewModel::resendConfirmation,
                enabled = !state.isLoading &&
                    state.resendSecondsRemaining == 0 &&
                    state.resendAttemptsRemaining > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 18.dp)
                    .height(46.dp),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, AuthNavy),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = AuthNavy,
                    disabledContentColor = AuthNavy.copy(alpha = 0.60f)
                )
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = AuthNavy,
                        strokeWidth = 2.dp
                    )
                } else {
                    val label = if (state.resendSecondsRemaining > 0) {
                        stringResource(
                            R.string.auth_resend_after,
                            formatCountdown(state.resendSecondsRemaining)
                        )
                    } else {
                        stringResource(R.string.auth_resend)
                    }
                    Text(
                        text = label,
                        fontFamily = AuthFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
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
    AuthPage {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.alumni_connect_logo),
                contentDescription = stringResource(R.string.auth_institute_name),
                modifier = Modifier.width(104.dp)
            )
            Text(
                text = stringResource(R.string.auth_authenticated_title),
                color = AuthNavy,
                fontFamily = AuthFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 22.dp)
            )
            Text(
                text = stringResource(R.string.auth_authenticated_body),
                color = AuthLabel,
                fontFamily = AuthFontFamily,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (identitiesUnavailable) {
                Text(
                    text = stringResource(R.string.auth_identity_unavailable),
                    color = AuthLabel,
                    fontFamily = AuthFontFamily,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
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
                    color = AuthInfoText,
                    fontFamily = AuthFontFamily,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AuthInfoBackground)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            if (errorMessageRes != null) {
                Text(
                    text = stringResource(errorMessageRes),
                    color = Color(0xFFB42318),
                    fontFamily = AuthFontFamily,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Button(
                onClick = onLogout,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp).height(46.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuthNavy,
                    contentColor = Color.White
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Color.White)
                } else {
                    Text(
                        text = stringResource(R.string.auth_logout),
                        fontFamily = AuthFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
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
    AuthPage {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(titleRes),
                color = AuthNavy,
                fontFamily = AuthFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(bodyRes),
                color = AuthLabel,
                fontFamily = AuthFontFamily,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
            if (errorMessageRes != null) {
                Text(
                    text = stringResource(errorMessageRes),
                    color = Color(0xFFB42318),
                    fontFamily = AuthFontFamily,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Button(
                onClick = onRetry,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(46.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuthNavy,
                    contentColor = Color.White
                )
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White)
                else Text(stringResource(primaryActionLabelRes), fontFamily = AuthFontFamily)
            }
            if (showLogoutAction) {
                TextButton(onClick = onLogout, enabled = !isLoading) {
                    Text(stringResource(R.string.auth_logout), color = AuthNavy, fontFamily = AuthFontFamily)
                }
            }
        }
    }
}

@Composable
private fun AuthPage(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthOuterCanvas)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp)
                .height(700.dp)
                .padding(horizontal = 0.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(AuthCanvas)
                .border(2.dp, Color(0xFFCFD5E3), RoundedCornerShape(26.dp)),
            content = content
        )
    }
}

@Composable
private fun AuthTopBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .background(AuthNavy)
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "←",
            color = Color.White,
            fontSize = 20.sp,
            modifier = Modifier.size(width = 24.dp, height = 28.dp).clickable(onClick = onBack),
            textAlign = TextAlign.Center
        )
        Text(
            text = title,
            color = Color.White,
            fontFamily = AuthFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun HeaderWave() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clip(RoundedCornerShape(bottomStart = 50.dp, bottomEnd = 50.dp))
            .background(AuthNavy)
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(5.dp)
                .background(AuthGold)
        )
    }
}

@Composable
private fun RegistrationInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    forceLtr: Boolean = false,
    invalid: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = AuthLabel,
            fontSize = 12.sp,
            fontFamily = AuthFontFamily,
            fontWeight = FontWeight.Bold
        )
        AuthInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            keyboardType = keyboardType,
            height = 40.dp,
            cornerRadius = 14.dp,
            password = password,
            passwordVisible = passwordVisible,
            onTogglePassword = onTogglePassword,
            forceLtr = forceLtr,
            invalid = invalid
        )
    }
}

@Composable
private fun AuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    height: androidx.compose.ui.unit.Dp = 44.dp,
    cornerRadius: androidx.compose.ui.unit.Dp = 22.dp,
    password: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null,
    leadingSymbol: String? = null,
    forceLtr: Boolean = false,
    invalid: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color.White)
            .border(
                width = if (invalid) 1.5.dp else 1.dp,
                color = if (invalid) Color(0xFFE5472B) else AuthLine,
                shape = RoundedCornerShape(cornerRadius)
            )
            .padding(horizontal = if (height == 44.dp) 16.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingSymbol != null) {
            Text(
                text = leadingSymbol,
                color = AuthNavy,
                fontSize = 15.sp,
                fontFamily = AuthFontFamily
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = Color(0xFF9AA3B8),
                    fontSize = if (height == 44.dp) 14.sp else 13.sp,
                    fontFamily = AuthFontFamily
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = AuthNavy,
                    fontFamily = AuthFontFamily,
                    fontSize = if (height == 44.dp) 14.sp else 13.sp,
                    textDirection = if (
                        forceLtr || keyboardType == KeyboardType.Email ||
                        keyboardType == KeyboardType.Phone || keyboardType == KeyboardType.Password
                    ) TextDirection.Ltr else TextDirection.Content
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType
                ),
                visualTransformation = if (password && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                cursorBrush = SolidColor(AuthNavy),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (password && onTogglePassword != null) {
            Text(
                text = if (passwordVisible) "◉" else "◎",
                color = AuthNavy,
                fontSize = 15.sp,
                modifier = Modifier.clickable(onClick = onTogglePassword)
            )
        }
    }
}


@Composable
private fun AuthNoticeMessage(notice: AuthUiNotice) {
    val message = when (notice) {
        AuthUiNotice.AccountAlreadyConfirmed -> R.string.auth_notice_account_already_confirmed
    }
    Text(
        text = stringResource(message),
        color = AuthInfoText,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontFamily = AuthFontFamily,
        textAlign = TextAlign.Start,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AuthInfoBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun AuthErrorMessage(error: AuthUiError) {
    Text(
        text = stringResource(errorMessageResource(error)),
        color = Color(0xFFB42318),
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontFamily = AuthFontFamily,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth()
    )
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
