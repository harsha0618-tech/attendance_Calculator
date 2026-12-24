package com.local.attendance.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.local.attendance.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.DayOfWeek

data class AppState(val semester: Semester? = null, val archived: List<Semester> = emptyList(), val subjects: List<Subject> = emptyList(), val timetable: List<Timetable> = emptyList(), val records: List<Attendance> = emptyList(), val overrides: List<DayOverride> = emptyList(), val profile: Profile? = null)
class AttendanceViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = AttendanceRepository(app)
    private val dao = repo.dao
    private val active = dao.activeSemester().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state
    private val _setupComplete = MutableStateFlow(false)
    val setupComplete: StateFlow<Boolean> = _setupComplete
    init {
        viewModelScope.launch { repo.initialize() }
        viewModelScope.launch { dao.profile().collect { profile -> _state.update { s -> s.copy(profile = profile) }; if (profile != null) _setupComplete.value = true } }
        viewModelScope.launch { dao.archivedSemesters().collect { _state.update { s -> s.copy(archived = it) } } }
        viewModelScope.launch { active.filterNotNull().distinctUntilChangedBy { it.id }.collectLatest { sem ->
            _state.update { it.copy(semester = sem) }
            combine(dao.subjects(sem.id), dao.timetable(sem.id), dao.records(sem.id), dao.overrides(sem.id)) { sub, table, rec, over -> Triple(sub, table, rec) to over }
                .collect { (first, over) -> _state.update { it.copy(subjects = first.first, timetable = first.second, records = first.third, overrides = over) } }
        } }
    }
    fun saveProfile(name: String, roll: String, section: String) = viewModelScope.launch { dao.saveProfile(Profile(name = name.trim(), roll = roll.trim(), section = section.trim())); _setupComplete.value = true }
    fun addSubject(name: String, code: String) = viewModelScope.launch { val sem = state.value.semester ?: return@launch; if (state.value.subjects.size < 12 && name.isNotBlank()) dao.addSubject(Subject(semesterId = sem.id, name = name.trim(), code = code.trim())) }
    fun editSubject(s: Subject, name: String, code: String, conducted: Int, attended: Int) = viewModelScope.launch { if (name.isNotBlank() && attended in 0..conducted) dao.updateSubject(s.copy(name = name.trim(), code = code.trim(), baseConducted = conducted, baseAttended = attended)) }
    fun deleteSubject(s: Subject) = viewModelScope.launch { dao.deleteSubject(s) }
    fun saveTimetable(subjectId: Long, day: Int, count: Int) = viewModelScope.launch { dao.saveTimetable(listOf(Timetable(subjectId, day, count))) }
    fun saveAttendance(subjectId: Long, date: String, conducted: Int, attended: Int) = viewModelScope.launch { if (conducted >= 0 && attended in 0..conducted) dao.saveAttendance(Attendance(subjectId, date, conducted, attended)) }
    fun deleteAttendance(subjectId: Long, date: String) = viewModelScope.launch { dao.deleteAttendance(subjectId, date) }
    fun setHoliday(date: String, holiday: Boolean, sourceDay: Int? = null) = viewModelScope.launch { val sem = state.value.semester ?: return@launch; if (runCatching { LocalDate.parse(date) }.isFailure) return@launch; if (holiday || sourceDay != null) dao.saveOverride(DayOverride(sem.id, date, holiday, sourceDay)) else dao.deleteOverride(sem.id, date) }
    fun startSemester(number: Int) = viewModelScope.launch { val current = state.value.semester ?: dao.snapshotActive(); if (current == null) dao.addSemester(Semester(number = number)) else if (current.number != number || state.value.subjects.isNotEmpty()) { dao.updateSemester(current.copy(archived = true)); dao.addSemester(Semester(number = number)) } }
    fun resetSemester(number: Int) = viewModelScope.launch { val current = state.value.semester ?: return@launch; dao.updateSemester(current.copy(archived = true)); dao.addSemester(Semester(number = number)) }
    fun restoreSemester(s: Semester) = viewModelScope.launch { val target = dao.semester(s.id) ?: return@launch; state.value.semester?.let { dao.updateSemester(it.copy(archived = true)) }; dao.updateSemester(target.copy(archived = false)) }
    fun scheduled(date: LocalDate, subject: Subject): Int { val s = state.value; val override = s.overrides.firstOrNull { it.date == date.toString() }; if (override?.holiday == true) return 0; val day = override?.sourceWeekday ?: date.dayOfWeek.value; if (day >= 6) return 0; return s.timetable.firstOrNull { it.subjectId == subject.id && it.weekday == day }?.count ?: 0 }
}
