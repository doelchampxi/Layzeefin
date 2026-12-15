package com.layzee.finance

import android.content.Context
import android.util.Log
import androidx.core.content.edit

/** Alasan gagal terakhir auto/cepat backup (rencana 19 §4.7). Disimpan sebagai nama enum. */
enum class AutoBackupFailureReason {
    NO_PASSWORD,
    NO_FOLDER,
    FOLDER_UNREACHABLE,
    WRITE_FAILED,
    ENCRYPT_FAILED,
    PASSWORD_UNREADABLE
}

/** Teks ramah user untuk alasan gagal (bukan kode enum) — dipakai status + notifikasi. */
fun AutoBackupFailureReason.stringRes(): Int = when (this) {
    AutoBackupFailureReason.NO_PASSWORD -> R.string.set_auto_fail_no_password
    AutoBackupFailureReason.NO_FOLDER -> R.string.set_auto_fail_no_folder
    AutoBackupFailureReason.FOLDER_UNREACHABLE -> R.string.set_auto_fail_folder
    AutoBackupFailureReason.WRITE_FAILED -> R.string.set_auto_fail_write
    AutoBackupFailureReason.ENCRYPT_FAILED -> R.string.set_auto_fail_encrypt
    AutoBackupFailureReason.PASSWORD_UNREADABLE -> R.string.set_auto_fail_pw_unreadable
}

/** Status bersama auto backup + Backup Cepat (rencana 19 §4.7, dipakai rencana 20). */
data class AutoBackupStatus(
    val enabled: Boolean = false,
    val folderUri: String = "",
    val lastSuccessMillis: Long = 0L,
    val lastFileName: String = "",
    val lastFailureMillis: Long = 0L,
    val lastFailureReason: AutoBackupFailureReason? = null
)

/**
 * Prefs status auto backup — berkas BIASA terpisah, mengikuti konvensi satu
 * berkas per keperluan. Password TIDAK PERNAH di sini (lihat
 * [AutoBackupPasswordStore]).
 */
object AutoBackupPrefs {
    const val PREF_NAME = "layzee_finance_autobackup_pref"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_FOLDER_URI = "folderUri"
    private const val KEY_LAST_SUCCESS = "lastSuccessMillis"
    private const val KEY_LAST_FILE = "lastFileName"
    private const val KEY_LAST_FAILURE = "lastFailureMillis"
    private const val KEY_LAST_REASON = "lastFailureReason"

    fun load(context: Context): AutoBackupStatus {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val reasonName = prefs.getString(KEY_LAST_REASON, null)
        val reason = try {
            reasonName?.let { AutoBackupFailureReason.valueOf(it) }
        } catch (e: IllegalArgumentException) {
            Log.w("AutoBackupPrefs", "Alasan gagal tersimpan tidak dikenal: $reasonName", e)
            null
        }
        return AutoBackupStatus(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            folderUri = prefs.getString(KEY_FOLDER_URI, "") ?: "",
            lastSuccessMillis = prefs.getLong(KEY_LAST_SUCCESS, 0L),
            lastFileName = prefs.getString(KEY_LAST_FILE, "") ?: "",
            lastFailureMillis = prefs.getLong(KEY_LAST_FAILURE, 0L),
            lastFailureReason = reason
        )
    }

    fun saveEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ENABLED, enabled) }
    }

    fun saveFolderUri(context: Context, uri: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_FOLDER_URI, uri) }
    }

    fun saveSuccess(context: Context, fileName: String, nowMillis: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
            putLong(KEY_LAST_SUCCESS, nowMillis)
            putString(KEY_LAST_FILE, fileName)
            remove(KEY_LAST_FAILURE)
            remove(KEY_LAST_REASON)
        }
    }

    fun saveFailure(
        context: Context,
        reason: AutoBackupFailureReason,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
            putLong(KEY_LAST_FAILURE, nowMillis)
            putString(KEY_LAST_REASON, reason.name)
        }
    }
}
