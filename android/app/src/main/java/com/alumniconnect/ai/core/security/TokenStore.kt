package com.alumniconnect.ai.core.security

import com.alumniconnect.ai.domain.model.AccountTokens

/**
 * عقد تخزين التوكن بأمان.
 *
 * كل عمليات التخزين معلّقة (suspend) لأن التشفير وفك التشفير على Keystore
 * عمليات مكلفة نسبياً، وممنوع تشغيلها على الـ main thread.
 */
interface TokenStore {
    /** يرجّع الجلسة المحفوظة، أو `null` لو مفيش جلسة أو البيانات غير قابلة للفك. */
    suspend fun read(): AccountTokens?

    /** يحفظ الجلسة مشفّرة، ويستبدل أي جلسة سابقة. */
    suspend fun save(tokens: AccountTokens)

    /** يمسح الجلسة المحفوظة. */
    suspend fun clear()
}
