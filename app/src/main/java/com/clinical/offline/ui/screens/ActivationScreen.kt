package com.clinical.offline.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clinical.offline.ui.components.ClinicalTabletShell
import com.clinical.offline.ui.components.InlineErrorBanner
import com.clinical.offline.ui.components.OnboardingStepHeader
import com.example.R
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun ActivationScreen(
    tokenInput: String,
    isActivating: Boolean,
    errorMessage: String?,
    assetPrepareError: String?,
    onTokenChange: (String) -> Unit,
    onActivateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    ClinicalTabletShell(
        modifier = modifier,
        maxCardWidth = 540.dp,
    ) {
        OnboardingStepHeader(
            stepNumber = 1,
            stepLabel = "Device Activation",
        )

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_clinical_header),
                contentDescription = "Offline clinical device provisioning banner",
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Medical security shield",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Clinical Device Activation",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Enter your regional facility provisioning token to verify role credentials offline and prune unused regional clinical packages.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(22.dp))

        OutlinedTextField(
            value = tokenInput,
            onValueChange = onTokenChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("activation_token_input"),
            label = { Text("Provisioning Token (CC-SS-FFFHHHH)") },
            placeholder = {
                Text(
                    text = "NG-FC-0019K2X",
                    fontFamily = JetBrainsMonoFamily,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = "Activation token icon",
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            supportingText = {
                Text("Format: Country (2) - State (2–4) - Facility ID & HMAC Tag (7)")
            },
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                letterSpacing = 1.4.sp,
            ),
            singleLine = true,
            enabled = !isActivating,
            isError = errorMessage != null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    keyboardController?.hide()
                    onActivateClick()
                }
            ),
            shape = MaterialTheme.shapes.medium,
        )

        AnimatedVisibility(
            visible = !errorMessage.isNullOrBlank() || !assetPrepareError.isNullOrBlank(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column {
                Spacer(modifier = Modifier.height(14.dp))
                InlineErrorBanner(
                    message = errorMessage ?: assetPrepareError.orEmpty(),
                    modifier = Modifier.testTag("activation_error_banner"),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                keyboardController?.hide()
                onActivateClick()
            },
            enabled = !isActivating && tokenInput.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .minimumInteractiveComponentSize()
                .testTag("activate_button"),
            shape = MaterialTheme.shapes.medium,
        ) {
            if (isActivating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Verifying Signature & Pruning Assets...",
                    style = MaterialTheme.typography.labelLarge,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Activate & Load Regional Assets",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
