package com.local.attendance.domain

enum class Status { NONE, LOW, NEAR, SAFE }
data class Totals(val conducted: Int, val attended: Int) {
    val missed get() = conducted - attended
    val percent: Double? get() = if (conducted == 0) null else attended * 100.0 / conducted
    val status get() = when { percent == null -> Status.NONE; percent!! <= 75.0 -> Status.LOW; percent!! < 77.0 -> Status.NEAR; else -> Status.SAFE }
}
object AttendanceMath {
    fun totals(baseConducted: Int, baseAttended: Int, dailyConducted: Int, dailyAttended: Int) = Totals(baseConducted + dailyConducted, baseAttended + dailyAttended)
    // Returns the largest number of additional missed classes that keeps attendance strictly above 75%.
    fun canMiss(t: Totals): Int = if (t.conducted == 0) 0 else maxOf(0L, (4L * t.attended - 3L * t.conducted - 1L) / 3L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    fun toGreen(t: Totals): Int = maxOf(0, kotlin.math.ceil((77.0 * t.conducted - 100.0 * t.attended) / 23.0).toInt())
    fun above75(t: Totals): Int = maxOf(0, 3 * t.conducted - 4 * t.attended + 1)
}
