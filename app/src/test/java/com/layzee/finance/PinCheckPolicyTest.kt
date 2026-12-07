package com.layzee.finance

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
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

    @Test
    fun `pin baru minimal 6 digit`() {
        assertEquals(6, PinCheckPolicy.MIN_NEW_PIN_LENGTH)
    }

    @Test
    fun `pin 4 digit lama tetap terverifikasi`() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        AppLockHelper.setPin(ctx, "1234")
        assertEquals(4, AppLockHelper.pinLength(ctx))
        assertTrue(AppLockHelper.checkPin(ctx, "1234"))
        assertFalse(AppLockHelper.checkPin(ctx, "1235"))
    }
}
