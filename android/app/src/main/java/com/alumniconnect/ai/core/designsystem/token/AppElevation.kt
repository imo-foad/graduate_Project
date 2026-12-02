package com.alumniconnect.ai.core.designsystem.token

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * الظلال.
 *
 * التصميم بيستخدم ظلين CSS مركّبين:
 * `--sh: 0 1px 2px rgba(15,37,64,.05), 0 18px 34px -24px rgba(15,37,64,.4)`
 * `--sh-sheet: 0 -18px 44px -26px rgba(15,37,64,.5)`
 *
 * Compose مش بيقبل ظلين في نفس الوقت على نفس العنصر، والتحويل الرياضي لظل CSS
 * ليس مطابقة تامة. عشان كده القيم دي تقريب مبني على الأثر البصري (انتشار واسع
 * وكثافة منخفضة)، وهي موثّقة كتقريب مقصود وليس قيمة مؤكدة من التصميم.
 */
object AppElevation {
    /** بدون ظل — العناصر المسطحة والصفوف الفاصلة. */
    val none: Dp = 0.dp

    /** تقريب `--sh` للبطاقات والأسطح البارزة. */
    val card: Dp = 6.dp

    /** تقريب `--sh-sheet` للألواح المنبثقة من الأسفل. */
    val sheet: Dp = 18.dp
}
