package com.alumniconnect.ai.data.repository

import com.alumniconnect.ai.core.security.SecureStorageException
import com.alumniconnect.ai.core.security.TokenStore
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.domain.model.accessTokenOrNull
import com.alumniconnect.ai.domain.repository.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * التنفيذ الافتراضي للجلسة.
 *
 * [state] هو المصدر الوحيد للحقيقة في الذاكرة، و[TokenStore] مسؤول عن البقاء بعد
 * إعادة تشغيل التطبيق. بنستخدم [Mutex] عشان تسلسل عمليات القراءة/الكتابة/المسح:
 * من غير قفل، مسح الجلسة أثناء حفظها ممكن يسيب توكن قديم في التخزين.
 *
 * كل الفشل في التخزين المؤمّن بيتحول لجلسة مسجّلة خروج بدل ما نرجّع توكن
 * مش مضمون — الأمان أهم من تجربة "تبدو شغالة".
 */
class DefaultSessionRepository(
    private val tokenStore: TokenStore
) : SessionRepository {

    private val _state = MutableStateFlow<SessionState>(SessionState.SignedOut)
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    private val mutex = Mutex()

    override suspend fun restore() {
        mutex.withLock {
            _state.value = try {
                val tokens = tokenStore.read()
                if (tokens != null && tokens.isUsable()) {
                    SessionState.Authenticated(tokens)
                } else {
                    SessionState.SignedOut
                }
            } catch (e: SecureStorageException) {
                // القيمة التالفة اتمسحت أصلاً في الـ store؛ بنأكد التنظيف ونكمل مسجّل خروج.
                runCatching { tokenStore.clear() }
                SessionState.SignedOut
            }
        }
    }

    override suspend fun save(tokens: AccountTokens) {
        if (!tokens.isUsable()) {
            clear()
            return
        }
        mutex.withLock {
            tokenStore.save(tokens)
            _state.value = SessionState.Authenticated(tokens)
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            runCatching { tokenStore.clear() }
            _state.value = SessionState.SignedOut
        }
    }

    override suspend fun currentAccessToken(): String? =
        mutex.withLock { _state.value.accessTokenOrNull() }
}
