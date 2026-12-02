package com.alumniconnect.ai.core.security

/**
 * تشفير متماثل مع مصادقة للبيانات الحساسة.
 *
 * التنفيذ الحقيقي [KeystoreSecretCipher] بيستخدم Android Keystore مباشرة،
 * ومفيش أي خوارزمية مكتوبة بإيدينا — بنستخدم واجهات المنصة المعتمدة فقط.
 */
interface SecretCipher {
    /** يشفّر النص ويرجّع الحمولة النهائية (المتجه الابتدائي + النص المشفّر). */
    fun encrypt(plaintext: ByteArray): ByteArray

    /** يفك التشفير، ويرمي [SecureStorageException] لو المفتاح اتغيّر أو البيانات تالفة. */
    fun decrypt(payload: ByteArray): ByteArray
}
