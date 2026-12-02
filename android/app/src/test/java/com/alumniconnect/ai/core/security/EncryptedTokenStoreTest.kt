package com.alumniconnect.ai.core.security

import com.alumniconnect.ai.core.common.AppDispatchers
import com.alumniconnect.ai.domain.model.AccountTokens
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EncryptedTokenStoreTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val dispatchers = FakeDispatchers(dispatcher)
    private val storage = InMemorySecureKeyValueStore()

    @Test
    fun savedTokensCanBeReadBack() = runTest(dispatcher) {
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)
        val tokens = AccountTokens(
            accessToken = "access-token-value",
            refreshToken = "refresh-token-value",
            expiresAtEpochSeconds = 1_800_000_000
        )

        store.save(tokens)

        assertEquals(tokens, store.read())
    }

    @Test
    fun storedPayloadNeverContainsPlaintextTokens() = runTest(dispatcher) {
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)

        store.save(AccountTokens(accessToken = "super-secret-access", refreshToken = "super-secret-refresh"))

        val persisted = storage.values.values.single()
        assertFalse(persisted.contains("super-secret-access"))
        assertFalse(persisted.contains("super-secret-refresh"))
    }

    @Test
    fun missingValueReadsAsNoSession() = runTest(dispatcher) {
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)

        assertNull(store.read())
    }

    @Test
    fun corruptPayloadFailsSafelyAndIsRemoved() = runTest(dispatcher) {
        storage.write("session_tokens_v1", "not-valid-base64-!!!")
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)

        val failure = runCatching { store.read() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertTrue(storage.values.isEmpty())
    }

    @Test
    fun decryptFailureFailsSafelyAndIsRemoved() = runTest(dispatcher) {
        storage.write("session_tokens_v1", "YWJjZGVmZ2hpamts")
        val store = EncryptedTokenStore(storage, AlwaysFailingCipher(), dispatchers)

        val failure = runCatching { store.read() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertTrue(storage.values.isEmpty())
    }

    @Test
    fun clearRemovesStoredCredentials() = runTest(dispatcher) {
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)
        store.save(AccountTokens(accessToken = "token"))

        store.clear()

        assertTrue(storage.values.isEmpty())
        assertNull(store.read())
    }

    @Test
    fun emptyAccessTokenIsRejected() = runTest(dispatcher) {
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)

        val failure = runCatching { store.save(AccountTokens(accessToken = " ")) }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(storage.values.isEmpty())
    }

    @Test
    fun storageWriteFailureIsReportedAsSecureStorageError() = runTest(dispatcher) {
        val store = EncryptedTokenStore(FailingSecureKeyValueStore(), ReversingCipher(), dispatchers)

        val failure = runCatching { store.save(AccountTokens(accessToken = "token")) }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
    }

    @Test
    fun clearInvalidatesTheEncryptionKey() = runTest(dispatcher) {
        val cipher = InvalidatableCipher()
        val store = EncryptedTokenStore(storage, cipher, dispatchers)
        store.save(AccountTokens(accessToken = "token"))

        store.clear()

        assertTrue(cipher.invalidated)
    }

    @Test
    fun removalFailureIsReportedAfterCleanupAttempt() = runTest(dispatcher) {
        val store = EncryptedTokenStore(FailingRemovalSecureKeyValueStore(), ReversingCipher(), dispatchers)

        val failure = runCatching { store.clear() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
    }

    @Test
    fun keyIsInvalidatedEvenWhenRemovalFails() = runTest(dispatcher) {
        val cipher = InvalidatableCipher()
        val store = EncryptedTokenStore(FailingRemovalSecureKeyValueStore(), cipher, dispatchers)

        runCatching { store.clear() }

        assertTrue(cipher.invalidated)
    }

    @Test
    fun restartAfterSuccessfulLogoutDoesNotRestoreTheSession() = runTest(dispatcher) {
        val store = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)
        store.save(AccountTokens(accessToken = "token"))
        store.clear()

        val restarted = EncryptedTokenStore(storage, ReversingCipher(), dispatchers)

        assertNull(restarted.read())
    }

    @Test
    fun restartAfterFailedCleanupDoesNotRestoreTheSession() = runTest(dispatcher) {
        // الحذف فشل والحمولة القديمة لسه في التخزين، لكن المفتاح اتبطّل — فمش
        // ممكن الحمولة دي تتحوّل لجلسة شغالة بعد إعادة تشغيل التطبيق.
        val cipher = InvalidatableCipher()
        val failingStorage = KeepValueOnRemoveFailureStore()
        val store = EncryptedTokenStore(failingStorage, cipher, dispatchers)
        store.save(AccountTokens(accessToken = "token"))

        val cleanupFailure = runCatching { store.clear() }.exceptionOrNull()

        assertTrue(cleanupFailure is SecureStorageException)
        assertTrue(failingStorage.values.isNotEmpty())

        val restarted = EncryptedTokenStore(failingStorage, cipher, dispatchers)
        val readFailure = runCatching { restarted.read() }.exceptionOrNull()
        val secondFailure = runCatching { restarted.read() }.exceptionOrNull()

        assertTrue(readFailure is SecureStorageException)
        // الحذف التاني فشل كمان، فالحمولة لسه موجودة — لكنها غير قابلة للفك
        // بالمفتاح المبطّل، فمش ممكن تتحوّل لجلسة شغالة في أي إعادة تشغيل.
        assertTrue(secondFailure is SecureStorageException)
        assertTrue(failingStorage.values.isNotEmpty())
    }
}

private class FakeDispatchers(private val dispatcher: CoroutineDispatcher) : AppDispatchers {
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
}

private class InMemorySecureKeyValueStore : SecureKeyValueStore {
    val values = mutableMapOf<String, String>()

    override fun read(key: String): String? = values[key]

    override fun write(key: String, value: String) {
        values[key] = value
    }

    override fun remove(key: String) {
        values.remove(key)
    }
}

private class FailingSecureKeyValueStore : SecureKeyValueStore {
    override fun read(key: String): String? = null
    override fun write(key: String, value: String) {
        throw SecureStorageException("disk unavailable")
    }

    override fun remove(key: String) = Unit
}

private class FailingRemovalSecureKeyValueStore : SecureKeyValueStore {
    override fun read(key: String): String? = null
    override fun write(key: String, value: String) = Unit
    override fun remove(key: String) {
        throw SecureStorageException("disk unavailable")
    }
}

/** بيحاكي prefs اللي بترفض الحذف بس مش بتضيّع القيمة القديمة. */
private class KeepValueOnRemoveFailureStore : SecureKeyValueStore {
    val values = mutableMapOf<String, String>()

    override fun read(key: String): String? = values[key]

    override fun write(key: String, value: String) {
        values[key] = value
    }

    override fun remove(key: String) {
        throw SecureStorageException("disk unavailable")
    }
}

/**
 * بديل اختباري بسيط للتشفير (عكس البايتات) — مش تشفير إنتاجي،
 * والغرض فقط التحقق من تدفق التخزين. التشفير الحقيقي هو [KeystoreSecretCipher].
 */
private class ReversingCipher : SecretCipher {
    override fun encrypt(plaintext: ByteArray): ByteArray = plaintext.reversedArray()

    override fun decrypt(payload: ByteArray): ByteArray = payload.reversedArray()
}

private class AlwaysFailingCipher : SecretCipher {
    override fun encrypt(plaintext: ByteArray): ByteArray =
        throw SecureStorageException("key invalidated")

    override fun decrypt(payload: ByteArray): ByteArray =
        throw SecureStorageException("key invalidated")
}

/** تشفير بيتتبطّل فعلاً، عشان نتحقق من سلوك المفتاح بعد تسجيل الخروج. */
private class InvalidatableCipher : SecretCipher {
    private val delegate = ReversingCipher()

    var invalidated: Boolean = false
        private set

    override fun encrypt(plaintext: ByteArray): ByteArray {
        if (invalidated) throw SecureStorageException("key invalidated")
        return delegate.encrypt(plaintext)
    }

    override fun decrypt(payload: ByteArray): ByteArray {
        if (invalidated) throw SecureStorageException("key invalidated")
        return delegate.decrypt(payload)
    }

    override fun invalidateKey() {
        invalidated = true
    }
}
