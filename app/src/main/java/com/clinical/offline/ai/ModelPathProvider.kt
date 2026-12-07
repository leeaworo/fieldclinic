package com.clinical.offline.ai

import android.content.Context
import com.clinical.offline.security.SecurePrefsManager
import java.io.File
import org.json.JSONObject

data class ActiveModelPaths(
    val modelsRootPath: String,
    val sileroVadPath: String,
    val campPlusPath: String,
    val gemmaBasePath: String,
    val activeLoraAdapterPath: String?,
    val isReady: Boolean,
    val missingFiles: List<String>,
)

class ModelPathProvider(
    private val context: Context,
    private val prefsManager: SecurePrefsManager? = null,
) {
    private val appContext = context.applicationContext

    fun getModelsRootDir(createIfMissing: Boolean = true): File {
        val dir = appContext.getExternalFilesDir(MODELS_DIR)
            ?: File(appContext.filesDir, MODELS_DIR)
        if (createIfMissing && !dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun resolveModels(
        countryCode: String? = prefsManager?.countryCode,
        stateCode: String? = prefsManager?.stateCode,
    ): ActiveModelPaths {
        val modelsRoot = getModelsRootDir(createIfMissing = true)

        val configFile = File(modelsRoot, CONFIG_FILE_NAME)
        val config = if (configFile.exists() && configFile.isFile) {
            runCatching { JSONObject(configFile.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
        } else {
            JSONObject()
        }

        val vadRel = config.optString("vad_model", DEFAULT_VAD_REL)
        val speakerRel = config.optString("speaker_model", DEFAULT_SPEAKER_REL)
        val llmRel = config.optString("llm_model", DEFAULT_LLM_REL)

        val vadFile = File(modelsRoot, vadRel)
        val speakerFile = File(modelsRoot, speakerRel)
        val llmFile = File(modelsRoot, llmRel)

        val activeLoraPath = findActiveLoraAdapter(
            modelsRoot = modelsRoot,
            countryCode = countryCode.orEmpty().trim().uppercase(),
            stateCode = stateCode.orEmpty().trim().uppercase(),
        )

        val missing = buildList {
            if (!vadFile.isFile) add(vadRel)
            if (!speakerFile.isFile) add(speakerRel)
            if (!llmFile.isFile) add(llmRel)
        }

        return ActiveModelPaths(
            modelsRootPath = modelsRoot.absolutePath,
            sileroVadPath = vadFile.absolutePath,
            campPlusPath = speakerFile.absolutePath,
            gemmaBasePath = llmFile.absolutePath,
            activeLoraAdapterPath = activeLoraPath,
            isReady = missing.isEmpty(),
            missingFiles = missing,
        )
    }

    fun resolvePromptFile(promptFileName: String): File? {
        val externalPrompt = File(getModelsRootDir(createIfMissing = false), "$PROMPTS_DIR/$promptFileName")
        return if (externalPrompt.exists() && externalPrompt.isFile) externalPrompt else null
    }

    private fun findActiveLoraAdapter(
        modelsRoot: File,
        countryCode: String,
        stateCode: String,
    ): String? {
        if (countryCode.isBlank() || stateCode.isBlank()) return null
        val stateAdapterDir = File(modelsRoot, "$ADAPTERS_DIR/${countryCode}_$stateCode")
        if (!stateAdapterDir.exists() || !stateAdapterDir.isDirectory) return null

        return stateAdapterDir.walkTopDown()
            .filter { it.isFile }
            .firstOrNull { file ->
                SUPPORTED_ADAPTER_EXTENSIONS.any { ext -> file.name.endsWith(ext, ignoreCase = true) }
            }
            ?.absolutePath
    }

    companion object {
        private const val MODELS_DIR = "models"
        private const val ADAPTERS_DIR = "adapters"
        private const val PROMPTS_DIR = "prompts"
        private const val CONFIG_FILE_NAME = "model_config.json"

        private const val DEFAULT_VAD_REL = "audio/silero_vad.onnx"
        private const val DEFAULT_SPEAKER_REL = "audio/campplus.onnx"
        private const val DEFAULT_LLM_REL = "llm/gemma-4-E4B-it.litertlm"

        private val SUPPORTED_ADAPTER_EXTENSIONS = listOf(
            ".bin",
            ".safetensors",
            ".task",
            ".litertlm",
        )
    }
}
