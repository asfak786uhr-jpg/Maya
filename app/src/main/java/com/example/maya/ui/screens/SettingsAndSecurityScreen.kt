package com.example.maya.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.maya.accessibility.AccessibilityBridge
import com.example.maya.notifications.NotificationBridge
import com.example.maya.settings.MayaLanguage
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.FirebaseRequiredNoticeBanner
import com.example.maya.ui.components.GlassPanelCard
import com.example.ui.theme.MayaAmber
import com.example.ui.theme.MayaCoral
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaEmerald
import com.example.ui.theme.MayaViolet
import com.example.ui.theme.NebulaSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightWhite

@Composable
fun SettingsAndSecurityScreen(
    viewModel: MayaViewModel,
    onRequestMicPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val voiceServiceRunning by viewModel.voiceServiceRunning.collectAsStateWithLifecycle()
    val voiceProfiles by viewModel.voiceProfiles.collectAsStateWithLifecycle()
    val guardianBusy by viewModel.guardianBusy.collectAsStateWithLifecycle()
    val guardianResult by viewModel.guardianResult.collectAsStateWithLifecycle()
    val backendStatus by viewModel.backendStatus.collectAsStateWithLifecycle()

    var nameInput by remember(settings.userName) { mutableStateOf(settings.userName) }
    var enrollName by remember { mutableStateOf("Primary Voice") }

    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    val hasCalendar = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    val hasNotifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true
    val hasBt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    } else true
    val accEnabled = AccessibilityBridge.isServiceEnabledInSettings(context)
    val notifListenerEnabled = NotificationBridge.isAccessEnabled(context)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings, Voice & Security", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
        }

        // Profile & Language
        item {
            GlassPanelCard {
                Text("Profile & Language", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.updateUserName(nameInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                        modifier = Modifier.testTag("save_profile_name_button")
                    ) { Text("Save") }
                }
                Text("Primary Assistant Language", style = MaterialTheme.typography.labelMedium, color = MayaCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MayaLanguage.entries) { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.updateLanguage(lang) },
                            label = { Text(lang.displayName) },
                            modifier = Modifier.testTag("lang_${lang.name}")
                        )
                    }
                }
            }
        }

        // Voice Assistant Controls
        item {
            GlassPanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MayaCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Voice Assistant Engine", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                }
                SettingToggleRow(
                    title = "Wake Word (\"Hey Maya\")",
                    subtitle = "Respond to Hey Maya / हे माया commands",
                    checked = settings.wakeWordEnabled,
                    onCheckedChange = { viewModel.updateWakeWord(it) },
                    tag = "toggle_wake_word"
                )
                SettingToggleRow(
                    title = "Continuous Listening",
                    subtitle = "Automatically resume listening after a command finishes",
                    checked = settings.continuousListening,
                    onCheckedChange = { viewModel.updateContinuousListening(it) },
                    tag = "toggle_continuous_listening"
                )
                SettingToggleRow(
                    title = "Background Voice Service",
                    subtitle = "User-controlled persistent notification (tap Stop anytime)",
                    checked = voiceServiceRunning,
                    onCheckedChange = { enable ->
                        if (enable && !hasMic) {
                            onRequestMicPermission()
                            viewModel.postNotice("Grant Microphone permission first, then enable background voice service.")
                        } else {
                            viewModel.toggleBackgroundVoiceService(enable)
                        }
                    },
                    tag = "toggle_background_voice_service"
                )
                SettingToggleRow(
                    title = "Voice Response (Text-to-Speech)",
                    subtitle = "Speak verified results aloud in chosen language",
                    checked = settings.ttsEnabled,
                    onCheckedChange = { viewModel.updateTts(it, settings.ttsRate, settings.ttsPitch, settings.selectedVoiceName) },
                    tag = "toggle_tts"
                )
                Text("Speech Speed: %.2fx".format(settings.ttsRate), style = MaterialTheme.typography.labelSmall, color = NebulaSilver)
                Slider(
                    value = settings.ttsRate,
                    onValueChange = { viewModel.updateTts(settings.ttsEnabled, it, settings.ttsPitch, settings.selectedVoiceName) },
                    valueRange = 0.7f..1.5f
                )
                Text("Voice Pitch: %.2fx".format(settings.ttsPitch), style = MaterialTheme.typography.labelSmall, color = NebulaSilver)
                Slider(
                    value = settings.ttsPitch,
                    onValueChange = { viewModel.updateTts(settings.ttsEnabled, settings.ttsRate, it, settings.selectedVoiceName) },
                    valueRange = 0.7f..1.4f
                )
                if (voices.isNotEmpty()) {
                    Text("Installed System Voices (${voices.size})", style = MaterialTheme.typography.labelSmall, color = MayaCyan)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(voices, key = { it.name }) { v ->
                            FilterChip(
                                selected = settings.selectedVoiceName == v.name,
                                onClick = {
                                    viewModel.updateTts(settings.ttsEnabled, settings.ttsRate, settings.ttsPitch, v.name)
                                    viewModel.ttsManager.speak("Namaste, main Maya hoon.")
                                },
                                label = { Text(v.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Voice Guardian
        item {
            GlassPanelCard(borderColor = MayaViolet.copy(alpha = 0.7f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MayaViolet)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Voice Guardian (Local Acoustic Model)", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                }
                Text(
                    "Optional local speaker-matching using encrypted acoustic features. Never used as authentication for payments or high-risk actions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NebulaSilver
                )
                SettingToggleRow(
                    title = "Enable Voice Guardian",
                    subtitle = "Match threshold: ${(settings.voiceGuardianThreshold * 100).toInt()}%",
                    checked = settings.voiceGuardianEnabled,
                    onCheckedChange = { viewModel.updateVoiceGuardian(it, settings.voiceGuardianThreshold) },
                    tag = "toggle_voice_guardian"
                )
                Slider(
                    value = settings.voiceGuardianThreshold,
                    onValueChange = { viewModel.updateVoiceGuardian(settings.voiceGuardianEnabled, it) },
                    valueRange = 0.60f..0.90f
                )
                OutlinedTextField(
                    value = enrollName,
                    onValueChange = { enrollName = it },
                    label = { Text("Profile Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (!hasMic) onRequestMicPermission()
                            else viewModel.enrollVoiceProfile(enrollName)
                        },
                        enabled = !guardianBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("enroll_voice_button")
                    ) {
                        if (guardianBusy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianVoid)
                        else Text("Enroll (2.2s)")
                    }
                    OutlinedButton(
                        onClick = {
                            if (!hasMic) onRequestMicPermission()
                            else viewModel.verifyVoiceNow()
                        },
                        enabled = !guardianBusy && voiceProfiles.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("verify_voice_button")
                    ) {
                        Text("Verify Now", color = StarlightWhite)
                    }
                }
                guardianResult?.let { res ->
                    Text(
                        text = res.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (res.matched) MayaEmerald else MayaAmber
                    )
                }
                voiceProfiles.forEach { p ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("• ${p.profileName} (${p.sampleCount} samples, encrypted)", style = MaterialTheme.typography.bodySmall, color = StarlightWhite)
                        IconButton(onClick = { viewModel.deleteVoiceProfile(p.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete voice profile", tint = MayaCoral)
                        }
                    }
                }
            }
        }

        // Security, Privacy & Permissions Dashboard
        item {
            GlassPanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MayaEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Security & Permissions Center", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                }
                SettingToggleRow(
                    title = "Strict Action Confirmation",
                    subtitle = "Always confirm before calls, SMS drafts, or screen taps",
                    checked = settings.strictConfirmation,
                    onCheckedChange = { viewModel.updatePrivacy(it, settings.maskSensitiveContent) },
                    tag = "toggle_strict_confirmation"
                )
                SettingToggleRow(
                    title = "Mask Passwords, OTPs & Banking",
                    subtitle = "Automatically redact sensitive text in Accessibility & Notifications",
                    checked = settings.maskSensitiveContent,
                    onCheckedChange = { viewModel.updatePrivacy(settings.strictConfirmation, it) },
                    tag = "toggle_mask_sensitive"
                )

                PermissionStatusRow("Microphone (Voice & Guardian)", hasMic, onRequestMicPermission)
                PermissionStatusRow("Notifications (Reminders)", hasNotifPerm, onRequestNotificationPermission)
                PermissionStatusRow("Contacts (Search & Dial)", hasContacts, onRequestContactsPermission)
                PermissionStatusRow("Calendar (Schedule Details)", hasCalendar, onRequestCalendarPermission)
                PermissionStatusRow("Bluetooth (Maya Home)", hasBt, onRequestBluetoothPermission)
                PermissionStatusRow("Accessibility Service", accEnabled) {
                    AccessibilityBridge.openAccessibilitySettings(context)
                }
                PermissionStatusRow("Notification Listener", notifListenerEnabled) {
                    NotificationBridge.openNotificationAccessSettings(context)
                }
            }
        }

        // Backend & Cloud Status
        item {
            GlassPanelCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MayaCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Backend & Sync Status", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                }
                Text(backendStatus.statusSummary, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                FirebaseRequiredNoticeBanner(
                    text = "Firebase setup was declined, so Gemini AI Logic & Firestore cloud sync are offline. Local AES-256 Room vault + encrypted SAF backup/restore are active."
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = StarlightWhite)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = if (granted) "Granted" else "Not granted",
                tint = if (granted) MayaEmerald else MayaAmber,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = StarlightWhite)
        }
        OutlinedButton(onClick = onAction) {
            Text(if (granted) "Verified" else "Grant", style = MaterialTheme.typography.labelSmall, color = if (granted) MayaEmerald else MayaCyan)
        }
    }
}
