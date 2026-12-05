package com.clinical.offline.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.clinical.offline.security.OnboardingStep
import com.clinical.offline.ui.ClinicalViewModel
import com.clinical.offline.ui.screens.ActivationScreen
import com.clinical.offline.ui.screens.DashboardScreen
import com.clinical.offline.ui.screens.FingerprintSetupScreen
import com.clinical.offline.ui.screens.LoginScreen
import com.clinical.offline.ui.screens.ProfileSetupScreen
import com.clinical.offline.ui.screens.VoiceOnboardingScreen

object ClinicalRoutes {
    const val ACTIVATION = "activation"
    const val PROFILE_SETUP = "profile_setup"
    const val FINGERPRINT_SETUP = "fingerprint_setup"
    const val VOICE_SETUP = "voice_setup"
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
}

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    viewModel: ClinicalViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recorderState by viewModel.voiceRecorderState.collectAsStateWithLifecycle()
    val enrolledVoice by viewModel.enrolledVoicePrint.collectAsStateWithLifecycle()

    if (uiState.isInitializing) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Preparing Offline Clinical Environment...",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
        return
    }

    val startDestination = when (uiState.initialStep) {
        OnboardingStep.ACTIVATION -> ClinicalRoutes.ACTIVATION
        OnboardingStep.PROFILE_SETUP -> ClinicalRoutes.PROFILE_SETUP
        OnboardingStep.FINGERPRINT_SETUP -> ClinicalRoutes.FINGERPRINT_SETUP
        OnboardingStep.VOICE_SETUP -> ClinicalRoutes.VOICE_SETUP
        OnboardingStep.COMPLETED -> ClinicalRoutes.LOGIN
    }

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier.fillMaxSize(),
    ) {
        composable(ClinicalRoutes.ACTIVATION) {
            ActivationScreen(
                tokenInput = uiState.activationTokenInput,
                isActivating = uiState.isActivating,
                errorMessage = uiState.activationError,
                assetPrepareError = uiState.assetPrepareError,
                onTokenChange = viewModel::onTokenChanged,
                onActivateClick = {
                    viewModel.activateDevice {
                        navController.navigate(ClinicalRoutes.PROFILE_SETUP) {
                            popUpTo(ClinicalRoutes.ACTIVATION) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(ClinicalRoutes.PROFILE_SETUP) {
            ProfileSetupScreen(
                profile = uiState.profile,
                clinicianNameInput = uiState.clinicianNameInput,
                errorMessage = uiState.profileError,
                onClinicianNameChange = viewModel::onClinicianNameChanged,
                onContinueClick = {
                    viewModel.saveClinicianProfile {
                        navController.navigate(ClinicalRoutes.FINGERPRINT_SETUP) {
                            popUpTo(ClinicalRoutes.PROFILE_SETUP) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(ClinicalRoutes.FINGERPRINT_SETUP) {
            FingerprintSetupScreen(
                profile = uiState.profile,
                statusMessage = uiState.fingerprintStatusMessage,
                errorMessage = uiState.fingerprintErrorMessage,
                onEnrollmentSucceeded = {
                    viewModel.onFingerprintEnrollmentSucceeded {
                        navController.navigate(ClinicalRoutes.VOICE_SETUP) {
                            popUpTo(ClinicalRoutes.FINGERPRINT_SETUP) { inclusive = true }
                        }
                    }
                },
                onEnrollmentError = viewModel::onFingerprintEnrollmentError,
            )
        }

        composable(ClinicalRoutes.VOICE_SETUP) {
            VoiceOnboardingScreen(
                recorderState = recorderState,
                isSavingVoicePrint = uiState.isSavingVoicePrint,
                saveErrorMessage = uiState.voiceSaveError,
                showSuccessOverlay = uiState.showVoiceEnrollmentSuccessOverlay,
                onStartRecording = viewModel::startVoiceRecording,
                onStopRecording = viewModel::stopVoiceRecordingEarly,
                onResetRecording = viewModel::resetVoiceRecording,
                onSaveVoicePrint = {
                    viewModel.saveVoicePrintAndComplete {
                        navController.navigate(ClinicalRoutes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(ClinicalRoutes.LOGIN) {
            LoginScreen(
                profile = uiState.profile,
                errorMessage = uiState.loginErrorMessage,
                onAuthSuccess = {
                    viewModel.onLoginStatus(status = null, error = null)
                    viewModel.refreshDashboardMetadata()
                    navController.navigate(ClinicalRoutes.DASHBOARD) {
                        popUpTo(ClinicalRoutes.LOGIN) { inclusive = true }
                    }
                },
                onAuthError = { err ->
                    viewModel.onLoginStatus(status = null, error = err)
                },
            )
        }

        composable(ClinicalRoutes.DASHBOARD) {
            DashboardScreen(
                profile = uiState.profile,
                voicePrint = enrolledVoice,
                protocols = uiState.regionalProtocols,
                activeRegionalDirs = uiState.activeRegionalDirectories,
                onLockScreenClick = {
                    viewModel.onLoginStatus(status = null, error = null)
                    navController.navigate(ClinicalRoutes.LOGIN) {
                        popUpTo(ClinicalRoutes.DASHBOARD) { inclusive = true }
                    }
                },
            )
        }
    }
}
