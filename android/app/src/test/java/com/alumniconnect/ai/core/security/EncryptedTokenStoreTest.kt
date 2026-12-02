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
