package com.clinical.offline.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.clinical.offline.security.ClinicalRole
import com.clinical.offline.security.ProvisionedClinicProfile
import com.clinical.offline.ui.components.ClinicalTabletShell
import com.clinical.offline.ui.components.FacilitySummaryCard
import com.clinical.offline.ui.components.InlineErrorBanner
import com.clinical.offline.ui.components.OnboardingStepHeader
import com.clinical.offline.ui.components.StatusInfoBanner

@Composable
fun ProfileSetupScreen(
    profile: ProvisionedClinicProfile?,
    clinicianNameInput: String,
    errorMessage: String?,
    onClinicianNameChange: (String) -> Unit,
    onContinueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val examplePlaceholder = if (profile?.role == ClinicalRole.CHW) {
        "CHW Musa Ibrahim"
    } else {
        "Dr. Amina Bello"
    }

    ClinicalTabletShell(
        modifier = modifier,
        maxCardWidth = 540.dp,
    ) {
        OnboardingStepHeader(
            stepNumber = 2,
            stepLabel = "Clinician Identity",
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Clinician Name Registration",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Your tablet has been cryptographically bound to the clinic below. Register your full clinical name for offline patient records.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (profile != null) {
            FacilitySummaryCard(
                profile = profile,
                modifier = Modifier.testTag("verified_facility_card"),
            )

            if (profile.prunedRegionsCount > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                StatusInfoBanner(
                    message = "Offline storage optimized: ${profile.prunedRegionsCount} non-matching regional package(s) purged.",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Packages pruned",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = clinicianNameInput,
            onValueChange = onClinicianNameChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("clinician_name_input"),
            label = { Text("Enter Your Full Name") },
            placeholder = { Text(examplePlaceholder) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Badge,
                    contentDescription = "Clinician badge icon",
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            supportingText = {
                Text("Minimum 3 characters (e.g., Dr. Amina Bello or CHW Musa Ibrahim)")
            },
            singleLine = true,
            isError = errorMessage != null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    keyboardController?.hide()
                    onContinueClick()
                }
            ),
            shape = MaterialTheme.shapes.medium,
        )

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                InlineErrorBanner(
                    message = errorMessage.orEmpty(),
                    modifier = Modifier.testTag("profile_error_banner"),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                keyboardController?.hide()
                onContinueClick()
            },
            enabled = clinicianNameInput.trim().length >= 3,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .minimumInteractiveComponentSize()
                .testTag("save_profile_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "Save & Continue to Fingerprint Setup",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
