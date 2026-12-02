package com.alumniconnect.ai.core.common.error

/**
 * خطأ التطبيق الموحّد.
 *
 * فكرة التصميم: الشاشات مش بتتعامل مع الاستثناءات الأصلية ولا مع أكواد HTTP،
 * بتتعامل مع النوع ده بس. عشان كده مفيش هنا أي رسالة جاهزة للمستخدم، ولا أي تفصيلة
 * داخلية من الباك إند؛ الترجمة لرسائل العرض بتحصل في طبقة العرض عن طريق
 * [com.alumniconnect.ai.core.common.error.messageRes].
 *
 * [code] هو كود ثابت وصريح راجع من عقد الباك إند (مثال: GRADUATE_PROFILE_REQUIRED)،
 * وبنستخدمه للتفريعات المنطقية فقط، وممنوع نعرضه للمستخدم.
 */
sealed class AppError {
    /** لا يوجد اتصال بالشبكة أصلاً. */
    data object NoInternet : AppError()

    /** فشل تحليل اسم النطاق (DNS)، وغالباً مشكلة شبكة عند المستخدم. */
    data object DnsFailure : AppError()

    /** انتهت مهلة الاتصال أو الطلب. */
    data object ConnectionTimeout : AppError()

    /** السيرفر غير متاح أو رفض الاتصال. */
    data object ServerUnavailable : AppError()

    /** 400/422 — المدخلات غير صحيحة حسب تحقق الباك إند. */
    data class Validation(val code: String? = null) : AppError()

    /** 401 — لا توجد جلسة صالحة، والمطلوب إعادة تسجيل الدخول. */
    data object Unauthorized : AppError()

    /** 403 — الجلسة صالحة لكن الصلاحية غير كافية. */
    data class Forbidden(val code: String? = null) : AppError()

    /** 404 — المورد غير موجود. */
    data class NotFound(val code: String? = null) : AppError()

    /** 409 — تعارض مع حالة موجودة، مثل بريد مسجّل مسبقاً. */
    data class Conflict(val code: String? = null) : AppError()

    /** 429 — تجاوز حد الطلبات، مع مدة انتظار إن أوضحها الباك إند. */
    data class RateLimited(val retryAfterSeconds: Long? = null) : AppError()

    /** 5xx — خطأ من جهة السيرفر. */
    data class ServerError(val statusCode: Int) : AppError()

    /** الاستجابة مش مطابقة للعقد، أو فشل تحليل JSON. */
    object MalformedResponse : AppError()

    /** فشل آمن في التخزين المحمي (Keystore/التشفير). */
    object SecureStorage : AppError()

    /** أي حالة أخرى غير مصنفة. */
    object Unknown : AppError()
}
