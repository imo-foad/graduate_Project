package com.alumniconnect.ai.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.designsystem.component.AppButton
import com.alumniconnect.ai.core.designsystem.component.AppButtonSize
import com.alumniconnect.ai.core.designsystem.component.AppButtonVariant
import com.alumniconnect.ai.core.designsystem.component.AppCard
import com.alumniconnect.ai.core.designsystem.component.AppEmptyState
import com.alumniconnect.ai.core.designsystem.component.AppErrorView
import com.alumniconnect.ai.core.designsystem.component.AppIconContainer
import com.alumniconnect.ai.core.designsystem.component.AppLoadingIndicator
import com.alumniconnect.ai.core.designsystem.component.AppStatusChip
import com.alumniconnect.ai.core.designsystem.component.AppStatusTone
import com.alumniconnect.ai.core.designsystem.component.AppTextField
import com.alumniconnect.ai.core.designsystem.component.AppTopBar
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.theme.AlumniConnectTheme

/**
 * معاينات المكوّنات المشتركة.
 *
 * كل معاينة محاطة بالثيم والتعريب، فبتظهر بنفس الخطوط والألوان والاتجاه
 * اللي هتظهر بيهم في التطبيق — ودي أسرع طريقة لمراجعة الالتزام بالتصميم
 * من غير بناء شاشات.
 */
@Preview(name = "Buttons — Arabic RTL", locale = "ar", showBackground = true, widthDp = 340, heightDp = 320)
@Composable
private fun ButtonsArabicPreview() {
    DesignPreview(language = AppLanguage.ARABIC) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
            AppButton(text = "إجراء رئيسي", onClick = {}, fillMaxWidth = true)
            AppButton(
                text = "إجراء ثانوي",
                onClick = {},
                variant = AppButtonVariant.Secondary,
                fillMaxWidth = true
            )
            AppButton(
                text = "إجراء مميّز",
                onClick = {},
                variant = AppButtonVariant.Brass,
                fillMaxWidth = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
                AppButton(text = "صغير", onClick = {}, size = AppButtonSize.Small)
                AppButton(text = "ممكّن", onClick = {}, enabled = false, size = AppButtonSize.Small)
            }
        }
    }
}

@Preview(name = "Buttons — English LTR", locale = "en", showBackground = true, widthDp = 340, heightDp = 320)
@Composable
private fun ButtonsEnglishPreview() {
    DesignPreview(language = AppLanguage.ENGLISH) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
            AppButton(text = "Primary action", onClick = {}, fillMaxWidth = true)
            AppButton(
                text = "Secondary action",
                onClick = {},
                variant = AppButtonVariant.Secondary,
                fillMaxWidth = true
            )
            AppButton(text = "Disabled", onClick = {}, enabled = false, fillMaxWidth = true)
        }
    }
}

@Preview(name = "Card, chip and field — Arabic RTL", locale = "ar", showBackground = true, widthDp = 360, heightDp = 380)
@Composable
private fun CardAndFieldArabicPreview() {
    DesignPreview(language = AppLanguage.ARABIC) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
            AppCard(title = "عنوان البطاقة", subtitle = "وصف مختصر يوضح المحتوى") {
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    AppStatusChip(text = "نشط", tone = AppStatusTone.Success)
                    AppStatusChip(text = "قيد المراجعة", tone = AppStatusTone.Warning)
                    AppStatusChip(text = "مرفوض", tone = AppStatusTone.Error)
                }
            }
            AppCard(variant = com.alumniconnect.ai.core.designsystem.component.AppCardVariant.Ink) {
                Text(
                    text = "بطاقة داكنة — --card.ink",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium
                )
            }
            AppTextField(
                value = "",
                onValueChange = {},
                label = "البريد الإلكتروني",
                placeholder = "name@university.edu"
            )
        }
    }
}

@Preview(name = "Feedback states", showBackground = true, widthDp = 360, heightDp = 420)
@Composable
private fun FeedbackPreview() {
    DesignPreview(language = AppLanguage.ENGLISH) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xl)) {
            AppEmptyState(
                title = "Nothing here yet",
                description = "Shared empty-state component with design tokens."
            )
            AppErrorView(error = AppError.NoInternet, onRetry = {})
            AppIconContainer(modifier = Modifier.size(36.dp), content = { AppLoadingIndicator() })
        }
    }
}

@Preview(name = "Top bar — Arabic RTL", locale = "ar", showBackground = true, widthDp = 360, heightDp = 120)
@Composable
private fun TopBarArabicPreview() {
    DesignPreview(language = AppLanguage.ARABIC) {
        AppTopBar(title = "الفرص", onBack = {}, showDivider = true)
    }
}

@Composable
private fun DesignPreview(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    AppLocalization(language = language) {
        AlumniConnectTheme {
            Column(modifier = Modifier.padding(AppSpacing.lg)) { content() }
        }
    }
}
