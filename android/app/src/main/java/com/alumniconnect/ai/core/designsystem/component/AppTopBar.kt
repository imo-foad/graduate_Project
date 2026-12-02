package com.alumniconnect.ai.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.designsystem.token.AppDimens
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.localization.appString

/**
 * الشريط العلوي المشترك (`.bar`، ارتفاع 54dp).
 *
 * سهم الرجوع بيستخدم أيقونة `autoMirrored` فبيتقلب تلقائياً في العربية،
 * ومفيش أي حساب يدوي للاتجاه هنا.
 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    showDivider: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val palette = LocalAppPalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppDimens.topBarHeight)
                .padding(start = AppSpacing.mdPlus, end = AppSpacing.mdPlus),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(AppDimens.iconButtonSize)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = appString(R.string.action_back),
                        tint = palette.ink,
                        modifier = Modifier.size(AppDimens.topBarIconSize)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onBack != null) AppSpacing.xs else AppSpacing.xs)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }

        if (showDivider) {
            HorizontalDivider(thickness = AppDimens.borderWidth, color = palette.lineSubtle)
        }
    }
}
