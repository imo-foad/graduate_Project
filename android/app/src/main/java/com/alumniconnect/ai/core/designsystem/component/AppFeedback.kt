package com.alumniconnect.ai.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.common.error.messageRes
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.localization.appString

/**
 * مؤشر التحميل المشترك.
 * اللون من دور primary في الثيم، فمفيش لون صريح هنا.
 */
@Composable
fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = color,
        strokeWidth = 2.dp
    )
}

/**
 * عرض خطأ موحّد.
 *
 * بياخد [AppError] التقني ويحوّله لرسالة مترجمة عبر [messageRes]،
 * فمفيش أي استثناء أو نص داخلي بيوصل للمستخدم.
 */
@Composable
fun AppErrorView(
    error: AppError,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.mdPlus)
    ) {
        Text(
            text = appString(R.string.error_title),
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = appString(error.messageRes()),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            AppButton(
                text = appString(R.string.action_retry),
                onClick = onRetry,
                variant = AppButtonVariant.Secondary
            )
        }
    }
}

/**
 * حالة فراغ مشتركة (لا توجد بيانات بعد / لا نتائج).
 * النصوص بتيجي من الشاشة، عشان كل شاشة تعبّر عن حالتها بدقة.
 */
@Composable
fun AppEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.screenGutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        if (icon != null) {
            Box(contentAlignment = Alignment.Center) { icon() }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink,
            textAlign = TextAlign.Center
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            AppButton(text = actionLabel, onClick = onAction, variant = AppButtonVariant.Secondary)
        }
    }
}

/**
 * حاوية أيقونة مشتركة (مربع/دائرة بخلفية خفيفة).
 *
 * موجودة في التصميم بأشكال متعددة (`.ava` و`.lbl` وأيقونات البطاقات)،
 * والغرض توحيد المقاس والخلفية بدل تكرار Box في كل شاشة.
 */
@Composable
fun AppIconContainer(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    shape: Shape = RoundedCornerShape(AppRadius.small),
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
        content = content
    )
}

