package com.layzee.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinLockoutTest {
    private fun failTimes(
        state: PinLockout.State,
        times: Int,
        nowMs: Long
    ): PinLockout.State {
        var s = state
        repeat(times) { s = PinLockout.onFailure(s, nowMs) }
        return s
    }

    @Test
    fun `empat kegagalan belum mengunci`() {
        val s = failTimes(PinLockout.State(), 4, nowMs = 1_000L)
        assertFalse(PinLockout.isLocked(s, 1_000L))
        assertEquals(4, s.failedAttempts)
    }

    @Test
    fun `kegagalan kelima mengunci 30 detik`() {
        val s = failTimes(PinLockout.State(), 5, nowMs = 1_000L)
        assertTrue(PinLockout.isLocked(s, 1_000L))
        assertEquals(30_000L, PinLockout.remainingMs(s, 1_000L))
        assertEquals(0, s.failedAttempts)
        assertEquals(1, s.episodes)
    }

    @Test
    fun `kegagalan selama terkunci tidak mengubah state`() {
        val locked = failTimes(PinLockout.State(), 5, nowMs = 0L)
        val after = PinLockout.onFailure(locked, 10_000L)
        assertEquals(locked, after)
    }

    @Test
    fun `sesudah kunci berakhir kegagalan dihitung segar`() {
        val locked = failTimes(PinLockout.State(), 5, nowMs = 0L)
        assertFalse(PinLockout.isLocked(locked, 30_000L))
        val s = PinLockout.onFailure(locked, 30_000L)
        assertEquals(1, s.failedAttempts)
        assertEquals(1, s.episodes)
    }

    @Test
    fun `durasi naik dua kali lipat per episode dan dibatasi 15 menit`() {
        assertEquals(30_000L, PinLockout.lockoutDurationMs(0))
        assertEquals(60_000L, PinLockout.lockoutDurationMs(1))
        assertEquals(120_000L, PinLockout.lockoutDurationMs(2))
        assertEquals(900_000L, PinLockout.lockoutDurationMs(5))
        assertEquals(900_000L, PinLockout.lockoutDurationMs(20))
    }

    @Test
    fun `episode kedua mengunci 60 detik`() {
        val first = failTimes(PinLockout.State(), 5, nowMs = 0L)
        val second = failTimes(first, 5, nowMs = 30_000L)
        assertEquals(60_000L, PinLockout.remainingMs(second, 30_000L))
        assertEquals(2, second.episodes)
    }

    @Test
    fun `sukses mereset semua state`() {
        val locked = failTimes(PinLockout.State(), 5, nowMs = 0L)
        assertEquals(PinLockout.State(), PinLockout.onSuccess(locked))
    }
}
