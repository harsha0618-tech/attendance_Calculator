package com.local.attendance.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceMathTest {
    @Test
    fun canMissIsZeroAtExactly75Percent() {
        assertEquals(0, AttendanceMath.canMiss(Totals(conducted = 4, attended = 3)))
    }

    @Test
    fun canMissKeepsAttendanceStrictlyAbove75Percent() {
        assertEquals(1, AttendanceMath.canMiss(Totals(conducted = 4, attended = 4)))
        assertEquals(0, AttendanceMath.canMiss(Totals(conducted = 5, attended = 4)))
    }

    @Test
    fun predictionsAreZeroWhenThereIsNoAttendanceYet() {
        val totals = Totals(conducted = 0, attended = 0)
        assertEquals(0, AttendanceMath.canMiss(totals))
        assertEquals(0, AttendanceMath.above75(totals))
        assertEquals(0, AttendanceMath.toGreen(totals))
    }
}
