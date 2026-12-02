package com.alumniconnect.ai.core.navigation

import java.net.URLEncoder

/**
 * معرّفات المسارات الثابتة لكل الوجهات.
 *
 * الغرض: مصدر واحد للمسارات، عشان الشاشات ما تكتبش نصاً حراً. المسارات دي
 * متوافقة مع خريطة المنتج الموثّقة، والشاشات الفعلية لسه مؤجلة لمراحل لاحقة.
 */
object AppRoutes {
    const val SIGN_IN = "auth/sign-in"
    const val REGISTER = "auth/register"
    const val EMAIL_CONFIRMATION = "auth/email-confirmation"
    const val EMAIL_CONFIRMED = "auth/email-confirmed"

    const val FEED = "feed"
    const val BOOKMARKS = "bookmarks"
    const val OPPORTUNITIES = "opportunities"
    const val PROFILE = "profile"
    const val COMPANY = "company"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"

    /**
     * شاشة العرض التقني لنظام التصميم.
     *
     * ليه مسار منفصل؟ لأنها أداة تحقّق بصري للتطوير فقط، وممنوع تكون جزءاً
     * من تدفّق التنقّل الإنتاجي. مسجّلة في [AppNavHost] لما `BuildConfig.DEBUG`
     * فقط، فمش موجودة أصلاً في إصدار release.
     */
    const val DESIGN_SYSTEM_SHOWCASE = "debug/design-system"

    /** اسم وسيط تفاصيل الفرصة، مشترك بين النمط وبناء المسار. */
    const val ARG_OPPORTUNITY_ID = "opportunityId"

    /** نمط تفاصيل فرصة واحدة، مع وسيط نصي إلزامي. */
    const val OPPORTUNITY_DETAILS_PATTERN = "opportunities/{$ARG_OPPORTUNITY_ID}"

    /** يبني مسار تفاصيل فرصة مع ترميز الوسيط بأمان. */
    fun opportunityDetails(opportunityId: String): String =
        "opportunities/${encodePathSegment(opportunityId)}"

    /** كل المسارات المعروفة، مفيدة في اختبارات التسجيل. */
    val all: Set<String> = setOf(
        SIGN_IN,
        REGISTER,
        EMAIL_CONFIRMATION,
        EMAIL_CONFIRMED,
        FEED,
        BOOKMARKS,
        OPPORTUNITIES,
        PROFILE,
        COMPANY,
        NOTIFICATIONS,
        ADMIN,
        OPPORTUNITY_DETAILS_PATTERN,
        DESIGN_SYSTEM_SHOWCASE
    )
}

/**
 * ترميز مقطع مسار بدون أي اعتماد على Android، فبيتختبر على JVM.
 *
 * `URLEncoder` بيسابق المسافات بـ `+` وده صحيح لاستعلامات فقط،
 * فبنحوّلها إلى `%20` عشان تبقى صالحة كمقطع في المسار.
 */
internal fun encodePathSegment(value: String): String =
    URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
