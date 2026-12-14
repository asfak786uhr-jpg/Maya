package com.example.maya.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.maya.settings.MayaLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class MayaSpeechManager(
    context: Context,
    private val onCommandRecognized: (commandText: String, viaWakeWord: Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _rmsNormalized = MutableStateFlow(0f)
    val rmsNormalized: StateFlow<Float> = _rmsNormalized.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _statusNote = MutableStateFlow<String?>(null)
    val statusNote: StateFlow<String?> = _statusNote.asStateFlow()

    private var activeLanguage: MayaLanguage = MayaLanguage.HINGLISH
    private var wakeWordOnly: Boolean = false
    private var continuousMode: Boolean = false
    private var shouldKeepListening: Boolean = false

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening(
        language: MayaLanguage,
        requireWakeWord: Boolean = false,
        continuous: Boolean = false
    ) {
        activeLanguage = language
        wakeWordOnly = requireWakeWord
        continuousMode = continuous
        shouldKeepListening = true

        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _statusNote.value = "Speech recognition service not available on this device. Use text input."
                _isListening.value = false
                return@post
            }
            launchRecognizerInternal()
        }
    }

    fun stopListening() {
        shouldKeepListening = false
        continuousMode = false
        mainHandler.post {
            _isListening.value = false
            _rmsNormalized.value = 0f
            _partialText.value = ""
            try {
                recognizer?.stopListening()
                recognizer?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    fun destroy() {
        shouldKeepListening = false
        mainHandler.post {
            try {
                recognizer?.destroy()
            } catch (_: Exception) {
            }
            recognizer = null
            _isListening.value = false
        }
    }

    private fun launchRecognizerInternal() {
        try {
            recognizer?.destroy()
            val instance = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer = instance
            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _statusNote.value = if (wakeWordOnly) {
                        "Wake word active: Say \"Hey Maya\"..."
                    } else {
                        "Listening (${activeLanguage.displayName})..."
                    }
                }

                override fun onBeginningOfSpeech() {
                    _isListening.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _rmsNormalized.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _rmsNormalized.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _rmsNormalized.value = 0f
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue during speech recognition"
                        SpeechRecognizer.ERROR_NO_MATCH -> "Kuch sunai nahi diya — dubara boliye"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                        else -> "Speech recognizer paused (code $error)"
                    }
                    _statusNote.value = msg
                    if (shouldKeepListening && continuousMode &&
                        error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    ) {
                        mainHandler.postDelayed({
                            if (shouldKeepListening) launchRecognizerInternal()
                        }, 850L)
                    } else {
                        shouldKeepListening = false
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _rmsNormalized.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = matches?.firstOrNull().orEmpty().trim()
                    _partialText.value = ""

                    if (heard.isNotBlank()) {
                        handleTranscript(heard)
                    }

                    if (shouldKeepListening && continuousMode) {
                        mainHandler.postDelayed({
                            if (shouldKeepListening) launchRecognizerInternal()
                        }, 900L)
                    } else {
                        shouldKeepListening = false
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialText.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            instance.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _statusNote.value = e.localizedMessage ?: "Failed to start microphone listener"
        }
    }

    private fun handleTranscript(raw: String) {
        val lower = raw.lowercase(Locale.ROOT)
        val wakeRegex = Regex(
            pattern = "^(?:hey\\s+maya|hi\\s+maya|ok\\s+maya|hello\\s+maya|maya|हे\\s+माया|माया)[,:\\s]*",
            option = RegexOption.IGNORE_CASE
        )
        val hasWakeWord = wakeRegex.containsMatchIn(lower) ||
            lower.contains("hey maya") ||
            raw.contains("हे माया") ||
            raw.contains("माया")

        if (wakeWordOnly && !hasWakeWord) {
            _statusNote.value = "Heard \"$raw\" — say \"Hey Maya\" to activate"
            return
        }

        val cleaned = raw.replace(wakeRegex, "").trim().ifBlank { raw }
        _statusNote.value = null
        onCommandRecognized(cleaned, hasWakeWord)
    }
}
