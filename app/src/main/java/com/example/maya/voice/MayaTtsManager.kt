package com.example.maya.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.maya.settings.MayaLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceOption(
    val name: String,
    val label: String,
    val localeTag: String
)

class MayaTtsManager(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var isReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private var currentLanguage: MayaLanguage = MayaLanguage.HINGLISH
    private var speechRate: Float = 1.0f
    private var pitch: Float = 1.0f
    private var preferredVoiceName: String = ""

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                configureListeners()
                refreshVoices()
                applySettings(currentLanguage, speechRate, pitch, preferredVoiceName)
            }
        }
    }

    private fun configureListeners() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
            }
        })
    }

    fun refreshVoices() {
        val voices: Set<Voice> = tts?.voices.orEmpty()
        val filtered = voices
            .filter { v ->
                val lang = v.locale.language.lowercase(Locale.ROOT)
                lang == "hi" || lang == "en"
            }
            .sortedWith(
                compareBy<Voice>(
                    { if (it.locale.language == "hi" || it.locale.country == "IN") 0 else 1 },
                    { it.name }
                )
            )
            .take(12)
            .map { v ->
                VoiceOption(
                    name = v.name,
                    label = "${v.locale.displayLanguage} (${v.locale.country.ifBlank { v.locale.language }}) • ${v.name.takeLast(14)}",
                    localeTag = v.locale.toLanguageTag()
                )
            }
        _availableVoices.value = filtered
    }

    fun applySettings(
        language: MayaLanguage,
        rate: Float,
        pitchValue: Float,
        voiceName: String
    ) {
        currentLanguage = language
        speechRate = rate.coerceIn(0.6f, 1.6f)
        pitch = pitchValue.coerceIn(0.6f, 1.5f)
        preferredVoiceName = voiceName
        val engine = tts ?: return
        if (!isReady) return

        engine.setSpeechRate(speechRate)
        engine.setPitch(pitch)

        val matchedVoice = if (voiceName.isNotBlank()) {
            engine.voices?.firstOrNull { it.name == voiceName }
        } else null

        if (matchedVoice != null) {
            engine.voice = matchedVoice
        } else {
            val locale = Locale.forLanguageTag(language.localeTag)
            val result = engine.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale("en", "IN"))
            }
        }
    }

    fun speak(text: String) {
        if (!isReady || text.isBlank()) return
        val cleanText = text
            .replace("[Sample AI Mode]", "")
            .replace("*", "")
            .take(450)
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    /** Immediate voice interruption (barge-in) when user speaks or taps mic. */
    fun interrupt() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
        _isSpeaking.value = false
    }
}
