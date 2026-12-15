package com.layzee.finance

import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Matriks fallback tombol Backup Cepat (rencana 20 §4.4) sebagai fungsi murni. */
enum class QuickBackupAction {
    WRITE_DIRECT,
    PICK_FOLDER,
    FALL_TO_MANUAL,
    STOP_UNREADABLE
}

fun decideQuickBackupAction(
    hasPassword: Boolean,
    hasFolder: Boolean,
    passwordReadable: Boolean
): QuickBackupAction = when {
    !passwordReadable -> QuickBackupAction.STOP_UNREADABLE
    !hasPassword -> QuickBackupAction.FALL_TO_MANUAL
    !hasFolder -> QuickBackupAction.PICK_FOLDER
    else -> QuickBackupAction.WRITE_DIRECT
}

/**
 * Satu jalur tulis backup bersama (rencana 19 §4.2–§4.7, dipakai ulang
 * rencana 20 §4.5): baca password + folder tersimpan -> bangun JSON ->
 * enkripsi -> tulis SAF -> retensi -> perbarui status. Dijaga satu Mutex
 * supaya ketuk ganda / tulis bersamaan hanya menjalankan satu penulisan.
 * TIDAK PERNAH melempar kegagalan yang sudah dikenali — semua kegagalan
 * itu dikembalikan sebagai outcome; galat pemrograman dibiarkan naik.
 */
object AutoBackupRunner {
    private val writeMutex = Mutex()

    suspend fun run(
        context: Context,
        notifyOnFailure: Boolean = false,
        folderResolver: (Context, Uri) -> BackupFolderHandle? = { ctx, uri ->
            DocumentFileFolderHandle.fromTreeUri(ctx, uri)
        },
        passwordStore: AutoBackupPasswordStore? = null
    ): BackupWriteOutcome = writeMutex.withLock {
        runLocked(context, notifyOnFailure, folderResolver, passwordStore)
    }

    private suspend fun runLocked(
        context: Context,
        notifyOnFailure: Boolean,
        folderResolver: (Context, Uri) -> BackupFolderHandle?,
        passwordStore: AutoBackupPasswordStore?
    ): BackupWriteOutcome {
        val status = AutoBackupPrefs.load(context)
        val passwordResult = loadSavedPassword(context, passwordStore)
        val outcome: BackupWriteOutcome = when {
            passwordResult.isFailure ->
                fail(context, AutoBackupFailureReason.PASSWORD_UNREADABLE, notifyOnFailure)

            passwordResult.getOrNull().isNullOrEmpty() ->
                fail(context, AutoBackupFailureReason.NO_PASSWORD, notifyOnFailure)

            status.folderUri.isBlank() ->
                fail(context, AutoBackupFailureReason.NO_FOLDER, notifyOnFailure)

            else -> {
                val handle = resolveFolder(context, status.folderUri, folderResolver)
                if (handle == null) {
                    fail(context, AutoBackupFailureReason.FOLDER_UNREACHABLE, notifyOnFailure)
                } else {
                    writeBackup(context, passwordResult.getOrNull().orEmpty(), handle, notifyOnFailure)
                }
            }
        }
        return outcome
    }

    /** Baca password tersimpan; failure Result = Keystore/prefs tidak bisa dibaca. */
    private fun loadSavedPassword(
        context: Context,
        passwordStore: AutoBackupPasswordStore?
    ): Result<String?> = try {
        val store = passwordStore ?: AutoBackupPasswordStore.create(context)
        Result.success(store.load())
    } catch (e: GeneralSecurityException) {
        Log.w("AutoBackupRunner", "Password tersimpan tidak bisa dibaca", e)
        Result.failure(e)
    } catch (e: IOException) {
        Log.w("AutoBackupRunner", "Password tersimpan tidak bisa dibaca", e)
        Result.failure(e)
    } catch (e: SecurityException) {
        Log.w("AutoBackupRunner", "Password tersimpan tidak bisa dibaca", e)
        Result.failure(e)
    } catch (e: IllegalStateException) {
        Log.w("AutoBackupRunner", "Password tersimpan tidak bisa dibaca", e)
        Result.failure(e)
    }

    private fun resolveFolder(
        context: Context,
        folderUri: String,
        folderResolver: (Context, Uri) -> BackupFolderHandle?
    ): BackupFolderHandle? = try {
        folderResolver(context, folderUri.toUri())
    } catch (e: IllegalArgumentException) {
        Log.w("AutoBackupRunner", "Folder backup tidak bisa diakses", e)
        null
    } catch (e: SecurityException) {
        Log.w("AutoBackupRunner", "Folder backup tidak bisa diakses", e)
        null
    } catch (e: IllegalStateException) {
        Log.w("AutoBackupRunner", "Folder backup tidak bisa diakses", e)
        null
    }

    /** Bangun JSON -> enkripsi -> tulis -> perbarui status. Satu return. */
    private suspend fun writeBackup(
        context: Context,
        password: String,
        handle: BackupFolderHandle,
        notifyOnFailure: Boolean
    ): BackupWriteOutcome {
        val dao = AppDatabase.getDatabase(context).appDao()
        val json = try {
            BackupDataBuilder.build(dao, context)
        } catch (e: SQLiteException) {
            Log.w("AutoBackupRunner", "Bangun data backup gagal", e)
            null
        } catch (e: IllegalStateException) {
            Log.w("AutoBackupRunner", "Bangun data backup gagal", e)
            null
        } catch (e: ClassCastException) {
            Log.w("AutoBackupRunner", "Bangun data backup gagal", e)
            null
        }
        val bytes = if (json == null) {
            null
        } else {
            try {
                CryptoUtils.encrypt(json, password)
            } catch (e: GeneralSecurityException) {
                Log.w("AutoBackupRunner", "Enkripsi backup gagal", e)
                null
            } catch (e: IllegalArgumentException) {
                Log.w("AutoBackupRunner", "Enkripsi backup gagal", e)
                null
            }
        }
        val outcome = when {
            json == null -> fail(context, AutoBackupFailureReason.WRITE_FAILED, notifyOnFailure)
            bytes == null -> fail(context, AutoBackupFailureReason.ENCRYPT_FAILED, notifyOnFailure)
            else -> withContext(Dispatchers.IO) { BackupWriter.writeBytes(handle, bytes) }
        }
        when (outcome) {
            is BackupWriteOutcome.Success ->
                AutoBackupPrefs.saveSuccess(context, outcome.fileName)

            is BackupWriteOutcome.Failure -> {
                AutoBackupPrefs.saveFailure(context, outcome.reason)
                if (notifyOnFailure) AutoBackupNotifier.notifyFailure(context, outcome.reason)
            }
        }
        return outcome
    }

    private fun fail(
        context: Context,
        reason: AutoBackupFailureReason,
        notifyOnFailure: Boolean
    ): BackupWriteOutcome {
        AutoBackupPrefs.saveFailure(context, reason)
        if (notifyOnFailure) AutoBackupNotifier.notifyFailure(context, reason)
        return BackupWriteOutcome.Failure(reason)
    }
}
