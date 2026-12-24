package com.rar.hearth.diag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagLogTest {

    @Test
    fun dropsTheVsyncTimestampComplaint() {
        assertTrue(DiagLog.isNoise(
            "12-24 10:56:21.048 W/Choreographer( 1255): Frame time is 0.020982 ms in the future!  " +
                "Check that graphics HAL is generating vsync timestamps using the correct timebase."
        ))
    }

    @Test
    fun keepsRealJankReportsAndLookalikesFromOtherTags() {
        assertFalse(DiagLog.isNoise(
            "12-24 10:56:21.048 I/Choreographer( 1255): Skipped 45 frames!  The application may be doing too much work"
        ))
        assertFalse(DiagLog.isNoise("12-24 10:56:21.048 W/Other( 1255): Frame time is 1 ms in the future!"))
    }

    @Test
    fun restartDelayBacksOffToACapAndResetsAfterAHealthyRun() {
        assertEquals(10_000L, DiagLog.nextRestartDelayMs(5_000L, ranMs = 100L))
        assertEquals(300_000L, DiagLog.nextRestartDelayMs(300_000L, ranMs = 100L))
        assertEquals(5_000L, DiagLog.nextRestartDelayMs(300_000L, ranMs = 60_000L))
    }
}
