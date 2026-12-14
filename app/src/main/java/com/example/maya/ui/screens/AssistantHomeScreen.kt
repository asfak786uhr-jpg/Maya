package com.example.maya.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.maya.agent.ActiveExecutionState
import com.example.maya.agent.StepStatus
import com.example.maya.memory.DecryptedMessage
import com.example.maya.ui.MayaStatus
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.FirebaseRequiredNoticeBanner
import com.example.maya.ui.components.GlassPanelCard
import com.example.maya.ui.components.MayaAiOrb
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.LuminousBorder
import com.example.ui.theme.MayaAmber
import com.example.ui.theme.MayaCoral
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaEmerald
import com.example.ui.theme.MayaViolet
import com.example.ui.theme.NebulaSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StarlightWhite

private val QUICK_COMMANDS = listOf(
    "Maya, YouTube kholo",
    "Maya, calculator kholo",
    "Maya, camera kholo",
    "Maya, mujhe reminder do 10 min",
    "Maya, mere calendar ki details batao",
    "Maya, notifications padho",
    "Maya, chess khelo",
    "Maya, wifi settings kholo"
)

@Composable
fun AssistantHomeScreen(
    viewModel: MayaViewModel,
    onRequestMicAndListen: (requireWakeWord: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val speechNote by viewModel.speechStatusNote.collectAsStateWithLifecycle()
    val voiceServiceRunning by viewModel.voiceServiceRunning.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val activeExecution by viewModel.activeExecution.collectAsStateWithLifecycle()

    var inputText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1024), ObsidianVoid, Color(0xFF070B18))
                )
            )
    ) {
        // Header Status Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MAYA AI",
                    style = MaterialTheme.typography.headlineMedium,
                    color = StarlightWhite
                )
                Text(
                    text = "${settings.language.displayName} • Autonomous Agent",
                    style = MaterialTheme.typography.bodySmall,
                    color = NebulaSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (voiceServiceRunning) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MayaEmerald.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MayaEmerald.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Hearing,
                                contentDescription = "Background voice active",
                                tint = MayaEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("LIVE", style = MaterialTheme.typography.labelSmall, color = MayaEmerald)
                        }
                    }
                }
                if (isSpeaking) {
                    IconButton(
                        onClick = { viewModel.interruptVoice() },
                        modifier = Modifier.testTag("interrupt_tts_button")
                    ) {
                        Icon(
                            Icons.Rounded.StopCircle,
                            contentDescription = "Interrupt Maya speech",
                            tint = MayaCoral
                        )
                    }
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { viewModel.clearConversation() },
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear conversation history",
                            tint = NebulaSilver
                        )
                    }
                }
            }
        }

        // Scrollable Orb + Plan + Conversation Stream
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "orb_hero") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MayaAiOrb(
                        status = status,
                        rmsLevel = rmsLevel,
                        onClick = { onRequestMicAndListen(false) },
                        size = 172.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                            speechNote != null -> speechNote!!
                            isListening -> "Boliye — Maya sun rahi hai..."
                            else -> settings.language.greeting
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (partialTranscript.isNotBlank()) MayaCyan else NebulaSilver,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            item(key = "quick_chips") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(QUICK_COMMANDS) { cmd ->
                        AssistChip(
                            onClick = { viewModel.submitCommand(cmd) },
                            label = { Text(cmd, style = MaterialTheme.typography.bodySmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = ElevatedPanel,
                                labelColor = StarlightWhite
                            ),
                            border = BorderStroke(1.dp, LuminousBorder),
                            modifier = Modifier.testTag("quick_cmd_${cmd.hashCode()}")
                        )
                    }
                }
            }

            if (activeExecution != null) {
                item(key = "active_plan") {
                    ActiveTaskExecutionCard(execution = activeExecution!!)
                }
            }

            if (messages.isEmpty()) {
                item(key = "empty_welcome") {
                    GlassPanelCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MayaCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Voice-First Autonomous Control",
                                style = MaterialTheme.typography.titleMedium,
                                color = StarlightWhite
                            )
                        }
                        Text(
                            text = "Tap the Maya Orb or type in Hindi, Hinglish, or English. Every command builds a transparent execution plan, requests confirmation for sensitive actions, and verifies real Android results.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NebulaSilver
                        )
                        FirebaseRequiredNoticeBanner()
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    ConversationBubble(message = msg)
                }
            }
        }

        // Bottom Command Input & Voice Controls
        Surface(
            color = DeepSpaceSurface,
            border = BorderStroke(1.dp, LuminousBorder.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            "Maya, YouTube kholo ya reminder set karo...",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MayaCyan,
                        unfocusedBorderColor = LuminousBorder,
                        focusedContainerColor = ElevatedPanel,
                        unfocusedContainerColor = ElevatedPanel,
                        focusedTextColor = StarlightWhite,
                        unfocusedTextColor = StarlightWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input")
                )

                FilledIconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            viewModel.submitCommand(inputText)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MayaViolet,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_command_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send command"
                    )
                }

                FilledIconButton(
                    onClick = { onRequestMicAndListen(false) },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) MayaCoral else MayaCyan,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("microphone_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start voice command"
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveTaskExecutionCard(execution: ActiveExecutionState) {
    GlassPanelCard(borderColor = MayaCyan.copy(alpha = 0.65f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TASK EXECUTION PLAN",
                style = MaterialTheme.typography.labelMedium,
                color = MayaCyan
            )
            if (execution.isRunning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MayaCyan
                )
            } else {
                Text(
                    text = execution.finalSummary.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MayaEmerald
                )
            }
        }
        Text(
            text = execution.plan.intentSummary,
            style = MaterialTheme.typography.titleSmall,
            color = StarlightWhite
        )
        execution.stepStates.forEach { st ->
            val (icon, tint) = when (st.status) {
                StepStatus.VERIFIED_SUCCESS -> Icons.Rounded.CheckCircle to MayaEmerald
                StepStatus.FAILED, StepStatus.CANCELLED -> Icons.Rounded.ErrorOutline to MayaCoral
                StepStatus.RESTRICTED, StepStatus.AWAITING_CONFIRMATION -> Icons.Rounded.Lock to MayaAmber
                StepStatus.PENDING, StepStatus.RUNNING -> Icons.Rounded.Pending to MayaCyan
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Icon(icon, contentDescription = st.status.name, tint = tint, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(st.step.title, style = MaterialTheme.typography.bodyMedium, color = StarlightWhite, fontWeight = FontWeight.Medium)
                    if (st.detail.isNotBlank()) {
                        Text(st.detail, style = MaterialTheme.typography.bodySmall, color = NebulaSilver)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationBubble(message: DecryptedMessage) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) MayaViolet.copy(alpha = 0.22f) else ElevatedPanel,
            border = BorderStroke(
                1.dp,
                if (isUser) MayaViolet.copy(alpha = 0.6f) else LuminousBorder
            ),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "YOU" else "MAYA AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MayaViolet else MayaCyan
                    )
                    message.verificationBadge?.let { badge ->
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (message.isPlaceholderAi) MayaAmber else MayaEmerald
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = StarlightWhite
                )
                if (message.isPlaceholderAi) {
                    FirebaseRequiredNoticeBanner(
                        text = "Sample AI response — live Gemini AI requires Firebase."
                    )
                }
            }
        }
    }
}
