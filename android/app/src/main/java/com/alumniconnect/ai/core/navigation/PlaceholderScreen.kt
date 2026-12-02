package com.alumniconnect.ai.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.designsystem.component.AppButton
import com.alumniconnect.ai.core.designsystem.component.AppTopBar
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.AppTextStyles
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.localization.appString

/**
 * شاشة مؤقتة للتحقق من التنقّل فقط.
 *
 * مقصود ألا تكون شاشة منتج: بسيطة، بلا منطق، وبتتستخدم للتأكد إن المسار
 * والرجوع والوسائط شغالين. هتتبدل بالشاشات المعتمدة في المراحل الجاية.
 */
@Composable
fun PlaceholderScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    showBrand: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    argumentLine: String? = null
) {
    val palette = LocalAppPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.paper)
    ) {
        AppTopBar(title = title, onBack = onBack, showDivider = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.screenGutter),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.mdPlus)
        ) {
            if (showBrand) {
                Text(
                    text = appString(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.ink
                )
            }
            Text(
                text = appString(R.string.foundation_placeholder_message),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkTertiary
            )
            if (argumentLine != null) {
                Text(
                    text = argumentLine,
                    style = AppTextStyles.mono,
                    color = palette.inkSecondary
                )
            }
            if (actionLabel != null && onAction != null) {
                AppButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}
