package com.alumniconnect.ai.feature.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.designsystem.component.AppButton
import com.alumniconnect.ai.core.designsystem.component.AppButtonSize
import com.alumniconnect.ai.core.designsystem.component.AppButtonVariant
import com.alumniconnect.ai.core.designsystem.component.AppCard
import com.alumniconnect.ai.core.designsystem.component.AppCardVariant
import com.alumniconnect.ai.core.designsystem.component.AppEmptyState
import com.alumniconnect.ai.core.designsystem.component.AppErrorView
import com.alumniconnect.ai.core.designsystem.component.AppLoadingIndicator
import com.alumniconnect.ai.core.designsystem.component.AppStatusChip
import com.alumniconnect.ai.core.designsystem.component.AppStatusTone
import com.alumniconnect.ai.core.designsystem.component.AppTextField
import com.alumniconnect.ai.core.designsystem.component.AppTopBar
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppPalette
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.AppTextStyles
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.AppLocalization
import com.alumniconnect.ai.core.localization.appString
import com.alumniconnect.ai.core.localization.localizedResources
import com.alumniconnect.ai.core.theme.AlumniConnectTheme

/**
 * شاشة العرض التقني لنظام التصميم — للتطوير فقط.
 *
 * ليه موجودة؟ عشان نراجع الهوية المستخرجة (ألوان، خطوط، مكوّنات، اتجاهين) على
 * جهاز حقيقي في شاشة واحدة، بدل بناء شاشة منتج كاملة. مستقلة تماماً عن الباك إند
 * ومش بتظهر في تنقّل الإصدار الإنتاجي: [com.alumniconnect.ai.core.navigation.AppNavHost]
 * بيسجّلها لما `BuildConfig.DEBUG` فقط.
 *
 * ممنوع تتحوّل لشاشة منتج: مفيش نصوص منتج حقيقية هنا، ومفيش أي بيانات شبكة.
 */
@Composable
fun DesignSystemShowcase(
    language: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        AppTopBar(
            title = appString(R.string.design_showcase_title),
            onBack = onBack,
            showDivider = true
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.screenGutter),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xlPlus)
        ) {
            ShowcaseSection(title = appString(R.string.showcase_language_section)) {
                LanguageSwitcher(
                    currentLanguage = language,
                    onLanguageSelected = onLanguageSelected
                )
            }

            ShowcaseSection(title = appString(R.string.showcase_colors_section)) {
                ColourSwatches(palette = palette)
            }

            ShowcaseSection(title = appString(R.string.showcase_typography_section)) {
                TypographySamples()
            }

            ShowcaseSection(title = appString(R.string.showcase_components_section)) {
                ButtonSamples()
                Spacer(modifier = Modifier.height(AppSpacing.lg))
                FieldSamples()
                Spacer(modifier = Modifier.height(AppSpacing.lg))
                CardSamples()
                Spacer(modifier = Modifier.height(AppSpacing.lg))
                ChipSamples()
                Spacer(modifier = Modifier.height(AppSpacing.lg))
                FeedbackSamples()
            }

            ShowcaseSection(title = appString(R.string.showcase_direction_section)) {
                DirectionSample(language = AppLanguage.ARABIC)
                Spacer(modifier = Modifier.height(AppSpacing.lg))
                DirectionSample(language = AppLanguage.ENGLISH)
            }
        }
    }
}

@Composable
private fun ShowcaseSection(title: String, content: @Composable () -> Unit) {
    val palette = LocalAppPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.mdPlus)) {
        Text(
            text = title,
            style = AppTextStyles.eyebrow,
            color = palette.inkTertiary
        )
        content()
    }
}

@Composable
private fun LanguageSwitcher(
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
        AppButton(
            text = appString(R.string.app_language_arabic),
            onClick = { onLanguageSelected(AppLanguage.ARABIC) },
            variant = if (currentLanguage == AppLanguage.ARABIC) {
                AppButtonVariant.Primary
            } else {
                AppButtonVariant.Secondary
            },
            modifier = Modifier.weight(1f)
        )
        AppButton(
            text = appString(R.string.app_language_english),
            onClick = { onLanguageSelected(AppLanguage.ENGLISH) },
            variant = if (currentLanguage == AppLanguage.ENGLISH) {
                AppButtonVariant.Primary
            } else {
                AppButtonVariant.Secondary
            },
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * كل ألوان الهوية كما هي في [AppPalette]، بأسماء الرموز نفسها المستخدمة في
 * التصميم — الأسماء تقنية وليست نصوص واجهة للمستخدم.
 */
@Composable
private fun ColourSwatches(palette: AppPalette) {
    val swatches = listOf(
        "ink" to palette.ink,
        "inkSecondary" to palette.inkSecondary,
        "inkTertiary" to palette.inkTertiary,
        "inkQuaternary" to palette.inkQuaternary,
        "paper" to palette.paper,
        "paperSecondary" to palette.paperSecondary,
        "card" to palette.card,
        "line" to palette.line,
        "lineSubtle" to palette.lineSubtle,
        "primary" to palette.primary,
        "primaryBright" to palette.primaryBright,
        "primaryContainer" to palette.primaryContainer,
        "brass" to palette.brass,
        "brassLight" to palette.brassLight,
        "brassContainer" to palette.brassContainer,
        "success" to palette.success,
        "error" to palette.error,
        "info" to palette.info,
        "onInk" to palette.onInk,
        "onInkMuted" to palette.onInkMuted,
        "brassOnContainer" to palette.brassOnContainer,
        "brassOnDarkAccent" to palette.brassOnDarkAccent
    )

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        swatches.chunked(2).forEach { rowSwatches ->
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
                rowSwatches.forEach { (label, color) ->
                    ColourSwatch(label = label, color = color, modifier = Modifier.weight(1f))
                }
                if (rowSwatches.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ColourSwatch(label: String, color: Color, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(AppRadius.extraSmall)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(shape)
                .background(color)
                .border(AppDimens.borderWidth, palette.line, shape)
        )
        Text(
            text = label,
            style = AppTextStyles.mono,
            color = palette.inkSecondary
        )
    }
}

@Composable
private fun TypographySamples() {
    val palette = LocalAppPalette.current
    val sample = appString(R.string.showcase_typography_sample)

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        Text(text = sample, style = MaterialTheme.typography.displayLarge, color = palette.ink)
        Text(text = sample, style = MaterialTheme.typography.headlineLarge, color = palette.ink)
        Text(text = sample, style = MaterialTheme.typography.titleLarge, color = palette.ink)
        Text(text = sample, style = MaterialTheme.typography.bodyLarge, color = palette.ink)
        Text(text = sample, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
        Text(text = sample, style = MaterialTheme.typography.labelLarge, color = palette.inkSecondary)
        Text(text = sample, style = MaterialTheme.typography.labelMedium, color = palette.inkTertiary)
        Text(
            text = appString(R.string.showcase_mono_sample),
            style = AppTextStyles.mono,
            color = palette.inkTertiary
        )
    }
}

@Composable
private fun ButtonSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        AppButton(
            text = appString(R.string.showcase_primary_action),
            onClick = {},
            fillMaxWidth = true
        )
        AppButton(
            text = appString(R.string.showcase_secondary_action),
            onClick = {},
            variant = AppButtonVariant.Secondary,
            fillMaxWidth = true
        )
        AppButton(
            text = appString(R.string.showcase_brass_action),
            onClick = {},
            variant = AppButtonVariant.Brass,
            fillMaxWidth = true
        )
        AppButton(
            text = appString(R.string.showcase_ghost_action),
            onClick = {},
            variant = AppButtonVariant.Ghost,
            fillMaxWidth = true
        )
        AppButton(
            text = appString(R.string.showcase_danger_action),
            onClick = {},
            variant = AppButtonVariant.Danger,
            fillMaxWidth = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.smPlus)) {
            AppButton(
                text = appString(R.string.showcase_disabled_action),
                onClick = {},
                enabled = false,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = appString(R.string.showcase_small_action),
                onClick = {},
                size = AppButtonSize.Small,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FieldSamples() {
    var email by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        AppTextField(
            value = email,
            onValueChange = { email = it },
            label = appString(R.string.showcase_field_label),
            placeholder = appString(R.string.showcase_field_placeholder)
        )
        AppTextField(
            value = "",
            onValueChange = {},
            label = appString(R.string.showcase_field_label),
            placeholder = appString(R.string.showcase_field_placeholder),
            errorMessage = appString(R.string.showcase_field_error)
        )
    }
}

@Composable
private fun CardSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        AppCard(
            title = appString(R.string.showcase_card_title),
            subtitle = appString(R.string.showcase_card_body)
        ) {
            AppStatusChip(text = appString(R.string.showcase_chip_neutral))
        }
        AppCard(variant = AppCardVariant.Ink) {
            Text(
                text = appString(R.string.showcase_card_body),
                style = MaterialTheme.typography.bodyMedium,
                color = LocalAppPalette.current.onInk
            )
        }
    }
}

@Composable
private fun ChipSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            AppStatusChip(text = appString(R.string.showcase_chip_neutral))
            AppStatusChip(
                text = appString(R.string.showcase_chip_success),
                tone = AppStatusTone.Success
            )
            AppStatusChip(
                text = appString(R.string.showcase_chip_warning),
                tone = AppStatusTone.Warning
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            AppStatusChip(
                text = appString(R.string.showcase_chip_error),
                tone = AppStatusTone.Error
            )
            AppStatusChip(
                text = appString(R.string.showcase_chip_info),
                tone = AppStatusTone.Info
            )
            AppStatusChip(
                text = appString(R.string.showcase_chip_ink),
                tone = AppStatusTone.Ink
            )
        }
    }
}

@Composable
private fun FeedbackSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppLoadingIndicator()
        }
        AppEmptyState(
            title = appString(R.string.showcase_empty_title),
            description = appString(R.string.showcase_empty_description)
        )
        AppErrorView(error = AppError.NoInternet, onRetry = {})
    }
}

/**
 * يعرض لغة باتجاهها المستقل عن اللغة الفعّالة للتطبيق.
 *
 * الاتجاه بيتفرض بـ [LocalLayoutDirection]، والنصوص بتتقرأ من موارد اللغة نفسها
 * عبر [localizedResources]، فالعربية بتظهر RTL والإنجليزية LTR جنب بعض في نفس
 * الشاشة — وده اللي بيثبت إن الاتجاه جاي من اللغة مش من الجهاز.
 */
@Composable
private fun DirectionSample(language: AppLanguage) {
    val resources = localizedResources(language)
    val direction = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val titleRes = if (language.isRtl) {
        R.string.showcase_direction_arabic
    } else {
        R.string.showcase_direction_english
    }

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            AppTopBar(
                title = resources.getString(titleRes),
                onBack = {},
                showDivider = true
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppStatusChip(text = resources.getString(R.string.showcase_direction_start))
                Spacer(modifier = Modifier.weight(1f))
                AppStatusChip(text = resources.getString(R.string.showcase_direction_end))
            }
        }
    }
}

@Preview(
    name = "Design system showcase — Arabic RTL",
    locale = "ar",
    showBackground = true,
    widthDp = 380,
    heightDp = 1600
)
@Composable
private fun DesignSystemShowcaseArabicPreview() {
    AppLocalization(language = AppLanguage.ARABIC) {
        AlumniConnectTheme {
            DesignSystemShowcase(
                language = AppLanguage.ARABIC,
                onLanguageSelected = {},
                onBack = {}
            )
        }
    }
}

@Preview(
    name = "Design system showcase — English LTR",
    locale = "en",
    showBackground = true,
    widthDp = 380,
    heightDp = 1600
)
@Composable
private fun DesignSystemShowcaseEnglishPreview() {
    AppLocalization(language = AppLanguage.ENGLISH) {
        AlumniConnectTheme {
            DesignSystemShowcase(
                language = AppLanguage.ENGLISH,
                onLanguageSelected = {},
                onBack = {}
            )
        }
    }
}
