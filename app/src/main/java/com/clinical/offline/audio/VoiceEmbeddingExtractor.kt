package com.clinical.offline.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Contract for speaker voice-print embedding extraction.
 * Allows swapping the acoustic DSP extractor with an on-device model without changing callers.
 */
interface VoiceEmbeddingExtractor {
    suspend fun extractEmbedding(wavFile: File): FloatArray
}

class AcousticFeatureEmbeddingExtractor : VoiceEmbeddingExtractor {

    override suspend fun extractEmbedding(wavFile: File): FloatArray = withContext(Dispatchers.Default) {
        val samples = readPcm16Samples(wavFile)
        require(samples.isNotEmpty()) { "WAV file contains no audio samples." }

        val frameSize = 400 // 25 ms @ 16 kHz
        val hopSize = 160 // 10 ms @ 16 kHz
        val fftSize = 512
        val halfFft = fftSize / 2
        val spectralBinCount = 16

        val hannWindow = FloatArray(frameSize) { i ->
            (0.5 - 0.5 * cos(2.0 * PI * i / (frameSize - 1))).toFloat()
        }

        val frameRmsList = ArrayList<Float>()
        val frameZcrList = ArrayList<Float>()
        val frameCentroidList = ArrayList<Float>()
        val spectralBandSums = DoubleArray(spectralBinCount)
        var activeFrames = 0

        val real = DoubleArray(fftSize)
        val imag = DoubleArray(fftSize)

        var start = 0
        while (start + frameSize <= samples.size) {
            var sumSq = 0.0
            var zeroCrossings = 0
            var prevSample = samples[start]

            real.fill(0.0)
            imag.fill(0.0)

            for (i in 0 until frameSize) {
                val s = samples[start + i]
                sumSq += s * s
                if (i > 0 && ((s >= 0f && prevSample < 0f) || (s < 0f && prevSample >= 0f))) {
                    zeroCrossings++
                }
                prevSample = s
                real[i] = (s * hannWindow[i]).toDouble()
            }

            val rms = sqrt(sumSq / frameSize).toFloat()
            val zcr = zeroCrossings.toFloat() / (frameSize - 1)
            frameRmsList.add(rms)
            frameZcrList.add(zcr)

            if (rms >= 0.01f) {
                activeFrames++
                fftInPlace(real, imag)

                var magSum = 0.0
                var weightedFreqSum = 0.0
                val binsPerGroup = halfFft / spectralBinCount

                for (k in 1 until halfFft) {
                    val mag = sqrt(real[k] * real[k] + imag[k] * imag[k])
                    val freqHz = k.toDouble() * SAMPLE_RATE / fftSize
                    magSum += mag
                    weightedFreqSum += mag * freqHz

                    val groupIdx = (k / binsPerGroup).coerceAtMost(spectralBinCount - 1)
                    spectralBandSums[groupIdx] += mag
                }

                val centroidHz = if (magSum > 1e-9) (weightedFreqSum / magSum) else 0.0
                frameCentroidList.add((centroidHz / (SAMPLE_RATE / 2.0)).toFloat())
            }

            start += hopSize
        }

        val meanRms = if (frameRmsList.isNotEmpty()) frameRmsList.average().toFloat() else 0f
        val stdRms = if (frameRmsList.isNotEmpty()) stdDev(frameRmsList, meanRms) else 0f
        val meanZcr = if (frameZcrList.isNotEmpty()) frameZcrList.average().toFloat() else 0f
        val stdZcr = if (frameZcrList.isNotEmpty()) stdDev(frameZcrList, meanZcr) else 0f
        val meanCentroid = if (frameCentroidList.isNotEmpty()) frameCentroidList.average().toFloat() else 0f
        val stdCentroid = if (frameCentroidList.isNotEmpty()) stdDev(frameCentroidList, meanCentroid) else 0f

        // 6 global acoustic descriptors + 16 log-compressed spectral centroid/band bins = 22-dim speaker vector
        val rawVector = FloatArray(6 + spectralBinCount)
        rawVector[0] = meanRms
        rawVector[1] = stdRms
        rawVector[2] = meanZcr
        rawVector[3] = stdZcr
        rawVector[4] = meanCentroid
        rawVector[5] = stdCentroid

        val divisor = maxOf(activeFrames, 1).toDouble()
        for (b in 0 until spectralBinCount) {
            rawVector[6 + b] = ln(1.0 + (spectralBandSums[b] / divisor)).toFloat()
        }

        l2Normalize(rawVector)
    }

    private fun readPcm16Samples(wavFile: File): FloatArray {
        val bytes = wavFile.readBytes()
        if (bytes.size <= WAV_HEADER_SIZE) return FloatArray(0)
        val pcmLength = bytes.size - WAV_HEADER_SIZE
        val sampleCount = pcmLength / 2
        val buffer = ByteBuffer.wrap(bytes, WAV_HEADER_SIZE, sampleCount * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(sampleCount) {
            buffer.short.toFloat() / 32768.0f
        }
    }

    private fun stdDev(values: List<Float>, mean: Float): Float {
        if (values.size <= 1) return 0f
        var sum = 0.0
        for (v in values) {
            val d = v - mean
            sum += d * d
        }
        return sqrt(sum / values.size).toFloat()
    }

    private fun l2Normalize(vec: FloatArray): FloatArray {
        var normSq = 0.0
        for (v in vec) {
            normSq += v * v
        }
        val norm = sqrt(normSq).toFloat()
        if (norm <= 1e-8f) return vec
        return FloatArray(vec.size) { i -> vec[i] / norm }
    }

    private fun fftInPlace(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                val ti = imag[i]
                real[i] = real[j]
                imag[i] = imag[j]
                real[j] = tr
                imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenReal = cos(ang)
            val wLenImag = sin(ang)
            var i = 0
            while (i < n) {
                var wReal = 1.0
                var wImag = 0.0
                for (k in 0 until len / 2) {
                    val uReal = real[i + k]
                    val uImag = imag[i + k]
                    val vReal = real[i + k + len / 2] * wReal - imag[i + k + len / 2] * wImag
                    val vImag = real[i + k + len / 2] * wImag + imag[i + k + len / 2] * wReal

                    real[i + k] = uReal + vReal
                    imag[i + k] = uImag + vImag
                    real[i + k + len / 2] = uReal - vReal
                    imag[i + k + len / 2] = uImag - vImag

                    val nextWReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextWReal
                }
                i += len
            }
            len = len shl 1
        }
    }

    companion object {
        private const val WAV_HEADER_SIZE = 44
        private const val SAMPLE_RATE = 16_000.0

        fun embeddingToJson(embedding: FloatArray): String {
            return embedding.joinToString(prefix = "[", postfix = "]", separator = ",") { value ->
                val safe = if (value.isFinite()) value else 0f
                String.format(Locale.US, "%.6f", safe)
            }
        }
    }
}
