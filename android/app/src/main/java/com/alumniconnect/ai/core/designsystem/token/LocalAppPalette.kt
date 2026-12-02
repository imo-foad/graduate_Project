package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * لوحة التصميم متاحة لأي مكوّن عبر `LocalAppPalette.current`.
 *
 * استخدمنا `staticCompositionLocalOf` لأن اللوحة ثابتة أثناء عمر التطبيق،
 * وتغييرها (لو أضفنا وضعاً داكناً) يستدعي إعادة تركيب الشجرة بالكامل، وده مقصود.
 */
val LocalAppPalette = staticCompositionLocalOf<AppPalette> {
    error("LocalAppPalette must be provided by AlumniConnectTheme")
}
