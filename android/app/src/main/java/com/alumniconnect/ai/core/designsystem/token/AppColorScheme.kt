package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme

/**
 * تحويل لوحة التصميم إلى أدوار Material 3.
 *
 * الملف ده هو المكان الوحيد اللي بيتم فيه ربط ألوان التصميم بأدوار M3.
 * أي شاشة مستقبلية تستخدم `MaterialTheme.colorScheme` أو [LocalAppPalette]
 * وممنوع تكتب `Color(0xFF...)` مباشرة.
 *
 * قرارات مقصودة:
 * - `background` و`surface` = --paper، لأن التصميم بيستخدم نفس الخلفية الرمادية
 *   خلف البطاقات البيضاء (--card) وده اللي بيخلق التباين.
 * - `outline` = --line و`outlineVariant` = --line-2 حسب استخدامات الحدود في التصميم.
 * - `error` = --clay، و`tertiary` = --sky (لون المعلومات).
 */
fun AppPalette.toColorScheme(): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = card,
    primaryContainer = primaryContainer,
    onPrimaryContainer = primary,
    inversePrimary = primaryBright,

    secondary = brass,
    onSecondary = card,
    secondaryContainer = brassContainer,
    onSecondaryContainer = brassOnContainer,

    tertiary = info,
    onTertiary = card,
    tertiaryContainer = primaryContainer,
    onTertiaryContainer = info,

    background = paper,
    onBackground = ink,
    surface = paper,
    onSurface = ink,
    surfaceVariant = paperSecondary,
    onSurfaceVariant = inkTertiary,
    surfaceTint = primary,

    surfaceContainerLowest = card,
    surfaceContainerLow = paper,
    surfaceContainer = paperSecondary,
    surfaceContainerHigh = paperSecondary,
    surfaceContainerHighest = paperSecondary,

    inverseSurface = ink,
    inverseOnSurface = onInk,

    outline = line,
    outlineVariant = lineSubtle,

    error = error,
    onError = card,
    errorContainer = Color0xErrorContainer,
    onErrorContainer = error,

    scrim = ink
)

/** نفس `rgba(190,74,48,.08)` المستخدم كخلفية لأخطاء التصميم. */
private val Color0xErrorContainer = androidx.compose.ui.graphics.Color(0x14BE4A30)
