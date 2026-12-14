package com.example.maya.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

data class AccessibleUiNode(
    val text: String,
    val contentDescription: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean
)

object AccessibilityBridge {
    private var serviceRef: WeakReference<MayaAccessibilityService>? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _currentPackage = MutableStateFlow("")
    val currentPackage: StateFlow<String> = _currentPackage.asStateFlow()

    private val _visibleNodes = MutableStateFlow<List<AccessibleUiNode>>(emptyList())
    val visibleNodes: StateFlow<List<AccessibleUiNode>> = _visibleNodes.asStateFlow()

    private val otpPattern = Regex("\\b\\d{4,8}\\b")
    private val sensitiveKeywords = listOf("password", "otp", "pin", "cvv", "mpin", "upi pin", "passcode")

    internal fun attach(service: MayaAccessibilityService) {
        serviceRef = WeakReference(service)
        _isConnected.value = true
    }

    internal fun detach() {
        serviceRef = null
        _isConnected.value = false
    }

    internal fun onScreenUpdated(packageName: String, nodes: List<AccessibleUiNode>) {
        _currentPackage.value = packageName
        _visibleNodes.value = nodes
    }

    fun isServiceEnabledInSettings(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.contains(context.packageName, ignoreCase = true) || _isConnected.value
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun readScreenText(maskSensitive: Boolean = true): List<String> {
        val service = serviceRef?.get() ?: return emptyList()
        val root = service.rootInActiveWindow ?: return emptyList()
        val lines = mutableListOf<String>()
        collectSafeTexts(root, lines, maskSensitive)
        return lines.distinct().take(40)
    }

    fun tapElementByText(targetText: String): Boolean {
        val service = serviceRef?.get() ?: return false
        val root = service.rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(targetText)
        for (node in matches) {
            if (node.isPassword) continue
            var clickable: AccessibilityNodeInfo? = node
            while (clickable != null && !clickable.isClickable) {
                clickable = clickable.parent
            }
            if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
        }
        return false
    }

    fun typeTextIntoFocusedField(text: String): Boolean {
        val service = serviceRef?.get() ?: return false
        val root = service.rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (focused.isPassword) return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun performGlobalNavigation(action: Int): Boolean {
        val service = serviceRef?.get() ?: return false
        return service.performGlobalAction(action)
    }

    private fun collectSafeTexts(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        maskSensitive: Boolean
    ) {
        if (node == null || out.size >= 60) return
        if (node.isPassword) return

        val rawText = node.text?.toString()?.trim().orEmpty()
        val rawDesc = node.contentDescription?.toString()?.trim().orEmpty()
        val combined = rawText.ifBlank { rawDesc }
        if (combined.isNotBlank()) {
            val lower = combined.lowercase()
            val containsSensitive = sensitiveKeywords.any { lower.contains(it) }
            if (maskSensitive && containsSensitive) {
                out.add("[Sensitive field masked by Maya Security]")
            } else if (maskSensitive && otpPattern.containsMatchIn(combined) &&
                (lower.contains("code") || lower.contains("verify") || lower.contains("bank"))
            ) {
                out.add(otpPattern.replace(combined, "****"))
            } else {
                out.add(combined)
            }
        }
        for (i in 0 until node.childCount) {
            collectSafeTexts(node.getChild(i), out, maskSensitive)
        }
    }
}

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        val root = rootInActiveWindow ?: return
        val snapshot = mutableListOf<AccessibleUiNode>()
        extractSnapshot(root, snapshot)
        AccessibilityBridge.onScreenUpdated(pkg, snapshot)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        AccessibilityBridge.detach()
        super.onDestroy()
    }

    private fun extractSnapshot(node: AccessibilityNodeInfo?, out: MutableList<AccessibleUiNode>) {
        if (node == null || out.size >= 30) return
        if (node.isPassword) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotBlank() || desc.isNotBlank()) {
            out.add(
                AccessibleUiNode(
                    text = text,
                    contentDescription = desc,
                    className = node.className?.toString().orEmpty(),
                    isClickable = node.isClickable,
                    isEditable = node.isEditable
                )
            )
        }
        for (i in 0 until node.childCount) {
            extractSnapshot(node.getChild(i), out)
        }
    }
}
