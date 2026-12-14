package com.example.maya.ai

import com.example.maya.settings.MayaLanguage
import java.util.Locale

enum class AgentTool {
    LAUNCH_APP,
    OPEN_CAMERA,
    CREATE_REMINDER,
    SET_ALARM,
    READ_CALENDAR,
    CREATE_CALENDAR_EVENT,
    SEARCH_CONTACTS,
    INITIATE_CALL,
    DRAFT_SMS,
    READ_NOTIFICATIONS,
    READ_SCREEN,
    TAP_SCREEN_ELEMENT,
    TYPE_SCREEN_TEXT,
    NAVIGATE_DEVICE,
    MEDIA_CONTROL,
    OPEN_SETTINGS,
    BROWSER_SEARCH,
    SAVE_MEMORY_NOTE,
    OPEN_MODULE,
    CONVERSATIONAL_REPLY
}

data class PlannedStep(
    val id: String,
    val title: String,
    val tool: AgentTool,
    val parameters: Map<String, String> = emptyMap(),
    val requiredPermission: String? = null,
    val requiresConfirmation: Boolean = false,
    val confirmationMessage: String? = null
)

data class AgentPlan(
    val userCommand: String,
    val intentSummary: String,
    val steps: List<PlannedStep>,
    val isPlaceholderAiReply: Boolean = false,
    val aiNotice: String? = null
)

data class StudioAnalysisResult(
    val summary: String,
    val isPlaceholder: Boolean,
    val firebaseRequiredNotice: String
)

/**
 * Single AI abstraction layer for Maya AI.
 * Currently backed by PlaceholderAiRepository because Firebase setup was declined.
 * Connect Firebase AI Logic to swap this interface to live Gemini models with zero UI rewrites.
 */
interface AiRepository {
    val isLiveGeminiConnected: Boolean
    val statusNotice: String

    suspend fun planUserCommand(
        command: String,
        language: MayaLanguage,
        installedApps: List<String>
    ): AgentPlan

    suspend fun generateConversationalResponse(
        prompt: String,
        language: MayaLanguage
    ): String

    suspend fun analyzeImageMetadata(
        prompt: String,
        widthPx: Int,
        heightPx: Int,
        aspectLabel: String
    ): StudioAnalysisResult

    suspend fun requestImageGeneration(prompt: String, style: String): StudioAnalysisResult

    suspend fun requestVideoGeneration(prompt: String): StudioAnalysisResult
}

class PlaceholderAiRepository : AiRepository {
    override val isLiveGeminiConnected: Boolean = false
    override val statusNotice: String =
        "AI features currently use sample placeholder mode because Firebase was not enabled. Live Gemini planning, chat, vision, and image generation require Firebase AI Logic."

    override suspend fun planUserCommand(
        command: String,
        language: MayaLanguage,
        installedApps: List<String>
    ): AgentPlan {
        val raw = command.trim()
        val lower = raw.lowercase(Locale.ROOT)
        val steps = mutableListOf<PlannedStep>()

        // 1. Open installed applications (Hindi / Hinglish / English)
        val openAppMatch = Regex(
            pattern = "(?:open|launch|start|kholo|khol|chalu karo|खोलो)\\s+([a-zA-Z0-9\\s.+]+)|([a-zA-Z0-9.+]+)\\s+(?:kholo|khol do|open karo|खोलो)",
            option = RegexOption.IGNORE_CASE
        ).find(raw)

        when {
            lower.contains("camera") || raw.contains("कैमरा") -> {
                steps += PlannedStep(
                    id = "step_camera",
                    title = "Open device Camera",
                    tool = AgentTool.OPEN_CAMERA
                )
            }
            lower.contains("calendar") || raw.contains("कैलेंडर") -> {
                if (lower.contains("add") || lower.contains("create") || lower.contains("schedule") || lower.contains("banao")) {
                    steps += PlannedStep(
                        id = "step_cal_add",
                        title = "Open Calendar event composer",
                        tool = AgentTool.CREATE_CALENDAR_EVENT,
                        parameters = mapOf("title" to raw)
                    )
                } else {
                    steps += PlannedStep(
                        id = "step_cal_read",
                        title = "Read upcoming Calendar events",
                        tool = AgentTool.READ_CALENDAR,
                        requiredPermission = "READ_CALENDAR"
                    )
                }
            }
            lower.contains("reminder") || lower.contains("yaad dila") || raw.contains("रिमाइंडर") || raw.contains("याद दिला") -> {
                val reminderTitle = raw
                    .replace(Regex("(?i)(maya|hey maya|mujhe|reminder|do|set|add|create|yaad dilana|yaad dila do|रिमाइंडर)"), "")
                    .trim()
                    .ifBlank { "Scheduled Maya Reminder" }
                steps += PlannedStep(
                    id = "step_reminder",
                    title = "Schedule reminder: $reminderTitle",
                    tool = AgentTool.CREATE_REMINDER,
                    parameters = mapOf("title" to reminderTitle, "minutesFromNow" to extractMinutes(lower).toString()),
                    requiredPermission = "POST_NOTIFICATIONS"
                )
            }
            lower.contains("alarm") || raw.contains("अलार्म") -> {
                val (hour, min) = extractTime(lower)
                steps += PlannedStep(
                    id = "step_alarm",
                    title = "Set system alarm for %02d:%02d".format(hour, min),
                    tool = AgentTool.SET_ALARM,
                    parameters = mapOf("hour" to hour.toString(), "minute" to min.toString(), "label" to "Maya Alarm")
                )
            }
            lower.contains("notification") || raw.contains("नोटिफिकेशन") -> {
                steps += PlannedStep(
                    id = "step_notif",
                    title = "Read authorized active notifications",
                    tool = AgentTool.READ_NOTIFICATIONS,
                    requiredPermission = "NOTIFICATION_LISTENER"
                )
            }
            lower.contains("call ") || lower.contains("phone lagao") || lower.contains("call karo") -> {
                val target = raw.replace(Regex("(?i)(maya|hey maya|call|karo|phone|lagao|ko)"), "").trim()
                steps += PlannedStep(
                    id = "step_call_lookup",
                    title = "Lookup contact & prepare call for \"$target\"",
                    tool = AgentTool.INITIATE_CALL,
                    parameters = mapOf("target" to target),
                    requiredPermission = "READ_CONTACTS",
                    requiresConfirmation = true,
                    confirmationMessage = "Confirm opening call/dialer for \"$target\"?"
                )
            }
            lower.contains("sms") || lower.contains("message bhejo") || lower.contains("text bhejo") -> {
                val target = raw.replace(Regex("(?i)(maya|hey maya|sms|message|bhejo|send|draft|ko)"), "").trim()
                steps += PlannedStep(
                    id = "step_sms",
                    title = "Draft SMS message (requires your confirmation)",
                    tool = AgentTool.DRAFT_SMS,
                    parameters = mapOf("target" to target, "body" to "Namaste, Maya AI se draft kiya gaya message."),
                    requiresConfirmation = true,
                    confirmationMessage = "Confirm drafting an SMS to \"$target\" in your messaging app?"
                )
            }
            lower.contains("contact") || lower.contains("number dhoond") -> {
                val q = raw.replace(Regex("(?i)(maya|hey maya|contact|contacts|search|find|number|dhoondho|batao)"), "").trim()
                steps += PlannedStep(
                    id = "step_contacts",
                    title = "Search device contacts for \"${q.ifBlank { "all" }}\"",
                    tool = AgentTool.SEARCH_CONTACTS,
                    parameters = mapOf("query" to q),
                    requiredPermission = "READ_CONTACTS"
                )
            }
            lower.contains("screen padho") || lower.contains("read screen") || lower.contains("screen par kya") -> {
                steps += PlannedStep(
                    id = "step_screen_read",
                    title = "Read visible non-sensitive screen text",
                    tool = AgentTool.READ_SCREEN,
                    requiredPermission = "ACCESSIBILITY_SERVICE"
                )
            }
            lower.startsWith("tap ") || lower.contains(" par click") -> {
                val target = raw.replace(Regex("(?i)(tap|click|par|karo|maya)"), "").trim()
                steps += PlannedStep(
                    id = "step_tap",
                    title = "Tap accessible UI element \"$target\"",
                    tool = AgentTool.TAP_SCREEN_ELEMENT,
                    parameters = mapOf("target" to target),
                    requiredPermission = "ACCESSIBILITY_SERVICE",
                    requiresConfirmation = true,
                    confirmationMessage = "Confirm letting Maya tap \"$target\" on screen?"
                )
            }
            lower.contains("play music") || lower.contains("pause music") || lower.contains("gaana") ||
                lower.contains("next song") || lower.contains("volume") -> {
                val action = when {
                    lower.contains("next") || lower.contains("agla") -> "next"
                    lower.contains("prev") || lower.contains("pichla") -> "previous"
                    lower.contains("volume up") || lower.contains("awaz badha") -> "volume_up"
                    lower.contains("volume down") || lower.contains("awaz kam") -> "volume_down"
                    lower.contains("mute") -> "mute"
                    else -> "play_pause"
                }
                steps += PlannedStep(
                    id = "step_media",
                    title = "Execute Android media control ($action)",
                    tool = AgentTool.MEDIA_CONTROL,
                    parameters = mapOf("action" to action)
                )
            }
            lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("bluetooth") ||
                lower.contains("battery") || lower.contains("display settings") -> {
                val sec = when {
                    lower.contains("wifi") || lower.contains("wi-fi") -> "wifi"
                    lower.contains("bluetooth") -> "bluetooth"
                    lower.contains("battery") -> "battery"
                    lower.contains("display") -> "display"
                    else -> "general"
                }
                steps += PlannedStep(
                    id = "step_settings",
                    title = "Open Android $sec settings panel",
                    tool = AgentTool.OPEN_SETTINGS,
                    parameters = mapOf("section" to sec)
                )
            }
            lower.contains("search ") || lower.contains("google ") || lower.contains("browse ") -> {
                val q = raw.replace(Regex("(?i)(maya|hey maya|search|google|browse|karo|par)"), "").trim()
                steps += PlannedStep(
                    id = "step_browser",
                    title = "Search web in device browser: \"$q\"",
                    tool = AgentTool.BROWSER_SEARCH,
                    parameters = mapOf("query" to q),
                    requiresConfirmation = false
                )
            }
            lower.contains("note save") || lower.contains("remember ") || lower.contains("yaad rakh") -> {
                val body = raw.replace(Regex("(?i)(maya|hey maya|note|save|karo|remember|yaad rakhna|yaad rakh)"), "").trim()
                steps += PlannedStep(
                    id = "step_memory",
                    title = "Save encrypted note to Maya Memory Vault",
                    tool = AgentTool.SAVE_MEMORY_NOTE,
                    parameters = mapOf("title" to "Voice Note", "body" to body.ifBlank { raw })
                )
            }
            lower.contains("chess") || raw.contains("शतरंज") -> {
                steps += PlannedStep(
                    id = "step_chess",
                    title = "Open Chess with Maya module",
                    tool = AgentTool.OPEN_MODULE,
                    parameters = mapOf("module" to "chess")
                )
            }
            lower.contains("smart home") || lower.contains("plug") || lower.contains("maya home") -> {
                steps += PlannedStep(
                    id = "step_home",
                    title = "Open Maya Home device control",
                    tool = AgentTool.OPEN_MODULE,
                    parameters = mapOf("module" to "home")
                )
            }
            openAppMatch != null -> {
                val appCandidate = (openAppMatch.groupValues[1].ifBlank { openAppMatch.groupValues[2] })
                    .replace(Regex("(?i)(maya|hey|please|app|karo|do)"), "")
                    .trim()
                steps += PlannedStep(
                    id = "step_launch_app",
                    title = "Launch installed Android app \"$appCandidate\"",
                    tool = AgentTool.LAUNCH_APP,
                    parameters = mapOf("appName" to appCandidate)
                )
            }
        }

        if (steps.isEmpty()) {
            // Check if command directly mentions an installed app name
            val directApp = installedApps.firstOrNull { app ->
                app.length >= 3 && lower.contains(app.lowercase(Locale.ROOT))
            }
            if (directApp != null && (lower.contains("khol") || lower.contains("open") || lower.contains("start"))) {
                steps += PlannedStep(
                    id = "step_launch_direct",
                    title = "Launch $directApp",
                    tool = AgentTool.LAUNCH_APP,
                    parameters = mapOf("appName" to directApp)
                )
            }
        }

        if (steps.isEmpty()) {
            val sampleReply = generateConversationalResponse(raw, language)
            return AgentPlan(
                userCommand = raw,
                intentSummary = "Conversational AI response (Sample Mode)",
                steps = listOf(
                    PlannedStep(
                        id = "step_reply",
                        title = "Respond in ${language.displayName}",
                        tool = AgentTool.CONVERSATIONAL_REPLY,
                        parameters = mapOf("reply" to sampleReply)
                    )
                ),
                isPlaceholderAiReply = true,
                aiNotice = statusNotice
            )
        }

        return AgentPlan(
            userCommand = raw,
            intentSummary = "Autonomous plan (${steps.size} executable Android step${if (steps.size > 1) "s" else ""})",
            steps = steps,
            isPlaceholderAiReply = false,
            aiNotice = null
        )
    }

    override suspend fun generateConversationalResponse(
        prompt: String,
        language: MayaLanguage
    ): String {
        return when (language) {
            MayaLanguage.HINDI ->
                "[सैंपल AI मोड] मैंने आपका संदेश पढ़ा: \"$prompt\"। लाइव Gemini AI उत्तर के लिए Firebase सक्षम करें। अभी आप मुझसे ऐप्स खोलने, रिमाइंडर सेट करने, कैलेंडर पढ़ने, कॉन्टैक्ट्स खोजने या ऑटोमेशन चलाने के लिए कह सकते हैं।"
            MayaLanguage.HINGLISH ->
                "[Sample AI Mode] Maine aapka command samjha: \"$prompt\". Live Gemini conversational reasoning ke liye Firebase enable karna zaroori hai. Abhi aap bol sakte hain: \"YouTube kholo\", \"Camera kholo\", \"Mujhe reminder do\", ya \"Mere calendar ki details batao\"!"
            MayaLanguage.ENGLISH ->
                "[Sample AI Mode] Received: \"$prompt\". Live Gemini AI responses require Firebase AI Logic. Meanwhile, all native Android actions work live — try \"Open YouTube\", \"Set a reminder\", \"Check my calendar\", or \"Open Camera\"."
        }
    }

    override suspend fun analyzeImageMetadata(
        prompt: String,
        widthPx: Int,
        heightPx: Int,
        aspectLabel: String
    ): StudioAnalysisResult {
        return StudioAnalysisResult(
            summary = "[Sample AI Mode] Loaded image (${widthPx}x${heightPx}, $aspectLabel) for prompt: \"$prompt\". Multimodal Gemini vision understanding requires Firebase AI Logic.",
            isPlaceholder = true,
            firebaseRequiredNotice = "Connect Firebase AI Logic to run live Gemini Vision analysis & image editing."
        )
    }

    override suspend fun requestImageGeneration(prompt: String, style: String): StudioAnalysisResult {
        return StudioAnalysisResult(
            summary = "[Sample AI Mode] Queued prompt \"$prompt\" ($style). Live Gemini Nano Banana image generation is disabled until Firebase AI Logic is enabled.",
            isPlaceholder = true,
            firebaseRequiredNotice = "Live Gemini image generation requires Firebase AI Logic (no API key needed once enabled)."
        )
    }

    override suspend fun requestVideoGeneration(prompt: String): StudioAnalysisResult {
        return StudioAnalysisResult(
            summary = "[Sample AI Mode] Video prompt \"$prompt\" recorded. Supported AI video generation requires a configured server-side Firebase backend.",
            isPlaceholder = true,
            firebaseRequiredNotice = "AI video generation requires Firebase backend integration."
        )
    }

    private fun extractMinutes(lower: String): Int {
        val m = Regex("(\\d+)\\s*(?:min|minute|minutes|मिनट)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        val h = Regex("(\\d+)\\s*(?:hour|hr|ghante|घंटे)").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        return when {
            h != null -> (h * 60).coerceIn(1, 1440)
            m != null -> m.coerceIn(1, 1440)
            else -> 15
        }
    }

    private fun extractTime(lower: String): Pair<Int, Int> {
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|baje)?").find(lower)
        val rawHour = match?.groupValues?.get(1)?.toIntOrNull() ?: 7
        val min = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
        val mer = match?.groupValues?.get(3).orEmpty()
        val hour24 = when {
            mer == "pm" && rawHour in 1..11 -> rawHour + 12
            mer == "am" && rawHour == 12 -> 0
            else -> rawHour.coerceIn(0, 23)
        }
        return hour24 to min.coerceIn(0, 59)
    }
}
