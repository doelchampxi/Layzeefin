package com.layzee.finance

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinCheckPolicyTest {
    @Test
    fun `panjang diketahui 6 - cek hanya di angka terakhir`() {
        assertFalse(PinCheckPolicy.shouldCheck(4, 6))
        assertFalse(PinCheckPolicy.shouldCheck(5, 6))
        assertTrue(PinCheckPolicy.shouldCheck(6, 6))
        assertFalse(PinCheckPolicy.shouldFailOut(5, 6))
        assertTrue(PinCheckPolicy.shouldFailOut(6, 6))
    }

    @Test
    fun `panjang diketahui 4 - cek dan gagal langsung di angka keempat`() {
        assertFalse(PinCheckPolicy.shouldCheck(3, 4))
        assertTrue(PinCheckPolicy.shouldCheck(4, 4))
        assertTrue(PinCheckPolicy.shouldFailOut(4, 4))
    }

    @Test
    fun `panjang belum diketahui - pola lama cek mulai 4 gagal di 6`() {
        assertFalse(PinCheckPolicy.shouldCheck(3, 0))
        assertTrue(PinCheckPolicy.shouldCheck(4, 0))
        assertTrue(PinCheckPolicy.shouldCheck(5, 0))
        assertTrue(PinCheckPolicy.shouldCheck(6, 0))
        assertFalse(PinCheckPolicy.shouldFailOut(4, 0))
        assertFalse(PinCheckPolicy.shouldFailOut(5, 0))
        assertTrue(PinCheckPolicy.shouldFailOut(6, 0))
    }
}
