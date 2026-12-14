package com.example.maya.automation

import com.example.maya.accessibility.AccessibilityBridge
import com.example.maya.agent.MayaAgentEngine
import com.example.maya.agent.StepStatus
import com.example.maya.ai.AgentTool
import com.example.maya.ai.PlannedStep
import com.example.maya.memory.AutomationMacroEntity
import com.example.maya.memory.MayaDao
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class MacroStepSpec(
    val title: String,
    val actionType: String, // READ_CALENDAR, READ_NOTIFICATIONS, OPEN_SETTINGS, LAUNCH_APP, MEDIA_CONTROL, WAIT_SCREEN_TEXT, DELAY_MS, SAVE_MEMORY_NOTE, BROWSER_SEARCH
    val param1: String = "",
    val param2: String = "",
    val continueOnError: Boolean = true
)

data class MacroExecutionReport(
    val macroName: String,
    val verifiedSteps: Int,
    val totalSteps: Int,
    val status: String,
    val stepLogs: List<String>
)

class AutomationEngine(
    private val dao: MayaDao,
    private val agentEngine: MayaAgentEngine
) {
    val macros: Flow<List<AutomationMacroEntity>> = dao.observeMacros()

    suspend fun ensureBuiltInMacrosSeeded() {
        if (dao.countMacros() > 0) return
        val defaults = listOf(
            AutomationMacroEntity(
                name = "Subah Ki Briefing (Morning Routine)",
                triggerPhrase = "Maya, morning routine chalu karo",
                description = "Reads upcoming calendar events, checks authorized notifications, and logs a daily check-in note.",
                requiredPermissions = "READ_CALENDAR, NOTIFICATION_LISTENER",
                stepsJson = encodeSteps(
                    listOf(
                        MacroStepSpec("Check upcoming Calendar schedule", "READ_CALENDAR"),
                        MacroStepSpec("Inspect active Notifications", "READ_NOTIFICATIONS"),
                        MacroStepSpec("Log morning check-in to Encrypted Vault", "SAVE_MEMORY_NOTE", "Morning Briefing", "Completed Maya Morning Routine")
                    )
                ),
                isBuiltIn = true
            ),
            AutomationMacroEntity(
                name = "Focus & Silent Workspace",
                triggerPhrase = "Maya, focus mode lagao",
                description = "Mutes media playback, opens Android Sound settings panel for DND review, and saves focus session note.",
                requiredPermissions = "None (Standard Android Intents)",
                stepsJson = encodeSteps(
                    listOf(
                        MacroStepSpec("Toggle media mute", "MEDIA_CONTROL", "mute"),
                        MacroStepSpec("Save focus session start in vault", "SAVE_MEMORY_NOTE", "Focus Session", "Started deep work focus macro"),
                        MacroStepSpec("Open Sound & Volume Panel", "OPEN_SETTINGS", "sound")
                    )
                ),
                isBuiltIn = true
            ),
            AutomationMacroEntity(
                name = "Screen & Accessibility Diagnostic",
                triggerPhrase = "Maya, screen check karo",
                description = "Verifies Accessibility Service visibility, reads non-sensitive screen text, and reports UI readiness.",
                requiredPermissions = "ACCESSIBILITY_SERVICE",
                stepsJson = encodeSteps(
                    listOf(
                        MacroStepSpec("Wait 400ms for active window settle", "DELAY_MS", "400"),
                        MacroStepSpec("Check visible screen text", "READ_SCREEN")
                    )
                ),
                isBuiltIn = true
            ),
            AutomationMacroEntity(
                name = "Quick News & Research Launch",
                triggerPhrase = "Maya, tech news kholo",
                description = "Opens device browser to search latest AI & Android technology headlines.",
                requiredPermissions = "None (Browser Intent)",
                stepsJson = encodeSteps(
                    listOf(
                        MacroStepSpec("Open browser search for latest AI news", "BROWSER_SEARCH", "latest Android AI news India")
                    )
                ),
                isBuiltIn = true
            )
        )
        defaults.forEach { dao.upsertMacro(it) }
    }

    suspend fun createCustomMacro(
        name: String,
        triggerPhrase: String,
        description: String,
        steps: List<MacroStepSpec>
    ): Long {
        val perms = steps.mapNotNull {
            when (it.actionType) {
                "READ_CALENDAR" -> "READ_CALENDAR"
                "READ_NOTIFICATIONS" -> "NOTIFICATION_LISTENER"
                "READ_SCREEN", "WAIT_SCREEN_TEXT" -> "ACCESSIBILITY_SERVICE"
                else -> null
            }
        }.distinct().joinToString(", ").ifBlank { "Standard Android APIs" }

        return dao.upsertMacro(
            AutomationMacroEntity(
                name = name.trim().ifBlank { "Custom Macro" },
                triggerPhrase = triggerPhrase.trim().ifBlank { "Maya, custom macro" },
                description = description.trim().ifBlank { "User-created multi-step automation" },
                requiredPermissions = perms,
                stepsJson = encodeSteps(steps),
                isBuiltIn = false
            )
        )
    }

    suspend fun deleteCustomMacro(id: Long) = dao.deleteCustomMacro(id)

    suspend fun executeMacro(
        macro: AutomationMacroEntity,
        maskSensitive: Boolean,
        onStepProgress: (stepIndex: Int, total: Int, statusLine: String) -> Unit
    ): MacroExecutionReport {
        val steps = decodeSteps(macro.stepsJson)
        val logs = mutableListOf<String>()
        var verifiedCount = 0

        for ((index, spec) in steps.withIndex()) {
            onStepProgress(index + 1, steps.size, "Running: ${spec.title}")
            val (ok, msg) = runMacroStep(spec, maskSensitive)
            if (ok) {
                verifiedCount++
                logs.add("✓ [${index + 1}/${steps.size}] ${spec.title}: $msg")
            } else {
                logs.add("✗ [${index + 1}/${steps.size}] ${spec.title}: $msg")
                if (!spec.continueOnError) {
                    logs.add("Stopped early due to step failure (error recovery policy).")
                    break
                }
            }
        }

        val overallStatus = when {
            steps.isEmpty() -> "FAILED"
            verifiedCount == steps.size -> "VERIFIED_SUCCESS"
            verifiedCount > 0 -> "PARTIAL"
            else -> "FAILED"
        }

        val now = System.currentTimeMillis()
        dao.updateMacroStatus(macro.id, overallStatus, now)
        agentEngine.logExecution(
            command = "Macro: ${macro.name}",
            planSummary = "${steps.size} steps (${macro.triggerPhrase})",
            status = overallStatus,
            verificationReport = logs.joinToString("\n")
        )

        return MacroExecutionReport(
            macroName = macro.name,
            verifiedSteps = verifiedCount,
            totalSteps = steps.size,
            status = overallStatus,
            stepLogs = logs
        )
    }

    private suspend fun runMacroStep(spec: MacroStepSpec, maskSensitive: Boolean): Pair<Boolean, String> {
        return when (spec.actionType) {
            "DELAY_MS" -> {
                val ms = spec.param1.toLongOrNull()?.coerceIn(100L, 10_000L) ?: 500L
                delay(ms)
                true to "Waited ${ms}ms."
            }
            "WAIT_SCREEN_TEXT" -> {
                if (!AccessibilityBridge.isConnected.value) {
                    return false to "Accessibility Service is off; cannot verify screen condition."
                }
                val expected = spec.param1.trim()
                repeat(4) {
                    val texts = AccessibilityBridge.readScreenText(maskSensitive)
                    if (texts.any { it.contains(expected, ignoreCase = true) }) {
                        return true to "Verified text \"$expected\" visible on screen."
                    }
                    delay(400L)
                }
                false to "Condition timed out: \"$expected\" not detected on screen."
            }
            else -> {
                val planned = when (spec.actionType) {
                    "READ_CALENDAR" -> PlannedStep("m", spec.title, AgentTool.READ_CALENDAR)
                    "READ_NOTIFICATIONS" -> PlannedStep("m", spec.title, AgentTool.READ_NOTIFICATIONS)
                    "READ_SCREEN" -> PlannedStep("m", spec.title, AgentTool.READ_SCREEN)
                    "OPEN_SETTINGS" -> PlannedStep("m", spec.title, AgentTool.OPEN_SETTINGS, mapOf("section" to spec.param1))
                    "LAUNCH_APP" -> PlannedStep("m", spec.title, AgentTool.LAUNCH_APP, mapOf("appName" to spec.param1))
                    "MEDIA_CONTROL" -> PlannedStep("m", spec.title, AgentTool.MEDIA_CONTROL, mapOf("action" to spec.param1))
                    "BROWSER_SEARCH" -> PlannedStep("m", spec.title, AgentTool.BROWSER_SEARCH, mapOf("query" to spec.param1))
                    "SAVE_MEMORY_NOTE" -> PlannedStep(
                        "m",
                        spec.title,
                        AgentTool.SAVE_MEMORY_NOTE,
                        mapOf("title" to spec.param1.ifBlank { "Macro Note" }, "body" to spec.param2.ifBlank { spec.title })
                    )
                    else -> return false to "Unsupported step type: ${spec.actionType}"
                }
                val outcome = agentEngine.executeStep(planned, maskSensitive, userConfirmed = false)
                (outcome.status == StepStatus.VERIFIED_SUCCESS) to outcome.message
            }
        }
    }

    fun decodeSteps(stepsJson: String): List<MacroStepSpec> {
        return try {
            val arr = JSONArray(stepsJson)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                MacroStepSpec(
                    title = obj.optString("title", "Step ${i + 1}"),
                    actionType = obj.optString("actionType", "DELAY_MS"),
                    param1 = obj.optString("param1", ""),
                    param2 = obj.optString("param2", ""),
                    continueOnError = obj.optBoolean("continueOnError", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeSteps(steps: List<MacroStepSpec>): String {
        return JSONArray().apply {
            steps.forEach { s ->
                put(
                    JSONObject().apply {
                        put("title", s.title)
                        put("actionType", s.actionType)
                        put("param1", s.param1)
                        put("param2", s.param2)
                        put("continueOnError", s.continueOnError)
                    }
                )
            }
        }.toString()
    }
}
