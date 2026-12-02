package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.alumniconnect.ai.R

/**
 * عائلات الخطوط المستخدمة في التصميم المعتمد.
 *
 * التصميم بيحمّل: IBM Plex Sans Arabic (النص الأساسي)، IBM Plex Mono (الأرقام
 * والوسوم اللاتينية)، Noto Naskh Arabic (العناوين الكبيرة في الغلاف).
 * الملفات دي موجودة فعلياً في `res/font` ومرخّصة بـ OFL (انظر `licenses/`).
 *
 * مفيش خط بديل هنا: نفس الملفات اللي التصميم بيستدعيها.
 */
object AppFontFamily {
    /** --sans */
    val sans: FontFamily = FontFamily(
        Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
        Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
        Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
    )

    /** --mono */
    val mono: FontFamily = FontFamily(
        Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
        Font(R.font.ibm_plex_mono_medium, FontWeight.Medium)
    )

    /** --naskh: الأوزان الوحيدة المتاحة والمستخدمة 700. */
    val naskh: FontFamily = FontFamily(
        Font(R.font.noto_naskh_arabic_bold, FontWeight.Bold)
    )
}

/**
 * مقياس الخطوط المستخرج من التصميم.
 *
 * القيم بالسنتيمتر البصري (sp) مأخوذة من تعريفات التصميم:
 * `.sp-1` 30/1.35، `.sp-2` 22/1.35، `.sp-3` 17/1.4، `.sp-4` 14/1.7،
 * `.sp-5` 11.5/1.6، `.sp-6` mono 10/0.16em، `.h1s` 23/1.35، `.h2s` 16،
 * `.card .ct` 14/600، `.lede` 12.5/1.7، `.btn` 13.5/600، `.flabel` 11.5/600.
 *
 * قيم `lineHeight` محسوبة من نسب التصميم نفسها (مثال 14 * 1.7 = 23.8 → 24sp)،
 * و`letterSpacing` بوحدة em كما في CSS.
 */
val AlumniTypography: Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = AppFontFamily.naskh,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 40.5.sp
    ),
    displayMedium = TextStyle(
        fontFamily = AppFontFamily.naskh,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 35.sp
    ),
    displaySmall = TextStyle(
        fontFamily = AppFontFamily.naskh,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 31.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.01).em
    ),
    headlineMedium = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.01).em
    ),
    headlineSmall = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    titleMedium = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 25.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 24.sp
    ),
    bodySmall = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 21.sp
    ),
    labelLarge = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 13.5.sp
    ),
    labelMedium = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = AppFontFamily.mono,
        fontWeight = FontWeight.Normal,
        fontSize = 9.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.16.em
    )
).withTrimmedLineHeight()

/**
 * أنماط إضافية موجودة في التصميم ولا يقابلها دور في Material 3
 * (الوسوم أحادية المسافة، وأرقام المقاييس، والنص الرمادي الثانوي).
 * منفصلة عن [Typography] لأن M3 عنده 15 دوراً فقط.
 */
object AppTextStyles {
    /** `.eyebrow` — نص لاتيني صغير بأحرف متباعدة على الخلفية الداكنة. */
    val eyebrow = TextStyle(
        fontFamily = AppFontFamily.mono,
        fontSize = 10.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.26.em
    )

    /** `.mono` — نص أحادي المسافة للأرقام والمعرّفات. */
    val mono = TextStyle(
        fontFamily = AppFontFamily.mono,
        fontSize = 10.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.04.em
    )

    /** `.metric b` — رقم مقياس كبير. */
    val metric = TextStyle(
        fontFamily = AppFontFamily.mono,
        fontWeight = FontWeight.Medium,
        fontSize = 26.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.03).em
    )

    /** `.stats b` — رقم إحصائي مصغّر. */
    val stat = TextStyle(
        fontFamily = AppFontFamily.mono,
        fontWeight = FontWeight.Medium,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.02).em
    )

    /** `.lede` — سطر توضيحي تحت العنوان. */
    val lede = TextStyle(
        fontFamily = AppFontFamily.sans,
        fontSize = 12.5.sp,
        lineHeight = 21.sp
    )
}

/**
 * التصميم بيستخدم `line-height` كنسبة بسيطة بدون مساحات إضافية أعلى/أسفل،
 * وMaterial بيضيفها افتراضياً فيقصّ النص العربي. ده بيوحّد السلوك مع CSS.
 */
private fun Typography.withTrimmedLineHeight(): Typography {
    val trim = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None
    )
    fun TextStyle.normalized() = copy(lineHeightStyle = trim)
    return Typography(
        displayLarge = displayLarge.normalized(),
        displayMedium = displayMedium.normalized(),
        displaySmall = displaySmall.normalized(),
        headlineLarge = headlineLarge.normalized(),
        headlineMedium = headlineMedium.normalized(),
        headlineSmall = headlineSmall.normalized(),
        titleLarge = titleLarge.normalized(),
        titleMedium = titleMedium.normalized(),
        titleSmall = titleSmall.normalized(),
        bodyLarge = bodyLarge.normalized(),
        bodyMedium = bodyMedium.normalized(),
        bodySmall = bodySmall.normalized(),
        labelLarge = labelLarge.normalized(),
        labelMedium = labelMedium.normalized(),
        labelSmall = labelSmall.normalized()
    )
}
