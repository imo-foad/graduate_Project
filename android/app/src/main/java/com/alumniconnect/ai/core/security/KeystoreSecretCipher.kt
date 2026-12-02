package com.alumniconnect.ai.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * تنفيذ [SecretCipher] فوق Android Keystore.
 *
 * ليه GCM؟ لأنه تشفير متماثل مع مصادقة (AEAD): أي تعديل في البيانات المشفّرة
 * بيتكشف وقت الفك ما دام المفتاح في الـ Keystore ومش قابل للتصدير.
 *
 * تنسيق الحمولة: `[12 بايت IV][النص المشفّر + tag]`. طول الـ IV ثابت لخوارزمية GCM،
 * ومخزّن مع كل قيمة، ومش مستخدم أكتر من مرة لنفس المفتاح.
 */
class KeystoreSecretCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : SecretCipher {

    override fun encrypt(plaintext: ByteArray): ByteArray {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, obtainOrCreateKey())
            val iv = cipher.iv
            check(iv.size == GCM_IV_SIZE_BYTES) { "Unexpected GCM IV size: ${iv.size}" }
            iv + cipher.doFinal(plaintext)
        } catch (e: SecureStorageException) {
            throw e
        } catch (e: Exception) {
            throw SecureStorageException("Failed to encrypt credentials", e)
        }
    }

    override fun decrypt(payload: ByteArray): ByteArray {
        if (payload.size <= GCM_IV_SIZE_BYTES) {
            // بيانات قصيرة جداً معناها إن القيمة اتعدلت أو اتكتبت بشكل ناقص.
            throw SecureStorageException("Encrypted credentials payload is truncated")
        }
        return try {
            val iv = payload.copyOfRange(0, GCM_IV_SIZE_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_SIZE_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, obtainOrCreateKey(), GCMParameterSpec(GCM_TAG_SIZE_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (e: KeyPermanentlyInvalidatedException) {
            // المفتاح بقى غير صالح (مثلاً تغيّر قفل الشاشة). بنمسح المفتاح التالف
            // ونرجّع فشل واضح بدل ما نكرر المحاولة على نفس المفتاح.
            deleteKeyIfPresent()
            throw SecureStorageException("Credential encryption key was invalidated", e)
        } catch (e: SecureStorageException) {
            throw e
        } catch (e: Exception) {
            throw SecureStorageException("Failed to decrypt credentials", e)
        }
    }

    /**
     * يمسح مفتاح التشفير نهائياً؛ بيتنادى بعد تسجيل الخروج أو عند فشل المفتاح.
     *
     * الفشل بيتحوّل لاستثناء [SecureStorageException] بدل ما يتجاهله، لأن
     * تسجيل الخروج لازم يتأكد من إبطال المفتاح قبل ما يُعتبر ناجحاً.
     */
    override fun invalidateKey() {
        deleteKeyIfPresent()
    }

    private fun obtainOrCreateKey(): SecretKey {
        val keyStore = loadKeyStore()
        (keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                // المفتاح مش بيتطلب إنه يتصدّر خارج المنصة، ولا يتحفظ في نسخة احتياطية.
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun deleteKeyIfPresent() {
        try {
            val keyStore = loadKeyStore()
            if (keyStore.containsAlias(keyAlias)) keyStore.deleteEntry(keyAlias)
        } catch (e: SecureStorageException) {
            throw e
        } catch (e: Exception) {
            throw SecureStorageException("Failed to invalidate credential encryption key", e)
        }
    }

    private fun loadKeyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    companion object {
        const val DEFAULT_KEY_ALIAS: String = "alumni_connect_session_tokens"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_SIZE_BITS = 128
        private const val GCM_IV_SIZE_BYTES = 12
    }
}
