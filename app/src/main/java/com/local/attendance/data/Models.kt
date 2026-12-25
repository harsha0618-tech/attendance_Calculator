package com.local.attendance.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity data class Semester(@PrimaryKey(autoGenerate = true) val id: Long = 0, val number: Int, val started: String = LocalDate.now().toString(), val archived: Boolean = false)
@Entity(foreignKeys = [ForeignKey(entity = Semester::class, parentColumns = ["id"], childColumns = ["semesterId"], onDelete = ForeignKey.CASCADE)], indices = [Index("semesterId")])
data class Subject(@PrimaryKey(autoGenerate = true) val id: Long = 0, val semesterId: Long, val name: String, val code: String = "", val baseConducted: Int = 0, val baseAttended: Int = 0)
@Entity(primaryKeys = ["subjectId", "weekday"], foreignKeys = [ForeignKey(entity = Subject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)])
data class Timetable(@ColumnInfo(index = true) val subjectId: Long, val weekday: Int, val count: Int)
@Entity(primaryKeys = ["subjectId", "date"], foreignKeys = [ForeignKey(entity = Subject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)], indices = [Index("date")])
data class Attendance(@ColumnInfo(index = true) val subjectId: Long, val date: String, val conducted: Int, val attended: Int)
@Entity(primaryKeys = ["semesterId", "date"], foreignKeys = [ForeignKey(entity = Semester::class, parentColumns = ["id"], childColumns = ["semesterId"], onDelete = ForeignKey.CASCADE)])
data class DayOverride(val semesterId: Long, val date: String, val holiday: Boolean, val sourceWeekday: Int? = null)
@Entity data class Profile(@PrimaryKey val id: Int = 1, val name: String, val roll: String, val section: String)

@Dao interface AttendanceDao {
    @Query("SELECT * FROM Semester WHERE archived = 0 ORDER BY id DESC LIMIT 1") fun activeSemester(): Flow<Semester?>
    @Query("SELECT * FROM Semester WHERE archived = 0 ORDER BY id DESC LIMIT 1") suspend fun snapshotActive(): Semester?
    @Query("SELECT * FROM Semester WHERE id = :id LIMIT 1") suspend fun semester(id: Long): Semester?
    @Query("SELECT * FROM Semester WHERE archived = 1 ORDER BY id DESC") fun archivedSemesters(): Flow<List<Semester>>
    @Query("SELECT * FROM Subject WHERE semesterId = :semesterId ORDER BY id") fun subjects(semesterId: Long): Flow<List<Subject>>
    @Query("SELECT * FROM Subject WHERE semesterId = :semesterId ORDER BY id") suspend fun snapshotSubjects(semesterId: Long): List<Subject>
    @Query("SELECT * FROM Timetable WHERE subjectId IN (SELECT id FROM Subject WHERE semesterId = :semesterId)") fun timetable(semesterId: Long): Flow<List<Timetable>>
    @Query("SELECT * FROM Attendance WHERE subjectId IN (SELECT id FROM Subject WHERE semesterId = :semesterId) ORDER BY date DESC") fun records(semesterId: Long): Flow<List<Attendance>>
    @Query("SELECT * FROM Attendance WHERE subjectId IN (SELECT id FROM Subject WHERE semesterId = :semesterId)") suspend fun snapshotRecords(semesterId: Long): List<Attendance>
    @Query("SELECT * FROM DayOverride WHERE semesterId = :semesterId") fun overrides(semesterId: Long): Flow<List<DayOverride>>
    @Query("SELECT * FROM DayOverride WHERE semesterId = :semesterId") suspend fun snapshotOverrides(semesterId: Long): List<DayOverride>
    @Query("SELECT * FROM Timetable WHERE subjectId IN (SELECT id FROM Subject WHERE semesterId = :semesterId)") suspend fun snapshotTimetable(semesterId: Long): List<Timetable>
    @Query("SELECT * FROM Profile WHERE id = 1") fun profile(): Flow<Profile?>
    @Query("SELECT COUNT(*) FROM Profile WHERE id = 1") suspend fun profileCount(): Int
    @Insert suspend fun addSemester(item: Semester): Long
    @Update suspend fun updateSemester(item: Semester)
    @Insert suspend fun addSubject(item: Subject): Long
    @Update suspend fun updateSubject(item: Subject)
    @Delete suspend fun deleteSubject(item: Subject)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveTimetable(items: List<Timetable>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveAttendance(item: Attendance)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveOverride(item: DayOverride)
    @Query("DELETE FROM Attendance WHERE subjectId = :subjectId AND date = :date") suspend fun deleteAttendance(subjectId: Long, date: String)
    @Query("DELETE FROM DayOverride WHERE semesterId = :semesterId AND date = :date") suspend fun deleteOverride(semesterId: Long, date: String)
    @Query("DELETE FROM DayOverride WHERE semesterId = :semesterId AND date = :date") suspend fun clearOverride(semesterId: Long, date: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveProfile(item: Profile)
}

@Database(entities = [Semester::class, Subject::class, Timetable::class, Attendance::class, DayOverride::class, Profile::class], version = 1, exportSchema = false)
abstract class AttendanceDatabase : RoomDatabase() { abstract fun dao(): AttendanceDao }
