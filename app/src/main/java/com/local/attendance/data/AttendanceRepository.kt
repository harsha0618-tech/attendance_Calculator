package com.local.attendance.data

import android.content.Context
import androidx.room.Room

class AttendanceRepository(context: Context) {
    val dao = Room.databaseBuilder(context, AttendanceDatabase::class.java, "attendance.db").build().dao()
    suspend fun initialize() { if (dao.activeSemesterSnapshot() == null) dao.addSemester(Semester(number = 1)) }
}

private suspend fun AttendanceDao.activeSemesterSnapshot(): Semester? {
    return this.snapshotActive()
}
