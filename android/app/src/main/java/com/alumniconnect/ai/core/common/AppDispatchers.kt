package com.alumniconnect.ai.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * مؤشرات الـ dispatchers كواجهة، عشان الاختبارات تشغّل الكود بشكل حتمي
 * من غير ما نعتمد على `Dispatchers.IO` الحقيقي.
 */
interface AppDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

class DefaultAppDispatchers : AppDispatchers {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
