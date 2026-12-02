package com.alumniconnect.ai.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppElevation
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette

/** `.card` (بيضاء بحد رمادي) و`.card.ink` (داكنة). */
enum class AppCardVariant { Surface, Ink }

/**
 * بطاقة مشتركة: حشو 14dp، حد 1dp، نصف قطر 14dp حسب التصميم.
 *
 * الظل تقريب مقصود لظل CSS المركّب (انظر [AppElevation]) وليس قيمة مؤكدة.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    variant: AppCardVariant = AppCardVariant.Surface,
    title: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val palette = LocalAppPalette.current
    val isInk = variant == AppCardVariant.Ink
    val shape = RoundedCornerShape(AppRadius.medium)
    val border = if (isInk) null else BorderStroke(AppDimens.borderWidth, palette.line)

    val cardContent: @Composable ColumnScope.() -> Unit = {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isInk) palette.onInk else palette.ink
            )
        }
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(AppSpacing.xxs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isInk) palette.onInkMuted else palette.inkTertiary
            )
        }
        if (title != null || subtitle != null) {
            Spacer(modifier = Modifier.height(AppSpacing.md))
        }
        content()
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = if (isInk) palette.ink else palette.card,
            contentColor = if (isInk) palette.onInk else palette.ink,
            shadowElevation = AppElevation.card,
            border = border
        ) {
            Column(modifier = Modifier.padding(AppSpacing.lg), content = cardContent)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = if (isInk) palette.ink else palette.card,
            contentColor = if (isInk) palette.onInk else palette.ink,
            shadowElevation = AppElevation.card,
            border = border
        ) {
            Column(modifier = Modifier.padding(AppSpacing.lg), content = cardContent)
        }
    }
}
