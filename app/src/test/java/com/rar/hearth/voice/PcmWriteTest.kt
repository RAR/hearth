package com.rar.hearth.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PcmWriteTest {

    @Test
    fun shortWritesAreResumedFromWhereTheyLeftOff() {
        val offsets = mutableListOf<Int>()
        val ok = writeFully(10, { true }) { off, len -> offsets += off; minOf(4, len) }
        assertTrue(ok)
        assertEquals(listOf(0, 4, 8), offsets)
    }

    @Test
    fun deadTrackErrorStopsInsteadOfWalkingTheOffsetBackwards() {
        // ERROR_DEAD_OBJECT (-6): the old loop added this to the offset and spun forever, silently.
        var calls = 0
        val ok = writeFully(10, { true }) { _, _ -> calls++; if (calls == 1) 4 else -6 }
        assertFalse(ok)
        assertEquals(2, calls)
    }

    @Test
    fun zeroProgressIsAFailureNotABusyLoop() {
        assertFalse(writeFully(10, { true }) { _, _ -> 0 })
    }

    @Test
    fun stoppingMidWriteIsNotAFailure() {
        var alive = true
        assertTrue(writeFully(10, { alive }) { _, _ -> alive = false; 0 })
    }
}
