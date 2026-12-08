package com.clinical.offline.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.clinical.offline.audio.VoiceRecorderUiState
import com.clinical.offline.audio.VoiceRecordingStatus
import com.clinical.offline.ui.components.ClinicalTabletShell
import com.clinical.offline.ui.components.InlineErrorBanner
import com.clinical.offline.ui.components.OnboardingStepHeader
import com.clinical.offline.ui.components.StatusInfoBanner
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun VoiceOnboardingScreen(
    recorderState: VoiceRecorderUiState,
    isSavingVoicePrint: Boolean,
    saveErrorMessage: String?,
    showSuccessOverlay: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onResetRecording: () -> Unit,
    onSaveVoicePrint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var permissionDeniedMessage by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDeniedMessage = null
            onStartRecording()
        } else {
            permissionDeniedMessage =
                "Microphone permission is required to record your voice print. Enable Microphone in App Info if needed."
        }
    }

    fun requestMicAndRecord() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            permissionDeniedMessage = null
            onStartRecording()
        } else {
            runCatching {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }.onFailure {
                permissionDeniedMessage =
                    "Unable to launch microphone permission prompt on this device."
            }
        }
    }

    val isRecording = recorderState.status is VoiceRecordingStatus.Recording
    val isRecorded = recorderState.status is VoiceRecordingStatus.Recorded

    Box(modifier = modifier.fillMaxSize()) {
        ClinicalTabletShell(maxCardWidth = 580.dp) {
            OnboardingStepHeader(
                stepNumber = 4,
                stepLabel = "Voice Diarization",
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Voice Print Registration (Speaker Diarization)",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Read the clinical verification phrase aloud. Your acoustic voice vector is extracted offline to separate clinician notes from patient speech.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "CLINICAL READING SCRIPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "“Good morning. I am recording this clinical consultation to ensure accurate patient documentation and follow-up care.”",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (recorderState.status) {
                                VoiceRecordingStatus.Idle -> "16 kHz Mono PCM • Ready"
                                VoiceRecordingStatus.Recording -> "Recording Live Audio..."
                                is VoiceRecordingStatus.Recorded -> "Capture Verified (${String.format("%.1f", recorderState.status.durationSeconds)}s)"
                                is VoiceRecordingStatus.RejectedSilent -> "Silent Capture Rejected"
                                is VoiceRecordingStatus.Error -> "Capture Error"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (isRecording) {
                                "${recorderState.remainingSeconds}s remaining"
                            } else {
                                "06.0s target"
                            },
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRecording) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    AmplitudeVisualizer(
                        bars = recorderState.amplitudeBars,
                        isRecording = isRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { recorderState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (isRecorded) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        trackColor = MaterialTheme.colorScheme.surface,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!isRecorded) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            FilledIconButton(
                                onClick = {
                                    if (isRecording) onStopRecording() else requestMicAndRecord()
                                },
                                modifier = Modifier
                                    .size(64.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_record_button"),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = if (isRecording) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                ),
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (isRecording) "Stop recording" else "Start voice recording",
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = if (isRecording) {
                                    "Speak clearly now (tap to stop early)"
                                } else {
                                    "Tap microphone to start 6-second capture"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            val errorText = permissionDeniedMessage
                ?: saveErrorMessage
                ?: (recorderState.status as? VoiceRecordingStatus.RejectedSilent)?.message
                ?: (recorderState.status as? VoiceRecordingStatus.Error)?.message

            AnimatedVisibility(visible = !errorText.isNullOrBlank()) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    InlineErrorBanner(
                        message = errorText.orEmpty(),
                        modifier = Modifier.testTag("voice_error_banner"),
                    )
                }
            }

            AnimatedVisibility(visible = isRecorded && errorText.isNullOrBlank()) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    StatusInfoBanner(
                        message = "Speech energy verified. Ready to extract acoustic speaker embedding and save to offline database.",
                        icon = {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Audio verified",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                }
            }

            if (isRecorded) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            permissionDeniedMessage = null
                            onResetRecording()
                        },
                        enabled = !isSavingVoicePrint,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("rerecord_voice_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Re-record")
                    }

                    Button(
                        onClick = onSaveVoicePrint,
                        enabled = !isSavingVoicePrint,
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("save_voice_print_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                        ),
                    ) {
                        if (isSavingVoicePrint) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onTertiary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Voice Print")
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showSuccessOverlay,
            enter = fadeIn() + scaleIn(initialScale = 0.88f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f))
                    .testTag("voice_enrollment_success_overlay"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier.padding(32.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 40.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Enrollment complete checkmark",
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(50.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Enrollment Complete — Loading Login Screen...",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmplitudeVisualizer(
    bars: List<Float>,
    isRecording: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bars.forEach { level ->
            val animatedHeightFraction by animateFloatAsState(
                targetValue = level.coerceIn(0.08f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "amplitude_bar",
            )
            val barColor = if (isRecording) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((56f * animatedHeightFraction).dp.coerceAtLeast(6.dp))
                    .clip(RoundedCornerShape(50))
                    .background(barColor),
            )
        }
    }
}
