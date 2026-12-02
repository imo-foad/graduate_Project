package com.alumniconnect.ai.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alumniconnect.ai.core.common.DefaultAppDispatchers
import com.alumniconnect.ai.domain.model.AccountTokens
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.Base64
import java.util.UUID
import javax.crypto.SecretKey

/**
 * اختبارات حقيقية لتخزين الاعتماد على جهاز/محاكي.
 *
 * ليه instrumentation؟ لأن اختبارات الـ JVM بتستخدم تشفير وهمي، ومش بتثبت إن
 * Android Keystore الحقيقي بيشتغل. الاختبار ده بيستخدم نفس التنفيذ الإنتاجي
 * ([KeystoreSecretCipher] و[EncryptedTokenStore] و[SharedPreferencesSecureKeyValueStore])
 * مع ملف تفضيلات ومفتاح Keystore معزولين لكل اختبار، وبينظّفهم بعده.
 */
@RunWith(AndroidJUnit4::class)
class KeystoreCredentialStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferencesName = "test_secure_credentials_${UUID.randomUUID()}"
    private val keyAlias = "test_credentials_key_${UUID.randomUUID()}"
    private val dispatchers = DefaultAppDispatchers()

    private lateinit var preferences: SharedPreferences
    private lateinit var store: EncryptedTokenStore

    @Before
    fun setUp() {
        preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        store = EncryptedTokenStore(
            storage = SharedPreferencesSecureKeyValueStore(preferences),
            cipher = KeystoreSecretCipher(keyAlias = keyAlias),
            dispatchers = dispatchers
        )
    }

    @After
    fun tearDown() {
        context.deleteSharedPreferences(preferencesName)
        deleteTestKeyIfPresent()
    }

    @Test
    fun roundTripEncryptsAndReadsBackTheSameTokens() = runBlocking {
        val tokens = sampleTokens()

        store.save(tokens)

        assertEquals(tokens, store.read())
    }

    @Test
    fun keyIsAGeneratedAesKeystoreKey() = runBlocking {
        store.save(sampleTokens())

        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = keyStore.getEntry(keyAlias, null) as KeyStore.SecretKeyEntry
        val key: SecretKey = entry.secretKey

        assertEquals("AES", key.algorithm)
        assertNull("Android Keystore secret keys must not be exportable", key.format)
        assertNull("Android Keystore secret keys must not expose encoded key bytes", key.encoded)
    }

    @Test
    fun plaintextTokensAreNeverPersisted() = runBlocking {
        val tokens = sampleTokens()

        store.save(tokens)

        val persistedValues = preferences.all.values.filterIsInstance<String>()
        assertEquals(1, persistedValues.size)
        assertTrue(!persistedValues.single().contains(tokens.accessToken))
        assertTrue(!persistedValues.single().contains(tokens.refreshToken ?: "unused"))
    }

    @Test
    fun tamperedCiphertextCannotBeDecrypted() = runBlocking {
        store.save(sampleTokens())
        val rawKey = preferences.all.keys.single()
        val envelope = preferences.all.getValue(rawKey) as String
        val tampered = Base64.getDecoder().decode(envelope)
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex] + 1).toByte()

        preferences.edit()
            .putString(rawKey, Base64.getEncoder().encodeToString(tampered))
            .commit()

        val failure = runCatching { store.read() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertTrue(preferences.all.isEmpty())
    }

    @Test
    fun clearRemovesPersistedCredentials() = runBlocking {
        store.save(sampleTokens())

        store.clear()

        assertTrue(preferences.all.isEmpty())
        assertNull(store.read())
    }

    @Test
    fun oldCredentialCannotBeRecoveredAfterSuccessfulCleanup() = runBlocking {
        store.save(sampleTokens())
        val rawKey = preferences.all.keys.single()
        val staleEnvelope = preferences.all.getValue(rawKey) as String

        store.clear()
        assertTrue(preferences.all.isEmpty())

        // كتابة الحمولة القديمة تاني بمحاكاة نسخ قديم من الملف.
        preferences.edit().putString(rawKey, staleEnvelope).commit()
        val failure = runCatching { store.read() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertNull(store.read())
    }

    @Test
    fun unavailableKeyPreventsDecryptionAndTheNextSaveUsesANewKey() = runBlocking {
        store.save(sampleTokens())
        deleteTestKeyIfPresent()

        val failure = runCatching { store.read() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)

        val next = AccountTokens(accessToken = "next-access", refreshToken = "next-refresh")
        store.save(next)
        assertEquals(next, store.read())
    }

    @Test
    fun blankAccessTokenIsRejectedWithoutPersistingAnything() = runBlocking {
        val failure = runCatching {
            store.save(AccountTokens(accessToken = " "))
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertTrue(preferences.all.isEmpty())
    }

    private fun sampleTokens() = AccountTokens(
        accessToken = "keystore-access-${UUID.randomUUID()}",
        refreshToken = "keystore-refresh-${UUID.randomUUID()}",
        expiresAtEpochSeconds = System.currentTimeMillis() / MILLIS_PER_SECOND + 3_600
    )

    private fun deleteTestKeyIfPresent() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) keyStore.deleteEntry(keyAlias)
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MILLIS_PER_SECOND = 1_000L
    }
}
