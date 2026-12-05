package com.clinical.offline

import com.clinical.offline.audio.AcousticFeatureEmbeddingExtractor
import com.clinical.offline.provisioning.CrockfordBase32
import com.clinical.offline.provisioning.OfflineActivationManager
import com.clinical.offline.security.ClinicalRole
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class OfflineProvisioningUnitTest {

    @Test
    fun crockfordBase32_disallowsAmbiguousCharacters() {
        assertTrue(CrockfordBase32.isValidSegment("0019AV0"))
        assertFalse(CrockfordBase32.isValidSegment("001ILOU"))
    }

    @Test
    fun hmacVerification_resolvesDocAndChwRoles() {
        val docTag = OfflineActivationManager.computeTokenHmacTag(
            country = "NG",
            state = "FC",
            role = ClinicalRole.DOC,
            facilityId = "001",
        )
        assertEquals("9AV0", docTag)
        assertEquals(
            ClinicalRole.DOC,
            OfflineActivationManager.verifyRoleFromHmac("NG", "FC", "001", docTag),
        )

        val chwTag = OfflineActivationManager.computeTokenHmacTag(
            country = "NG",
            state = "FC",
            role = ClinicalRole.CHW,
            facilityId = "001",
        )
        assertEquals("PBZX", chwTag)
        assertEquals(
            ClinicalRole.CHW,
            OfflineActivationManager.verifyRoleFromHmac("NG", "FC", "001", chwTag),
        )

        assertNull(
            OfflineActivationManager.verifyRoleFromHmac("NG", "FC", "001", "ZZZZ")
        )
    }

    @Test
    fun voiceEmbeddingExtractor_extractsNormalizedAcousticVector() = runTest {
        val tempWav = File.createTempFile("test_voice", ".wav")
        try {
            val sampleRate = 16_000
            val sampleCount = sampleRate * 2 // 2 seconds
            val pcmBytes = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                val sample = (sin(2.0 * PI * 220.0 * i / sampleRate) * 12000.0).toInt().toShort()
                pcmBytes.putShort(sample)
            }
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray())
                putInt(sampleCount * 2 + 36)
                put("WAVE".toByteArray())
                put("fmt ".toByteArray())
                putInt(16)
                putShort(1)
                putShort(1)
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2)
                putShort(16)
                put("data".toByteArray())
                putInt(sampleCount * 2)
            }.array()

            FileOutputStream(tempWav).use { fos ->
                fos.write(header)
                fos.write(pcmBytes.array())
            }

            val extractor = AcousticFeatureEmbeddingExtractor()
            val embedding = extractor.extractEmbedding(tempWav)
            assertEquals(22, embedding.size)
            val norm = sqrt(embedding.sumOf { (it * it).toDouble() })
            assertTrue("Expected L2-normalized vector, got norm=$norm", norm in 0.99..1.01)
            val json = AcousticFeatureEmbeddingExtractor.embeddingToJson(embedding)
            assertNotNull(json)
            assertTrue(json.startsWith("[") && json.endsWith("]"))
        } finally {
            tempWav.delete()
        }
    }
}
