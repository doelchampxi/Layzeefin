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
    private const val KEY_PIN_LENGTH = "lock_pin_length"
    private const val KEY_LOCK_FAILED = "lock_failed_attempts"
    private const val KEY_LOCK_EPISODES = "lock_episodes"
    private const val KEY_LOCK_UNTIL = "lock_until_ms"

    // Format baru: "pbkdf2$iterasi$saltBase64$hashBase64" (salt acak 16 byte per PIN)
    private const val PREFIX = "pbkdf2"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    // Nilai ini adalah bahan input PBKDF2 untuk semua PIN yang sudah tersimpan;
    // mengubah nilainya membuat PIN yang ada tidak bisa diverifikasi lagi.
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

    fun hasPin(context: Context): Boolean {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, null)
        return saved != null
    }

    internal fun isPbkdf2Format(saved: String): Boolean = saved.startsWith("$PREFIX\$")

    /** Hash tersimpan bukan format pbkdf2 = peninggalan format lama pra-PBKDF2. */
    fun hasLegacyPin(context: Context): Boolean {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, null)
        return saved != null && !isPbkdf2Format(saved)
    }

    /** Panjang PIN tersimpan (0 = belum tercatat, PIN dari sebelum fitur ini ada). */
    fun pinLength(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_PIN_LENGTH, 0)
    }

    fun lockoutRemainingMs(context: Context): Long {
        val state = lockoutState(context)
        return PinLockout.remainingMs(state, System.currentTimeMillis())
    }

    private fun lockoutState(context: Context): PinLockout.State {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PinLockout.State(
            failedAttempts = prefs.getInt(KEY_LOCK_FAILED, 0),
            episodes = prefs.getInt(KEY_LOCK_EPISODES, 0),
            lockedUntilMs = prefs.getLong(KEY_LOCK_UNTIL, 0L)
        )
    }

    private fun saveLockoutState(
        context: Context,
        state: PinLockout.State
    ) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LOCK_FAILED, state.failedAttempts)
            .putInt(KEY_LOCK_EPISODES, state.episodes)
            .putLong(KEY_LOCK_UNTIL, state.lockedUntilMs)
            .apply()
    }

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
            .putInt(KEY_PIN_LENGTH, pin.length)
            .remove(KEY_LOCK_FAILED)
            .remove(KEY_LOCK_EPISODES)
            .remove(KEY_LOCK_UNTIL)
            .apply()
    }

    fun checkPin(
        context: Context,
        pin: String
    ): Boolean {
        val now = System.currentTimeMillis()
        val state = lockoutState(context)
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, null)
        // Format lama (SHA-256 tanpa salt) tidak lagi diterima; hash seperti itu
        // dibersihkan paksa saat aplikasi mulai supaya pemilik membuat PIN baru.
        val verifiable = !PinLockout.isLocked(state, now) && saved != null && isPbkdf2Format(saved)
        val ok = verifiable && verifyPbkdf2(saved!!, pin)
        if (verifiable) {
            saveLockoutState(
                context,
                if (ok) PinLockout.onSuccess(state) else PinLockout.onFailure(state, now)
            )
            // Migrasi PIN lama: panjang PIN tercatat pada keberhasilan pertama;
            // sesudah itu cek hanya berjalan di angka terakhir (PinCheckPolicy).
            if (ok) {
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                if (prefs.getInt(KEY_PIN_LENGTH, 0) != pin.length) {
                    prefs.edit().putInt(KEY_PIN_LENGTH, pin.length).apply()
                }
            }
        }
        return ok
    }

    fun clearPin(context: Context) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_LENGTH)
            .remove(KEY_LOCK_FAILED)
            .remove(KEY_LOCK_EPISODES)
            .remove(KEY_LOCK_UNTIL)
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
}
