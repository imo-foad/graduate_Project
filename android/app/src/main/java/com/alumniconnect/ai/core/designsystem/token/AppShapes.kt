package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * أنصاف الأقطار المستخرجة من متغيّرات التصميم:
 * `--r1:4px --r2:10px --r3:14px --r4:22px`.
 *
 * بنستخدمها كما هي بدون تقريب، لأن التصميم نفسه بيعتمد على تدرّج واضح
 * بين العناصر الصغيرة (شرائح 4) والعناصر التفاعلية (أزرار/حقول 10)
 * والبطاقات (14) والأسطح الكبيرة مثل الألواح والحوارات (22).
 */
object AppRadius {
    /** --r1: شرائح الحالة والأرقام الصغيرة. */
    val extraSmall = 4.dp

    /** --r2: أزرار، حقول إدخال، صفوف مقسّمة. */
    val small = 10.dp

    /** --r3: البطاقات والأسطح الافتراضية. */
    val medium = 14.dp

    /** --r4: الألواح والحوارات. */
    val large = 22.dp

    /** شارة صغيرة داخل التصميم تستخدم 3px صريحة. */
    val badge = 3.dp

    /** زر صغير (`.btn.sm`) يستخدم 7px. */
    val smallButton = 7.dp

    /** مقطع التحكم (`.seg`) يستخدم 9px. */
    val segmented = 9.dp

    /** الحروف المربعة (`.ava.sq`) تستخدم 11px. */
    val avatarSquare = 11.dp
}

/** خرائط M3: الحقول الصغيرة تأخذ --r2، والكبيرة --r4. */
fun appShapes(): Shapes = Shapes(
    extraSmall = RoundedCornerShape(AppRadius.extraSmall),
    small = RoundedCornerShape(AppRadius.small),
    medium = RoundedCornerShape(AppRadius.medium),
    large = RoundedCornerShape(AppRadius.large),
    extraLarge = RoundedCornerShape(AppRadius.large)
)
