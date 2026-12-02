package com.layzee.finance

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Berkas ekspor teks biasa di cacheDir harus dikenali buat dibersihkan; berkas lain jangan disentuh. */
class ExportCacheCleanupTest {
    @Test
    fun `csv ekspor dikenali`() {
        assertTrue(isExportCacheFileName("Layzeefin_Export.csv"))
    }

    @Test
    fun `pdf ekspor dikenali`() {
        assertTrue(isExportCacheFileName("Layzeefin_20261201.pdf"))
        assertTrue(isExportCacheFileName("Layzeefin_October_2026.pdf"))
    }

    @Test
    fun `xlsx ekspor dikenali`() {
        assertTrue(isExportCacheFileName("Layzeefin_20261201.xlsx"))
    }

    @Test
    fun `backup terenkripsi bukan berkas ekspor`() {
        assertFalse(isExportCacheFileName("Layzeefin_20261201.lzenc"))
    }

    @Test
    fun `berkas lain tidak disentuh`() {
        assertFalse(isExportCacheFileName("dokumen.pdf"))
        assertFalse(isExportCacheFileName("Layzeefin_catatan.txt"))
        assertFalse(isExportCacheFileName("Layzeefin"))
    }
}
