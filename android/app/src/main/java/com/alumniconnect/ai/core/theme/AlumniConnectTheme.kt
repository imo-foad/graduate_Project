package com.alumniconnect.ai.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.alumniconnect.ai.core.designsystem.token.AlumniLightPalette
import com.alumniconnect.ai.core.designsystem.token.AlumniTypography
import com.alumniconnect.ai.core.designsystem.token.AppPalette
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.designsystem.token.appShapes
import com.alumniconnect.ai.core.designsystem.token.toColorScheme

/**
 * ثيم التطبيق المبني على التصميم المعتمد.
 *
 * الوضع الفاتح فقط هو المعتمد في ملف التصميم (`:root` واحد بدون أي تعريف داكن)،
 * لذلك لا نولّد لوحة داكنة من عندنا ولا نستبدل الهوية.
 *
 * لدعم الوضع الداكن لاحقاً: أضف `AppPalette` داكنة معتمدة في `core/designsystem/token`،
 * ثم اختر بينها وبين [AlumniLightPalette] هنا فقط. كل الشاشات هتتغير تلقائياً لأنها
 * بتقرأ الأدوار من `MaterialTheme` أو [LocalAppPalette].
 */
@Composable
fun AlumniConnectTheme(content: @Composable () -> Unit) {
    val palette: AppPalette = AlumniLightPalette
    val colorScheme = remember(palette) { palette.toColorScheme() }
    val shapes = remember { appShapes() }

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AlumniTypography,
            shapes = shapes,
            content = content
        )
    }
}
