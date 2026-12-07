package com.layzee.finance

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Enkripsi backup memakai AES-256-GCM dengan kunci dari password (PBKDF2-HMAC-SHA256).
 * Format file: [magic "LZF1" (4 byte)][salt (16)][iv (12)][ciphertext+tag]
 * Password salah -> dekripsi gagal (AEADBadTagException) -> restore ditolak.
 */
object CryptoUtils {
    private val MAGIC = byteArrayOf(0x4C, 0x5A, 0x46, 0x31) // "LZF1"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    /** Ukuran minimum file backup terenkripsi yang sah: header 32 byte + tag GCM 16 byte. */
    const val MIN_ENCRYPTED_SIZE = 32 + 16

    fun isEncryptedBackup(data: ByteArray): Boolean {
        if (data.size < MAGIC.size) return false
        return data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)
    }

    fun encrypt(
        plainText: String,
        password: String
    ): ByteArray {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return MAGIC + salt + iv + cipherText
    }

    /** @throws Exception bila password salah atau file rusak */
    fun decrypt(
        data: ByteArray,
        password: String
    ): String {
        require(isEncryptedBackup(data)) { "Bukan file backup terenkripsi" }
        var off = MAGIC.size
        val salt = data.copyOfRange(off, off + SALT_LEN)
        off += SALT_LEN
        val iv = data.copyOfRange(off, off + IV_LEN)
        off += IV_LEN
        val cipherText = data.copyOfRange(off, data.size)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }

    private fun deriveKey(
        password: String,
        salt: ByteArray
    ): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
