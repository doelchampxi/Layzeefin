package com.layzee.finance

import android.content.Context
import android.util.Base64
import android.util.Log
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Kunci aplikasi: "none" (default), "pin", "biometric" (wajib PIN cadangan). */
object AppLockHelper {
    private const val PREFS = "layzee_finance_prefs"
    private const val KEY_MODE = "lock_mode"
    private const val KEY_PIN_HASH = "lock_pin_hash"

    // Format baru: "pbkdf2$iterasi$saltBase64$hashBase64" (salt acak 16 byte per PIN)
    private const val PREFIX = "pbkdf2"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val PEPPER = "dompet-pemalas:"

    fun getMode(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, "none") ?: "none"

    fun setMode(
        context: Context,
        mode: String
    ) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode)
            .apply()
    }

    fun hasPin(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, null) != null

    fun setPin(
        context: Context,
        pin: String
    ) {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(pin, salt, ITERATIONS)
        val stored = "$PREFIX\$$ITERATIONS\$${b64enc(salt)}\$${b64enc(hash)}"
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PIN_HASH, stored)
            .apply()
    }

    fun checkPin(
        context: Context,
        pin: String
    ): Boolean {
        val saved =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, null)
                ?: return false
        return if (saved.startsWith("$PREFIX\$")) {
            verifyPbkdf2(saved, pin)
        } else {
            // Kompatibel mundur: hash lama SHA-256 hex. Kalau cocok, upgrade diam-diam ke format baru.
            val ok =
                MessageDigest.isEqual(
                    saved.toByteArray(),
                    sha256Legacy("$PEPPER$pin").toByteArray()
                )
            if (ok) {
                try {
                    setPin(context, pin)
                } catch (e: Exception) {
                    Log.e("AppLockHelper", "Gagal upgrade format PIN", e)
                }
            }
            ok
        }
    }

    fun clearPin(context: Context) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PIN_HASH)
            .putString(KEY_MODE, "none")
            .apply()
    }

    private fun verifyPbkdf2(
        saved: String,
        pin: String
    ): Boolean {
        return try {
            val parts = saved.split("$")
            if (parts.size != 4 || parts[0] != PREFIX) return false
            val iterations = parts[1].toInt()
            val salt = b64dec(parts[2])
            val expected = b64dec(parts[3])
            val actual = pbkdf2(pin, salt, iterations)
            MessageDigest.isEqual(expected, actual)
        } catch (e: Exception) {
            Log.e("AppLockHelper", "Verifikasi PIN gagal", e)
            false
        }
    }

    private fun pbkdf2(
        pin: String,
        salt: ByteArray,
        iterations: Int
    ): ByteArray {
        val spec = PBEKeySpec("$PEPPER$pin".toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun b64enc(b: ByteArray): String = Base64.encodeToString(b, Base64.NO_WRAP)

    private fun b64dec(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)

    /** Hash lama (pra-PBKDF2): SHA-256 hex tanpa salt unik. Hanya untuk migrasi. */
    private fun sha256Legacy(s: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }
}
