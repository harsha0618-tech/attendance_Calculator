package com.local.attendance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.local.attendance.data.*
import com.local.attendance.domain.*
import com.local.attendance.ui.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { AttendanceApp() } }
}

private val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
private val ink = Color(0xFF192338)
private val canvas = Color(0xFFF4F6FA)
private data class SemesterAction(val number: Int, val restore: Semester? = null)

@Composable fun AttendanceApp(vm: AttendanceViewModel = viewModel()) {
    val s by vm.state.collectAsState()
    val setupComplete by vm.setupComplete.collectAsState()
    var tab by remember { mutableStateOf("Home") }
    var selected by remember { mutableStateOf<Long?>(null) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF415FC1), secondary = Color(0xFF6C75A8), background = canvas, surface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (s.semester == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (s.profile == null) ProfileSetup(vm)
            else if (!setupComplete) SubjectSetup(vm, s)
            else if (selected != null) SubjectDetail(vm, s, selected!!, onBack = { selected = null })
            else Scaffold(bottomBar = { NavigationBar(containerColor = Color.White) {
                listOf("Home" to Icons.Default.Home, "Attendance" to Icons.Default.CheckCircle, "History" to Icons.Default.History, "Calculator" to Icons.Default.Calculate, "Settings" to Icons.Default.Settings).forEach { (label, icon) ->
                    NavigationBarItem(selected = tab == label, onClick = { tab = label }, icon = { Icon(icon, null) }, label = { Text(label) })
                }
            } }) { padding -> Box(Modifier.fillMaxSize().padding(padding)) { when(tab) {
                "Home" -> Dashboard(vm, s, onSubject = { selected = it })
                "Attendance" -> DailyAttendance(vm, s)
                "History" -> History(vm, s)
                "Calculator" -> Calculator(s, onSubject = { selected = it })
                else -> Settings(vm, s)
            } } }
        }
    }
}

@Composable private fun ProfileSetup(vm: AttendanceViewModel) {
    var name by remember { mutableStateOf("") }; var roll by remember { mutableStateOf("") }; var section by remember { mutableStateOf("") }; var sem by remember { mutableIntStateOf(1) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Your semester, in view", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink)
        Text("Set up your private attendance tracker", color = Color.Gray, modifier = Modifier.padding(top = 6.dp, bottom = 22.dp))
        Field("Student name", name) { name = it }; Field("Roll number", roll) { roll = it }; Field("Section", section) { section = it }
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) { OutlinedTextField(value = "Semester $sem", onValueChange = {}, readOnly = true, label = { Text("Semester") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth()); ExposedDropdownMenu(expanded, { expanded = false }) { (1..12).forEach { DropdownMenuItem(text = { Text("Semester $it") }, onClick = { sem = it; expanded = false }) } } }
        Button(onClick = { vm.startSemester(sem); vm.saveProfile(name, roll, section) }, enabled = name.isNotBlank() && roll.isNotBlank() && section.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(52.dp)) { Text("Continue") }
    }
}

@Composable private fun SubjectSetup(vm: AttendanceViewModel, s: AppState) {
    var name by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Add your subjects", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink)
        Text("${s.subjects.size} of 12 subjects", color = Color.Gray, modifier = Modifier.padding(vertical = 8.dp))
        Field("Subject name", name) { name = it }; Field("Subject code (optional)", code) { code = it }
        Button(onClick = { vm.addSubject(name, code); name = ""; code = "" }, enabled = name.isNotBlank() && s.subjects.size < 12, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("Add subject") }
        s.subjects.forEach { Text("✓  ${it.name}", Modifier.fillMaxWidth().padding(vertical = 8.dp), color = ink) }
        if (s.subjects.isNotEmpty()) { Text("Your timetable is ready to configure from Settings.", color = Color.Gray, modifier = Modifier.padding(top = 18.dp)); Button(onClick = { vm.saveProfile(s.profile?.name.orEmpty(), s.profile?.roll.orEmpty(), s.profile?.section.orEmpty()) }, modifier = Modifier.fillMaxWidth()) { Text("Continue to dashboard") } }
    }
}

@Composable private fun Dashboard(vm: AttendanceViewModel, s: AppState, onSubject: (Long) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Good ${if (java.time.LocalTime.now().hour < 12) "morning" else "afternoon"}, ${s.profile?.name?.substringBefore(" ") ?: "student"}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ink); Text("Semester ${s.semester?.number}  ·  ${LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))}", color = Color.Gray) }
        item { SectionTitle("Today’s classes"); val today = LocalDate.now(); val classes = s.subjects.map { it to vm.scheduled(today, it) }.filter { it.second > 0 }; if (classes.isEmpty()) CardBlock { Text("No classes scheduled today", color = Color.Gray) } else classes.forEach { (subject, count) -> CardBlock { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(subject.name, fontWeight = FontWeight.SemiBold); Text("$count ${if (count == 1) "class" else "classes"}", color = Color.Gray) } } } }
        item { SectionTitle("Subject attendance") }
        items(s.subjects) { subject -> val totals = totals(subject, s.records); SubjectCard(subject, totals) { onSubject(subject.id) } }
    }
}

private fun totals(subject: Subject, records: List<Attendance>): Totals { val rows = records.filter { it.subjectId == subject.id }; return AttendanceMath.totals(subject.baseConducted, subject.baseAttended, rows.sumOf { it.conducted }, rows.sumOf { it.attended }) }

@Composable private fun SubjectCard(subject: Subject, t: Totals, click: () -> Unit) {
    val c = statusColor(t.status)
    Card(onClick = click, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) { Column { Text(subject.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = ink); if (subject.code.isNotBlank()) Text(subject.code, color = Color.Gray) }; Column(horizontalAlignment = Alignment.End) { Text(t.percent?.let { "%.2f%%".format(it) } ?: "—", color = c, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge); Text(statusLabel(t.status), color = c, style = MaterialTheme.typography.labelMedium) } }
        if (t.percent != null) { LinearProgressIndicator(progress = { (t.percent / 100.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), color = c, trackColor = c.copy(alpha = .12f)); Text("${t.attended} attended  ·  ${t.conducted} conducted  ·  ${t.missed} missed", color = Color.Gray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) } else Text("No attendance recorded", color = Color.Gray, modifier = Modifier.padding(top = 10.dp))
    } }
}

@Composable private fun DailyAttendance(vm: AttendanceViewModel, s: AppState) {
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }; var date by remember(dateText) { mutableStateOf(runCatching { LocalDate.parse(dateText) }.getOrDefault(LocalDate.now())) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("Mark attendance", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink); Text("Actual classes only. Unmarked days remain pending.", color = Color.Gray, modifier = Modifier.padding(bottom = 12.dp))
        OutlinedTextField(dateText, { dateText = it }, label = { Text("Date (YYYY-MM-DD)") }, isError = runCatching { LocalDate.parse(dateText) }.isFailure, supportingText = { if (runCatching { LocalDate.parse(dateText) }.isFailure) Text("Enter a valid date") }, modifier = Modifier.fillMaxWidth())
        val override = s.overrides.firstOrNull { it.date == date.toString() }; val scheduled = s.subjects.associateWith { vm.scheduled(date, it) }.filterValues { it > 0 }
        if (scheduled.isEmpty()) { CardBlock(Modifier.padding(top = 12.dp)) { Text(if (override?.holiday == true || date.dayOfWeek.value >= 6) "Holiday · no classes scheduled" else "No classes on this date", fontWeight = FontWeight.SemiBold) } }
        if (date.dayOfWeek.value == 6 && override?.sourceWeekday != null) Text("Saturday follows ${days[override.sourceWeekday - 1]}", color = Color.Gray, modifier = Modifier.padding(top = 8.dp))
        scheduled.forEach { (sub, count) ->
            val record = s.records.firstOrNull { it.subjectId == sub.id && it.date == date.toString() }
            var conducted by remember(sub.id, dateText, record) { mutableIntStateOf(record?.conducted ?: count) }; var attended by remember(sub.id, dateText, record) { mutableIntStateOf(record?.attended ?: 0) }
            CardBlock(Modifier.padding(top = 10.dp)) { Text(sub.name, fontWeight = FontWeight.Bold); Text("Scheduled $count", color = Color.Gray); Row(verticalAlignment = Alignment.CenterVertically) { Text("Conducted", Modifier.weight(1f)); NumberPicker(conducted, 0, 20) { conducted = it }; Text("Attended", Modifier.padding(start = 10.dp)); NumberPicker(attended, 0, conducted) { attended = it } }; Button(onClick = { vm.saveAttendance(sub.id, date.toString(), conducted, attended) }, modifier = Modifier.fillMaxWidth()) { Text(if (record == null) "Save attendance" else "Update saved attendance") } }
        }
    }
}

@Composable private fun History(vm: AttendanceViewModel, s: AppState) {
    var filter by remember { mutableStateOf<Long?>(null) }; var showFilter by remember { mutableStateOf(false) }; var edit by remember { mutableStateOf<Attendance?>(null) }
    Column(Modifier.fillMaxSize().padding(18.dp)) { Text("Attendance history", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink); Box { OutlinedButton(onClick = { showFilter = true }) { Text(filter?.let { id -> s.subjects.firstOrNull { it.id == id }?.name ?: "All subjects" } ?: "All subjects") }; DropdownMenu(showFilter, { showFilter = false }) { DropdownMenuItem(text = { Text("All subjects") }, onClick = { filter = null; showFilter = false }); s.subjects.forEach { DropdownMenuItem(text = { Text(it.name) }, onClick = { filter = it.id; showFilter = false }) } } }
        val rows = s.records.filter { filter == null || it.subjectId == filter }
        if (rows.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No attendance entries yet", color = Color.Gray) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(rows) { record -> CardBlock(Modifier.fillMaxWidth().clickable { edit = record }) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text(s.subjects.firstOrNull { it.id == record.subjectId }?.name ?: "Subject", fontWeight = FontWeight.SemiBold); Text(record.date, color = Color.Gray) }; Text("${record.attended} / ${record.conducted}", color = ink, fontWeight = FontWeight.Bold) } } } }
    }
    edit?.let { record -> EditRecordDialog(record, { c, a -> vm.saveAttendance(record.subjectId, record.date, c, a); edit = null }, { vm.deleteAttendance(record.subjectId, record.date); edit = null }, { edit = null }) }
}

@Composable private fun Calculator(s: AppState, onSubject: (Long) -> Unit) {
    var selected by remember { mutableStateOf<Long?>(s.subjects.firstOrNull()?.id) }; var menu by remember { mutableStateOf(false) }; val sub = s.subjects.firstOrNull { it.id == selected }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) { Text("Attendance outlook", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink); Box { OutlinedButton(onClick = { menu = true }) { Text(sub?.name ?: "Choose subject"); Icon(Icons.Default.ExpandMore, null) }; DropdownMenu(menu, { menu = false }) { s.subjects.forEach { DropdownMenuItem(text = { Text(it.name) }, onClick = { selected = it.id; menu = false }) } } }
        if (sub != null) { val t = totals(sub, s.records); CardBlock(Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Current attendance", fontWeight = FontWeight.SemiBold); Text(t.percent?.let { "%.2f%%".format(it) } ?: "No attendance recorded", style = MaterialTheme.typography.headlineMedium, color = statusColor(t.status), fontWeight = FontWeight.Bold); Text("${t.attended} attended of ${t.conducted} conducted", color = Color.Gray) }; if (t.conducted > 0) { PredictionCard("Classes you can miss and remain above 75%", "${AttendanceMath.canMiss(t)} classes"); PredictionCard("Consecutive classes to exceed 75%", "${AttendanceMath.above75(t)} classes"); PredictionCard("Consecutive classes to reach 77% (green)", "${AttendanceMath.toGreen(t)} classes") }; TextButton(onClick = { onSubject(sub.id) }) { Text("View subject details") } }
    }
}

@Composable private fun SubjectDetail(vm: AttendanceViewModel, s: AppState, id: Long, onBack: () -> Unit) {
    val subject = s.subjects.firstOrNull { it.id == id } ?: run { onBack(); return }; val t = totals(subject, s.records); var edit by remember { mutableStateOf(false) }; var showTable by remember { mutableStateOf(false) }; var selectedRecord by remember { mutableStateOf<Attendance?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) { TextButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null); Text(" Back") }; Text(subject.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink); if (subject.code.isNotBlank()) Text(subject.code, color = Color.Gray); SubjectCard(subject, t) {}; CardBlock(Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Starting attendance", fontWeight = FontWeight.Bold); Text("${subject.baseAttended} attended / ${subject.baseConducted} conducted", color = Color.Gray); TextButton(onClick = { edit = true }) { Text("Edit subject and starting totals") } }; CardBlock(Modifier.fillMaxWidth().padding(top = 12.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Weekly timetable", fontWeight = FontWeight.Bold); TextButton(onClick = { showTable = !showTable }) { Text(if (showTable) "Done" else "Edit") } }; days.forEachIndexed { index, day -> val count = s.timetable.firstOrNull { it.subjectId == id && it.weekday == index + 1 }?.count ?: 0; Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(day); if (showTable && index < 5) NumberPicker(count, 0, 10) { vm.saveTimetable(id, index + 1, it) } else Text(if (index >= 5) "Holiday" else "$count classes", color = Color.Gray) } } }; Text("Daily records", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 15.dp)); s.records.filter { it.subjectId == id }.forEach { record -> Row(Modifier.fillMaxWidth().clickable { selectedRecord = record }.padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text("${record.date}   ·   ${record.attended} / ${record.conducted}", color = ink); Icon(Icons.Default.Edit, "Edit record", tint = Color.Gray) } } }
    if (edit) EditSubjectDialog(subject, { n, c, conducted, attended -> vm.editSubject(subject, n, c, conducted, attended); edit = false }, { edit = false }, { vm.deleteSubject(subject); edit = false; onBack() })
    selectedRecord?.let { record -> EditRecordDialog(record, { c, a -> vm.saveAttendance(record.subjectId, record.date, c, a); selectedRecord = null }, { vm.deleteAttendance(record.subjectId, record.date); selectedRecord = null }, { selectedRecord = null }) }
}

@Composable private fun Settings(vm: AttendanceViewModel, s: AppState) {
    var name by remember(s.profile) { mutableStateOf(s.profile?.name.orEmpty()) }; var roll by remember(s.profile) { mutableStateOf(s.profile?.roll.orEmpty()) }; var section by remember(s.profile) { mutableStateOf(s.profile?.section.orEmpty()) }; var newSem by remember { mutableIntStateOf((s.semester?.number ?: 1) + 1) }; var holidayDate by remember { mutableStateOf(LocalDate.now().toString()) }; var source by remember { mutableIntStateOf(1) }; var manage by remember { mutableStateOf(false) }; var semesterAction by remember { mutableStateOf<SemesterAction?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) { Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ink); SectionTitle("Student profile"); Field("Name", name) { name = it }; Field("Roll number", roll) { roll = it }; Field("Section", section) { section = it }; Button(onClick = { vm.saveProfile(name, roll, section) }, modifier = Modifier.fillMaxWidth()) { Text("Save profile") }
        SectionTitle("Manage subjects"); s.subjects.forEach { sub -> Row(Modifier.fillMaxWidth().clickable { manage = !manage }.padding(7.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(sub.name); Text(if (manage) "Tap to see subject" else "Edit in details") }; if (manage) TextButton(onClick = { vm.deleteSubject(sub) }) { Text("Delete ${sub.name}", color = Color.Red) } }; if (s.subjects.size < 12) { var n by remember { mutableStateOf("") }; var c by remember { mutableStateOf("") }; Field("New subject", n) { n = it }; Field("Code (optional)", c) { c = it }; OutlinedButton(onClick = { vm.addSubject(n, c); n = "" }) { Text("Add subject") } }
        SectionTitle("Weekly timetable"); s.subjects.forEach { sub -> Text(sub.name, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)); (1..5).forEach { day -> val count = s.timetable.firstOrNull { it.subjectId == sub.id && it.weekday == day }?.count ?: 0; Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(days[day - 1]); NumberPicker(count, 0, 10) { vm.saveTimetable(sub.id, day, it) } } } }
        SectionTitle("Date-specific schedule"); Field("Date (YYYY-MM-DD)", holidayDate) { holidayDate = it }; Row(verticalAlignment = Alignment.CenterVertically) { Text("Holiday", Modifier.weight(1f)); OutlinedButton(onClick = { vm.setHoliday(holidayDate, true) }) { Text("Mark holiday") }; TextButton(onClick = { vm.setHoliday(holidayDate, false) }) { Text("Clear") } }; Text("Saturday follows weekday", color = Color.Gray); Row(verticalAlignment = Alignment.CenterVertically) { var menu by remember { mutableStateOf(false) }; Box { OutlinedButton(onClick = { menu = true }) { Text(days[source - 1]) }; DropdownMenu(menu, { menu = false }) { (1..5).forEach { d -> DropdownMenuItem(text = { Text(days[d - 1]) }, onClick = { source = d; menu = false }) } } }; Button(onClick = { vm.setHoliday(holidayDate, false, source) }, modifier = Modifier.padding(start = 8.dp)) { Text("Apply to date") } }
        SectionTitle("Semester archive"); Text("Current: Semester ${s.semester?.number}", color = Color.Gray); Row(verticalAlignment = Alignment.CenterVertically) { NumberPicker(newSem, 1, 20) { newSem = it }; Button(onClick = { semesterAction = SemesterAction(newSem) }, modifier = Modifier.padding(start = 12.dp)) { Text("Archive and start") } }; s.archived.forEach { old -> OutlinedButton(onClick = { semesterAction = SemesterAction(old.number, old) }, modifier = Modifier.fillMaxWidth().padding(top = 5.dp)) { Text("Open archived Semester ${old.number}") } }
        Text("All information stays on this device. No account, internet access, sync, or notifications.", color = Color.Gray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 22.dp, bottom = 20.dp))
    }
    semesterAction?.let { action -> AlertDialog(onDismissRequest = { semesterAction = null }, title = { Text(if (action.restore == null) "Start a new semester?" else "Open archived semester?") }, text = { Text(if (action.restore == null) "Semester ${s.semester?.number} will be archived with its attendance. Semester ${action.number} starts with a fresh subject list and attendance." else "The current semester will be archived. Semester ${action.number} will become active with its saved subjects and records.") }, confirmButton = { TextButton(onClick = { if (action.restore == null) vm.resetSemester(action.number) else vm.restoreSemester(action.restore); semesterAction = null }) { Text("Confirm") } }, dismissButton = { TextButton(onClick = { semesterAction = null }) { Text("Cancel") } }) }
}

@Composable private fun EditSubjectDialog(subject: Subject, save: (String, String, Int, Int) -> Unit, cancel: () -> Unit, delete: () -> Unit) {
    var name by remember { mutableStateOf(subject.name) }; var code by remember { mutableStateOf(subject.code) }; var conducted by remember { mutableStateOf(subject.baseConducted.toString()) }; var attended by remember { mutableStateOf(subject.baseAttended.toString()) }; var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = cancel, title = { Text(if (confirmDelete) "Delete subject?" else "Edit subject") }, text = { if (confirmDelete) Text("This removes ${subject.name}, its timetable, starting totals, and all daily attendance in this semester.") else Column { Field("Name", name) { name = it }; Field("Code", code) { code = it }; NumberField("Existing conducted", conducted) { conducted = it }; NumberField("Existing attended", attended) } }, confirmButton = { TextButton(onClick = { if (confirmDelete) delete() else { val c = conducted.toIntOrNull() ?: 0; val a = attended.toIntOrNull() ?: 0; if (name.isNotBlank() && a <= c) save(name, code, c, a) } }) { Text(if (confirmDelete) "Delete" else "Save", color = if (confirmDelete) Color.Red else MaterialTheme.colorScheme.primary) } }, dismissButton = { Row { if (!confirmDelete) TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = Color.Red) }; TextButton(onClick = { if (confirmDelete) confirmDelete = false else cancel() }) { Text(if (confirmDelete) "Keep subject" else "Cancel") } } })
}

@Composable private fun EditRecordDialog(record: Attendance, save: (Int, Int) -> Unit, delete: () -> Unit, cancel: () -> Unit) {
    var conducted by remember { mutableStateOf(record.conducted.toString()) }; var attended by remember { mutableStateOf(record.attended.toString()) }
    AlertDialog(onDismissRequest = cancel, title = { Text("Edit ${record.date}") }, text = { Column { NumberField("Conducted", conducted) { conducted = it }; NumberField("Attended", attended) { attended = it } } }, confirmButton = { TextButton(onClick = { val c = conducted.toIntOrNull() ?: -1; val a = attended.toIntOrNull() ?: -1; if (c >= 0 && a in 0..c) save(c, a) }) { Text("Save") } }, dismissButton = { Row { TextButton(onClick = delete) { Text("Delete", color = Color.Red) }; TextButton(onClick = cancel) { Text("Cancel") } } })
}

@Composable private fun Field(label: String, value: String, onChange: (String) -> Unit) { OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) }
@Composable private fun NumberField(label: String, value: String, onChange: (String) -> Unit) { OutlinedTextField(value, { onChange(it.filter(Char::isDigit)) }, label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) }
@Composable private fun NumberPicker(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) { var expanded by remember { mutableStateOf(false) }; Box { OutlinedButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)) { Text(value.toString()); Icon(Icons.Default.ExpandMore, null) }; DropdownMenu(expanded, { expanded = false }) { (min..max).forEach { DropdownMenuItem(text = { Text(it.toString()) }, onClick = { onChange(it); expanded = false }) } } } }
@Composable private fun CardBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) { Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(16.dp), content = content) } }
@Composable private fun SectionTitle(title: String) { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)) }
@Composable private fun PredictionCard(title: String, value: String) { CardBlock(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(title, color = Color.Gray); Text(value, color = ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) } }
private fun statusColor(status: Status) = when(status) { Status.NONE -> Color(0xFF858B98); Status.LOW -> Color(0xFFC74343); Status.NEAR -> Color(0xFFAE7900); Status.SAFE -> Color(0xFF238259) }
private fun statusLabel(status: Status) = when(status) { Status.NONE -> "No data"; Status.LOW -> "Low attendance"; Status.NEAR -> "Near threshold"; Status.SAFE -> "Safe" }
