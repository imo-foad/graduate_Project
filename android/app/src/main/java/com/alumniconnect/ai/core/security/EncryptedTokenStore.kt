package com.alumniconnect.ai.core.security

import com.alumniconnect.ai.core.common.AppDispatchers
import com.alumniconnect.ai.domain.model.AccountTokens
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.Base64

/**
 * تخزين التوكن بشكل مشفّر.
 *
 * دورة الحياة: JSON ← تشفير AES-GCM ← Base64 ← مخزن خاص بالتطبيق.
 * مفيش أي نص صريح للتوكن في التفضيلات، ومفيش مفاتيح جوّه الكود.
 *
 * لو فك التشفير فشل (مفتاح اتغيّر، أو بيانات تالفة)، بنمسح القيمة التالفة
 * ونرمي [SecureStorageException]، والـ repository بيترجمها لجلسة مسجّلة خروج.
 *
 * [clear] بيتعامل مع الحذف كعملية موثّقة: بيحذف الحمولة، وبيبطل مفتاح التشفير
 * كمان. إبطال المفتاح ضروري لأن حذف التخزين ممكن يفشل؛ من غيره حمولة قديمة
 * متبقية ممكن تتحوّل لجلسة شغالة بعد إعادة تشغيل التطبيق (نفس مفتاح Keystore).
 */
class EncryptedTokenStore(
    private val storage: SecureKeyValueStore,
    private val cipher: SecretCipher,
    private val dispatchers: AppDispatchers,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : TokenStore {

    override suspend fun read(): AccountTokens? = withContext(dispatchers.io) {
        val encoded = storage.read(KEY_TOKEN_ENVELOPE) ?: return@withContext null
        val plaintext = try {
            cipher.decrypt(Base64.getDecoder().decode(encoded))
        } catch (e: IllegalArgumentException) {
            // Base64 غير صالح: البيانات اتعدلت أو اتكتبت بشكل ناقص.
            storage.remove(KEY_TOKEN_ENVELOPE)
            throw SecureStorageException("Stored credentials are corrupted", e)
        } catch (e: SecureStorageException) {
            storage.remove(KEY_TOKEN_ENVELOPE)
            throw e
        }

        try {
            json.decodeFromString<AccountTokens>(plaintext.decodeToString())
        } catch (e: SerializationException) {
            storage.remove(KEY_TOKEN_ENVELOPE)
            throw SecureStorageException("Stored credentials are unreadable", e)
        }
    }

    override suspend fun save(tokens: AccountTokens) = withContext(dispatchers.io) {
        require(tokens.isUsable()) { "Refusing to store empty access token" }
        val plaintext = json.encodeToString(AccountTokens.serializer(), tokens).encodeToByteArray()
        val encrypted = cipher.encrypt(plaintext)
        storage.write(KEY_TOKEN_ENVELOPE, Base64.getEncoder().encodeToString(encrypted))
    }

    override suspend fun clear(): Unit = withContext(dispatchers.io) {
        var failure: SecureStorageException? = null

        try {
            storage.remove(KEY_TOKEN_ENVELOPE)
        } catch (e: SecureStorageException) {
            // بنكمل لإبطال المفتاح حتى لو الحذف فشل، وبعدين بنبلّغ عن الفشل.
            failure = e
        }

        try {
            cipher.invalidateKey()
        } catch (e: SecureStorageException) {
            if (failure == null) failure = e
        }

        if (failure != null) throw failure!!
    }

    private companion object {
        const val KEY_TOKEN_ENVELOPE = "session_tokens_v1"
    }
}
