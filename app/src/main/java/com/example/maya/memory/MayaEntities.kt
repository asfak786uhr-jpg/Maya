package com.example.maya.memory

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "maya", "system"
    val encryptedText: String,
    val isPlaceholderAi: Boolean = false,
    val verificationBadge: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_notes")
data class MemoryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "PREFERENCE", "NOTE", "SAVED_TASK", "CONVERSATION"
    val encryptedTitle: String,
    val encryptedBody: String,
    val tags: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_macros")
data class AutomationMacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    val description: String,
    val requiredPermissions: String,
    val stepsJson: String,
    val isBuiltIn: Boolean = false,
    val lastRunStatus: String = "NEVER_RUN",
    val lastRunAt: Long? = null
)

@Entity(tableName = "task_execution_logs")
data class TaskExecutionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val command: String,
    val planSummary: String,
    val status: String, // "VERIFIED_SUCCESS", "PARTIAL", "FAILED", "RESTRICTED", "CANCELLED"
    val verificationReport: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val triggerTimeMillis: Long,
    val repeatInterval: String = "NONE", // "NONE", "DAILY", "WEEKLY"
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileName: String,
    val encryptedFeaturesJson: String,
    val sampleCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_plugs")
data class SmartPlugEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hostUrl: String,
    val onPath: String = "/cm?cmnd=Power%20On",
    val offPath: String = "/cm?cmnd=Power%20Off",
    val statusPath: String = "/cm?cmnd=Power",
    val lastKnownStatus: String = "UNVERIFIED",
    val lastCheckedAt: Long? = null
)
