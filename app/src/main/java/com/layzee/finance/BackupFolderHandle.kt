package com.layzee.finance

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import java.io.IOException
import java.io.OutputStream

/**
 * Handle folder tujuan backup (rencana 19 §4.5). Abstraksi tipis di atas
 * DocumentFile supaya logika tulis + retensi bisa diuji tanpa SAF asli
 * (pengujian memakai handle dalam memori).
 */
interface BackupFolderHandle {
    /** Nama semua file di folder (apa pun polanya). */
    fun listNames(): List<String>

    /** Buat file baru; null bila tidak bisa. */
    fun createFile(name: String): OutputStream?

    fun delete(name: String): Boolean

    fun findFile(name: String): Boolean
}

/**
 * Tangkap hanya kegagalan I/O / izin / argumen yang realistis dari operasi
 * DocumentFile; galat pemrograman (mis. NullPointerException) dibiarkan
 * naik supaya terlihat, bukan diam-diam dianggap "folder tidak bisa diakses".
 */
private inline fun <T> catchingDocumentFile(message: String, block: () -> T): T? = try {
    block()
} catch (e: IOException) {
    Log.w("BackupFolder", message, e)
    null
} catch (e: SecurityException) {
    Log.w("BackupFolder", message, e)
    null
} catch (e: IllegalArgumentException) {
    Log.w("BackupFolder", message, e)
    null
} catch (e: IllegalStateException) {
    Log.w("BackupFolder", message, e)
    null
}

/**
 * Implementasi SAF asli: tree URI -> DocumentFile, subfolder "Layzeefin"
 * dibuat saat tulis pertama bila belum ada.
 */
class DocumentFileFolderHandle(
    private val context: Context,
    private val dir: DocumentFile
) : BackupFolderHandle {
    companion object {
        private const val SUBFOLDER = "Layzeefin"
        private const val MIME = "application/octet-stream"

        /** null bila folder tidak bisa diakses (URI dicabut / folder hilang). */
        fun fromTreeUri(context: Context, folderUri: Uri): BackupFolderHandle? {
            val sub = openSubfolder(context, folderUri)
            return if (sub == null) null else DocumentFileFolderHandle(context, sub)
        }

        private fun openSubfolder(context: Context, folderUri: Uri): DocumentFile? {
            val tree = catchingDocumentFile("Folder backup tidak bisa diakses") {
                DocumentFile.fromTreeUri(context, folderUri)
            }
            val sub = if (tree == null || !tree.exists() || !tree.canWrite()) {
                null
            } else {
                catchingDocumentFile("Subfolder backup tidak bisa dibuat") {
                    tree.findFile(SUBFOLDER) ?: tree.createDirectory(SUBFOLDER)
                }
            }
            return if (sub != null && sub.isDirectory && sub.canWrite()) sub else null
        }
    }

    override fun listNames(): List<String> = catchingDocumentFile("Daftar file gagal") {
        dir.listFiles().mapNotNull { it.name }
    } ?: emptyList()

    override fun createFile(name: String): OutputStream? {
        return catchingDocumentFile("Buat file backup gagal") {
            val file = dir.createFile(MIME, name) ?: return@catchingDocumentFile null
            context.contentResolver.openOutputStream(file.uri)
        }
    }

    override fun delete(name: String): Boolean = catchingDocumentFile("Hapus file lama gagal") {
        dir.findFile(name)?.delete() ?: false
    } ?: false

    override fun findFile(name: String): Boolean = catchingDocumentFile("Cari file gagal") {
        dir.findFile(name) != null
    } ?: false
}

/**
 * Turunkan tree URI folder dari URI dokumen hasil CreateDocument
 * (rencana 20 §4.3.2). Best-effort: null bila ID dokumen tidak berpola
 * provider sistem (tanpa segmen nama file) — jangan pernah crash dan
 * jangan pernah menggagalkan backup manual karenanya.
 */
fun deriveFolderTreeUri(documentUri: Uri): Uri? {
    return catchingDocumentFile("Turunkan folder dari URI dokumen gagal") {
        val docId = DocumentsContract.getDocumentId(documentUri)
        val parentId = docId.substringBeforeLast('/', "")
        if (parentId.isEmpty() || parentId == docId) return@catchingDocumentFile null
        DocumentsContract.buildTreeDocumentUri(
            documentUri.authority,
            parentId
        )
    }
}

/**
 * Nama folder yang ramah dibaca dari string URI SAF, mis. "Documents/Layzeefin".
 * Mengembalikan string URI apa adanya bila tidak bisa diurai.
 */
fun folderDisplayName(folderUri: String): String = catchingDocumentFile("Urai nama folder gagal") {
    val treeId = DocumentsContract.getTreeDocumentId(folderUri.toUri())
    treeId.substringAfter(':', treeId)
} ?: folderUri
