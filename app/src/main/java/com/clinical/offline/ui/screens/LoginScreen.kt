package com.clinical.offline.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clinical.offline.security.BiometricAvailability
import com.clinical.offline.security.BiometricHelper
import com.clinical.offline.security.ProvisionedClinicProfile
import com.clinical.offline.ui.components.ClinicalTabletShell
import com.clinical.offline.ui.components.InlineErrorBanner
import com.clinical.offline.ui.components.RegionChip
import com.clinical.offline.ui.components.RoleBadgePill

@Composable
fun LoginScreen(
    profile: ProvisionedClinicProfile?,
    errorMessage: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val availability = remember(context) { BiometricHelper.checkAvailability(context) }
    var promptAttemptedOnEntry by rememberSaveable { mutableStateOf(false) }

    fun triggerBiometricLogin() {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            onAuthError("Unable to access host activity for biometric unlock.")
            return
        }
        BiometricHelper.authenticate(
            activity = activity,
            title = "Unlock Clinical Workspace",
            subtitle = profile?.clinicianName?.ifBlank { "Enrolled Clinician" } ?: "Enrolled Clinician",
            description = profile?.facilityName?.let { "Authenticate to access offline patient records at $it." },
            onSuccess = onAuthSuccess,
            onError = { _, msg ->
                onAuthError("Authentication paused: $msg. Tap below to scan fingerprint.")
            },
            onFailed = {
                onAuthError("Fingerprint not recognized. Please try scanning again.")
            },
        )
    }

    LaunchedEffect(availability) {
        if (!promptAttemptedOnEntry && availability == BiometricAvailability.Ready) {
            promptAttemptedOnEntry = true
            triggerBiometricLogin()
        }
    }

    ClinicalTabletShell(
        modifier = modifier,
        maxCardWidth = 540.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Clinical workstation locked",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(38.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (profile != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RegionChip(regionCode = profile.regionDisplay)
                    RoleBadgePill(role = profile.role)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = profile.clinicianName.ifBlank { "Registered Clinician" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("login_clinician_name"),
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalHospital,
                            contentDescription = "Facility",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = profile.facilityName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                Text(
                    text = "FieldClinic Workstation",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Offline biometric authentication is required before viewing patient triage or starting a diarized consultation.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Column {
                Spacer(modifier = Modifier.height(16.dp))
                InlineErrorBanner(
                    message = errorMessage.orEmpty(),
                    modifier = Modifier.testTag("login_error_banner"),
                )
            }
        }

        if (availability == BiometricAvailability.NeedsEnrollment) {
            Spacer(modifier = Modifier.height(16.dp))
            InlineErrorBanner(
                message = "No biometric or screen lock credential is configured on this tablet.",
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(BiometricHelper.buildEnrollmentSettingsIntent())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("login_security_settings_button"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Security Settings")
            }
        } else if (availability is BiometricAvailability.Unavailable) {
            Spacer(modifier = Modifier.height(16.dp))
            InlineErrorBanner(message = availability.reason)
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { triggerBiometricLogin() },
            enabled = availability == BiometricAvailability.Ready,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .minimumInteractiveComponentSize()
                .testTag("login_fingerprint_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (promptAttemptedOnEntry) "Tap to Scan Fingerprint" else "Login with Fingerprint",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
