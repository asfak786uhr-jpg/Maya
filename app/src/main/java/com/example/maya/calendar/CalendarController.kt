package com.example.maya.calendar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val location: String
) {
    fun formattedTime(): String {
        val fmt = SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.getDefault())
        return fmt.format(Date(startMillis))
    }
}

class CalendarController(private val context: Context) {

    fun hasReadCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun getUpcomingEvents(daysAhead: Int = 7, limit: Int = 12): Result<List<CalendarEventItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasReadCalendarPermission()) {
                    error("READ_CALENDAR permission is required to read your calendar events.")
                }
                val now = System.currentTimeMillis()
                val horizon = now + daysAhead * 24L * 60L * 60L * 1000L
                val projection = arrayOf(
                    CalendarContract.Events._ID,
                    CalendarContract.Events.TITLE,
                    CalendarContract.Events.DTSTART,
                    CalendarContract.Events.DTEND,
                    CalendarContract.Events.EVENT_LOCATION
                )
                val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
                val args = arrayOf(now.toString(), horizon.toString())

                val items = mutableListOf<CalendarEventItem>()
                context.contentResolver.query(
                    CalendarContract.Events.CONTENT_URI,
                    projection,
                    selection,
                    args,
                    "${CalendarContract.Events.DTSTART} ASC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events._ID)
                    val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
                    val startIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                    val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
                    val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Events.EVENT_LOCATION)
                    while (cursor.moveToNext() && items.size < limit) {
                        val title = cursor.getString(titleIdx)?.trim().orEmpty()
                        if (title.isNotBlank()) {
                            items.add(
                                CalendarEventItem(
                                    id = cursor.getLong(idIdx),
                                    title = title,
                                    startMillis = cursor.getLong(startIdx),
                                    endMillis = cursor.getLong(endIdx),
                                    location = cursor.getString(locIdx).orEmpty()
                                )
                            )
                        }
                    }
                }
                items
            }
        }

    fun openAddCalendarEvent(title: String, description: String = "", startMillis: Long = System.currentTimeMillis() + 3600_000L): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.Events.DESCRIPTION, description)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 3600_000L)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
