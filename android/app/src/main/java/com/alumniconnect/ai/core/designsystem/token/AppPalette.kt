package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * الهوية اللونية المستخرجة من التصميم المعتمد (Alumni_Connect_AI_redesign.html).
 *
 * المصدر: متغيّرات CSS في `:root` — لم نخترع أي لون. كل قيمة هنا مأخوذة حرفياً
 * من ملف التصميم، عدا [brassContainer] الذي يمثّل `rgba(176,130,44,.1)` بعد إزالة الشفافية.
 *
 * الأسماء الأصلية في التصميم بين قوسين بجانب كل خاصية لسهولة المراجعة.
 */
@Immutable
data class AppPalette(
    /** --ink: العناوين والنص الأساسي ولوحات الغلاف الداكنة. */
    val ink: Color,
    /** --ink-2: نص أساسي مخفف. */
    val inkSecondary: Color,
    /** --ink-3: نص ثانوي/وصفي. */
    val inkTertiary: Color,
    /** --ink-4: نص معطّل أو توضيحي خفيف. */
    val inkQuaternary: Color,
    /** --paper: خلفية الشاشة. */
    val paper: Color,
    /** --paper-2: خلفية عناصر ثابتة مثل الحروف الرمزية. */
    val paperSecondary: Color,
    /** --card: خلفية البطاقات. */
    val card: Color,
    /** --line: حدود العناصر. */
    val line: Color,
    /** --line-2: حدود داخلية خفيفة. */
    val lineSubtle: Color,
    /** --blue: اللون الأساسي للعلامة وأزرار الإجراء الرئيسي. */
    val primary: Color,
    /** --blue-2: درجة أفتح من الأساسي للعناصر المضيئة. */
    val primaryBright: Color,
    /** --blue-bg: خلفية تظليل زرقاء خفيفة. */
    val primaryContainer: Color,
    /** --brass: اللون الثانوي (نحاسي) للتمييز والمؤشرات. */
    val brass: Color,
    /** --brass-l: نحاسي فاتح للنص على الخلفيات الداكنة. */
    val brassLight: Color,
    /** --brass-bg: تظليل نحاسي شفاف بقيمة 10%. */
    val brassContainer: Color,
    /** --sage: حالة نجاح. */
    val success: Color,
    /** --clay: حالة خطأ. */
    val error: Color,
    /** --sky: حالة معلومات. */
    val info: Color,
    /** #EFF4FA: نص على خلفية --ink. */
    val onInk: Color,
    /** #F5F1E6: نص ثانوي على خلفية --ink. */
    val onInkMuted: Color,
    /** #7E5F1D: نص النحاسي الغامق المستخدم في شرائح التحذير. */
    val brassOnContainer: Color,
    /** #8FC0EA: نص الإيبرو على الغلاف الداكن. */
    val brassOnDarkAccent: Color
)

/** لوحة التصميم المعتمد الوحيدة في المرحلة صفر. */
val AlumniLightPalette: AppPalette = AppPalette(
    ink = Color(0xFF0F2540),
    inkSecondary = Color(0xFF3B4C61),
    inkTertiary = Color(0xFF72849A),
    inkQuaternary = Color(0xFFA3B1C2),
    paper = Color(0xFFF3F6FA),
    paperSecondary = Color(0xFFE4EAF2),
    card = Color(0xFFFFFFFF),
    line = Color(0xFFD7E0EA),
    lineSubtle = Color(0xFFEAF0F6),
    primary = Color(0xFF1E5A99),
    primaryBright = Color(0xFF2E86CE),
    primaryContainer = Color(0xFFE9F2FA),
    brass = Color(0xFFB0822C),
    brassLight = Color(0xFFE2C07A),
    brassContainer = Color(0x1AB0822C),
    success = Color(0xFF1C7A5E),
    error = Color(0xFFBE4A30),
    info = Color(0xFF2C6E9E),
    onInk = Color(0xFFEFF4FA),
    onInkMuted = Color(0xFFF5F1E6),
    brassOnContainer = Color(0xFF7E5F1D),
    brassOnDarkAccent = Color(0xFF8FC0EA)
)
