package com.example.maya.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.maya.accessibility.AccessibilityBridge
import com.example.maya.agent.ActiveExecutionState
import com.example.maya.agent.ExecutedStepState
import com.example.maya.agent.MayaAgentEngine
import com.example.maya.agent.PendingConfirmation
import com.example.maya.agent.StepStatus
import com.example.maya.ai.AiRepository
import com.example.maya.ai.PlaceholderAiRepository
import com.example.maya.ai.StudioAnalysisResult
import com.example.maya.automation.AutomationEngine
import com.example.maya.automation.MacroExecutionReport
import com.example.maya.automation.MacroStepSpec
import com.example.maya.backend.BackendStatusRepository
import com.example.maya.backend.BackendStatusSnapshot
import com.example.maya.calendar.CalendarController
import com.example.maya.calendar.CalendarEventItem
import com.example.maya.camera.DeviceControlController
import com.example.maya.camera.InstalledAppInfo
import com.example.maya.contacts.ContactEntry
import com.example.maya.contacts.ContactsController
import com.example.maya.extras.ChessBoardState
import com.example.maya.extras.ChessMove
import com.example.maya.extras.ChessPos
import com.example.maya.extras.MayaChessEngine
import com.example.maya.extras.PieceColor
import com.example.maya.home.MayaHomeController
import com.example.maya.home.PairedBluetoothItem
import com.example.maya.home.WifiStateInfo
import com.example.maya.memory.AutomationMacroEntity
import com.example.maya.memory.DecryptedMemoryNote
import com.example.maya.memory.DecryptedMessage
import com.example.maya.memory.MayaDatabase
import com.example.maya.memory.MemoryRepository
import com.example.maya.memory.ReminderEntity
import com.example.maya.memory.SmartPlugEntity
import com.example.maya.memory.TaskExecutionLogEntity
import com.example.maya.memory.VoiceProfileEntity
import com.example.maya.notifications.NotificationBridge
import com.example.maya.reminders.ReminderScheduler
import com.example.maya.settings.MayaLanguage
import com.example.maya.settings.MayaSettings
import com.example.maya.settings.MayaSettingsStore
import com.example.maya.voice.MayaSpeechManager
import com.example.maya.voice.MayaTtsManager
import com.example.maya.voice.MayaVoiceForegroundService
import com.example.maya.voice.VoiceGuardianManager
import com.example.maya.voice.VoiceOption
import com.example.maya.voice.VoiceServiceState
import com.example.maya.voice.VoiceVerificationResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MayaStatus {
    IDLE,
    LISTENING,
    THINKING,
    EXECUTING,
    SPEAKING,
    AWAITING_CONFIRMATION
}

class MayaViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = MayaDatabase.getInstance(appContext)
    private val dao = db.mayaDao()

    val memoryRepository = MemoryRepository(dao)
    val settingsStore = MayaSettingsStore(appContext)
    val backendStatusRepository = BackendStatusRepository()
    val aiRepository: AiRepository = PlaceholderAiRepository()
    val deviceControl = DeviceControlController(appContext)
    val contactsController = ContactsController(appContext)
    val calendarController = CalendarController(appContext)
    val reminderScheduler = ReminderScheduler(appContext, dao)
    val voiceGuardian = VoiceGuardianManager(appContext, dao)
    val homeController = MayaHomeController(appContext, dao)
    val agentEngine = MayaAgentEngine(
        deviceControl = deviceControl,
        contactsController = contactsController,
        calendarController = calendarController,
        reminderScheduler = reminderScheduler,
        memoryRepository = memoryRepository,
        dao = dao
    )
    val automationEngine = AutomationEngine(dao, agentEngine)
    val ttsManager = MayaTtsManager(appContext)
    val speechManager = MayaSpeechManager(appContext) { command, _ ->
        submitCommand(command)
    }

    val settings: StateFlow<MayaSettings> = settingsStore.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        MayaSettings()
    )

    val messages: StateFlow<List<DecryptedMessage>> = memoryRepository.messages.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val memoryNotes: StateFlow<List<DecryptedMemoryNote>> = memoryRepository.memoryNotes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val macros: StateFlow<List<AutomationMacroEntity>> = automationEngine.macros.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val taskLogs: StateFlow<List<TaskExecutionLogEntity>> = dao.observeTaskLogs().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val reminders: StateFlow<List<ReminderEntity>> = reminderScheduler.reminders.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val voiceProfiles: StateFlow<List<VoiceProfileEntity>> = voiceGuardian.profiles.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val smartPlugs: StateFlow<List<SmartPlugEntity>> = homeController.smartPlugs.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val isListening: StateFlow<Boolean> = speechManager.isListening
    val rmsLevel: StateFlow<Float> = speechManager.rmsNormalized
    val partialTranscript: StateFlow<String> = speechManager.partialText
    val speechStatusNote: StateFlow<String?> = speechManager.statusNote
    val isSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking
    val availableVoices: StateFlow<List<VoiceOption>> = ttsManager.availableVoices
    val voiceServiceRunning: StateFlow<Boolean> = VoiceServiceState.isRunning

    val accessibilityConnected: StateFlow<Boolean> = AccessibilityBridge.isConnected
    val accessibilityNodes = AccessibilityBridge.visibleNodes
    val notificationConnected: StateFlow<Boolean> = NotificationBridge.isConnected
    val activeNotifications = NotificationBridge.notifications

    private val _status = MutableStateFlow(MayaStatus.IDLE)
    val status: StateFlow<MayaStatus> = _status.asStateFlow()

    private val _activeExecution = MutableStateFlow<ActiveExecutionState?>(null)
    val activeExecution: StateFlow<ActiveExecutionState?> = _activeExecution.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val contacts: StateFlow<List<ContactEntry>> = _contacts.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarEventItem>> = _calendarEvents.asStateFlow()

    private val _bluetoothStatus = MutableStateFlow("Tap refresh to check Bluetooth state")
    val bluetoothStatus: StateFlow<String> = _bluetoothStatus.asStateFlow()

    private val _pairedBluetooth = MutableStateFlow<List<PairedBluetoothItem>>(emptyList())
    val pairedBluetooth: StateFlow<List<PairedBluetoothItem>> = _pairedBluetooth.asStateFlow()

    private val _wifiState = MutableStateFlow(WifiStateInfo(false, "Checking Wi-Fi..."))
    val wifiState: StateFlow<WifiStateInfo> = _wifiState.asStateFlow()

    private val _chessState = MutableStateFlow(MayaChessEngine.initialBoard())
    val chessState: StateFlow<ChessBoardState> = _chessState.asStateFlow()
    private val chessHistoryStack = mutableListOf<ChessBoardState>()

    private val _selectedChessSquare = MutableStateFlow<ChessPos?>(null)
    val selectedChessSquare: StateFlow<ChessPos?> = _selectedChessSquare.asStateFlow()

    private val _legalChessMoves = MutableStateFlow<List<ChessMove>>(emptyList())
    val legalChessMoves: StateFlow<List<ChessMove>> = _legalChessMoves.asStateFlow()

    private val _studioResult = MutableStateFlow<StudioAnalysisResult?>(null)
    val studioResult: StateFlow<StudioAnalysisResult?> = _studioResult.asStateFlow()

    private val _lastMacroReport = MutableStateFlow<MacroExecutionReport?>(null)
    val lastMacroReport: StateFlow<MacroExecutionReport?> = _lastMacroReport.asStateFlow()

    private val _macroProgressText = MutableStateFlow<String?>(null)
    val macroProgressText: StateFlow<String?> = _macroProgressText.asStateFlow()

    private val _guardianBusy = MutableStateFlow(false)
    val guardianBusy: StateFlow<Boolean> = _guardianBusy.asStateFlow()

    private val _guardianResult = MutableStateFlow<VoiceVerificationResult?>(null)
    val guardianResult: StateFlow<VoiceVerificationResult?> = _guardianResult.asStateFlow()

    private val _backendStatus = MutableStateFlow(backendStatusRepository.getStatus(null))
    val backendStatus: StateFlow<BackendStatusSnapshot> = _backendStatus.asStateFlow()

    private val _navigationEvent = MutableStateFlow<String?>(null)
    val navigationEvent: StateFlow<String?> = _navigationEvent.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            automationEngine.ensureBuiltInMacrosSeeded()
            refreshInstalledApps()
            refreshHomeDevices()
        }
        viewModelScope.launch {
            settings.collect { cfg ->
                ttsManager.applySettings(cfg.language, cfg.ttsRate, cfg.ttsPitch, cfg.selectedVoiceName)
            }
        }
        viewModelScope.launch {
            isListening.collect { listening ->
                if (listening) _status.value = MayaStatus.LISTENING
                else if (_status.value == MayaStatus.LISTENING) _status.value = MayaStatus.IDLE
            }
        }
        viewModelScope.launch {
            isSpeaking.collect { speaking ->
                if (speaking) _status.value = MayaStatus.SPEAKING
                else if (_status.value == MayaStatus.SPEAKING) _status.value = MayaStatus.IDLE
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun consumeNavigationEvent() {
        _navigationEvent.value = null
    }

    fun postNotice(message: String) {
        _snackbarMessage.value = message
    }

    // --- Voice Controls ---
    fun toggleListening(requireWakeWord: Boolean = false) {
        if (isSpeaking.value) {
            ttsManager.interrupt()
        }
        if (isListening.value) {
            speechManager.stopListening()
        } else {
            val cfg = settings.value
            speechManager.startListening(
                language = cfg.language,
                requireWakeWord = requireWakeWord,
                continuous = cfg.continuousListening
            )
        }
    }

    fun interruptVoice() {
        ttsManager.interrupt()
        speechManager.stopListening()
        _status.value = MayaStatus.IDLE
    }

    fun toggleBackgroundVoiceService(enable: Boolean) {
        viewModelScope.launch {
            settingsStore.updateBackgroundService(enable)
            if (enable) {
                MayaVoiceForegroundService.start(appContext)
                postNotice("Background voice notification started. Tap Stop anytime to turn off.")
            } else {
                MayaVoiceForegroundService.stop(appContext)
                postNotice("Background voice service stopped.")
            }
        }
    }

    // --- Autonomous Command Execution ---
    fun submitCommand(rawCommand: String) {
        val cleaned = rawCommand.trim()
        if (cleaned.isBlank()) return
        ttsManager.interrupt()

        viewModelScope.launch {
            _status.value = MayaStatus.THINKING
            memoryRepository.addMessage(role = "user", text = cleaned)

            val cfg = settings.value
            val appNames = _installedApps.value.map { it.label }
            val plan = aiRepository.planUserCommand(cleaned, cfg.language, appNames)

            val mutableSteps = plan.steps.map { ExecutedStepState(it, StepStatus.PENDING) }.toMutableList()
            _activeExecution.value = ActiveExecutionState(
                plan = plan,
                stepStates = mutableSteps.toList(),
                isRunning = true
            )
            _status.value = MayaStatus.EXECUTING

            val verificationLines = mutableListOf<String>()
            val spokenParts = mutableListOf<String>()
            var verifiedCount = 0
            var hadPlaceholder = plan.isPlaceholderAiReply

            for (i in plan.steps.indices) {
                val step = plan.steps[i]
                mutableSteps[i] = mutableSteps[i].copy(status = StepStatus.RUNNING, detail = "Executing...")
                _activeExecution.value = _activeExecution.value?.copy(stepStates = mutableSteps.toList())

                var confirmed = false
                if (step.requiresConfirmation && cfg.strictConfirmation) {
                    mutableSteps[i] = mutableSteps[i].copy(
                        status = StepStatus.AWAITING_CONFIRMATION,
                        detail = "Waiting for user permission..."
                    )
                    _activeExecution.value = _activeExecution.value?.copy(stepStates = mutableSteps.toList())
                    _status.value = MayaStatus.AWAITING_CONFIRMATION

                    val decision = CompletableDeferred<Boolean>()
                    _pendingConfirmation.value = PendingConfirmation(
                        step = step,
                        title = "Confirm Sensitive Action",
                        message = step.confirmationMessage ?: "Allow Maya to execute: ${step.title}?",
                        onApprove = {
                            _pendingConfirmation.value = null
                            decision.complete(true)
                        },
                        onDeny = {
                            _pendingConfirmation.value = null
                            decision.complete(false)
                        }
                    )
                    confirmed = decision.await()
                    _status.value = MayaStatus.EXECUTING

                    if (!confirmed) {
                        mutableSteps[i] = mutableSteps[i].copy(
                            status = StepStatus.CANCELLED,
                            detail = "Cancelled by user."
                        )
                        _activeExecution.value = _activeExecution.value?.copy(stepStates = mutableSteps.toList())
                        verificationLines.add("Cancelled: ${step.title}")
                        spokenParts.add("Action cancel kar diya gaya.")
                        continue
                    }
                }

                val outcome = agentEngine.executeStep(step, cfg.maskSensitiveContent, confirmed)
                mutableSteps[i] = mutableSteps[i].copy(status = outcome.status, detail = outcome.message)
                _activeExecution.value = _activeExecution.value?.copy(stepStates = mutableSteps.toList())
                if (outcome.status == StepStatus.VERIFIED_SUCCESS) verifiedCount++
                if (outcome.isPlaceholderAi) hadPlaceholder = true
                verificationLines.add("${outcome.status.name}: ${outcome.message}")
                spokenParts.add(outcome.spokenReply)
                outcome.navigateToModule?.let { _navigationEvent.value = it }
            }

            val overallStatus = when {
                mutableSteps.all { it.status == StepStatus.VERIFIED_SUCCESS } -> "VERIFIED_SUCCESS"
                mutableSteps.any { it.status == StepStatus.RESTRICTED } -> "RESTRICTED"
                mutableSteps.any { it.status == StepStatus.CANCELLED } -> "CANCELLED"
                verifiedCount > 0 -> "PARTIAL"
                else -> "FAILED"
            }

            val finalText = verificationLines.joinToString("\n")
            _activeExecution.value = _activeExecution.value?.copy(
                isRunning = false,
                finalSummary = "$overallStatus • $verifiedCount/${mutableSteps.size} steps verified"
            )

            memoryRepository.addMessage(
                role = "maya",
                text = finalText,
                isPlaceholderAi = hadPlaceholder,
                verificationBadge = if (hadPlaceholder) "SAMPLE AI • FIREBASE REQUIRED" else overallStatus
            )
            agentEngine.logExecution(
                command = cleaned,
                planSummary = plan.intentSummary,
                status = overallStatus,
                verificationReport = finalText
            )

            val speechReply = spokenParts.firstOrNull().orEmpty()
            if (cfg.ttsEnabled && speechReply.isNotBlank()) {
                ttsManager.speak(speechReply)
            } else {
                _status.value = MayaStatus.IDLE
            }
        }
    }

    // --- Automations ---
    fun runMacro(macro: AutomationMacroEntity) {
        viewModelScope.launch {
            _macroProgressText.value = "Starting ${macro.name}..."
            val report = automationEngine.executeMacro(macro, settings.value.maskSensitiveContent) { idx, total, line ->
                _macroProgressText.value = "[$idx/$total] $line"
            }
            _macroProgressText.value = null
            _lastMacroReport.value = report
            postNotice("${report.macroName}: ${report.verifiedSteps}/${report.totalSteps} steps verified (${report.status})")
            if (settings.value.ttsEnabled) {
                ttsManager.speak("${report.macroName} complete. ${report.verifiedSteps} of ${report.totalSteps} steps verified.")
            }
        }
    }

    fun createCustomMacro(name: String, trigger: String, desc: String, steps: List<MacroStepSpec>) {
        viewModelScope.launch {
            automationEngine.createCustomMacro(name, trigger, desc, steps)
            postNotice("Saved custom macro \"$name\".")
        }
    }

    fun deleteCustomMacro(id: Long) {
        viewModelScope.launch {
            automationEngine.deleteCustomMacro(id)
            postNotice("Custom macro deleted.")
        }
    }

    // --- Reminders ---
    fun addReminder(title: String, notes: String, minutesFromNow: Int, repeatInterval: String) {
        viewModelScope.launch {
            val trigger = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1) * 60_000L
            val res = reminderScheduler.createAndScheduleReminder(title, notes, trigger, repeatInterval)
            postNotice(res.verificationMessage)
        }
    }

    fun completeReminder(item: ReminderEntity) {
        viewModelScope.launch {
            reminderScheduler.markCompleted(item)
            postNotice("Reminder marked completed.")
        }
    }

    fun cancelReminder(item: ReminderEntity) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(item)
            postNotice("Reminder cancelled.")
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            reminderScheduler.deleteReminder(id)
        }
    }

    // --- Memory Vault & Backup ---
    fun saveMemoryNote(id: Long = 0, category: String, title: String, body: String, tags: String) {
        viewModelScope.launch {
            memoryRepository.saveNote(id, category, title, body, tags)
            postNotice("Encrypted and saved to Maya Memory Vault.")
        }
    }

    fun deleteMemoryNote(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteNote(id)
            postNotice("Memory entry deleted.")
        }
    }

    fun clearConversation() {
        viewModelScope.launch {
            memoryRepository.clearConversation()
            _activeExecution.value = null
            postNotice("Conversation history cleared.")
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            memoryRepository.exportEncryptedBackup(appContext, uri).fold(
                onSuccess = { count ->
                    _backendStatus.value = backendStatusRepository.getStatus(System.currentTimeMillis())
                    postNotice("Exported $count encrypted memory entries.")
                },
                onFailure = { e -> postNotice("Export failed: ${e.localizedMessage}") }
            )
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            memoryRepository.restoreEncryptedBackup(appContext, uri).fold(
                onSuccess = { count -> postNotice("Restored $count memory entries from encrypted backup.") },
                onFailure = { e -> postNotice("Restore failed: ${e.localizedMessage}") }
            )
        }
    }

    // --- Phone Controls / Contacts / Calendar / Apps ---
    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = deviceControl.listLaunchableApps()
        }
    }

    fun searchContacts(query: String) {
        viewModelScope.launch {
            contactsController.searchContacts(query).fold(
                onSuccess = { _contacts.value = it },
                onFailure = { postNotice(it.localizedMessage ?: "Contacts permission required") }
            )
        }
    }

    fun requestConfirmedCall(name: String, number: String) {
        _pendingConfirmation.value = PendingConfirmation(
            step = com.example.maya.ai.PlannedStep("call", "Call $name", com.example.maya.ai.AgentTool.INITIATE_CALL),
            title = "Confirm Phone Call",
            message = "Open dialer / call $name ($number)?",
            onApprove = {
                _pendingConfirmation.value = null
                val ok = contactsController.initiateCall(number, directCallAfterConfirmation = false)
                postNotice(if (ok) "Opened dialer for $name." else "Could not open dialer.")
            },
            onDeny = { _pendingConfirmation.value = null }
        )
    }

    fun requestConfirmedSms(name: String, number: String, body: String) {
        _pendingConfirmation.value = PendingConfirmation(
            step = com.example.maya.ai.PlannedStep("sms", "SMS $name", com.example.maya.ai.AgentTool.DRAFT_SMS),
            title = "Confirm SMS Draft",
            message = "Open messaging app to draft SMS to $name ($number)?",
            onApprove = {
                _pendingConfirmation.value = null
                val ok = contactsController.draftSms(number, body)
                postNotice(if (ok) "SMS draft opened for review." else "Messaging app unavailable.")
            },
            onDeny = { _pendingConfirmation.value = null }
        )
    }

    fun loadCalendarEvents() {
        viewModelScope.launch {
            calendarController.getUpcomingEvents().fold(
                onSuccess = { _calendarEvents.value = it },
                onFailure = { postNotice(it.localizedMessage ?: "Calendar permission required") }
            )
        }
    }

    // --- AI Visual Studio (routed through AiRepository) ---
    fun runStudioImageAnalysis(prompt: String, width: Int, height: Int) {
        viewModelScope.launch {
            val aspect = if (height > 0) "%.2f:1".format(width.toFloat() / height) else "Unknown"
            _studioResult.value = aiRepository.analyzeImageMetadata(prompt, width, height, aspect)
        }
    }

    fun runStudioImageGeneration(prompt: String, style: String) {
        viewModelScope.launch {
            _studioResult.value = aiRepository.requestImageGeneration(prompt, style)
        }
    }

    fun runStudioVideoGeneration(prompt: String) {
        viewModelScope.launch {
            _studioResult.value = aiRepository.requestVideoGeneration(prompt)
        }
    }

    // --- Voice Guardian ---
    fun enrollVoiceProfile(name: String) {
        viewModelScope.launch {
            _guardianBusy.value = true
            voiceGuardian.enrollProfile(name).fold(
                onSuccess = { p -> postNotice("Enrolled voice profile \"${p.profileName}\" (AES-256 encrypted).") },
                onFailure = { e -> postNotice(e.localizedMessage ?: "Enrollment failed") }
            )
            _guardianBusy.value = false
        }
    }

    fun verifyVoiceNow() {
        viewModelScope.launch {
            _guardianBusy.value = true
            voiceGuardian.verifyLiveVoice(settings.value.voiceGuardianThreshold).fold(
                onSuccess = { res -> _guardianResult.value = res },
                onFailure = { e -> postNotice(e.localizedMessage ?: "Verification failed") }
            )
            _guardianBusy.value = false
        }
    }

    fun deleteVoiceProfile(id: Long) {
        viewModelScope.launch {
            voiceGuardian.deleteProfile(id)
            postNotice("Voice profile deleted.")
        }
    }

    // --- Maya Home ---
    fun refreshHomeDevices() {
        viewModelScope.launch(Dispatchers.IO) {
            val (btStat, paired) = homeController.getBluetoothStatusAndPairedDevices()
            _bluetoothStatus.value = btStat
            _pairedBluetooth.value = paired
            _wifiState.value = homeController.getWifiStatus()
        }
    }

    fun addSmartPlug(name: String, hostUrl: String, onPath: String, offPath: String) {
        viewModelScope.launch {
            homeController.addSmartPlug(name, hostUrl, onPath, offPath).fold(
                onSuccess = { postNotice("Added local smart plug \"$name\".") },
                onFailure = { postNotice(it.localizedMessage ?: "Invalid plug URL") }
            )
        }
    }

    fun toggleSmartPlug(plug: SmartPlugEntity, turnOn: Boolean) {
        viewModelScope.launch {
            val res = homeController.sendPlugCommand(plug, turnOn)
            postNotice("${plug.name}: ${res.statusText}")
        }
    }

    fun deleteSmartPlug(id: Long) {
        viewModelScope.launch { homeController.deleteSmartPlug(id) }
    }

    // --- Chess with Maya ---
    fun onChessSquareTapped(pos: ChessPos) {
        val current = _chessState.value
        if (current.isGameOver || current.turn != PieceColor.WHITE) return

        val chosenMove = _legalChessMoves.value.firstOrNull { it.to == pos }
        if (chosenMove != null) {
            executeChessUserMove(chosenMove)
            return
        }

        val piece = current.squares[pos.row][pos.col]
        if (piece != null && piece.color == PieceColor.WHITE) {
            _selectedChessSquare.value = pos
            _legalChessMoves.value = MayaChessEngine.legalMovesForSquare(current.squares, pos, PieceColor.WHITE)
        } else {
            _selectedChessSquare.value = null
            _legalChessMoves.value = emptyList()
        }
    }

    fun submitChessAlgebraicMove(text: String) {
        val move = MayaChessEngine.parseAlgebraicMove(text, _chessState.value)
        if (move == null) {
            postNotice("Illegal or unrecognized move. Example: e2 to e4")
        } else {
            executeChessUserMove(move)
        }
    }

    private fun executeChessUserMove(move: ChessMove) {
        val prev = _chessState.value
        chessHistoryStack.add(prev)
        val afterWhite = MayaChessEngine.applyUserMove(prev, move)
        _chessState.value = afterWhite
        _selectedChessSquare.value = null
        _legalChessMoves.value = emptyList()

        if (!afterWhite.isGameOver && afterWhite.turn == PieceColor.BLACK) {
            viewModelScope.launch {
                delay(380L)
                val mayaMove = withContext(Dispatchers.Default) {
                    MayaChessEngine.computeMayaBestMove(_chessState.value)
                }
                if (mayaMove != null) {
                    val afterBlack = MayaChessEngine.applyUserMove(_chessState.value, mayaMove)
                    _chessState.value = afterBlack
                    if (settings.value.ttsEnabled) {
                        ttsManager.speak("Maya played ${mayaMove.from.toAlgebraic()} to ${mayaMove.to.toAlgebraic()}.")
                    }
                }
            }
        }
    }

    fun undoChessMove() {
        val last = chessHistoryStack.removeLastOrNull() ?: return
        _chessState.value = last
        _selectedChessSquare.value = null
        _legalChessMoves.value = emptyList()
    }

    fun resetChessGame() {
        chessHistoryStack.clear()
        _chessState.value = MayaChessEngine.initialBoard()
        _selectedChessSquare.value = null
        _legalChessMoves.value = emptyList()
    }

    // --- Settings updaters ---
    fun updateUserName(name: String) = viewModelScope.launch { settingsStore.updateUserName(name) }
    fun updateLanguage(lang: MayaLanguage) = viewModelScope.launch { settingsStore.updateLanguage(lang) }
    fun updateWakeWord(enabled: Boolean) = viewModelScope.launch { settingsStore.updateWakeWord(enabled) }
    fun updateContinuousListening(enabled: Boolean) = viewModelScope.launch { settingsStore.updateContinuousListening(enabled) }
    fun updateTts(enabled: Boolean, rate: Float, pitch: Float, voiceName: String) =
        viewModelScope.launch { settingsStore.updateTts(enabled, rate, pitch, voiceName) }
    fun updatePrivacy(strictConfirmation: Boolean, maskSensitive: Boolean) =
        viewModelScope.launch { settingsStore.updatePrivacy(strictConfirmation, maskSensitive) }
    fun updateVoiceGuardian(enabled: Boolean, threshold: Float) =
        viewModelScope.launch { settingsStore.updateVoiceGuardian(enabled, threshold) }

    override fun onCleared() {
        speechManager.destroy()
        ttsManager.shutdown()
        super.onCleared()
    }
}
