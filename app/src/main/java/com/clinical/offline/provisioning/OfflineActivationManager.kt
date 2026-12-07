package com.clinical.offline.provisioning

import android.content.Context
import com.clinical.offline.security.ClinicalRole
import com.clinical.offline.security.SecurePrefsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class FacilityMetadata(
    val facilityId: String,
    val facilityName: String,
    val lga: String,
)

data class ClinicalProtocol(
    val id: String,
    val title: String,
    val category: String,
    val audience: String,
    val summary: String,
    val steps: List<String>,
)

sealed interface ActivationResult {
    data class Success(
        val countryCode: String,
        val stateCode: String,
        val facilityId: String,
        val facilityName: String,
        val facilityLga: String,
        val role: ClinicalRole,
        val prunedCount: Int,
    ) : ActivationResult

    data class Failure(val message: String) : ActivationResult
}

class OfflineActivationManager(
    private val context: Context,
    private val prefsManager: SecurePrefsManager,
) {
    private val appContext = context.applicationContext

    private val regionalAssetsRoot: File
        get() = File(appContext.filesDir, REGIONAL_ASSETS_DIR)

    fun getModelsRootDir(createIfMissing: Boolean = true): File {
        val root = appContext.getExternalFilesDir(MODELS_DIR)
            ?: File(appContext.filesDir, MODELS_DIR)
        if (createIfMissing && !root.exists()) {
            root.mkdirs()
        }
        return root
    }

    fun getAdaptersRootDir(): File = File(getModelsRootDir(createIfMissing = false), ADAPTERS_DIR)

    suspend fun ensureRegionalAssetsUnpacked(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDir = regionalAssetsRoot
            val hasContent = rootDir.exists() && (rootDir.listFiles()?.isNotEmpty() == true)
            if (prefsManager.assetsUnpacked && hasContent) {
                return@runCatching rootDir
            }
            unpackRegionalAssetsZip(rootDir)
            prefsManager.assetsUnpacked = true
            rootDir
        }
    }

    private fun unpackRegionalAssetsZip(destDir: File) {
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw IllegalStateException("Unable to create regional assets directory.")
        }
        val canonicalDestDir = destDir.canonicalPath + File.separator
        var entryCount = 0
        var totalBytesWritten = 0L

        appContext.assets.open(ASSET_ZIP_NAME).use { assetStream ->
            ZipInputStream(BufferedInputStream(assetStream)).use { zipInput ->
                val buffer = ByteArray(8192)
                while (true) {
                    val entry = zipInput.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        throw SecurityException("Zip archive exceeds maximum allowed entry count.")
                    }

                    val targetFile = File(destDir, entry.name)
                    val canonicalTarget = targetFile.canonicalPath
                    val isInsideRoot = canonicalTarget.startsWith(canonicalDestDir) ||
                        canonicalTarget == destDir.canonicalPath
                    if (!isInsideRoot) {
                        throw SecurityException("Blocked unsafe zip entry path: ${entry.name}")
                    }

                    if (entry.isDirectory) {
                        if (!targetFile.exists() && !targetFile.mkdirs()) {
                            throw IllegalStateException("Failed to create directory: ${targetFile.name}")
                        }
                    } else {
                        targetFile.parentFile?.let { parent ->
                            if (!parent.exists() && !parent.mkdirs()) {
                                throw IllegalStateException("Failed to create parent directory for ${targetFile.name}")
                            }
                        }
                        FileOutputStream(targetFile).use { output ->
                            while (true) {
                                val bytesRead = zipInput.read(buffer)
                                if (bytesRead == -1) break
                                totalBytesWritten += bytesRead
                                if (totalBytesWritten > MAX_UNCOMPRESSED_BYTES) {
                                    throw SecurityException("Zip archive exceeds maximum safe uncompressed size.")
                                }
                                output.write(buffer, 0, bytesRead)
                            }
                        }
                    }
                    zipInput.closeEntry()
                }
            }
        }
    }

    suspend fun activateWithToken(rawToken: String): ActivationResult = withContext(Dispatchers.IO) {
        val normalizedToken = rawToken.trim().uppercase()
        val match = TOKEN_REGEX.matchEntire(normalizedToken)
            ?: return@withContext ActivationResult.Failure(
                "Invalid token format. Expected CC-SS-FFFHHHH (e.g., NG-FC-0019K2X)."
            )

        val country = match.groupValues[1]
        val state = match.groupValues[2]
        val thirdSegment = match.groupValues[3]

        val facilityId = thirdSegment.substring(0, 3)
        val providedHmac = thirdSegment.substring(3, 7)

        if (!CrockfordBase32.isValidSegment(facilityId) || !CrockfordBase32.isValidSegment(providedHmac)) {
            return@withContext ActivationResult.Failure(
                "Token contains invalid Crockford Base32 characters (I, L, O, U are disallowed)."
            )
        }

        val resolvedRole = verifyRoleFromHmac(
            country = country,
            state = state,
            facilityId = facilityId,
            providedHmac = providedHmac,
        ) ?: return@withContext ActivationResult.Failure(
            "Cryptographic signature verification failed. Check the token and try again."
        )

        val unpackResult = ensureRegionalAssetsUnpacked()
        if (unpackResult.isFailure) {
            return@withContext ActivationResult.Failure(
                "Failed to unpack regional clinical assets: ${unpackResult.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
            )
        }

        val targetRegionFolderName = "${country}_$state"
        val targetRegionDir = File(regionalAssetsRoot, targetRegionFolderName)
        if (!targetRegionDir.exists() || !targetRegionDir.isDirectory) {
            return@withContext ActivationResult.Failure(
                "Regional asset package '$targetRegionFolderName' was not found on this device. No existing packages were modified."
            )
        }

        // Prune non-matching regional assets AND non-matching dialect adapters only after verifying target region
        val prunedRegionsCount = pruneNonMatchingRegions(targetRegionFolderName)
        val prunedAdaptersCount = pruneNonMatchingAdapters(targetRegionFolderName)
        val totalPrunedCount = prunedRegionsCount + prunedAdaptersCount

        val facilityMetadata = loadFacilityMetadata(
            regionDir = targetRegionDir,
            stateCode = state,
            facilityId = facilityId,
        )

        prefsManager.saveActivationDetails(
            countryCode = country,
            stateCode = state,
            facilityId = facilityId,
            facilityName = facilityMetadata.facilityName,
            facilityLga = facilityMetadata.lga,
            role = resolvedRole,
            prunedCount = totalPrunedCount,
        )

        ActivationResult.Success(
            countryCode = country,
            stateCode = state,
            facilityId = facilityId,
            facilityName = facilityMetadata.facilityName,
            facilityLga = facilityMetadata.lga,
            role = resolvedRole,
            prunedCount = totalPrunedCount,
        )
    }

    private fun pruneNonMatchingRegions(activeFolderName: String): Int {
        val siblings = regionalAssetsRoot.listFiles() ?: return 0
        var deletedCount = 0
        for (item in siblings) {
            if (item.name != activeFolderName) {
                if (item.deleteRecursively()) {
                    deletedCount++
                }
            }
        }
        return deletedCount
    }

    private fun pruneNonMatchingAdapters(activeRegionFolderName: String): Int {
        val adaptersRoot = getAdaptersRootDir()
        if (!adaptersRoot.exists() || !adaptersRoot.isDirectory) return 0
        val entries = adaptersRoot.listFiles() ?: return 0
        var deletedCount = 0
        for (item in entries) {
            if (item.name != activeRegionFolderName) {
                if (item.deleteRecursively()) {
                    deletedCount++
                }
            }
        }
        return deletedCount
    }

    private fun loadFacilityMetadata(
        regionDir: File,
        stateCode: String,
        facilityId: String,
    ): FacilityMetadata {
        val fallbackName = "$stateCode Health Facility ($facilityId)"
        val facilitiesFile = File(regionDir, FACILITIES_FILE_NAME)
        if (!facilitiesFile.exists()) {
            return FacilityMetadata(facilityId = facilityId, facilityName = fallbackName, lga = "")
        }

        return runCatching {
            val rootJson = JSONObject(facilitiesFile.readText(StandardCharsets.UTF_8))
            val facilityObj = rootJson.optJSONObject(facilityId)
            if (facilityObj != null) {
                val name = facilityObj.optString("facilityName").ifBlank { fallbackName }
                val lga = facilityObj.optString("lga", "")
                FacilityMetadata(facilityId = facilityId, facilityName = name, lga = lga)
            } else {
                FacilityMetadata(facilityId = facilityId, facilityName = fallbackName, lga = "")
            }
        }.getOrDefault(
            FacilityMetadata(facilityId = facilityId, facilityName = fallbackName, lga = "")
        )
    }

    suspend fun loadRegionalProtocols(countryCode: String, stateCode: String): List<ClinicalProtocol> =
        withContext(Dispatchers.IO) {
            val regionDir = File(regionalAssetsRoot, "${countryCode}_$stateCode")
            val protocolsFile = File(regionDir, PROTOCOLS_FILE_NAME)
            if (!protocolsFile.exists()) return@withContext emptyList()

            runCatching {
                val jsonArray = JSONArray(protocolsFile.readText(StandardCharsets.UTF_8))
                buildList {
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val stepsArray = obj.optJSONArray("steps")
                        val steps = buildList {
                            if (stepsArray != null) {
                                for (s in 0 until stepsArray.length()) {
                                    add(stepsArray.getString(s))
                                }
                            }
                        }
                        add(
                            ClinicalProtocol(
                                id = obj.optString("id"),
                                title = obj.optString("title"),
                                category = obj.optString("category"),
                                audience = obj.optString("audience", "ALL"),
                                summary = obj.optString("summary"),
                                steps = steps,
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

    suspend fun listActiveRegionalDirectories(): List<String> = withContext(Dispatchers.IO) {
        if (!regionalAssetsRoot.exists()) return@withContext emptyList()
        regionalAssetsRoot.listFiles()?.map { it.name }?.sorted() ?: emptyList()
    }

    suspend fun listActiveAdapterDirectories(): List<String> = withContext(Dispatchers.IO) {
        val adaptersRoot = getAdaptersRootDir()
        if (!adaptersRoot.exists()) return@withContext emptyList()
        adaptersRoot.listFiles()?.map { it.name }?.sorted() ?: emptyList()
    }

    companion object {
        private const val ASSET_ZIP_NAME = "regional_assets.zip"
        private const val REGIONAL_ASSETS_DIR = "regional_assets"
        private const val MODELS_DIR = "models"
        private const val ADAPTERS_DIR = "adapters"
        private const val FACILITIES_FILE_NAME = "facilities.json"
        private const val PROTOCOLS_FILE_NAME = "protocols.json"
        private const val SHARED_SECRET = "HOSP_OFFLINE_KEY_2026"
        private const val MAX_ZIP_ENTRIES = 500
        private const val MAX_UNCOMPRESSED_BYTES = 50L * 1024L * 1024L
        private val TOKEN_REGEX = Regex("^([A-Z]{2})-([A-Z0-9]{2,4})-([0-9A-Z]{7})$")

        fun computeTokenHmacTag(
            country: String,
            state: String,
            role: ClinicalRole,
            facilityId: String,
        ): String {
            val payload = "$country-$state-${role.code}-$facilityId"
            val mac = Mac.getInstance("HmacSHA256")
            val secretKey = SecretKeySpec(
                SHARED_SECRET.toByteArray(StandardCharsets.UTF_8),
                "HmacSHA256",
            )
            mac.init(secretKey)
            val digest = mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
            return CrockfordBase32.encode(digest).take(4)
        }

        fun verifyRoleFromHmac(
            country: String,
            state: String,
            facilityId: String,
            providedHmac: String,
        ): ClinicalRole? {
            val providedBytes = providedHmac.toByteArray(StandardCharsets.UTF_8)
            for (candidateRole in listOf(ClinicalRole.DOC, ClinicalRole.CHW)) {
                val expectedTag = computeTokenHmacTag(country, state, candidateRole, facilityId)
                val expectedBytes = expectedTag.toByteArray(StandardCharsets.UTF_8)
                if (MessageDigest.isEqual(providedBytes, expectedBytes)) {
                    return candidateRole
                }
            }
            return null
        }
    }
}


---

