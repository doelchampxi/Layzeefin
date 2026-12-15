package com.layzee.finance

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Password backup tersimpan terenkripsi (rencana 19 §4.4, dipakai bersama
 * rencana 20). SATU penyimpanan untuk auto backup + Backup Cepat.
 *
 * MasterKey AES256_GCM TANPA autentikasi user — backup harus bisa jalan
 * saat HP terkunci tengah malam; kunci yang menuntut autentikasi akan
 * membuat Worker gagal setiap malam. Password TIDAK PERNAH ditulis ke
 * prefs biasa, log, atau nama file.
 *
 * Peringatan jujur (juga tampil di UI): siapa pun yang memegang HP yang
 * sudah terbuka + file backupnya bisa membuka file itu. Fitur ini opt-in
 * sadar; backup manual (password hanya di kepala) tetap ada.
 */
class AutoBackupPasswordStore(private val prefs: SharedPreferences) {
    companion object {
        const val PREF_NAME = "layzee_finance_autobackup_pw"
        private const val KEY_PASSWORD = "password"

        /** Jalur produksi: EncryptedSharedPreferences + Keystore. */
        fun create(context: Context): AutoBackupPasswordStore {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val prefs = EncryptedSharedPreferences.create(
                context,
                PREF_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            return AutoBackupPasswordStore(prefs)
        }
    }

    /** null bila belum pernah disimpan. Melempar bila Keystore tak terbaca. */
    fun load(): String? = prefs.getString(KEY_PASSWORD, null)

    fun save(password: String) {
        prefs.edit { putString(KEY_PASSWORD, password) }
    }

    fun clear() {
        prefs.edit { remove(KEY_PASSWORD) }
    }
}
