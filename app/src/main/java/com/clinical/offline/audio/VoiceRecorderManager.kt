package com.clinical.offline.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.sqrt

sealed interface VoiceRecordingStatus {
    data object Idle : VoiceRecordingStatus
    data object Recording : VoiceRecordingStatus
    data class Recorded(val wavFile: File, val durationSeconds: Float, val peakRms: Float) : VoiceRecordingStatus
    data class RejectedSilent(val message: String) : VoiceRecordingStatus
    data class Error(val message: String) : VoiceRecordingStatus
}

data class VoiceRecorderUiState(
    val status: VoiceRecordingStatus = VoiceRecordingStatus.Idle,
    val elapsedMs: Long = 0L,
    val maxDurationMs: Long = VoiceRecorderManager.TARGET_DURATION_MS,
    val amplitudeBars: List<Float> = List(BAR_COUNT) { 0.08f },
) {
    val progress: Float
        get() = (elapsedMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)

    val remainingSeconds: Int
        get() = (((maxDurationMs - elapsedMs).coerceAtLeast(0L) + 999L) / 1000L).toInt()

    companion object {
        const val BAR_COUNT = 28
    }
}

class VoiceRecorderManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null

    private val _state = MutableStateFlow(VoiceRecorderUiState())
    val state: StateFlow<VoiceRecorderUiState> = _state.asStateFlow()

    val targetWavFile: File
        get() = File(File(appContext.filesDir, VOICE_PRINTS_DIR), ENROLLMENT_WAV_NAME)

    @SuppressLint("MissingPermission")
    fun startRecording() {
        if (recordingJob?.isActive == true) return

        recordingJob = scope.launch {
            val minBufferSize = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBufferSize <= 0) {
                _state.value = VoiceRecorderUiState(
                    status = VoiceRecordingStatus.Error("Audio hardware is unavailable on this tablet.")
                )
                return@launch
            }

            val bufferSizeBytes = maxOf(minBufferSize * 2, SAMPLE_RATE_HZ * 2 / 5)
            val audioRecord: AudioRecord = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes,
                )
            } catch (_: SecurityException) {
                _state.value = VoiceRecorderUiState(
                    status = VoiceRecordingStatus.Error("Microphone permission is required to capture your voice print.")
                )
                return@launch
            } catch (_: IllegalArgumentException) {
                _state.value = VoiceRecorderUiState(
                    status = VoiceRecordingStatus.Error("Unable to configure 16kHz microphone capture.")
                )
                return@launch
            }

            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord.release()
                _state.value = VoiceRecorderUiState(
                    status = VoiceRecordingStatus.Error("Microphone failed to initialize.")
                )
                return@launch
            }

            val pcmStream = ByteArrayOutputStream()
            val shortBuffer = ShortArray(1024)
            var totalSamples = 0L
            var activeSpeechChunks = 0
            var totalChunks = 0
            var peakRms = 0f
            var sumSqAll = 0.0

            _state.value = VoiceRecorderUiState(
                status = VoiceRecordingStatus.Recording,
                elapsedMs = 0L,
                amplitudeBars = List(VoiceRecorderUiState.BAR_COUNT) { 0.08f },
            )

            try {
                audioRecord.startRecording()
                val startTimeMs = System.currentTimeMillis()

                while (currentCoroutineContext().isActive) {
                    val elapsed = System.currentTimeMillis() - startTimeMs
                    if (elapsed >= TARGET_DURATION_MS) break

                    val readCount = audioRecord.read(shortBuffer, 0, shortBuffer.size)
                    if (readCount > 0) {
                        val byteBuffer = ByteBuffer.allocate(readCount * 2).order(ByteOrder.LITTLE_ENDIAN)
                        var chunkSumSq = 0.0
                        for (i in 0 until readCount) {
                            val sample = shortBuffer[i]
                            byteBuffer.putShort(sample)
                            val normalized = sample / 32768.0
                            chunkSumSq += normalized * normalized
                        }
                        pcmStream.write(byteBuffer.array())

                        totalSamples += readCount
                        sumSqAll += chunkSumSq
                        val chunkRms = sqrt(chunkSumSq / readCount).toFloat()
                        if (chunkRms > peakRms) peakRms = chunkRms
                        totalChunks++
                        if (chunkRms >= SPEECH_CHUNK_RMS_THRESHOLD) {
                            activeSpeechChunks++
                        }

                        val visualAmplitude = (chunkRms * 5.5f).coerceIn(0.08f, 1.0f)
                        _state.update { current ->
                            val updatedBars = (current.amplitudeBars.drop(1) + visualAmplitude)
                            current.copy(
                                elapsedMs = min(elapsed, TARGET_DURATION_MS),
                                amplitudeBars = updatedBars,
                            )
                        }
                    } else if (readCount < 0) {
                        break
                    }
                }
            } finally {
                runCatching { audioRecord.stop() }
                audioRecord.release()
            }

            if (!currentCoroutineContext().isActive) {
                _state.value = VoiceRecorderUiState(status = VoiceRecordingStatus.Idle)
                return@launch
            }

            val durationSec = totalSamples.toFloat() / SAMPLE_RATE_HZ.toFloat()
            val overallRms = if (totalSamples > 0L) sqrt(sumSqAll / totalSamples).toFloat() else 0f
            val activeRatio = if (totalChunks > 0) activeSpeechChunks.toFloat() / totalChunks else 0f

            if (durationSec < MIN_DURATION_SECONDS) {
                _state.value = VoiceRecorderUiState(
                    status = VoiceRecordingStatus.RejectedSilent(
                        "Recording too short (${String.format("%.1f", durationSec)}s). Please record at least 2 seconds."
                    )
                )
                return@launch
            }

            if (overallRms < MIN_OVERALL_RMS || activeRatio < MIN_ACTIVE_SPEECH_RATIO) {
                _state.value = VoiceRecorderUiState(
                    status = VoiceRecordingStatus.RejectedSilent(
                        "Voice signal was too quiet or silent. Please read the clinical phrase clearly near the tablet microphone."
                    )
                )
                return@launch
            }

            val outFile = targetWavFile
            outFile.parentFile?.mkdirs()
            writeWavFile(outFile, pcmStream.toByteArray())

            _state.value = VoiceRecorderUiState(
                status = VoiceRecordingStatus.Recorded(
                    wavFile = outFile,
                    durationSeconds = durationSec,
                    peakRms = peakRms,
                ),
                elapsedMs = TARGET_DURATION_MS,
                amplitudeBars = _state.value.amplitudeBars,
            )
        }
    }

    fun stopRecordingEarly() {
        recordingJob?.cancel()
        recordingJob = null
    }

    fun reset() {
        stopRecordingEarly()
        runCatching {
            if (targetWavFile.exists()) {
                targetWavFile.delete()
            }
        }
        _state.value = VoiceRecorderUiState(status = VoiceRecordingStatus.Idle)
    }

    private suspend fun writeWavFile(file: File, pcmData: ByteArray) = withContext(Dispatchers.IO) {
        FileOutputStream(file).use { fos ->
            val header = buildWavHeader(
                pcmDataSize = pcmData.size.toLong(),
                sampleRate = SAMPLE_RATE_HZ,
                channels = 1,
                bitsPerSample = 16,
            )
            fos.write(header)
            fos.write(pcmData)
        }
    }

    private fun buildWavHeader(
        pcmDataSize: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ): ByteArray {
        val totalDataLen = pcmDataSize + 36L
        val byteRate = sampleRate * channels * bitsPerSample / 8L
        val blockAlign = (channels * bitsPerSample / 8).toShort()

        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataSize.toInt())
        }.array()
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val TARGET_DURATION_MS = 6_000L
        private const val MIN_DURATION_SECONDS = 2.0f
        private const val SPEECH_CHUNK_RMS_THRESHOLD = 0.012f
        private const val MIN_OVERALL_RMS = 0.010f
        private const val MIN_ACTIVE_SPEECH_RATIO = 0.10f
        private const val VOICE_PRINTS_DIR = "voice_prints"
        private const val ENROLLMENT_WAV_NAME = "clinician_enrollment.wav"

        fun hasEnrolledWav(context: Context): Boolean {
            val file = File(File(context.applicationContext.filesDir, VOICE_PRINTS_DIR), ENROLLMENT_WAV_NAME)
            return file.exists() && file.length() > 44L
        }

        fun verifyWavHeader(file: File): Boolean {
            if (!file.exists() || file.length() <= 44L) return false
            return RandomAccessFile(file, "r").use { raf ->
                val riff = ByteArray(4)
                raf.readFully(riff)
                String(riff, Charsets.US_ASCII) == "RIFF"
            }
        }
    }
}
