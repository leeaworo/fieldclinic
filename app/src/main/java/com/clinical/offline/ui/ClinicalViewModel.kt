package com.clinical.offline.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clinical.offline.ai.ActiveModelPaths
import com.clinical.offline.ai.ModelPathProvider
import com.clinical.offline.audio.AcousticFeatureEmbeddingExtractor
import com.clinical.offline.audio.VoiceEmbeddingExtractor
import com.clinical.offline.audio.VoiceRecorderManager
import com.clinical.offline.audio.VoiceRecorderUiState
import com.clinical.offline.audio.VoiceRecordingStatus
import com.clinical.offline.data.local.AppDatabase
import com.clinical.offline.data.local.ClinicianVoiceEntity
import com.clinical.offline.data.local.ClinicianVoiceRepository
import com.clinical.offline.provisioning.ActivationResult
import com.clinical.offline.provisioning.ClinicalProtocol
import com.clinical.offline.provisioning.OfflineActivationManager
import com.clinical.offline.security.OnboardingStep
import com.clinical.offline.security.ProvisionedClinicProfile
import com.clinical.offline.security.SecurePrefsManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClinicalUiState(
    val isInitializing: Boolean = true,
    val initialStep: OnboardingStep = OnboardingStep.ACTIVATION,
    val profile: ProvisionedClinicProfile? = null,
    val activationTokenInput: String = "",
    val isActivating: Boolean = false,
    val activationError: String? = null,
    val assetPrepareError: String? = null,
    val clinicianNameInput: String = "",
    val profileError: String? = null,
    val fingerprintStatusMessage: String? = null,
    val fingerprintErrorMessage: String? = null,
    val isSavingVoicePrint: Boolean = false,
    val voiceSaveError: String? = null,
    val showVoiceEnrollmentSuccessOverlay: Boolean = false,
    val loginStatusMessage: String? = null,
    val loginErrorMessage: String? = null,
    val regionalProtocols: List<ClinicalProtocol> = emptyList(),
    val activeRegionalDirectories: List<String> = emptyList(),
    val modelPaths: ActiveModelPaths? = null,
)

class ClinicalViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsManager = SecurePrefsManager(application)
    private val activationManager = OfflineActivationManager(application, prefsManager)
    private val modelPathProvider = ModelPathProvider(application, prefsManager)
    private val voiceRecorderManager = VoiceRecorderManager(application)
    private val embeddingExtractor: VoiceEmbeddingExtractor = AcousticFeatureEmbeddingExtractor()
    private val voiceRepository = ClinicianVoiceRepository(
        AppDatabase.getInstance(application).clinicianVoiceDao()
    )

    val voiceRecorderState: StateFlow<VoiceRecorderUiState> = voiceRecorderManager.state

    val enrolledVoicePrint: StateFlow<ClinicianVoiceEntity?> = voiceRepository.voicePrintFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null,
        )

    private val _uiState = MutableStateFlow(ClinicalUiState())
    val uiState: StateFlow<ClinicalUiState> = _uiState.asStateFlow()

    init {
        bootstrapApp()
    }

    private fun bootstrapApp() {
        viewModelScope.launch {
            modelPathProvider.getModelsRootDir(createIfMissing = true)

            val savedStep = prefsManager.onboardingStep
            var prepareError: String? = null

            if (savedStep != OnboardingStep.COMPLETED) {
                val unpackResult = activationManager.ensureRegionalAssetsUnpacked()
                if (unpackResult.isFailure) {
                    prepareError = unpackResult.exceptionOrNull()?.localizedMessage
                        ?: "Unable to unpack regional clinical assets."
                }
            }

            val currentProfile = prefsManager.getProvisionedProfile()
            val protocols = if (currentProfile != null) {
                activationManager.loadRegionalProtocols(
                    currentProfile.countryCode,
                    currentProfile.stateCode,
                )
            } else {
                emptyList()
            }
            val activeDirs = activationManager.listActiveRegionalDirectories()
            val resolvedModels = modelPathProvider.resolveModels(
                countryCode = currentProfile?.countryCode,
                stateCode = currentProfile?.stateCode,
            )

            _uiState.update {
                it.copy(
                    isInitializing = false,
                    initialStep = savedStep,
                    profile = currentProfile,
                    clinicianNameInput = currentProfile?.clinicianName.orEmpty(),
                    assetPrepareError = prepareError,
                    regionalProtocols = protocols,
                    activeRegionalDirectories = activeDirs,
                    modelPaths = resolvedModels,
                )
            }
        }
    }

    fun onTokenChanged(raw: String) {
        val sanitized = raw.uppercase().filter { it.isLetterOrDigit() || it == '-' }.take(16)
        _uiState.update {
            it.copy(
                activationTokenInput = sanitized,
                activationError = null,
            )
        }
    }

    fun activateDevice(onActivated: () -> Unit) {
        val token = _uiState.value.activationTokenInput
        if (token.isBlank()) {
            _uiState.update {
                it.copy(activationError = "Please enter the clinical activation token.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isActivating = true, activationError = null) }
            when (val result = activationManager.activateWithToken(token)) {
                is ActivationResult.Success -> {
                    val updatedProfile = prefsManager.getProvisionedProfile()
                    val protocols = activationManager.loadRegionalProtocols(
                        result.countryCode,
                        result.stateCode,
                    )
                    val activeDirs = activationManager.listActiveRegionalDirectories()
                    val resolvedModels = modelPathProvider.resolveModels(
                        countryCode = result.countryCode,
                        stateCode = result.stateCode,
                    )

                    _uiState.update {
                        it.copy(
                            isActivating = false,
                            activationError = null,
                            profile = updatedProfile,
                            regionalProtocols = protocols,
                            activeRegionalDirectories = activeDirs,
                            modelPaths = resolvedModels,
                        )
                    }
                    onActivated()
                }
                is ActivationResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isActivating = false,
                            activationError = result.message,
                        )
                    }
                }
            }
        }
    }

    fun onClinicianNameChanged(value: String) {
        _uiState.update {
            it.copy(
                clinicianNameInput = value,
                profileError = null,
            )
        }
    }

    fun saveClinicianProfile(onSaved: () -> Unit) {
        val trimmed = _uiState.value.clinicianNameInput.trim()
        if (trimmed.length < 3) {
            _uiState.update {
                it.copy(profileError = "Please enter your full name (at least 3 characters).")
            }
            return
        }

        prefsManager.clinicianName = trimmed
        prefsManager.onboardingStep = OnboardingStep.FINGERPRINT_SETUP
        _uiState.update {
            it.copy(
                profile = prefsManager.getProvisionedProfile(),
                profileError = null,
            )
        }
        onSaved()
    }

    fun onFingerprintEnrollmentSucceeded(onProceed: () -> Unit) {
        prefsManager.fingerprintEnrolled = true
        prefsManager.onboardingStep = OnboardingStep.VOICE_SETUP
        _uiState.update {
            it.copy(
                profile = prefsManager.getProvisionedProfile(),
                fingerprintStatusMessage = "Biometric credential verified and enrolled.",
                fingerprintErrorMessage = null,
            )
        }
        onProceed()
    }

    fun onFingerprintEnrollmentError(message: String) {
        _uiState.update {
            it.copy(fingerprintErrorMessage = message, fingerprintStatusMessage = null)
        }
    }

    fun startVoiceRecording() {
        _uiState.update { it.copy(voiceSaveError = null) }
        voiceRecorderManager.startRecording()
    }

    fun stopVoiceRecordingEarly() {
        voiceRecorderManager.stopRecordingEarly()
    }

    fun resetVoiceRecording() {
        _uiState.update { it.copy(voiceSaveError = null) }
        voiceRecorderManager.reset()
    }

    fun saveVoicePrintAndComplete(onCompleted: () -> Unit) {
        val recStatus = voiceRecorderState.value.status
        if (recStatus !is VoiceRecordingStatus.Recorded) {
            _uiState.update {
                it.copy(voiceSaveError = "Please complete a valid voice recording before saving.")
            }
            return
        }
        val profile = _uiState.value.profile ?: prefsManager.getProvisionedProfile()
        if (profile == null) {
            _uiState.update {
                it.copy(voiceSaveError = "Clinician provisioning details are missing.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingVoicePrint = true, voiceSaveError = null) }
            val result = runCatching {
                val embedding = embeddingExtractor.extractEmbedding(recStatus.wavFile)
                val embeddingJson = AcousticFeatureEmbeddingExtractor.embeddingToJson(embedding)
                val entity = ClinicianVoiceEntity(
                    id = 1,
                    clinicianName = profile.clinicianName,
                    role = profile.role.code,
                    facilityName = profile.facilityName,
                    regionCode = profile.regionCode,
                    wavFilePath = recStatus.wavFile.absolutePath,
                    embeddingJson = embeddingJson,
                    enrolledAtTimestamp = System.currentTimeMillis(),
                )
                voiceRepository.saveVoicePrint(entity)
            }

            if (result.isSuccess) {
                prefsManager.onboardingStep = OnboardingStep.COMPLETED
                val refreshedProtocols = activationManager.loadRegionalProtocols(
                    profile.countryCode,
                    profile.stateCode,
                )
                val activeDirs = activationManager.listActiveRegionalDirectories()
                val resolvedModels = modelPathProvider.resolveModels(
                    countryCode = profile.countryCode,
                    stateCode = profile.stateCode,
                )
                _uiState.update {
                    it.copy(
                        isSavingVoicePrint = false,
                        profile = prefsManager.getProvisionedProfile(),
                        regionalProtocols = refreshedProtocols,
                        activeRegionalDirectories = activeDirs,
                        modelPaths = resolvedModels,
                        showVoiceEnrollmentSuccessOverlay = true,
                    )
                }
                delay(1200L)
                _uiState.update { it.copy(showVoiceEnrollmentSuccessOverlay = false) }
                onCompleted()
            } else {
                _uiState.update {
                    it.copy(
                        isSavingVoicePrint = false,
                        voiceSaveError = result.exceptionOrNull()?.localizedMessage
                            ?: "Failed to save voice print to encrypted local database.",
                    )
                }
            }
        }
    }

    fun onLoginStatus(status: String?, error: String?) {
        _uiState.update {
            it.copy(loginStatusMessage = status, loginErrorMessage = error)
        }
    }

    fun refreshDashboardMetadata() {
        viewModelScope.launch {
            val currentProfile = prefsManager.getProvisionedProfile() ?: return@launch
            val protocols = activationManager.loadRegionalProtocols(
                currentProfile.countryCode,
                currentProfile.stateCode,
            )
            val activeDirs = activationManager.listActiveRegionalDirectories()
            val resolvedModels = modelPathProvider.resolveModels(
                countryCode = currentProfile.countryCode,
                stateCode = currentProfile.stateCode,
            )
            _uiState.update {
                it.copy(
                    profile = currentProfile,
                    regionalProtocols = protocols,
                    activeRegionalDirectories = activeDirs,
                    modelPaths = resolvedModels,
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorderManager.stopRecordingEarly()
    }
}
