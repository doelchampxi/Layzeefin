package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class GapScaleTest {
    @Test
    fun `konten muat di skala penuh skala tetap satu`() {
        // tetap 500 + celah 300 = alami 800, ruang 1000: tidak perlu kompresi.
        assertEquals(1f, adaptiveGapScale(800f, 1000f, 300f, 1f), 0.001f)
    }

    @Test
    fun `konten tepat pas skala tetap satu`() {
        assertEquals(1f, adaptiveGapScale(800f, 800f, 300f, 1f), 0.001f)
    }

    @Test
    fun `defisit separuh celah skala turun ke setengah`() {
        // tetap 600 + celah 400 = alami 1000, ruang 800: skala (800-600)/400 = 0,5.
        assertEquals(0.5f, adaptiveGapScale(1000f, 800f, 400f, 1f), 0.001f)
    }

    @Test
    fun `hasil idempoten pada pengukuran ulang`() {
        // Pada skala 0,5 tinggi alami terukur = 600 + 0,5*400 = 800;
        // hitung ulang dari sana harus memberi 0,5 lagi (tidak osilasi).
        assertEquals(0.5f, adaptiveGapScale(800f, 800f, 400f, 0.5f), 0.001f)
    }

    @Test
    fun `defisit ekstrem berhenti di lantai minimum`() {
        assertEquals(0.3f, adaptiveGapScale(2000f, 800f, 400f, 1f), 0.001f)
    }

    @Test
    fun `ruang belum terukur skala tidak berubah`() {
        assertEquals(0.7f, adaptiveGapScale(1500f, 0f, 400f, 0.7f), 0.001f)
    }

    @Test
    fun `total celah nol skala tidak berubah`() {
        assertEquals(0.7f, adaptiveGapScale(1500f, 800f, 0f, 0.7f), 0.001f)
    }
}
