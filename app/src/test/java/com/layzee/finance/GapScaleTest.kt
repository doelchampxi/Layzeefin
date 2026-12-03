package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Test

class GapScaleTest {
    @Test
    fun `konten muat skala tidak berubah`() {
        assertEquals(1f, compressedGapScale(1f, 900f, 1000f), 0.001f)
    }

    @Test
    fun `konten tepat pas skala tidak berubah`() {
        assertEquals(1f, compressedGapScale(1f, 1000f, 1000f), 0.001f)
    }

    @Test
    fun `luber seperempat skala turun sebanding`() {
        assertEquals(0.8f, compressedGapScale(1f, 1250f, 1000f), 0.001f)
    }

    @Test
    fun `luber dari skala yang sudah turun tetap sebanding`() {
        assertEquals(0.64f, compressedGapScale(0.8f, 1250f, 1000f), 0.001f)
    }

    @Test
    fun `luber ekstrem berhenti di lantai minimum`() {
        assertEquals(0.3f, compressedGapScale(1f, 5000f, 1000f), 0.001f)
    }

    @Test
    fun `ruang belum terukur skala tidak berubah`() {
        assertEquals(1f, compressedGapScale(1f, 1500f, 0f), 0.001f)
    }
}
