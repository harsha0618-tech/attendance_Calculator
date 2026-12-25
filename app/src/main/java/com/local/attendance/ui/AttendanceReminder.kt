package com.local.attendance.ui

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import com.local.attendance.MainActivity
import com.local.attendance.R
import com.local.attendance.data.AttendanceDatabase
import com.local.attendance.data.DayOverride
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object AttendanceReminder {
    const val CHANNEL_ID = "attendance_reminders"
    const val EXTRA_OPEN_ATTENDANCE = "open_attendance"
    const val EXTRA_DATE = "reminder_date"
    const val ACTION_HOLIDAY = "com.local.attendance.ACTION_MARK_HOLIDAY"
    private const val REQUEST_REMINDER = 7001

    fun schedule(context: Context) {
        createChannel(context)
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, AttendanceReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(context, REQUEST_REMINDER, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(22, 0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
    }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Attendance reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Reminds you to record today's scheduled classes at 10 PM"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

class AttendanceReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == "android.intent.action.BOOT_COMPLETED") { AttendanceReminder.schedule(context); return }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = Room.databaseBuilder(context, AttendanceDatabase::class.java, "attendance.db").build()
                try {
                    val dao = db.dao()
                    val semester = dao.snapshotActive() ?: return@launch
                    val date = LocalDate.now()
                    val subjects = dao.snapshotSubjects(semester.id)
                    val table = dao.snapshotTimetable(semester.id)
                    val records = dao.snapshotRecords(semester.id).filter { it.date == date.toString() }
                    val override = dao.snapshotOverrides(semester.id).firstOrNull { it.date == date.toString() }
                    val weekday = override?.sourceWeekday ?: date.dayOfWeek.value
                    val scheduled = if (override?.holiday == true || weekday !in 1..5) emptyMap() else subjects.associateWith { sub ->
                        table.firstOrNull { it.subjectId == sub.id && it.weekday == weekday }?.count ?: 0
                    }.filterValues { it > 0 }
                    val needsEntry = scheduled.any { (subject, count) ->
                        val record = records.firstOrNull { it.subjectId == subject.id }
                        record == null || record.conducted < count
                    }
                    if (needsEntry && NotificationManagerCompat.from(context).areNotificationsEnabled()) postReminder(context, date)
                } finally { db.close() }
            } finally {
                AttendanceReminder.schedule(context)
                pending.finish()
            }
        }
    }

    private fun postReminder(context: Context, date: LocalDate) {
        val openIntent = Intent(context, MainActivity::class.java).putExtra(AttendanceReminder.EXTRA_OPEN_ATTENDANCE, true)
        val open = PendingIntent.getActivity(context, 7002, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val holidayIntent = Intent(context, AttendanceHolidayReceiver::class.java).setAction(AttendanceReminder.ACTION_HOLIDAY).putExtra(AttendanceReminder.EXTRA_DATE, date.toString())
        val holiday = PendingIntent.getBroadcast(context, 7003, holidayIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, AttendanceReminder.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Attendance reminder")
            .setContentText("Record today's scheduled classes?")
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Continue", open)
            .addAction(0, "Holiday", holiday)
            .build()
        NotificationManagerCompat.from(context).notify(7004, notification)
    }
}

class AttendanceHolidayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val rawDate = intent?.getStringExtra(AttendanceReminder.EXTRA_DATE) ?: return
        val date = runCatching { LocalDate.parse(rawDate) }.getOrNull() ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = Room.databaseBuilder(context, AttendanceDatabase::class.java, "attendance.db").build()
                try {
                    val semester = db.dao().snapshotActive() ?: return@launch
                    db.dao().saveOverride(DayOverride(semester.id, date.toString(), holiday = true))
                    NotificationManagerCompat.from(context).cancel(7004)
                } finally { db.close() }
            } finally { pending.finish() }
        }
    }
}

class AttendanceReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == "android.intent.action.BOOT_COMPLETED") AttendanceReminder.schedule(context)
    }
}
