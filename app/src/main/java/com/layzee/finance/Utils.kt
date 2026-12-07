package com.layzee.finance

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

/** Input angka dengan kursor yang benar: format ribuan + kursor tetap di posisi logis.
 *  WAJIB dipakai dengan state TextFieldValue agar kursor tidak loncat saat separator muncul. */
fun formatAmountField(context: Context, newValue: TextFieldValue): TextFieldValue {
    val digits = newValue.text.filter { it.isDigit() }.take(15)
    if (digits.isEmpty()) return TextFieldValue("", TextRange.Zero)
    val formatted = formatMoneyPlain(context, digits.toLong())
    // Digit sebelum kursor pada teks baru (sebelum diformat)
    val selStart = newValue.selection.start.coerceIn(0, newValue.text.length)
    val digitsBefore = newValue.text.take(selStart).count { it.isDigit() }.coerceAtMost(digits.length)
    // Petakan ke posisi pada teks hasil format
    var seen = 0
    var newCursor = formatted.length
    for (i in formatted.indices) {
        if (seen >= digitsBefore) {
            newCursor = i
            break
        }
        if (formatted[i].isDigit()) seen++
    }
    return TextFieldValue(formatted, TextRange(newCursor))
}

// --- Format mata uang mengikuti pengaturan (CurrencyHelper) ---
private val localeId = Locale("id", "ID")
private fun moneyLocale(context: Context): Locale = if (CurrencyHelper.getCode(context) == "IDR") localeId else Locale.US

// Cache formatter: NumberFormat/SimpleDateFormat mahal dibuat per panggilan dan TIDAK
// thread-safe, jadi disimpan per thread. Dulu formatMoney membuat instance baru di setiap panggilan;
// di daftar panjang itu terasa sebagai berat/lag di HP kelas A51.
private val integerFormatCache = object : ThreadLocal<MutableMap<Locale, java.text.NumberFormat>>() {
    override fun initialValue() = mutableMapOf<Locale, java.text.NumberFormat>()
}
private fun integerFormat(locale: Locale): java.text.NumberFormat = integerFormatCache.get().getOrPut(locale) { java.text.NumberFormat.getIntegerInstance(locale) }

private val dateFormatCache = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
    override fun initialValue() = mutableMapOf<String, SimpleDateFormat>()
}
private fun dateFormat(pattern: String): SimpleDateFormat {
    val key = pattern + "|" + Locale.getDefault().toLanguageTag()
    return dateFormatCache.get().getOrPut(key) { SimpleDateFormat(pattern, Locale.getDefault()) }
}

fun moneySymbol(context: Context): String = CurrencyHelper.get(context).symbol

/** Restart aplikasi dengan bersih (ganti Activity.recreate() yang merusak state keyboard/IME). */
fun restartApp(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val component = launch?.component ?: return
    context.startActivity(Intent.makeRestartActivityTask(component))
}

/** "Rp 2.420.000" / "$2,420,000" — minus di depan simbol */
fun formatMoney(context: Context, amount: Long): String {
    val c = CurrencyHelper.get(context)
    val num = integerFormat(moneyLocale(context)).format(kotlin.math.abs(amount))
    val sign = if (amount < 0) "-" else ""
    val gap = if (c.code == "IDR") " " else ""
    return "$sign${c.symbol}$gap$num"
}

/** Angka saja dengan grup ribuan sesuai mata uang (untuk field input) */
fun formatMoneyPlain(context: Context, amount: Long): String = integerFormat(moneyLocale(context)).format(amount)

/** Parse angka dari field input: buang semua non-digit (aman untuk titik/koma).
 *  Kosong/gagal parse -> default. */
fun parseAmountInput(input: String, default: Long = 0L): Long {
    val digits = input.filter { it.isDigit() }
    return if (digits.isEmpty()) default else digits.toLongOrNull() ?: default
}

private fun shortNum(v: Double, locale: Locale): String {
    if (v % 1.0 == 0.0) return v.toLong().toString()
    val s = String.format(locale, "%.1f", v).trimEnd('0')
    return s.trimEnd(if (locale == Locale.US) '.' else ',')
}

/** "Rp 2,4 jt" / "$2.4K" — konsisten di semua tempat, handle negatif */
fun formatMoneyShort(context: Context, amount: Long): String {
    val c = CurrencyHelper.get(context)
    val neg = amount < 0
    val a = kotlin.math.abs(amount)
    val sign = if (neg) "-" else ""
    return if (c.code == "IDR") {
        val num = when {
            a >= 1_000_000 -> shortNum(a / 1_000_000.0, localeId) + " jt"
            a >= 1_000 -> shortNum(a / 1_000.0, localeId) + " rb"
            else -> a.toString()
        }
        "$sign${c.symbol} $num"
    } else {
        val num = when {
            a >= 1_000_000 -> shortNum(a / 1_000_000.0, Locale.US) + "M"
            a >= 1_000 -> shortNum(a / 1_000.0, Locale.US) + "K"
            else -> a.toString()
        }
        "$sign${c.symbol}$num"
    }
}

/**
 * Nama berkas ekspor teks biasa (PDF/XLSX) yang ditulis sementara ke cacheDir.
 * Akhiran .csv dipertahankan untuk menyapu sisa berkas ekspor CSV dari versi
 * lama; ekspor CSV sendiri sudah dicabut (tidak pernah tersambung ke UI).
 */
internal fun isExportCacheFileName(name: String): Boolean {
    if (!name.startsWith("Layzeefin_")) return false
    return name.endsWith(".csv") || name.endsWith(".pdf") || name.endsWith(".xlsx")
}

/** Batas ukuran file restore: 20 MB (backup 10 tahun pemakaian berat ~11 MB). */
const val MAX_RESTORE_BYTES = 20 * 1024 * 1024
private const val READ_CHUNK_BYTES = 8192

/**
 * Baca stream sampai habis dengan batas ukuran; null bila stream melebihi
 * [maxBytes] (dipakai untuk file restore — jangan muat ratusan MB ke RAM).
 */
fun readCappedBytes(
    input: InputStream,
    maxBytes: Int = MAX_RESTORE_BYTES
): ByteArray? {
    val out = ByteArrayOutputStream()
    val chunk = ByteArray(READ_CHUNK_BYTES)
    var total = 0
    while (true) {
        val read = input.read(chunk)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        out.write(chunk, 0, read)
    }
    return out.toByteArray()
}

/**
 * Hapus sisa berkas ekspor dari cacheDir. Berkas ekspor berisi data keuangan teks
 * biasa, jadi tidak boleh menetap: yang dibagikan lewat share sheet dibersihkan
 * pada start berikutnya, yang disimpan ke HP dihapus langsung sesudah penyalinan.
 */
fun clearExportCache(context: Context) {
    try {
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && isExportCacheFileName(file.name)) file.delete()
        }
    } catch (e: SecurityException) {
        Log.e("Utils", "Bersih cache ekspor gagal", e)
    }
}

fun shareFile(context: Context, file: File, mime: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.set_share)))
}

fun formatDateShort(ms: Long): String = dateFormat("dd/MM").format(Date(ms))
fun formatDate(ms: Long): String = dateFormat("EEEE, dd MMMM yyyy").format(Date(ms))
