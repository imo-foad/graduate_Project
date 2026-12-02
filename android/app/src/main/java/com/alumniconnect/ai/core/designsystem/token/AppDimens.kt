package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * أبعاد المكوّنات المستخرجة مباشرة من التصميم.
 *
 * القيم دي بتتكرر في كل الشاشات المعتمدة، فأي شاشة جديدة لازم تستخدمها
 * بدل ما تعرّف أرقامها الخاصة (اللي بتسبب اختلاف ارتفاع الأزرار بين الشاشات).
 */
object AppDimens {
    /** `.btn` — ارتفاع الزر الأساسي. */
    val buttonHeight: Dp = 46.dp

    /** `.btn.sm` — ارتفاع الزر الصغير. */
    val smallButtonHeight: Dp = 32.dp

    /** `.inp` — ارتفاع حقل الإدخال. */
    val inputHeight: Dp = 45.dp

    /** `.bar` — ارتفاع الشريط العلوي. */
    val topBarHeight: Dp = 54.dp

    /** `.ibtn` — مساحة لمس زر الأيقونة (التصميم 36 + هامش الراحة). */
    val iconButtonSize: Dp = 48.dp

    /** `.ibtn .i` — حجم أيقونة الشريط العلوي. */
    val topBarIconSize: Dp = 21.dp

    /** `.i` — أيقونة عامة. */
    val iconSize: Dp = 22.dp

    /** `.chev` — سهم الانتقال. */
    val chevronSize: Dp = 15.dp

    /** `.ava` — الحرف/الصورة الرمزية الافتراضية. */
    val avatarSize: Dp = 40.dp

    /** `.ava.lg` — الصورة الرمزية الكبيرة. */
    val avatarLargeSize: Dp = 66.dp

    /** `.ava.sm` — الصورة الرمزية الصغيرة. */
    val avatarSmallSize: Dp = 30.dp

    /** `--line` — سماكة الحد الافتراضية. */
    val borderWidth: Dp = 1.dp

    /** الحد الأدنى الرسمي لهدف اللمس في Android — أعلى من ارتفاع الزر الصغير. */
    val minTouchTarget: Dp = 48.dp

    /** `.prog` — سماكة شريط التقدم. */
    val progressTrackHeight: Dp = 4.dp
}
