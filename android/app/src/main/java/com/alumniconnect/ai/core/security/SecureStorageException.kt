package com.alumniconnect.ai.core.security

/**
 * فشل في التخزين المحمي للاعتماد.
 *
 * النوع ده مقصود إنه منفصل عن أخطاء الشبكة: فشل التخزين معناه إن الجلسة مش آمنة،
 * ولازم المستخدم يعرف إنه هيسجّل الدخول تاني بدل ما نوهمه إن كل حاجة تمام.
 */
class SecureStorageException(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)
