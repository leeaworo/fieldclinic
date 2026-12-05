package com.clinical.offline.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.clinical.offline.security.BiometricAvailability
import com.clinical.offline.security.BiometricHelper
import com.clinical.offline.security.ProvisionedClinicProfile
import com.clinical.offline.ui.components.ClinicalTabletShell
import com.clinical.offline.ui.components.InlineErrorBanner
import com.clinical.offline.ui.components.OnboardingStepHeader
import com.clinical.offline.ui.components.StatusInfoBanner

@Composable
fun FingerprintSetupScreen(
    profile: ProvisionedClinicProfile?,
    statusMessage: String?,
    errorMessage: String?,
    onEnrollmentSucceeded: () -> Unit,
    onEnrollmentError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var availability by remember { mutableStateOf(BiometricHelper.checkAvailability(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                availability = BiometricHelper.checkAvailability(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pulseTransition = rememberInfiniteTransition(label = "biometric_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    fun launchBiometricPrompt() {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            onEnrollmentError("Unable to access host activity for biometric verification.")
            return
        }
        BiometricHelper.authenticate(
            activity = activity,
            title = "Clinical Fingerprint Enrollment",
            subtitle = profile?.clinicianName?.ifBlank { "Clinician Verification" } ?: "Clinician Verification",
            description = "Verify your fingerprint or device lock credential to protect offline patient records.",
            onSuccess = onEnrollmentSucceeded,
            onError = { _, msg -> onEnrollmentError(msg) },
            onFailed = { onEnrollmentError("Fingerprint not recognized. Please try scanning again.") },
        )
    }

    ClinicalTabletShell(
        modifier = modifier,
        maxCardWidth = 540.dp,
    ) {
        OnboardingStepHeader(
            stepNumber = 3,
            stepLabel = "Biometric Lock",
        )

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                )
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        modifier = Modifier.size(58.dp),
                    )
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Biometric shield icon",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Fingerprint Enrollment",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Register your fingerprint to protect patient records and unlock this tablet offline",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        when (val state = availability) {
            BiometricAvailability.Ready -> {
                StatusInfoBanner(
                    message = "Biometric & strong device credential security is ready on this tablet.",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Hardware ready",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
            BiometricAvailability.NeedsEnrollment -> {
                InlineErrorBanner(
                    message = "No fingerprint or screen lock is currently configured on this tablet. Open Security Settings to enroll a fingerprint or PIN, then return here.",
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
                        .testTag("open_security_settings_button"),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Device Security Settings")
                }
            }
            is BiometricAvailability.Unavailable -> {
                InlineErrorBanner(message = state.reason)
            }
        }

        AnimatedVisibility(visible = !statusMessage.isNullOrBlank()) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                StatusInfoBanner(
                    message = statusMessage.orEmpty(),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                InlineErrorBanner(
                    message = errorMessage.orEmpty(),
                    modifier = Modifier.testTag("fingerprint_error_banner"),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { launchBiometricPrompt() },
            enabled = availability == BiometricAvailability.Ready,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .minimumInteractiveComponentSize()
                .testTag("scan_fingerprint_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Scan Fingerprint",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

internal tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
