package com.alumniconnect.ai.core.network

/**
 * مصدر التوكن الحالي للطلبات المحمية.
 *
 * الواجهة صغيرة عمداً: الطبقة دي هي الحد الوحيد اللي الشبكة تعرفه عن الجلسة،
 * فمفيش أي اعتماد على تنفيذ الجلسة أو على Supabase مباشرة.
 */
fun interface AccessTokenProvider {
    /** يرجّع التوكن الصالح، أو `null` لو مفيش جلسة نشطة. */
    suspend fun accessToken(): String?
}
