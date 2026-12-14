package com.example.maya.agent

import android.accessibilityservice.AccessibilityService
import com.example.maya.accessibility.AccessibilityBridge
import com.example.maya.ai.AgentPlan
import com.example.maya.ai.AgentTool
import com.example.maya.ai.PlannedStep
import com.example.maya.calendar.CalendarController
import com.example.maya.camera.DeviceControlController
import com.example.maya.contacts.ContactsController
import com.example.maya.memory.MayaDao
import com.example.maya.memory.MemoryRepository
import com.example.maya.memory.TaskExecutionLogEntity
import com.example.maya.notifications.NotificationBridge
import com.example.maya.reminders.ReminderScheduler

enum class StepStatus {
    PENDING,
    RUNNING,
    AWAITING_CONFIRMATION,
    VERIFIED_SUCCESS,
    FAILED,
    RESTRICTED,
    CANCELLED
}

data class ExecutedStepState(
    val step: PlannedStep,
    val status: StepStatus = StepStatus.PENDING,
    val detail: String = ""
)

data class ActiveExecutionState(
    val plan: AgentPlan,
    val stepStates: List<ExecutedStepState>,
    val isRunning: Boolean,
    val finalSummary: String? = null
)

data class PendingConfirmation(
    val step: PlannedStep,
    val title: String,
    val message: String,
    val onApprove: () -> Unit,
    val onDeny: () -> Unit
)

data class StepOutcome(
    val status: StepStatus,
    val message: String,
    val spokenReply: String,
    val navigateToModule: String? = null,
    val isPlaceholderAi: Boolean = false
)

class MayaAgentEngine(
    private val deviceControl: DeviceControlController,
    private val contactsController: ContactsController,
    private val calendarController: CalendarController,
    private val reminderScheduler: ReminderScheduler,
    private val memoryRepository: MemoryRepository,
    private val dao: MayaDao
) {
    suspend fun executeStep(
        step: PlannedStep,
        maskSensitive: Boolean,
        userConfirmed: Boolean
    ): StepOutcome {
        return when (step.tool) {
            AgentTool.LAUNCH_APP -> {
                val appName = step.parameters["appName"].orEmpty()
                val res = deviceControl.launchAppByName(appName)
                StepOutcome(
                    status = if (res.verified) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = res.summary,
                    spokenReply = if (res.verified) "$appName khol diya hai." else res.summary
                )
            }
            AgentTool.OPEN_CAMERA -> {
                val res = deviceControl.openCamera()
                StepOutcome(
                    status = if (res.verified) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = res.summary,
                    spokenReply = if (res.verified) "Camera khol diya hai." else res.summary
                )
            }
            AgentTool.CREATE_REMINDER -> {
                val title = step.parameters["title"].orEmpty().ifBlank { "Maya Reminder" }
                val minutes = step.parameters["minutesFromNow"]?.toIntOrNull() ?: 15
                val triggerAt = System.currentTimeMillis() + minutes * 60_000L
                val result = reminderScheduler.createAndScheduleReminder(
                    title = title,
                    notes = "Created via Maya Voice Agent",
                    triggerTimeMillis = triggerAt,
                    repeatInterval = "NONE"
                )
                StepOutcome(
                    status = if (result.scheduled) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = result.verificationMessage,
                    spokenReply = if (result.scheduled) {
                        "Reminder set ho gaya: $title ($minutes minute baad)."
                    } else {
                        result.verificationMessage
                    }
                )
            }
            AgentTool.SET_ALARM -> {
                val hour = step.parameters["hour"]?.toIntOrNull() ?: 7
                val min = step.parameters["minute"]?.toIntOrNull() ?: 0
                val label = step.parameters["label"].orEmpty()
                val res = deviceControl.setSystemAlarm(hour, min, label)
                StepOutcome(
                    status = if (res.verified) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = res.summary,
                    spokenReply = if (res.verified) "Alarm setup open kar diya hai." else res.summary
                )
            }
            AgentTool.READ_CALENDAR -> {
                if (!calendarController.hasReadCalendarPermission()) {
                    return StepOutcome(
                        status = StepStatus.RESTRICTED,
                        message = "READ_CALENDAR permission not granted. Grant Calendar permission in Settings or Tools.",
                        spokenReply = "Calendar padhne ke liye Calendar permission chahiye."
                    )
                }
                val res = calendarController.getUpcomingEvents()
                res.fold(
                    onSuccess = { events ->
                        if (events.isEmpty()) {
                            StepOutcome(
                                status = StepStatus.VERIFIED_SUCCESS,
                                message = "Verified: 0 upcoming calendar events in the next 7 days.",
                                spokenReply = "Agle 7 dino mein aapke calendar par koi upcoming event nahi mila."
                            )
                        } else {
                            val summary = events.take(4).joinToString("\n") { "• ${it.title} (${it.formattedTime()})" }
                            StepOutcome(
                                status = StepStatus.VERIFIED_SUCCESS,
                                message = "Found ${events.size} upcoming events:\n$summary",
                                spokenReply = "Aapke ${events.size} upcoming events hain. Pehla hai ${events.first().title}."
                            )
                        }
                    },
                    onFailure = { err ->
                        StepOutcome(StepStatus.FAILED, err.localizedMessage ?: "Calendar query failed", "Calendar read nahi ho paya.")
                    }
                )
            }
            AgentTool.CREATE_CALENDAR_EVENT -> {
                val title = step.parameters["title"].orEmpty()
                val ok = calendarController.openAddCalendarEvent(title)
                StepOutcome(
                    status = if (ok) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = if (ok) "Opened Android Calendar event editor." else "Calendar app unavailable.",
                    spokenReply = if (ok) "Calendar event composer khol diya hai." else "Calendar app nahi mila."
                )
            }
            AgentTool.SEARCH_CONTACTS -> {
                if (!contactsController.hasReadContactsPermission()) {
                    return StepOutcome(
                        status = StepStatus.RESTRICTED,
                        message = "READ_CONTACTS permission required. Grant Contacts permission in Permissions panel.",
                        spokenReply = "Contacts search karne ke liye Contacts permission zaroori hai."
                    )
                }
                val q = step.parameters["query"].orEmpty()
                contactsController.searchContacts(q).fold(
                    onSuccess = { contacts ->
                        if (contacts.isEmpty()) {
                            StepOutcome(
                                status = StepStatus.VERIFIED_SUCCESS,
                                message = "No contacts matched \"$q\".",
                                spokenReply = "$q naam ka koi contact nahi mila."
                            )
                        } else {
                            val list = contacts.take(5).joinToString("\n") { "• ${it.name}: ${it.phoneNumber}" }
                            StepOutcome(
                                status = StepStatus.VERIFIED_SUCCESS,
                                message = "Found ${contacts.size} contact(s):\n$list",
                                spokenReply = "${contacts.size} contacts mile. Pehla hai ${contacts.first().name}."
                            )
                        }
                    },
                    onFailure = { err ->
                        StepOutcome(StepStatus.FAILED, err.localizedMessage ?: "Contacts lookup failed", "Contacts lookup fail ho gaya.")
                    }
                )
            }
            AgentTool.INITIATE_CALL -> {
                val target = step.parameters["target"].orEmpty()
                val number = if (target.any { it.isDigit() }) {
                    target
                } else if (contactsController.hasReadContactsPermission()) {
                    contactsController.searchContacts(target, 1).getOrNull()?.firstOrNull()?.phoneNumber.orEmpty()
                } else ""
                if (number.isBlank()) {
                    StepOutcome(
                        status = StepStatus.FAILED,
                        message = "Could not resolve phone number for \"$target\" (grant READ_CONTACTS or say a number).",
                        spokenReply = "$target ka phone number nahi mila."
                    )
                } else {
                    val ok = contactsController.initiateCall(number, directCallAfterConfirmation = userConfirmed)
                    StepOutcome(
                        status = if (ok) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                        message = if (ok) "Call/Dialer launched for $number." else "Failed to open dialer.",
                        spokenReply = if (ok) "$target ko call initiate kar diya hai." else "Call start nahi ho paya."
                    )
                }
            }
            AgentTool.DRAFT_SMS -> {
                val target = step.parameters["target"].orEmpty()
                val body = step.parameters["body"].orEmpty()
                val ok = contactsController.draftSms(target, body)
                StepOutcome(
                    status = if (ok) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = if (ok) "SMS draft opened in messaging app for user review." else "No SMS app found.",
                    spokenReply = if (ok) "SMS draft khol diya hai, kripya verify karke bhejein." else "Messaging app nahi mila."
                )
            }
            AgentTool.READ_NOTIFICATIONS -> {
                val active = NotificationBridge.notifications.value
                if (!NotificationBridge.isConnected.value && active.isEmpty()) {
                    StepOutcome(
                        status = StepStatus.RESTRICTED,
                        message = "Notification Listener is not enabled. Enable Maya AI in Notification Access settings.",
                        spokenReply = "Notifications padhne ke liye pehle Notification Access on kijiye."
                    )
                } else if (active.isEmpty()) {
                    StepOutcome(
                        status = StepStatus.VERIFIED_SUCCESS,
                        message = "Verified: No active notifications right now.",
                        spokenReply = "Abhi koi nayi notification nahi hai."
                    )
                } else {
                    val summary = active.take(4).joinToString("\n") { "• ${it.title}: ${it.text}" }
                    StepOutcome(
                        status = StepStatus.VERIFIED_SUCCESS,
                        message = "Active notifications (${active.size}):\n$summary",
                        spokenReply = "Aapki ${active.size} active notifications hain. Latest hai ${active.first().title}."
                    )
                }
            }
            AgentTool.READ_SCREEN -> {
                if (!AccessibilityBridge.isConnected.value) {
                    StepOutcome(
                        status = StepStatus.RESTRICTED,
                        message = "Maya Accessibility Service is off. Enable it in Android Accessibility Settings to read screen text.",
                        spokenReply = "Screen padhne ke liye Accessibility Service enable karni hogi."
                    )
                } else {
                    val lines = AccessibilityBridge.readScreenText(maskSensitive)
                    StepOutcome(
                        status = StepStatus.VERIFIED_SUCCESS,
                        message = if (lines.isEmpty()) "Screen has no readable text nodes." else lines.take(8).joinToString(" • "),
                        spokenReply = if (lines.isEmpty()) "Screen par koi text nahi mila." else "Screen par dikh raha hai: ${lines.take(3).joinToString(", ")}"
                    )
                }
            }
            AgentTool.TAP_SCREEN_ELEMENT -> {
                if (!AccessibilityBridge.isConnected.value) {
                    StepOutcome(
                        status = StepStatus.RESTRICTED,
                        message = "Enable Maya Accessibility Service to tap screen elements.",
                        spokenReply = "Tap karne ke liye Accessibility Service on karni hogi."
                    )
                } else {
                    val target = step.parameters["target"].orEmpty()
                    val ok = AccessibilityBridge.tapElementByText(target)
                    StepOutcome(
                        status = if (ok) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                        message = if (ok) "Verified click on \"$target\"." else "Element \"$target\" was not found on active screen.",
                        spokenReply = if (ok) "$target par tap kar diya." else "$target screen par nahi mila."
                    )
                }
            }
            AgentTool.TYPE_SCREEN_TEXT -> {
                val text = step.parameters["text"].orEmpty()
                val ok = AccessibilityBridge.typeTextIntoFocusedField(text)
                StepOutcome(
                    status = if (ok) StepStatus.VERIFIED_SUCCESS else StepStatus.RESTRICTED,
                    message = if (ok) "Typed authorized text into focused non-password field." else "No non-password editable field focused or Accessibility off.",
                    spokenReply = if (ok) "Text type kar diya hai." else "Type karne ke liye editable box focus mein nahi hai."
                )
            }
            AgentTool.NAVIGATE_DEVICE -> {
                val dir = step.parameters["action"].orEmpty()
                val globalAction = when (dir) {
                    "home" -> AccessibilityService.GLOBAL_ACTION_HOME
                    "recents" -> AccessibilityService.GLOBAL_ACTION_RECENTS
                    else -> AccessibilityService.GLOBAL_ACTION_BACK
                }
                val ok = AccessibilityBridge.performGlobalNavigation(globalAction)
                StepOutcome(
                    status = if (ok) StepStatus.VERIFIED_SUCCESS else StepStatus.RESTRICTED,
                    message = if (ok) "Executed navigation: $dir" else "Accessibility Service required for global navigation.",
                    spokenReply = if (ok) "Navigation $dir complete." else "Accessibility service chalu nahi hai."
                )
            }
            AgentTool.MEDIA_CONTROL -> {
                val res = deviceControl.controlMedia(step.parameters["action"].orEmpty())
                StepOutcome(
                    status = if (res.verified) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = res.summary,
                    spokenReply = res.summary
                )
            }
            AgentTool.OPEN_SETTINGS -> {
                val res = deviceControl.openPhoneSettings(step.parameters["section"].orEmpty())
                StepOutcome(
                    status = if (res.verified) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = listOfNotNull(res.summary, res.restrictionNote).joinToString(" "),
                    spokenReply = res.summary
                )
            }
            AgentTool.BROWSER_SEARCH -> {
                val res = deviceControl.openBrowserSearch(step.parameters["query"].orEmpty())
                StepOutcome(
                    status = if (res.verified) StepStatus.VERIFIED_SUCCESS else StepStatus.FAILED,
                    message = res.summary,
                    spokenReply = res.summary
                )
            }
            AgentTool.SAVE_MEMORY_NOTE -> {
                val title = step.parameters["title"].orEmpty().ifBlank { "Maya Note" }
                val body = step.parameters["body"].orEmpty()
                memoryRepository.saveNote(category = "NOTE", title = title, body = body, tags = "voice")
                StepOutcome(
                    status = StepStatus.VERIFIED_SUCCESS,
                    message = "Encrypted and saved to Maya Memory Vault: \"$body\"",
                    spokenReply = "Note aapke encrypted memory vault mein save kar diya hai."
                )
            }
            AgentTool.OPEN_MODULE -> {
                val module = step.parameters["module"].orEmpty()
                StepOutcome(
                    status = StepStatus.VERIFIED_SUCCESS,
                    message = "Navigated to Maya module: $module",
                    spokenReply = "$module module khol diya hai.",
                    navigateToModule = module
                )
            }
            AgentTool.CONVERSATIONAL_REPLY -> {
                val reply = step.parameters["reply"].orEmpty()
                StepOutcome(
                    status = StepStatus.VERIFIED_SUCCESS,
                    message = reply,
                    spokenReply = reply,
                    isPlaceholderAi = true
                )
            }
        }
    }

    suspend fun logExecution(
        command: String,
        planSummary: String,
        status: String,
        verificationReport: String
    ) {
        dao.insertTaskLog(
            TaskExecutionLogEntity(
                command = command,
                planSummary = planSummary,
                status = status,
                verificationReport = verificationReport
            )
        )
    }
}
