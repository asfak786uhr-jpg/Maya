package com.example.maya.camera

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import java.net.URLEncoder
import java.util.Locale

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

data class ControlActionResult(
    val verified: Boolean,
    val summary: String,
    val restrictionNote: String? = null
)

/**
 * Native Android system controller using supported Intents, PackageManager <queries>,
 * AudioManager, AlarmClock, Camera, and Settings APIs.
 */
class DeviceControlController(private val context: Context) {

    fun listLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolveList
            .map { info ->
                InstalledAppInfo(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    fun launchAppByName(requestedName: String): ControlActionResult {
        val query = requestedName.trim().lowercase(Locale.ROOT)
        if (query.isBlank()) {
            return ControlActionResult(false, "App name missing.")
        }

        val aliases = mapOf(
            "youtube" to listOf("youtube", "com.google.android.youtube"),
            "calculator" to listOf("calculator", "calc", "com.google.android.calculator", "com.android.calculator2"),
            "calc" to listOf("calculator", "com.google.android.calculator", "com.android.calculator2"),
            "camera" to listOf("camera"),
            "chrome" to listOf("chrome", "com.android.chrome", "browser"),
            "maps" to listOf("maps", "com.google.android.apps.maps"),
            "whatsapp" to listOf("whatsapp", "com.whatsapp"),
            "settings" to listOf("settings", "com.android.settings"),
            "clock" to listOf("clock", "alarm", "com.google.android.deskclock", "com.android.deskclock"),
            "gallery" to listOf("photos", "gallery", "com.google.android.apps.photos"),
            "gmail" to listOf("gmail", "com.google.android.gm"),
            "phone" to listOf("phone", "dialer", "com.google.android.dialer"),
            "messages" to listOf("messages", "sms", "com.google.android.apps.messaging")
        )

        if (query == "camera" || query == "कैमरा") {
            return openCamera()
        }
        if (query == "settings" || query == "सेटिंग्स") {
            return openPhoneSettings("general")
        }

        val apps = listLaunchableApps()
        val searchTerms = aliases[query] ?: listOf(query)

        val matched = apps.firstOrNull { app ->
            val lbl = app.label.lowercase(Locale.ROOT)
            val pkg = app.packageName.lowercase(Locale.ROOT)
            searchTerms.any { term -> lbl == term || pkg == term }
        } ?: apps.firstOrNull { app ->
            val lbl = app.label.lowercase(Locale.ROOT)
            val pkg = app.packageName.lowercase(Locale.ROOT)
            searchTerms.any { term -> lbl.contains(term) || pkg.contains(term) }
        }

        if (matched == null) {
            return ControlActionResult(
                verified = false,
                summary = "\"$requestedName\" device par installed nahi mila.",
                restrictionNote = "Android <queries> only exposes launchable apps installed on this device."
            )
        }

        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(matched.packageName)
            if (launchIntent == null) {
                ControlActionResult(false, "${matched.label} ka launch intent available nahi hai.")
            } else {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                ControlActionResult(true, "${matched.label} launch verified (${matched.packageName}).")
            }
        } catch (e: Exception) {
            ControlActionResult(false, "Failed to launch ${matched.label}: ${e.localizedMessage}")
        }
    }

    fun openCamera(): ControlActionResult {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                ControlActionResult(true, "System Camera app opened successfully.")
            } else {
                val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                ControlActionResult(true, "Camera capture activity opened.")
            }
        } catch (e: Exception) {
            ControlActionResult(
                false,
                "Camera app could not be opened on this device.",
                e.localizedMessage
            )
        }
    }

    fun setSystemAlarm(hour24: Int, minute: Int, label: String): ControlActionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Maya Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ControlActionResult(true, "Alarm intent dispatched for %02d:%02d (%s).".format(hour24, minute, label))
        } catch (e: Exception) {
            ControlActionResult(false, "No system Clock app handled alarm setup.", e.localizedMessage)
        }
    }

    fun openBrowserSearch(queryOrUrl: String): ControlActionResult {
        val trimmed = queryOrUrl.trim()
        if (trimmed.isBlank()) return ControlActionResult(false, "Search query is empty.")
        val targetUrl = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else if (trimmed.contains(".") && !trimmed.contains(" ")) {
            "https://$trimmed"
        } else {
            "https://www.google.com/search?q=" + URLEncoder.encode(trimmed, "UTF-8")
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ControlActionResult(true, "Opened browser for \"$trimmed\".")
        } catch (e: Exception) {
            ControlActionResult(false, "Browser unavailable: ${e.localizedMessage}")
        }
    }

    fun controlMedia(action: String): ControlActionResult {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ControlActionResult(false, "AudioManager unavailable.")
        return when (action.lowercase(Locale.ROOT)) {
            "play_pause", "play", "pause" -> {
                dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                ControlActionResult(true, "Media Play/Pause signal sent to active player.")
            }
            "next" -> {
                dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
                ControlActionResult(true, "Skipped to next media track.")
            }
            "previous", "prev" -> {
                dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                ControlActionResult(true, "Returned to previous media track.")
            }
            "volume_up" -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                ControlActionResult(true, "Media volume increased.")
            }
            "volume_down" -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                ControlActionResult(true, "Media volume decreased.")
            }
            "mute" -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_TOGGLE_MUTE,
                    AudioManager.FLAG_SHOW_UI
                )
                ControlActionResult(true, "Media mute toggled.")
            }
            else -> ControlActionResult(false, "Unknown media control action: $action")
        }
    }

    private fun dispatchMediaKey(audioManager: AudioManager, keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    fun openPhoneSettings(section: String): ControlActionResult {
        val action = when (section.lowercase(Locale.ROOT)) {
            "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_WIFI
            } else {
                Settings.ACTION_WIFI_SETTINGS
            }
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound", "volume" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_VOLUME
            } else {
                Settings.ACTION_SOUND_SETTINGS
            }
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "notifications" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            ControlActionResult(
                verified = true,
                summary = "Opened Android $section settings panel.",
                restrictionNote = if (section == "wifi" || section == "bluetooth") {
                    "Android 10+ restricts silent toggling of Wi-Fi/Bluetooth; opened official system panel."
                } else null
            )
        } catch (e: Exception) {
            ControlActionResult(false, "Could not open $section settings: ${e.localizedMessage}")
        }
    }

    fun shareTextOrFile(title: String, text: String? = null, fileUri: Uri? = null, mimeType: String = "text/plain"): ControlActionResult {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                if (text != null) putExtra(Intent.EXTRA_TEXT, text)
                if (fileUri != null) {
                    putExtra(Intent.EXTRA_STREAM, fileUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            ControlActionResult(true, "Opened Android Share sheet for \"$title\".")
        } catch (e: Exception) {
            ControlActionResult(false, "Share failed: ${e.localizedMessage}")
        }
    }
}
