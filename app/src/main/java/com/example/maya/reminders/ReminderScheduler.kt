package com.example.maya.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.maya.memory.MayaDao
import com.example.maya.memory.ReminderEntity
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReminderScheduleResult(
    val id: Long,
    val scheduled: Boolean,
    val verificationMessage: String
)

class ReminderScheduler(
    private val context: Context,
    private val dao: MayaDao
) {
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()

    suspend fun createAndScheduleReminder(
        title: String,
        notes: String,
        triggerTimeMillis: Long,
        repeatInterval: String
    ): ReminderScheduleResult {
        ReminderAlarmReceiver.ensureChannel(context)
        val cleanTitle = title.trim().ifBlank { "Maya Task Reminder" }
        val safeTrigger = maxOf(triggerTimeMillis, System.currentTimeMillis() + 10_000L)
        val entity = ReminderEntity(
            title = cleanTitle,
            notes = notes.trim(),
            triggerTimeMillis = safeTrigger,
            repeatInterval = repeatInterval
        )
        val id = dao.upsertReminder(entity)
        val scheduledExact = scheduleAlarmInternal(id, cleanTitle, notes, safeTrigger, repeatInterval)
        val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(safeTrigger))
        return ReminderScheduleResult(
            id = id,
            scheduled = true,
            verificationMessage = if (scheduledExact) {
                "Verified exact reminder scheduled for $timeFmt ($repeatInterval)."
            } else {
                "Scheduled reminder for $timeFmt ($repeatInterval, battery-optimized window)."
            }
        )
    }

    suspend fun markCompleted(reminder: ReminderEntity) {
        cancelAlarmInternal(reminder.id)
        dao.updateReminder(reminder.copy(isCompleted = true))
    }

    suspend fun cancelReminder(reminder: ReminderEntity) {
        cancelAlarmInternal(reminder.id)
        dao.updateReminder(reminder.copy(isCancelled = true))
    }

    suspend fun deleteReminder(id: Long) {
        cancelAlarmInternal(id)
        dao.deleteReminder(id)
    }

    private fun scheduleAlarmInternal(
        id: Long,
        title: String,
        notes: String,
        triggerTimeMillis: Long,
        repeatInterval: String
    ): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val pending = buildPendingIntent(id, title, notes)

        val repeatMs = when (repeatInterval) {
            "DAILY" -> AlarmManager.INTERVAL_DAY
            "WEEKLY" -> AlarmManager.INTERVAL_DAY * 7L
            else -> 0L
        }

        if (repeatMs > 0L) {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerTimeMillis,
                repeatMs,
                pending
            )
            return false
        }

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        return try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTimeMillis,
                    pending
                )
                true
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTimeMillis,
                    pending
                )
                false
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerTimeMillis, pending)
            false
        }
    }

    private fun cancelAlarmInternal(id: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(id, "", "")
        alarmManager.cancel(pending)
    }

    private fun buildPendingIntent(id: Long, title: String, notes: String): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, id)
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_TITLE, title)
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_NOTES, notes)
        }
        return PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
