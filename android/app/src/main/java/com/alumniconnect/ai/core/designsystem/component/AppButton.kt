package com.alumniconnect.ai.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppPalette
import com.alumniconnect.ai.core.designsystem.token.AppRadius
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette

/**
 * أنماط الأزرار الموجودة فعلياً في التصميم المعتمد:
 * `.btn.pri` و`.btn` الافتراضي و`.btn.brass` و`.btn.ghost` و`.btn.danger`.
 */
enum class AppButtonVariant {
    /** `.btn.pri` — إجراء رئيسي واحد في الشاشة. */
    Primary,

    /** `.btn` الافتراضي — خلفية بيضاء وحد رمادي. */
    Secondary,

    /** `.btn.brass` — إجراء تمييزي (نحاسي). */
    Brass,

    /** `.btn.ghost` — بدون خلفية ولا حد. */
    Ghost,

    /** `.btn.danger` — إجراء تدميري. */
    Danger
}

/** `.btn` (46px) و`.btn.sm` (32px). */
enum class AppButtonSize { Regular, Small }

@Immutable
private data class AppButtonVisuals(
    val container: Color,
    val content: Color,
    val border: Color
)

/**
 * زر مشترك واحد لكل الشاشات.
 *
 * استخدمنا `Row` + `clickable` بدل `Button` من Material لأن `Button` بيفرض
 * حداً أدنى للارتفاع (48dp) وده بيكسر ارتفاع التصميم المعتمد (46dp / 32dp).
 * الدور (Role.Button) موجود، فالوصولية محفوظة.
 *
 * المسافات الداخلية أفقية فقط لأن الارتفاع ثابت من التصميم، و`padding`
 * بيتعامل مع `start/end` حسب اتجاه التخطيط تلقائياً.
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AppButtonVariant = AppButtonVariant.Primary,
    size: AppButtonSize = AppButtonSize.Regular,
    enabled: Boolean = true,
    fillMaxWidth: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    val visuals = buttonVisuals(variant = variant, enabled = enabled, palette = palette)
    val isSmall = size == AppButtonSize.Small
    val shape = RoundedCornerShape(if (isSmall) AppRadius.smallButton else AppRadius.small)
    val height = if (isSmall) AppDimens.smallButtonHeight else AppDimens.buttonHeight
    val textStyle = if (isSmall) {
        MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp)
    } else {
        MaterialTheme.typography.labelLarge
    }

    Row(
        modifier = modifier
            .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
            .height(height)
            .clip(shape)
            .background(visuals.container)
            .border(AppDimens.borderWidth, visuals.border, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (isSmall) 11.dp else AppSpacing.xl),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(modifier = Modifier.width(if (isSmall) 5.dp else 7.dp))
        }
        Text(
            text = text,
            style = textStyle,
            color = visuals.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun buttonVisuals(
    variant: AppButtonVariant,
    enabled: Boolean,
    palette: AppPalette
): AppButtonVisuals {
    if (!enabled) {
        // `.btn.dis`
        return AppButtonVisuals(
            container = palette.paperSecondary,
            content = palette.inkTertiary,
            border = palette.line
        )
    }
    return when (variant) {
        AppButtonVariant.Primary -> AppButtonVisuals(palette.primary, palette.card, palette.primary)
        AppButtonVariant.Secondary -> AppButtonVisuals(palette.card, palette.ink, palette.line)
        AppButtonVariant.Brass -> AppButtonVisuals(palette.brass, palette.card, palette.brass)
        AppButtonVariant.Ghost -> AppButtonVisuals(Color.Transparent, palette.inkSecondary, Color.Transparent)
        AppButtonVariant.Danger ->
            AppButtonVisuals(Color.Transparent, palette.error, palette.error.copy(alpha = 0.34f))
    }
}
