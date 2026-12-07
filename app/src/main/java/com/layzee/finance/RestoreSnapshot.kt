package com.layzee.finance

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.SecureRandom

/**
 * Snapshot pengaman sebelum restore: salinan data saat ini (JSON backup) yang
 * dienkripsi dengan password acak sekali pakai dan disimpan di cache internal.
 * Dipakai untuk "Kembalikan data sebelum restore" di Settings. Password snapshot
 * disimpan di SharedPreferences aplikasi — perlindungannya setara dengan data
 * aplikasi lain di HP (bukan pengganti enkripsi backup oleh user).
 */
object RestoreSnapshot {
    private const val PREF = "layzee_finance_restore_pref"
    private const val KEY_PASSWORD = "snapshot_password"
    private const val KEY_TIME = "snapshot_time_millis"
    private const val FILE_NAME = "restore_snapshot.lzenc"
    private const val PASSWORD_LENGTH = 32
    private const val PASSWORD_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

    fun hasSnapshot(context: Context): Boolean {
        if (!File(context.cacheDir, FILE_NAME).exists()) return false
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE).contains(KEY_PASSWORD)
    }

    /** Tulis snapshot; false bila gagal (pemanggil tidak boleh menggagalkan restore). */
    fun save(
        context: Context,
        json: String
    ): Boolean = try {
        val password = generatePassword()
        val bytes = CryptoUtils.encrypt(json, password)
        File(context.cacheDir, FILE_NAME).writeBytes(bytes)
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PASSWORD, password)
            .putLong(KEY_TIME, System.currentTimeMillis())
            .commit()
        true
    } catch (e: IOException) {
        Log.w("RestoreSnapshot", "Gagal menyimpan snapshot", e)
        false
    } catch (e: GeneralSecurityException) {
        Log.w("RestoreSnapshot", "Gagal mengenkripsi snapshot", e)
        false
    }

    /** Baca isi snapshot; null bila tidak ada, rusak, atau password tidak cocok. */
    fun loadJson(context: Context): String? {
        return try {
            val password = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY_PASSWORD, null) ?: return null
            val bytes = File(context.cacheDir, FILE_NAME).readBytes()
            CryptoUtils.decrypt(bytes, password)
        } catch (e: IOException) {
            Log.w("RestoreSnapshot", "Gagal membaca snapshot", e)
            null
        } catch (e: GeneralSecurityException) {
            Log.w("RestoreSnapshot", "Gagal mendekripsi snapshot", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w("RestoreSnapshot", "Snapshot rusak", e)
            null
        }
    }

    fun clear(context: Context) {
        File(context.cacheDir, FILE_NAME).delete()
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun generatePassword(): String {
        val random = SecureRandom()
        return (1..PASSWORD_LENGTH)
            .map { PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)] }
            .joinToString("")
    }
}
