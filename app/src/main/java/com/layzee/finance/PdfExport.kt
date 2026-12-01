package com.layzee.finance

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

/**
 * Export PDF laporan (portrait A4): Transaksi + Ringkasan Bulanan + Tabungan + Utang/Piutang.
 * Murni PdfDocument bawaan Android — tanpa library tambahan, 100% offline.
 * @param month null = semua transaksi, atau Pair(tahun, bulan 0-11) untuk bulan tertentu
 * @return file .pdf di cacheDir
 */
fun generatePdf(
    context: Context,
    txs: List<Transaction>,
    savings: List<SavingTarget>,
    debts: List<Debt>,
    month: Pair<Int, Int>?,
    accounts: List<Account> = emptyList()
): File {
    val fileName = if (month == null) {
        val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        "Layzeefin_$today.pdf"
    } else {
        val cal = Calendar.getInstance().apply { set(month.first, month.second, 1) }
        val monthName = SimpleDateFormat("MMMM", Locale.ENGLISH).format(cal.time)
        "Layzeefin_${monthName}_${month.first}.pdf"
    }
    val periodTitle = if (month == null) {
        context.getString(R.string.exp_all_time)
    } else {
        val cal = Calendar.getInstance().apply { set(month.first, month.second, 1) }
        SimpleDateFormat("MMMM yyyy", LocaleHelper.resolveLocale(context)).format(cal.time)
    }
    val r = PdfReport(context, periodTitle)

    val filtered = (
        if (month == null) {
            txs
        } else {
            txs.filter {
                val c = Calendar.getInstance().apply { timeInMillis = it.date }
                c.get(Calendar.YEAR) == month.first && c.get(Calendar.MONTH) == month.second
            }
        }
        ).sortedBy { it.date }

    r.sectionTransactions(filtered)
    r.sectionSummary(filtered, month)
    r.sectionSavings(savings)
    r.sectionDebts(debts)
    r.endPage() // pastikan halaman terakhir selalu di-finish (wajib walau tabungan/utang kosong)

    val file = File(context.cacheDir, fileName)
    FileOutputStream(file).use { r.doc.writeTo(it) }
    r.doc.close()
    return file
}

/**
 * Label tampilan tipe buat ekspor. Nilai tersimpan selalu kode Indonesia
 * ("Pemasukan"/"Pengeluaran"/"Mutasi", "Hutang"/"Piutang") dan logika aplikasi
 * bertumpu pada teks persis itu, jadi terjemahan HANYA di lapisan tampil ekspor,
 * datanya tidak pernah diubah.
 */
fun localizedTxType(context: Context, type: String): String = when (type) {
    "Pemasukan" -> context.getString(R.string.home_income)
    "Pengeluaran" -> context.getString(R.string.home_expense)
    "Mutasi" -> context.getString(R.string.home_mutasi)
    else -> type
}

fun localizedDebtType(context: Context, type: String): String = when (type) {
    "Hutang" -> context.getString(R.string.exp_debt)
    "Piutang" -> context.getString(R.string.exp_receivable)
    else -> type
}

/** Mesin gambar laporan PDF portrait A4 (595 x 842 pt). */
private class PdfReport(val context: Context, val periodTitle: String) {
    val doc = PdfDocument()
    val PW = 595
    val PH = 842
    val M = 36f
    var pageNo = 0
    lateinit var canvas: android.graphics.Canvas
    var curPage: PdfDocument.Page? = null
    var y = 0f

    // Warna selaras aplikasi
    val INK = Color.rgb(30, 30, 30)
    val MUTED = Color.rgb(130, 130, 130)
    val EMERALD = Color.rgb(16, 122, 87)
    val TERRA = Color.rgb(200, 90, 60)
    val GREEN = Color.rgb(22, 140, 70)
    val HEAD_BG = Color.rgb(27, 42, 38)
    val TABLE_HEAD = Color.rgb(238, 243, 241)
    val ROW_ALT = Color.rgb(248, 250, 249)
    val LINE = Color.rgb(225, 228, 226)
    val BAR_BG = Color.rgb(230, 233, 231)

    fun pTitle() = Paint().apply {
        color = Color.WHITE
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
    }
    fun pSub() = Paint().apply {
        color = Color.rgb(170, 190, 182)
        textSize = 10f
    }
    fun pSection() = Paint().apply {
        color = INK
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
    }
    fun pHead() = Paint().apply {
        color = Color.rgb(90, 100, 96)
        textSize = 9f
        typeface = Typeface.DEFAULT_BOLD
    }
    fun pCell() = Paint().apply {
        color = INK
        textSize = 9.5f
    }
    fun pFoot() = Paint().apply {
        color = MUTED
        textSize = 9f
    }

    val dateFmt = SimpleDateFormat("dd/MM", Locale.US)
    val exportDate = SimpleDateFormat("d MMMM yyyy", LocaleHelper.resolveLocale(context)).format(Date())

    fun beginPage() {
        pageNo++
        val info = PdfDocument.PageInfo.Builder(PW, PH, pageNo).create()
        curPage = doc.startPage(info)
        canvas = curPage!!.canvas
        canvas.drawRect(0f, 0f, PW.toFloat(), 56f, Paint().apply { color = HEAD_BG })
        canvas.drawText("LAYZEEFIN", M, 24f, pTitle())
        canvas.drawText("${context.getString(R.string.exp_pdf_label)}  •  $exportDate", M, 42f, pSub())
        canvas.drawText(periodTitle, PW - M, 32f, pTitle().apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText(context.getString(R.string.exp_page, pageNo), M, PH - 18f, pFoot())
        y = 56f + 22f
    }
    fun endPage() {
        curPage?.let { doc.finishPage(it) }
        curPage = null
    }

    /** Pindah halaman baru bila sisa ruang tak cukup. */
    fun need(h: Float) {
        if (y + h > PH - 34f) {
            endPage()
            beginPage()
        }
    }

    fun sectionTitle(t: String) {
        need(52f)
        canvas.drawText(t, M, y + 14f, pSection())
        canvas.drawRect(M, y + 24f, PW - M, y + 27f, Paint().apply { color = EMERALD })
        y += 40f
    }

    fun ellipsize(text: String, paint: Paint, maxW: Float): String = TextUtils.ellipsize(text, TextPaint(paint), maxW, TextUtils.TruncateAt.END).toString()

    /** Tabel generik dengan paginasi: kepala diulang tiap halaman baru.
     *  subRows (opsional): teks baris kedua per sel, digambar kecil di bawah teks utama
     *  (dipakai tabel Transaksi portrait: subkategori di bawah kategori, toko di bawah catatan). */
    fun table(
        headers: List<String>,
        widths: List<Float>,
        rows: List<List<String>>,
        amountCol: Int = -1,
        amountColors: List<Int>? = null,
        rowH: Float = 22f,
        continuedLabel: String? = null,
        subRows: List<List<String>>? = null
    ) {
        val x0 = M
        val totalW = widths.sum()
        val rh = rowH
        val hrh = 25f
        val border = Paint().apply {
            style = Paint.Style.STROKE
            color = LINE
            strokeWidth = 1.5f
        }
        fun drawHead() {
            need(hrh + 8f)
            canvas.drawRect(x0, y, x0 + totalW, y + hrh, Paint().apply { color = TABLE_HEAD })
            var x = x0
            val ph = pHead()
            headers.forEachIndexed { i, h ->
                val right = amountCol == i
                val tp = Paint(ph).apply { if (right) textAlign = Paint.Align.RIGHT }
                canvas.drawText(h, if (right) x + widths[i] - 8f else x + 8f, y + 16f, tp)
                x += widths[i]
            }
            y += hrh
        }
        drawHead()
        var topY = y - hrh
        rows.forEachIndexed { ri, row ->
            if (y + rh > PH - 34f) {
                canvas.drawRect(x0, topY, x0 + totalW, y, border)
                endPage()
                beginPage()
                if (continuedLabel != null) sectionTitle(continuedLabel)
                drawHead()
                topY = y - hrh
            }
            canvas.drawRect(x0, y, x0 + totalW, y + rh, Paint().apply { color = if (ri % 2 == 1) ROW_ALT else Color.WHITE })
            var cx = x0
            row.forEachIndexed { ci, cell ->
                val right = amountCol == ci
                val cp = pCell()
                if (right) {
                    cp.textAlign = Paint.Align.RIGHT
                    amountColors?.getOrNull(ri)?.let { cp.color = it }
                }
                canvas.drawText(ellipsize(cell, cp, widths[ci] - 16f), if (right) cx + widths[ci] - 8f else cx + 8f, y + 15f, cp)
                val sub = subRows?.getOrNull(ri)?.getOrNull(ci).orEmpty()
                if (sub.isNotBlank()) {
                    val sp = Paint(cp).apply {
                        textSize = 8f
                        color = MUTED
                    }
                    canvas.drawText(ellipsize(sub, sp, widths[ci] - 16f), if (right) cx + widths[ci] - 8f else cx + 8f, y + 27f, sp)
                }
                cx += widths[ci]
            }
            y += rh
        }
        canvas.drawRect(x0, topY, x0 + totalW, y, border)
        y += 18f
    }

    fun amountColor(type: String) = when (type) {
        "Pemasukan" -> GREEN
        "Pengeluaran" -> TERRA
        else -> MUTED
    }

    // ---------- SECTIONS ----------

    fun sectionTransactions(filtered: List<Transaction>) {
        beginPage()
        sectionTitle(context.getString(R.string.exp_transactions))
        if (filtered.isEmpty()) {
            canvas.drawText("-", M, y + 14f, pCell().apply { color = MUTED })
            y += 36f
            return
        }
        // Portrait: 5 kolom, subkategori bertumpuk di bawah kategori, toko di bawah catatan.
        val widths = listOf(56f, 66f, 122f, 160f, 100f)
        val rows = filtered.map { tx ->
            listOf(
                dateFmt.format(Date(tx.date)),
                localizedTxType(context, tx.type),
                tx.categoryName,
                tx.note,
                formatMoney(context, tx.amount)
            )
        }
        val subRows = filtered.map { tx ->
            listOf("", "", tx.tagName, listOf(tx.store, tx.source).filter { it.isNotBlank() }.joinToString(" • "), "")
        }
        val colors = filtered.map { amountColor(it.type) }
        table(
            listOf(
                context.getString(R.string.exp_date),
                context.getString(R.string.exp_type),
                context.getString(R.string.exp_category),
                context.getString(R.string.exp_note),
                context.getString(R.string.exp_amount)
            ),
            widths,
            rows,
            amountCol = 4,
            amountColors = colors,
            rowH = 36f,
            continuedLabel = context.getString(R.string.exp_transactions_continued),
            subRows = subRows
        )
    }

    fun sectionSummary(filtered: List<Transaction>, month: Pair<Int, Int>?) {
        sectionTitle(context.getString(R.string.exp_monthly_summary))
        val byMonth = filtered.groupBy {
            val c = Calendar.getInstance().apply { timeInMillis = it.date }
            String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
        }.toSortedMap()
        val rows = byMonth.map { (ym, list) ->
            val parts = ym.split("-")
            val cal = Calendar.getInstance().apply { set(parts[0].toInt(), parts[1].toInt() - 1, 1) }
            val label = SimpleDateFormat("MMMM yyyy", LocaleHelper.resolveLocale(context)).format(cal.time)
            val masuk = list.filter { it.type == "Pemasukan" }.sumOf { it.amount }
            val keluar = list.filter { it.type == "Pengeluaran" }.sumOf { it.amount }
            listOf(label, formatMoney(context, masuk), formatMoney(context, keluar), formatMoney(context, masuk - keluar))
        }
        if (rows.isEmpty()) {
            canvas.drawText("-", M, y + 14f, pCell().apply { color = MUTED })
            y += 36f
            return
        }
        val colors = byMonth.values.map { list ->
            val masuk = list.filter { it.type == "Pemasukan" }.sumOf { it.amount }
            val keluar = list.filter { it.type == "Pengeluaran" }.sumOf { it.amount }
            if (masuk - keluar < 0) TERRA else GREEN
        }
        table(
            listOf(
                context.getString(R.string.exp_month),
                context.getString(R.string.home_income),
                context.getString(R.string.home_expense),
                context.getString(R.string.exp_balance)
            ),
            listOf(160f, 121f, 121f, 121f),
            rows,
            amountCol = 3,
            amountColors = colors
        )
    }

    fun sectionSavings(savings: List<SavingTarget>) {
        if (savings.isEmpty()) return
        sectionTitle(context.getString(R.string.exp_savings_targets))
        val widths = listOf(170f, 95f, 95f, 163f)
        val x0 = M
        val totalW = widths.sum()
        val hrh = 25f
        val rh = 30f
        val border = Paint().apply {
            style = Paint.Style.STROKE
            color = LINE
            strokeWidth = 1.5f
        }
        fun drawHead() {
            canvas.drawRect(x0, y, x0 + totalW, y + hrh, Paint().apply { color = TABLE_HEAD })
            var x = x0
            listOf(
                context.getString(R.string.exp_name),
                context.getString(R.string.exp_saved),
                context.getString(R.string.exp_goal),
                context.getString(R.string.exp_progress)
            ).forEachIndexed { i, h ->
                canvas.drawText(h, x + 8f, y + 16f, pHead())
                x += widths[i]
            }
            y += hrh
        }
        need(hrh + rh + 8f)
        drawHead()
        var segTop = y - hrh
        savings.forEachIndexed { ri, s ->
            if (y + rh > PH - 34f) {
                // Tutup bingkai segmen halaman ini, lanjut halaman baru dengan kepala tabel baru.
                canvas.drawRect(x0, segTop, x0 + totalW, y, border)
                endPage()
                beginPage()
                drawHead()
                segTop = y - hrh
            }
            canvas.drawRect(x0, y, x0 + totalW, y + rh, Paint().apply { color = if (ri % 2 == 1) ROW_ALT else Color.WHITE })
            val bp = pCell().apply { typeface = Typeface.DEFAULT_BOLD }
            canvas.drawText(ellipsize(s.name, bp, widths[0] - 16f), x0 + 8f, y + 19f, bp)
            canvas.drawText(formatMoney(context, s.currentAmount), x0 + widths[0] + 8f, y + 19f, pCell())
            canvas.drawText(formatMoney(context, s.targetAmount), x0 + widths[0] + widths[1] + 8f, y + 19f, pCell())
            // progress bar
            val bx = x0 + widths[0] + widths[1] + widths[2] + 8f
            val bw = widths[3] - 56f
            val pct = if (s.targetAmount > 0) (s.currentAmount.toFloat() / s.targetAmount).coerceIn(0f, 1f) else 0f
            canvas.drawRoundRect(bx, y + 10f, bx + bw, y + 20f, 5f, 5f, Paint().apply { color = BAR_BG })
            canvas.drawRoundRect(bx, y + 10f, bx + bw * pct, y + 20f, 5f, 5f, Paint().apply { color = EMERALD })
            canvas.drawText(
                "${(pct * 100).toInt()}%",
                bx + bw + 8f,
                y + 19f,
                pCell().apply {
                    color = EMERALD
                    typeface = Typeface.DEFAULT_BOLD
                }
            )
            y += rh
        }
        canvas.drawRect(x0, segTop, x0 + totalW, y, border)
        y += 18f
    }

    fun sectionDebts(debts: List<Debt>) {
        if (debts.isEmpty()) return
        sectionTitle(context.getString(R.string.exp_debts_title))
        val rows = debts.map { d ->
            listOf(
                d.name,
                localizedDebtType(context, d.type),
                formatMoney(context, d.totalAmount),
                formatMoney(context, d.remainingAmount)
            )
        }
        val colors = debts.map { TERRA }
        table(
            listOf(
                context.getString(R.string.exp_name),
                context.getString(R.string.exp_type),
                context.getString(R.string.exp_total),
                context.getString(R.string.exp_remaining)
            ),
            listOf(200f, 93f, 115f, 115f),
            rows,
            amountCol = 3,
            amountColors = colors
        )
    }
}
