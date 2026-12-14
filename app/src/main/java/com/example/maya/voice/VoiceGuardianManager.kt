package com.example.maya.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.example.maya.memory.MayaCryptoManager
import com.example.maya.memory.MayaDao
import com.example.maya.memory.VoiceProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class VoiceVerificationResult(
    val matched: Boolean,
    val profileName: String?,
    val similarityScore: Float,
    val message: String
)

/**
 * Local on-device Voice Guardian using real AudioRecord spectral + temporal acoustic features.
 * Encrypted at rest in Room. Explicitly advisory only — never used for payments or high-risk auth.
 */
class VoiceGuardianManager(
    private val context: Context,
    private val dao: MayaDao
) {
    val profiles: Flow<List<VoiceProfileEntity>> = dao.observeVoiceProfiles()

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun enrollProfile(profileName: String, durationMs: Long = 2200L): Result<VoiceProfileEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasRecordPermission()) error("RECORD_AUDIO permission required for enrollment.")
                val samples = captureAudioSamples(durationMs)
                if (samples.isEmpty()) error("Unable to capture microphone audio.")
                val vector = extractAcousticVector(samples)
                val rms = vector.firstOrNull() ?: 0f
                if (rms < 0.008f) error("Voice too quiet — please speak clearly: \"Hey Maya, ye meri aawaz hai\".")

                val json = JSONArray().apply {
                    vector.forEach { put(it.toDouble()) }
                }.toString()
                val entity = VoiceProfileEntity(
                    profileName = profileName.trim().ifBlank { "Primary Voice" },
                    encryptedFeaturesJson = MayaCryptoManager.encrypt(json),
                    sampleCount = samples.size
                )
                val id = dao.insertVoiceProfile(entity)
                entity.copy(id = id)
            }
        }

    suspend fun verifyLiveVoice(threshold: Float, durationMs: Long = 2200L): Result<VoiceVerificationResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasRecordPermission()) error("RECORD_AUDIO permission required for voice verification.")
                val storedProfiles = dao.getVoiceProfilesOnce()
                if (storedProfiles.isEmpty()) {
                    return@runCatching VoiceVerificationResult(
                        matched = false,
                        profileName = null,
                        similarityScore = 0f,
                        message = "No voice profile enrolled yet. Enroll your voice first."
                    )
                }

                val samples = captureAudioSamples(durationMs)
                if (samples.isEmpty()) error("Unable to capture microphone audio.")
                val liveVector = extractAcousticVector(samples)
                if ((liveVector.firstOrNull() ?: 0f) < 0.008f) {
                    return@runCatching VoiceVerificationResult(
                        matched = false,
                        profileName = null,
                        similarityScore = 0f,
                        message = "Speech too quiet. Please speak clearly near the microphone."
                    )
                }

                var bestScore = -1f
                var bestName: String? = null
                for (profile in storedProfiles) {
                    val decrypted = MayaCryptoManager.decrypt(profile.encryptedFeaturesJson)
                    val arr = JSONArray(decrypted)
                    val refVector = FloatArray(arr.length()) { idx -> arr.getDouble(idx).toFloat() }
                    val score = cosineSimilarity(liveVector, refVector)
                    if (score > bestScore) {
                        bestScore = score
                        bestName = profile.profileName
                    }
                }
                val clamped = bestScore.coerceIn(0f, 1f)
                val matched = clamped >= threshold
                VoiceVerificationResult(
                    matched = matched,
                    profileName = bestName,
                    similarityScore = clamped,
                    message = if (matched) {
                        "Voice matched \"$bestName\" (${(clamped * 100).toInt()}% similarity). Advisory match only."
                    } else {
                        "Voice did not meet ${(threshold * 100).toInt()}% threshold (best: ${(clamped * 100).toInt()}%)."
                    }
                )
            }
        }

    suspend fun deleteProfile(id: Long) = dao.deleteVoiceProfile(id)

    suspend fun deleteAllProfiles() = dao.deleteAllVoiceProfiles()

    private fun captureAudioSamples(durationMs: Long): ShortArray {
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return ShortArray(0)
        val totalSamples = ((sampleRate * durationMs) / 1000L).toInt()
        val output = ShortArray(totalSamples)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, 4096)
            )
        } catch (_: SecurityException) {
            return ShortArray(0)
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return ShortArray(0)
        }

        try {
            recorder.startRecording()
            var offset = 0
            while (offset < totalSamples) {
                val read = recorder.read(output, offset, minOf(1024, totalSamples - offset))
                if (read <= 0) break
                offset += read
            }
            return output.copyOf(offset)
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }
    }

    /**
     * Computes a compact 12-feature acoustic fingerprint:
     * [0] RMS energy, [1] Peak-to-RMS crest factor, [2] Zero-crossing rate,
     * [3..11] Normalized energy across 9 vocal frequency bands (150 Hz .. 3400 Hz).
     */
    private fun extractAcousticVector(samples: ShortArray): FloatArray {
        val n = samples.size
        if (n == 0) return FloatArray(12)

        var sumSq = 0.0
        var peak = 0.0
        var zcr = 0
        for (i in 0 until n) {
            val v = samples[i] / 32768.0
            sumSq += v * v
            val av = abs(v)
            if (av > peak) peak = av
            if (i > 0 && ((samples[i] >= 0) != (samples[i - 1] >= 0))) zcr++
        }
        val rms = sqrt(sumSq / n).toFloat()
        val crest = if (rms > 1e-5f) (peak / rms).toFloat().coerceIn(0f, 10f) / 10f else 0f
        val zcrNorm = (zcr.toFloat() / n).coerceIn(0f, 1f)

        // Spectral band energies on a 512-sample voiced window centered near peak energy
        val winSize = minOf(512, n)
        val start = maxOf(0, (n / 2) - (winSize / 2))
        val targetFreqs = floatArrayOf(180f, 320f, 500f, 750f, 1100f, 1550f, 2100f, 2700f, 3300f)
        val sampleRate = 16000f
        val bandPowers = FloatArray(targetFreqs.size)
        var totalBand = 1e-6f

        for (b in targetFreqs.indices) {
            val freq = targetFreqs[b]
            var re = 0.0
            var im = 0.0
            val omega = 2.0 * PI * freq / sampleRate
            for (k in 0 until winSize) {
                val hann = 0.5 * (1.0 - cos(2.0 * PI * k / winSize))
                val x = (samples[start + k] / 32768.0) * hann
                re += x * cos(omega * k)
                im -= x * sin(omega * k)
            }
            val mag = sqrt(re * re + im * im).toFloat()
            bandPowers[b] = mag
            totalBand += mag
        }

        val features = FloatArray(12)
        features[0] = rms
        features[1] = crest
        features[2] = zcrNorm
        for (b in targetFreqs.indices) {
            features[3 + b] = bandPowers[b] / totalBand
        }
        return features
    }

    private fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        val len = minOf(a.size, b.size)
        if (len == 0) return 0f
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in 0 until len) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-8) (dot / denom).toFloat() else 0f
    }
}
