package com.alumniconnect.ai.data.repository

import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.security.SecureStorageException
import com.alumniconnect.ai.core.security.TokenStore
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.domain.model.TokenExpiry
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
 *
 * [clock] هو الوقت الوحيد المستخدم في قرارات الانتهاء، فمفيش أي اعتماد على
 * `System.currentTimeMillis` هنا، والاختبارات بتحدد الوقت بشكل حتمي.
 */
class DefaultSessionRepository(
    private val tokenStore: TokenStore,
    private val clock: AppClock
) : SessionRepository {

    private val _state = MutableStateFlow<SessionState>(SessionState.SignedOut)
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    private val mutex = Mutex()

    override suspend fun restore() {
        mutex.withLock {
            val tokens = try {
                tokenStore.read()
            } catch (e: SecureStorageException) {
                // القيمة غير القابلة للفك بتتشال جوه [TokenStore] نفسه؛ الحالة
                // مسجّلة خروج ومفيش توكن قديم هيتحوّل للشبكة.
                null
            }
            _state.value = stateFor(tokens)
        }
    }

    override suspend fun save(tokens: AccountTokens) {
        mutex.withLock {
            val nextState = stateFor(tokens)
            if (nextState is SessionState.SignedOut) {
                // لا جلسة قابلة للاستخدام (توكن فاضي، أو منتهي بلا refresh token):
                // مفيش معنى نحفظ اعتماد مش هيتقدر يستخدم.
                _state.value = SessionState.SignedOut
                tokenStore.clear()
                return
            }
            tokenStore.save(tokens)
            _state.value = nextState
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            // الحالة أولاً وقبل الحذف: حتى لو الحذف الدائم فشل، مفيش توكن قديم
            // هيتحوّل لطلب جديد، والفشل بيتحوّل للمتصل بدل ما نعالجه بصمت.
            _state.value = SessionState.SignedOut
            tokenStore.clear()
        }
    }

    override suspend fun currentAccessToken(): String? = mutex.withLock {
        when (val current = _state.value) {
            SessionState.SignedOut -> null
            is SessionState.RefreshRequired -> null
            is SessionState.Authenticated -> when (
                current.tokens.expiryState(clock.nowEpochSeconds())
            ) {
                TokenExpiry.Valid -> current.tokens.accessToken
                // التوكن مش صالح للاستخدام: بنحدّث الحالة (تجديد مطلوب لو فيه
                // refresh token) ونرجّع null بدل ما نبعث توكن منتهي/غير موثوق.
                TokenExpiry.Expired, TokenExpiry.Unknown -> {
                    _state.value = stateFor(current.tokens)
                    null
                }
            }
        }
    }

    /**
     * يحوّل التوكنات لحالة جلسة حسب صلاحيتها الحقيقية عند [clock].
     *
     * توكن منتهي مع refresh token صالح بيبقى [SessionState.RefreshRequired]،
     * مش [SessionState.SignedOut]، لأن refresh token لسه قابل للاستخدام.
     */
    private fun stateFor(tokens: AccountTokens?): SessionState {
        if (tokens == null || !tokens.isUsable()) return SessionState.SignedOut
        return when (tokens.expiryState(clock.nowEpochSeconds())) {
            TokenExpiry.Valid -> SessionState.Authenticated(tokens)
            TokenExpiry.Expired, TokenExpiry.Unknown ->
                if (tokens.hasRefreshToken()) {
                    SessionState.RefreshRequired(tokens)
                } else {
                    SessionState.SignedOut
                }
        }
    }
}
