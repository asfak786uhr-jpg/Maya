package com.example.maya.memory

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MayaDao {
    // Conversations
    @Query("SELECT * FROM conversation_messages ORDER BY timestamp ASC")
    fun observeMessages(): Flow<List<ConversationMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessageEntity): Long

    @Query("DELETE FROM conversation_messages")
    suspend fun clearMessages()

    // Memory Notes
    @Query("SELECT * FROM memory_notes ORDER BY updatedAt DESC")
    fun observeMemoryNotes(): Flow<List<MemoryNoteEntity>>

    @Query("SELECT * FROM memory_notes ORDER BY updatedAt DESC")
    suspend fun getAllMemoryNotesOnce(): List<MemoryNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemoryNote(note: MemoryNoteEntity): Long

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteMemoryNote(id: Long)

    // Automation Macros
    @Query("SELECT * FROM automation_macros ORDER BY isBuiltIn DESC, id ASC")
    fun observeMacros(): Flow<List<AutomationMacroEntity>>

    @Query("SELECT COUNT(*) FROM automation_macros")
    suspend fun countMacros(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMacro(macro: AutomationMacroEntity): Long

    @Query("UPDATE automation_macros SET lastRunStatus = :status, lastRunAt = :time WHERE id = :id")
    suspend fun updateMacroStatus(id: Long, status: String, time: Long)

    @Query("DELETE FROM automation_macros WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomMacro(id: Long)

    // Task Execution Logs
    @Query("SELECT * FROM task_execution_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeTaskLogs(): Flow<List<TaskExecutionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskLog(log: TaskExecutionLogEntity): Long

    @Query("DELETE FROM task_execution_logs")
    suspend fun clearTaskLogs()

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, isCancelled ASC, triggerTimeMillis ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    // Voice Profiles
    @Query("SELECT * FROM voice_profiles ORDER BY createdAt DESC")
    fun observeVoiceProfiles(): Flow<List<VoiceProfileEntity>>

    @Query("SELECT * FROM voice_profiles ORDER BY createdAt DESC")
    suspend fun getVoiceProfilesOnce(): List<VoiceProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceProfile(profile: VoiceProfileEntity): Long

    @Query("DELETE FROM voice_profiles WHERE id = :id")
    suspend fun deleteVoiceProfile(id: Long)

    @Query("DELETE FROM voice_profiles")
    suspend fun deleteAllVoiceProfiles()

    // Smart Plugs
    @Query("SELECT * FROM smart_plugs ORDER BY id ASC")
    fun observeSmartPlugs(): Flow<List<SmartPlugEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmartPlug(plug: SmartPlugEntity): Long

    @Query("UPDATE smart_plugs SET lastKnownStatus = :status, lastCheckedAt = :checkedAt WHERE id = :id")
    suspend fun updateSmartPlugStatus(id: Long, status: String, checkedAt: Long)

    @Query("DELETE FROM smart_plugs WHERE id = :id")
    suspend fun deleteSmartPlug(id: Long)
}
