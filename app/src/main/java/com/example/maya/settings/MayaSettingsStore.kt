package com.example.maya.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mayaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "maya_ai_preferences"
)

enum class MayaLanguage(val displayName: String, val localeTag: String, val greeting: String) {
    HINGLISH("Hinglish (Primary)", "en-IN", "Namaste! Main Maya hoon — aapki autonomous Android assistant."),
    HINDI("हिन्दी (Hindi)", "hi-IN", "नमस्ते! मैं माया हूँ — आपकी पर्सनल एंड्रॉइड असिस्टेंट।"),
    ENGLISH("English", "en-US", "Hello! I am Maya, your voice-first autonomous Android assistant.")
}

data class MayaSettings(
    val userName: String = "Commander",
    val language: MayaLanguage = MayaLanguage.HINGLISH,
    val wakeWordEnabled: Boolean = true,
    val continuousListening: Boolean = false,
    val backgroundVoiceService: Boolean = false,
    val ttsEnabled: Boolean = true,
    val ttsRate: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val selectedVoiceName: String = "",
    val strictConfirmation: Boolean = true,
    val maskSensitiveContent: Boolean = true,
    val voiceGuardianEnabled: Boolean = false,
    val voiceGuardianThreshold: Float = 0.72f
)

class MayaSettingsStore(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val LANGUAGE = stringPreferencesKey("language")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val CONTINUOUS = booleanPreferencesKey("continuous_listening")
        val BG_SERVICE = booleanPreferencesKey("background_voice_service")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val STRICT_CONFIRM = booleanPreferencesKey("strict_confirmation")
        val MASK_SENSITIVE = booleanPreferencesKey("mask_sensitive_content")
        val GUARDIAN_ENABLED = booleanPreferencesKey("voice_guardian_enabled")
        val GUARDIAN_THRESHOLD = floatPreferencesKey("voice_guardian_threshold")
    }

    val settings: Flow<MayaSettings> = context.mayaSettingsDataStore.data.map { prefs ->
        MayaSettings(
            userName = prefs[Keys.USER_NAME] ?: "Commander",
            language = prefs[Keys.LANGUAGE]?.let { name ->
                MayaLanguage.entries.firstOrNull { it.name == name }
            } ?: MayaLanguage.HINGLISH,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: true,
            continuousListening = prefs[Keys.CONTINUOUS] ?: false,
            backgroundVoiceService = prefs[Keys.BG_SERVICE] ?: false,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsRate = prefs[Keys.TTS_RATE] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.0f,
            selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
            strictConfirmation = prefs[Keys.STRICT_CONFIRM] ?: true,
            maskSensitiveContent = prefs[Keys.MASK_SENSITIVE] ?: true,
            voiceGuardianEnabled = prefs[Keys.GUARDIAN_ENABLED] ?: false,
            voiceGuardianThreshold = prefs[Keys.GUARDIAN_THRESHOLD] ?: 0.72f
        )
    }

    suspend fun updateUserName(name: String) {
        context.mayaSettingsDataStore.edit { it[Keys.USER_NAME] = name.trim().ifBlank { "Commander" } }
    }

    suspend fun updateLanguage(language: MayaLanguage) {
        context.mayaSettingsDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun updateWakeWord(enabled: Boolean) {
        context.mayaSettingsDataStore.edit { it[Keys.WAKE_WORD] = enabled }
    }

    suspend fun updateContinuousListening(enabled: Boolean) {
        context.mayaSettingsDataStore.edit { it[Keys.CONTINUOUS] = enabled }
    }

    suspend fun updateBackgroundService(enabled: Boolean) {
        context.mayaSettingsDataStore.edit { it[Keys.BG_SERVICE] = enabled }
    }

    suspend fun updateTts(enabled: Boolean, rate: Float, pitch: Float, voiceName: String) {
        context.mayaSettingsDataStore.edit {
            it[Keys.TTS_ENABLED] = enabled
            it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.6f)
            it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.5f)
            it[Keys.VOICE_NAME] = voiceName
        }
    }

    suspend fun updatePrivacy(strictConfirmation: Boolean, maskSensitive: Boolean) {
        context.mayaSettingsDataStore.edit {
            it[Keys.STRICT_CONFIRM] = strictConfirmation
            it[Keys.MASK_SENSITIVE] = maskSensitive
        }
    }

    suspend fun updateVoiceGuardian(enabled: Boolean, threshold: Float) {
        context.mayaSettingsDataStore.edit {
            it[Keys.GUARDIAN_ENABLED] = enabled
            it[Keys.GUARDIAN_THRESHOLD] = threshold.coerceIn(0.55f, 0.92f)
        }
    }
}
