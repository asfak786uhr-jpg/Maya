package com.example.maya.notifications

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationSummary(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val isSensitiveMasked: Boolean
)

object NotificationBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationSummary>>(emptyList())
    val notifications: StateFlow<List<NotificationSummary>> = _notifications.asStateFlow()

    private val sensitiveTerms = listOf(
        "otp", "one time password", "verification code", "passcode", "cvv",
        "pin", "bank", "upi", "transaction", "debited", "credited"
    )

    internal fun setConnected(connected: Boolean) {
        _isConnected.value = connected
    }

    internal fun updateNotifications(list: List<NotificationSummary>) {
        _notifications.value = list
    }

    fun isAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabled.contains(context.packageName, ignoreCase = true) || _isConnected.value
    }

    fun openNotificationAccessSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun sanitize(sbn: StatusBarNotification): NotificationSummary? {
        val extras = sbn.notification?.extras ?: return null
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return null

        val combined = "$title $text".lowercase()
        val isSensitive = sensitiveTerms.any { combined.contains(it) }
        return NotificationSummary(
            key = sbn.key,
            packageName = sbn.packageName,
            title = if (isSensitive) "$title (Protected)" else title,
            text = if (isSensitive) "[Hidden: OTP / financial notification protected by Maya Security]" else text,
            postTime = sbn.postTime,
            isSensitiveMasked = isSensitive
        )
    }
}

class MayaNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationBridge.setConnected(true)
        refreshSnapshot()
    }

    override fun onListenerDisconnected() {
        NotificationBridge.setConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshSnapshot()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshSnapshot()
    }

    private fun refreshSnapshot() {
        val active = try {
            activeNotifications.orEmpty()
                .filter { it.packageName != packageName }
                .mapNotNull { NotificationBridge.sanitize(it) }
                .sortedByDescending { it.postTime }
                .take(25)
        } catch (_: Exception) {
            emptyList()
        }
        NotificationBridge.updateNotifications(active)
    }
}
