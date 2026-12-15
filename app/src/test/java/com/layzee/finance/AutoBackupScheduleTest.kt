package com.layzee.finance

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

/** Jadwal auto backup: delay awal ke jam 02:00 lokal berikutnya (rencana 19 §4.2). */
class AutoBackupScheduleTest {

    private fun delayFrom(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val now = Calendar.getInstance().apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return AutoBackupScheduler.initialDelayToNext2am(now.timeInMillis)
    }

    @Test
    fun oneAmMeansOneHour() {
        assertEquals(3_600_000L, delayFrom(2026, Calendar.DECEMBER, 13, 1, 0))
    }

    @Test
    fun threeAmMeansTwentyThreeHours() {
        assertEquals(82_800_000L, delayFrom(2026, Calendar.DECEMBER, 13, 3, 0))
    }

    @Test
    fun exactlyTwoAmMeansTwentyFourHours() {
        assertEquals(86_400_000L, delayFrom(2026, Calendar.DECEMBER, 13, 2, 0))
    }

    @Test
    fun justAfterTwoAmMeansAlmostTwentyFourHours() {
        assertEquals(86_340_000L, delayFrom(2026, Calendar.DECEMBER, 13, 2, 1))
    }

    @Test
    fun justBeforeTwoAmMeansOneMinute() {
        assertEquals(60_000L, delayFrom(2026, Calendar.DECEMBER, 13, 1, 59))
    }

    @Test
    fun lateNightMeansFewHours() {
        assertEquals(10_800_000L, delayFrom(2026, Calendar.DECEMBER, 13, 23, 0))
    }
}
