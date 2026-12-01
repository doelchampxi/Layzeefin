package com.layzee.finance

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// ============================================================
// Export Excel (.xlsx) — ditulis manual sebagai ZIP+XML tanpa
// library tambahan. Tanggal = date asli Excel, nominal = angka
// murni, header ada AutoFilter, tanpa merged cells.
// ============================================================

private fun xmlEsc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun colLetter(i: Int): String {
    var n = i
    var s = ""
    do {
        s = ('A'.code + n % 26).toChar() + s
        n = n / 26 - 1
    } while (n >= 0)
    return s
}

/** Serial date Excel dari millis (days since 1899-12-30). */
private fun excelSerial(ms: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    var y = c.get(Calendar.YEAR)
    val m = c.get(Calendar.MONTH) + 1
    val d = c.get(Calendar.DAY_OF_MONTH)
    y -= if (m <= 2) 1 else 0
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097L + doe - 719468L + 25569L
}

private data class XCell(
    val v: String,
    val style: Int = 0,
    val isStr: Boolean = true
)

private fun xRow(
    r: Int,
    cells: List<XCell>
): String {
    val sb = StringBuilder("<row r=\"$r\">")
    cells.forEachIndexed { i, cell ->
        val ref = "${colLetter(i)}$r"
        sb.append("<c r=\"$ref\" s=\"${cell.style}\"")
        if (cell.isStr) {
            sb.append(" t=\"inlineStr\"><is><t>${xmlEsc(cell.v)}</t></is></c>")
        } else {
            sb.append("><v>${cell.v}</v></c>")
        }
    }
    return sb.append("</row>").toString()
}

private fun xSheet(
    headers: List<String>,
    rows: List<List<XCell>>,
    widths: List<Double>
): String {
    val sb = StringBuilder()
    sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
    sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
    sb.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/><selection pane=\"bottomLeft\" activeCell=\"A2\" sqref=\"A2\"/></sheetView></sheetViews>")
    if (widths.isNotEmpty()) {
        sb.append("<cols>")
        widths.forEachIndexed { i, w -> sb.append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$w\" customWidth=\"1\"/>") }
        sb.append("</cols>")
    }
    sb.append("<sheetData>")
    sb.append(xRow(1, headers.map { XCell(it, style = 1) }))
    rows.forEachIndexed { i, cells -> sb.append(xRow(i + 2, cells)) }
    sb.append("</sheetData>")
    sb.append("<autoFilter ref=\"A1:${colLetter(headers.size - 1)}${rows.size + 1}\"/>")
    sb.append("</worksheet>")
    return sb.toString()
}

private const val STYLE_DEFAULT = 0
private const val STYLE_HEADER = 1
private const val STYLE_DATE = 2
private const val STYLE_PCT = 3
private const val STYLE_NUM = 4

private fun stylesXml(): String {
    val sb = StringBuilder()
    sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
    sb.append("<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
    sb.append("<numFmts count=\"3\">")
    sb.append("<numFmt numFmtId=\"165\" formatCode=\"YYYY-MM-DD\"/>")
    sb.append("<numFmt numFmtId=\"166\" formatCode=\"0%\"/>")
    sb.append("<numFmt numFmtId=\"167\" formatCode=\"#,##0\"/>")
    sb.append("</numFmts>")
    sb.append("<fonts count=\"2\">")
    sb.append("<font><sz val=\"11\"/><name val=\"Calibri\"/></font>")
    sb.append("<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>")
    sb.append("</fonts>")
    sb.append("<fills count=\"2\">")
    sb.append("<fill><patternFill patternType=\"none\"/></fill>")
    sb.append("<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFD9D9D9\"/><bgColor indexed=\"64\"/></patternFill></fill>")
    sb.append("</fills>")
    sb.append("<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>")
    sb.append("<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>")
    sb.append("<cellXfs count=\"5\">")
    sb.append("<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>")
    sb.append("<xf numFmtId=\"0\" fontId=\"1\" fillId=\"1\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>")
    sb.append("<xf numFmtId=\"165\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>")
    sb.append("<xf numFmtId=\"166\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>")
    sb.append("<xf numFmtId=\"167\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>")
    sb.append("</cellXfs>")
    sb.append("</styleSheet>")
    return sb.toString()
}

/**
 * @param month null = semua transaksi, atau Pair(tahun, bulan 0-11) untuk bulan tertentu
 * @return file .xlsx di cacheDir
 */
fun generateXlsx(
    context: Context,
    txs: List<Transaction>,
    savings: List<SavingTarget>,
    debts: List<Debt>,
    month: Pair<Int, Int>?,
    accounts: List<Account> = emptyList()
): File {
    // Nama file SELALU bahasa Inggris (opsi bahasa Indonesia hanya untuk UI/UX):
    // - Semua: Layzeefin_20261007.xlsx
    // - Bulan: Layzeefin_October_2026.xlsx
    val fileName =
        if (month == null) {
            val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            "Layzeefin_$today.xlsx"
        } else {
            val cal = Calendar.getInstance().apply { set(month.first, month.second, 1) }
            val monthName = SimpleDateFormat("MMMM", Locale.ENGLISH).format(cal.time)
            "Layzeefin_${monthName}_${month.first}.xlsx"
        }

    val filtered =
        (
            if (month == null) {
                txs
            } else {
                txs.filter {
                    val c = Calendar.getInstance().apply { timeInMillis = it.date }
                    c.get(Calendar.YEAR) == month.first && c.get(Calendar.MONTH) == month.second
                }
            }
            ).sortedBy { it.date }

    // --- Sheet 1: Transaksi ---
    val accNameById = accounts.associate { it.id to it.name }
    val txRows =
        filtered.map { tx ->
            listOf(
                XCell(excelSerial(tx.date).toString(), STYLE_DATE, false),
                XCell(localizedTxType(context, tx.type)),
                XCell(tx.categoryName),
                XCell(tx.tagName),
                XCell(tx.note),
                XCell(tx.amount.toString(), STYLE_NUM, false),
                XCell(tx.source),
                XCell(tx.store),
                XCell(accNameById[tx.accountId] ?: tx.source)
            )
        }
    val txSheet =
        xSheet(
            listOf(
                context.getString(R.string.exp_date),
                context.getString(R.string.exp_type),
                context.getString(R.string.exp_category),
                context.getString(R.string.exp_subcategory),
                context.getString(R.string.exp_note),
                context.getString(R.string.exp_amount),
                context.getString(R.string.exp_source),
                context.getString(R.string.exp_store),
                context.getString(R.string.exp_account)
            ),
            txRows,
            listOf(13.0, 13.0, 16.0, 16.0, 30.0, 15.0, 10.0, 14.0, 12.0)
        )

    // --- Sheet 2: Ringkasan (per bulan) ---
    val byMonth =
        filtered
            .groupBy {
                val c = Calendar.getInstance().apply { timeInMillis = it.date }
                String.format(Locale.US, "%04d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
            }.toSortedMap()
    val ringRows =
        byMonth.map { (ym, list) ->
            val masuk = list.filter { it.type == "Pemasukan" }.sumOf { it.amount }
            val keluar = list.filter { it.type == "Pengeluaran" }.sumOf { it.amount }
            listOf(
                XCell(ym),
                XCell(masuk.toString(), STYLE_NUM, false),
                XCell(keluar.toString(), STYLE_NUM, false),
                XCell((masuk - keluar).toString(), STYLE_NUM, false)
            )
        }
    val ringSheet =
        xSheet(
            listOf(
                context.getString(R.string.exp_month),
                context.getString(R.string.home_income),
                context.getString(R.string.home_expense),
                context.getString(R.string.exp_balance)
            ),
            ringRows,
            listOf(10.0, 16.0, 16.0, 16.0)
        )

    // --- Sheet 3: Tabungan ---
    val savRows =
        savings.map { s ->
            val pct = if (s.targetAmount > 0) s.currentAmount.toDouble() / s.targetAmount else 0.0
            listOf(
                XCell(s.name),
                XCell(s.targetAmount.toString(), STYLE_NUM, false),
                XCell(s.currentAmount.toString(), STYLE_NUM, false),
                XCell(pct.toString(), STYLE_PCT, false)
            )
        }
    val savSheet =
        xSheet(
            listOf(
                context.getString(R.string.exp_name),
                context.getString(R.string.exp_goal),
                context.getString(R.string.exp_saved),
                "%"
            ),
            savRows,
            listOf(24.0, 16.0, 16.0, 8.0)
        )

    // --- Sheet 4: Hutang ---
    val debtRows =
        debts.map { d ->
            listOf(
                XCell(d.name),
                XCell(localizedDebtType(context, d.type)),
                XCell(d.totalAmount.toString(), STYLE_NUM, false),
                XCell(d.remainingAmount.toString(), STYLE_NUM, false)
            )
        }
    val debtSheet =
        xSheet(
            listOf(
                context.getString(R.string.exp_name),
                context.getString(R.string.exp_type),
                context.getString(R.string.exp_total),
                context.getString(R.string.exp_remaining)
            ),
            debtRows,
            listOf(24.0, 12.0, 16.0, 16.0)
        )

    val sheets =
        listOf(
            context.getString(R.string.exp_transactions) to txSheet,
            context.getString(R.string.exp_sheet_summary) to ringSheet,
            context.getString(R.string.exp_sheet_savings) to savSheet,
            context.getString(R.string.exp_sheet_debts) to debtSheet
        )

    val ct = StringBuilder()
    ct.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
    ct.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
    ct.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
    ct.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
    ct.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
    ct.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>")
    sheets.forEachIndexed { i, _ ->
        ct.append("<Override PartName=\"/xl/worksheets/sheet${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>")
    }
    ct.append("</Types>")

    val wb = StringBuilder()
    wb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
    wb.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>")
    sheets.forEachIndexed { i, (name, _) ->
        wb.append("<sheet name=\"${xmlEsc(name)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>")
    }
    wb.append("</sheets></workbook>")

    val rels = StringBuilder()
    rels.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
    rels.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">")
    sheets.forEachIndexed { i, _ ->
        rels.append("<Relationship Id=\"rId${i + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${i + 1}.xml\"/>")
    }
    rels.append("<Relationship Id=\"rId${sheets.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>")
    rels.append("</Relationships>")

    val rootRels =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    val file = File(context.cacheDir, fileName)
    ZipOutputStream(file.outputStream().buffered()).use { z ->
        fun entry(
            name: String,
            content: String
        ) {
            z.putNextEntry(ZipEntry(name))
            z.write(content.toByteArray(Charsets.UTF_8))
            z.closeEntry()
        }
        entry("[Content_Types].xml", ct.toString())
        entry("_rels/.rels", rootRels)
        entry("xl/workbook.xml", wb.toString())
        entry("xl/_rels/workbook.xml.rels", rels.toString())
        entry("xl/styles.xml", stylesXml())
        sheets.forEachIndexed { i, (_, xml) -> entry("xl/worksheets/sheet${i + 1}.xml", xml) }
    }
    return file
}
