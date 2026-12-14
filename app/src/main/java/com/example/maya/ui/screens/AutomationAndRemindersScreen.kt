package com.example.maya.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.maya.automation.MacroStepSpec
import com.example.maya.memory.AutomationMacroEntity
import com.example.maya.memory.ReminderEntity
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.GlassPanelCard
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.MayaAmber
import com.example.ui.theme.MayaCoral
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaEmerald
import com.example.ui.theme.MayaViolet
import com.example.ui.theme.NebulaSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutomationAndRemindersScreen(
    viewModel: MayaViewModel,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val macros by viewModel.macros.collectAsStateWithLifecycle()
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val macroProgress by viewModel.macroProgressText.collectAsStateWithLifecycle()
    val lastReport by viewModel.lastMacroReport.collectAsStateWithLifecycle()

    var showCreateMacroDialog by remember { mutableStateOf(false) }
    var showCreateReminderDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = DeepSpaceSurface,
            contentColor = MayaCyan
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Macros (${macros.size})") },
                icon = { Icon(Icons.Rounded.AutoMode, contentDescription = null) },
                modifier = Modifier.testTag("tab_macros")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Reminders (${reminders.count { !it.isCompleted && !it.isCancelled }})") },
                icon = { Icon(Icons.Rounded.Alarm, contentDescription = null) },
                modifier = Modifier.testTag("tab_reminders")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("History") },
                icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                modifier = Modifier.testTag("tab_task_history")
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AI Automation Engine", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
                                Text("Multi-step tasks with permissions & verification", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                            }
                            Button(
                                onClick = { showCreateMacroDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                                modifier = Modifier.testTag("create_macro_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New")
                            }
                        }
                    }

                    if (macroProgress != null) {
                        item {
                            GlassPanelCard(borderColor = MayaCyan) {
                                Text(macroProgress!!, style = MaterialTheme.typography.bodyMedium, color = MayaCyan)
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MayaCyan)
                            }
                        }
                    }

                    if (lastReport != null) {
                        item {
                            GlassPanelCard(borderColor = MayaEmerald) {
                                Text(
                                    "LAST VERIFICATION • ${lastReport!!.macroName} (${lastReport!!.status})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MayaEmerald
                                )
                                lastReport!!.stepLogs.forEach { line ->
                                    Text(line, style = MaterialTheme.typography.bodySmall, color = StarlightWhite)
                                }
                            }
                        }
                    }

                    items(macros, key = { it.id }) { macro ->
                        MacroCard(
                            macro = macro,
                            stepCount = viewModel.automationEngine.decodeSteps(macro.stepsJson).size,
                            onRun = { viewModel.runMacro(macro) },
                            onDelete = { viewModel.deleteCustomMacro(macro.id) }
                        )
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tasks & Reminders", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
                                Text("AlarmManager background notifications + system alarms", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                            }
                            Button(
                                onClick = {
                                    onRequestNotificationPermission()
                                    showCreateReminderDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MayaCyan, contentColor = ObsidianVoid),
                                modifier = Modifier.testTag("create_reminder_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = { viewModel.deviceControl.setSystemAlarm(7, 0, "Maya Morning Alarm") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_system_alarm_button"),
                            border = BorderStroke(1.dp, MayaViolet)
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MayaViolet)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Android Clock Alarm (07:00)", color = StarlightWhite)
                        }
                    }

                    if (reminders.isEmpty()) {
                        item {
                            GlassPanelCard {
                                Text("No reminders scheduled yet.", style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                                Text("Tap Add or say \"Maya, mujhe 15 min baad reminder do\".", style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                            }
                        }
                    } else {
                        items(reminders, key = { it.id }) { rem ->
                            ReminderCard(
                                reminder = rem,
                                onComplete = { viewModel.completeReminder(rem) },
                                onCancel = { viewModel.cancelReminder(rem) },
                                onDelete = { viewModel.deleteReminder(rem.id) }
                            )
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("Verified Execution History", style = MaterialTheme.typography.headlineSmall, color = StarlightWhite)
                    }
                    if (taskLogs.isEmpty()) {
                        item {
                            GlassPanelCard {
                                Text("No executed tasks recorded yet.", style = MaterialTheme.typography.bodyMedium, color = NebulaSilver)
                            }
                        }
                    } else {
                        items(taskLogs, key = { it.id }) { log ->
                            GlassPanelCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.command, style = MaterialTheme.typography.titleMedium, color = StarlightWhite, modifier = Modifier.weight(1f))
                                    Text(
                                        log.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.status == "VERIFIED_SUCCESS") MayaEmerald else MayaAmber
                                    )
                                }
                                Text(log.planSummary, style = MaterialTheme.typography.bodySmall, color = MayaCyan)
                                Text(log.verificationReport, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateMacroDialog) {
        CreateMacroDialog(
            onDismiss = { showCreateMacroDialog = false },
            onSave = { name, trigger, actionType, param ->
                viewModel.createCustomMacro(
                    name = name,
                    trigger = trigger,
                    desc = "Custom user macro ($actionType)",
                    steps = listOf(
                        MacroStepSpec(title = "$actionType: $param", actionType = actionType, param1 = param, param2 = name),
                        MacroStepSpec(title = "Record macro run in Memory Vault", actionType = "SAVE_MEMORY_NOTE", param1 = name, param2 = "Executed custom macro ($actionType)")
                    )
                )
                showCreateMacroDialog = false
            }
        )
    }

    if (showCreateReminderDialog) {
        CreateReminderDialog(
            onDismiss = { showCreateReminderDialog = false },
            onSave = { title, notes, minutes, repeat ->
                viewModel.addReminder(title, notes, minutes, repeat)
                showCreateReminderDialog = false
            }
        )
    }
}

@Composable
private fun MacroCard(
    macro: AutomationMacroEntity,
    stepCount: Int,
    onRun: () -> Unit,
    onDelete: () -> Unit
) {
    GlassPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(macro.name, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Text("Trigger: \"${macro.triggerPhrase}\"", style = MaterialTheme.typography.bodySmall, color = MayaCyan)
            }
            if (!macro.isBuiltIn) {
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_macro_${macro.id}")) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete custom macro", tint = MayaCoral)
                }
            }
        }
        Text(macro.description, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
        Text("Permissions: ${macro.requiredPermissions} • $stepCount steps", style = MaterialTheme.typography.labelSmall, color = MayaAmber)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Last status: ${macro.lastRunStatus}", style = MaterialTheme.typography.labelSmall, color = NebulaSilver)
            Button(
                onClick = onRun,
                colors = ButtonDefaults.buttonColors(containerColor = MayaViolet, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("run_macro_${macro.id}")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Run Macro")
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.getDefault()) }
    val statusColor = when {
        reminder.isCompleted -> MayaEmerald
        reminder.isCancelled -> MayaCoral
        else -> MayaCyan
    }
    GlassPanelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(reminder.title, style = MaterialTheme.typography.titleMedium, color = StarlightWhite)
                Text("${fmt.format(Date(reminder.triggerTimeMillis))} • ${reminder.repeatInterval}", style = MaterialTheme.typography.bodySmall, color = statusColor)
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_reminder_${reminder.id}")) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder", tint = NebulaSilver)
            }
        }
        if (reminder.notes.isNotBlank()) {
            Text(reminder.notes, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
        }
        if (!reminder.isCompleted && !reminder.isCancelled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onComplete, modifier = Modifier.testTag("complete_reminder_${reminder.id}")) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MayaEmerald, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Complete", color = MayaEmerald)
                }
                OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("cancel_reminder_${reminder.id}")) {
                    Icon(Icons.Rounded.Cancel, contentDescription = null, tint = MayaCoral, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel", color = MayaCoral)
                }
            }
        }
    }
}

@Composable
private fun CreateMacroDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, trigger: String, actionType: String, param: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("Maya, mera macro chalu karo") }
    var actionType by remember { mutableStateOf("LAUNCH_APP") }
    var param by remember { mutableStateOf("YouTube") }

    val options = listOf("LAUNCH_APP", "BROWSER_SEARCH", "OPEN_SETTINGS", "MEDIA_CONTROL", "READ_CALENDAR")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Automation Macro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Macro Name") }, singleLine = true)
                OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Voice Trigger Phrase") }, singleLine = true)
                Text("Primary Action", style = MaterialTheme.typography.labelMedium, color = MayaCyan)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.take(3).forEach { opt ->
                        FilterChip(
                            selected = actionType == opt,
                            onClick = { actionType = opt },
                            label = { Text(opt.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MayaCyan.copy(alpha = 0.2f))
                        )
                    }
                }
                OutlinedTextField(
                    value = param,
                    onValueChange = { param = it },
                    label = { Text("Target Parameter (app, query, wifi/sound)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name.ifBlank { "My Custom Macro" }, trigger, actionType, param) }) {
                Text("Save Macro")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CreateReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, minutesFromNow: Int, repeat: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var minutesText by remember { mutableStateOf("10") }
    var repeat by remember { mutableStateOf("NONE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder Title") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, singleLine = true)
                OutlinedTextField(value = minutesText, onValueChange = { minutesText = it.filter(Char::isDigit) }, label = { Text("Trigger after (minutes)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("NONE", "DAILY", "WEEKLY").forEach { mode ->
                        FilterChip(
                            selected = repeat == mode,
                            onClick = { repeat = mode },
                            label = { Text(mode) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    title.ifBlank { "Maya Reminder" },
                    notes,
                    minutesText.toIntOrNull()?.coerceAtLeast(1) ?: 10,
                    repeat
                )
            }) { Text("Schedule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
