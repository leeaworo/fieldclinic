package com.clinical.offline.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clinical.offline.ai.ActiveModelPaths
import com.clinical.offline.data.local.ClinicianVoiceEntity
import com.clinical.offline.provisioning.ClinicalProtocol
import com.clinical.offline.security.ClinicalRole
import com.clinical.offline.security.ProvisionedClinicProfile
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DashboardSheet {
    CONSULTATION,
    PROTOCOLS,
    TRIAGE,
    VOICE_PROFILE,
}

private val NewPatientGreen = Color(0xFF2E9E3B)
private val ReturningPatientBlue = Color(0xFF2563EB)
private val SyncRecordsOrange = Color(0xFFF97316)
private val DarkCardSurface = Color(0xFF141820)
private val DarkSubtleBorder = Color(0xFF2B3240)
private val OnlineGreen = Color(0xFF22C55E)
private val OfflineAmber = Color(0xFFF59E0B)

@Composable
private fun rememberDeviceOnlineStatus(): Boolean {
    val context = LocalContext.current
    val connectivityManager = remember(context) {
        runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
    }

    var isOnline by remember(connectivityManager) {
        mutableStateOf(isCurrentlyOnline(connectivityManager))
    }

    DisposableEffect(connectivityManager) {
        val cm = connectivityManager ?: return@DisposableEffect onDispose {}
        isOnline = isCurrentlyOnline(cm)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = isCurrentlyOnline(cm)
            }

            override fun onLost(network: Network) {
                isOnline = isCurrentlyOnline(cm)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                isOnline = isCurrentlyOnline(cm)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        try {
            cm.registerNetworkCallback(request, callback)
        } catch (_: SecurityException) {
            isOnline = false
        } catch (_: Exception) {
            isOnline = false
        }

        onDispose {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Ignore cleanup errors on teardown
            }
        }
    }

    return isOnline
}

private fun isCurrentlyOnline(cm: ConnectivityManager?): Boolean {
    if (cm == null) return false
    return try {
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: SecurityException) {
        false
    } catch (_: Exception) {
        false
    }
}

@Composable
fun DashboardScreen(
    profile: ProvisionedClinicProfile?,
    voicePrint: ClinicianVoiceEntity?,
    protocols: List<ClinicalProtocol>,
    activeRegionalDirs: List<String>,
    onLockScreenClick: () -> Unit,
    modifier: Modifier = Modifier,
    modelPaths: ActiveModelPaths? = null,
) {
    var activeSheet by remember { mutableStateOf<DashboardSheet?>(null) }
    var metricsExpanded by remember { mutableStateOf(false) }

    val isOnline = rememberDeviceOnlineStatus()
    val role = profile?.role ?: ClinicalRole.CHW

    val hospitalTitle = (profile?.facilityName?.takeIf { it.isNotBlank() } ?: "FIELD CLINIC")
        .uppercase(Locale.getDefault())
    val clinicianLabel = (profile?.clinicianName?.takeIf { it.isNotBlank() } ?: "CLINICIAN")
        .uppercase(Locale.getDefault())

    val now = remember { Date() }
    val dateText = remember(now) {
        SimpleDateFormat("MMM dd, yyyy", Locale.US).format(now).uppercase(Locale.getDefault())
    }
    val timeText = remember(now) {
        SimpleDateFormat("hh:mm a", Locale.US).format(now)
    }

    val consultationTotal = remember(protocols.size, voicePrint) {
        if (protocols.isNotEmpty()) protocols.size * 4 else 24
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val isCompactWidth = maxWidth < 380.dp
            val horizontalPad = if (isCompactWidth) 12.dp else 16.dp
            val primaryButtonHeight = if (maxHeight < 680.dp) 64.dp else 70.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = 10.dp,
                    bottom = 14.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Top Header
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_header"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = hospitalTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (isCompactWidth) 15.sp else 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = onLockScreenClick,
                                modifier = Modifier
                                    .size(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("lock_screen_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Lock Screen",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dateText,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = timeText,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = clinicianLabel,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isOnline) "[● ONLINE]" else "[● OFFLINE]",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnline) OnlineGreen else OfflineAmber,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("connection_status_label"),
                                )
                            }
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        )
                    }
                }

                // 2. Patient Overview
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("patient_overview_section"),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkCardSurface,
                        border = BorderStroke(1.dp, DarkSubtleBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "PATIENT OVERVIEW",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            PrimaryActionButton(
                                label = "NEW PATIENT",
                                icon = Icons.Default.PlayArrow,
                                containerColor = NewPatientGreen,
                                contentColor = Color.White,
                                height = primaryButtonHeight,
                                modifier = Modifier.testTag("action_new_patient"),
                                onClick = { activeSheet = DashboardSheet.TRIAGE },
                            )

                            PrimaryActionButton(
                                label = "RETURNING PATIENT",
                                icon = Icons.Default.Replay,
                                containerColor = ReturningPatientBlue,
                                contentColor = Color.White,
                                height = primaryButtonHeight,
                                modifier = Modifier.testTag("action_returning_patient"),
                                onClick = { activeSheet = DashboardSheet.PROTOCOLS },
                            )

                            OutlinedButton(
                                onClick = { activeSheet = DashboardSheet.CONSULTATION },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(primaryButtonHeight)
                                    .minimumInteractiveComponentSize()
                                    .testTag("action_sync_records"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.5.dp, SyncRecordsOrange),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFF1C1917),
                                    contentColor = Color.White,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = null,
                                        tint = SyncRecordsOrange,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "SYNC IN RECORDS",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.6.sp,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Consultation Metrics (Collapsed by default)
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("consultation_metrics_card"),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkCardSurface,
                        border = BorderStroke(1.dp, DarkSubtleBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { metricsExpanded = !metricsExpanded }
                                    .minimumInteractiveComponentSize()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "METRICS",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "$consultationTotal TODAY",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Text(
                                        text = "↑ +3.6%",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OnlineGreen,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }

                                Icon(
                                    imageVector = if (metricsExpanded) {
                                        Icons.Default.ExpandLess
                                    } else {
                                        Icons.Default.ExpandMore
                                    },
                                    contentDescription = if (metricsExpanded) {
                                        "Collapse metrics"
                                    } else {
                                        "Expand metrics"
                                    },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            AnimatedVisibility(visible = metricsExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    HorizontalDivider(
                                        thickness = 1.dp,
                                        color = DarkSubtleBorder.copy(alpha = 0.6f),
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        Text(
                                            text = consultationTotal.toString(),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 36.sp,
                                            color = Color.White,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "TOTAL • ↑ +3.6%",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = OnlineGreen,
                                            modifier = Modifier.padding(bottom = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Assistant Onboarding
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assistant_onboarding_section"),
                        shape = RoundedCornerShape(14.dp),
                        color = DarkCardSurface,
                        border = BorderStroke(1.dp, DarkSubtleBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "✦ ASSISTANT ONBOARDING",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = { activeSheet = DashboardSheet.VOICE_PROFILE },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "Onboard New",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            val enrolledName = voicePrint?.clinicianName
                                ?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?.uppercase(Locale.getDefault())
                                ?: "SARA M."

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SquareOnboardingTile(
                                    label = "NEW",
                                    icon = Icons.Default.Add,
                                    modifier = Modifier.weight(1f),
                                    onClick = { activeSheet = DashboardSheet.VOICE_PROFILE },
                                )
                                SquareOnboardingTile(
                                    label = enrolledName,
                                    icon = Icons.Default.Person,
                                    modifier = Modifier.weight(1f),
                                    onClick = { activeSheet = DashboardSheet.VOICE_PROFILE },
                                )
                                SquareOnboardingTile(
                                    label = "JOHN D.",
                                    icon = Icons.Default.Person,
                                    modifier = Modifier.weight(1f),
                                    onClick = { activeSheet = DashboardSheet.VOICE_PROFILE },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (activeSheet) {
        DashboardSheet.CONSULTATION -> {
            ConsultationDiarizationDialog(
                profile = profile,
                voicePrint = voicePrint,
                isOnline = isOnline,
                onDismiss = { activeSheet = null },
            )
        }
        DashboardSheet.PROTOCOLS -> {
            RegionalProtocolsDialog(
                regionCode = profile?.regionCode ?: "OFFLINE",
                role = role,
                protocols = protocols,
                onDismiss = { activeSheet = null },
            )
        }
        DashboardSheet.TRIAGE -> {
            PatientTriageDialog(
                role = role,
                onDismiss = { activeSheet = null },
            )
        }
        DashboardSheet.VOICE_PROFILE -> {
            VoicePrintDetailDialog(
                voicePrint = voicePrint,
                onDismiss = { activeSheet = null },
            )
        }
        null -> Unit
    }
}

@Composable
private fun PrimaryActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SquareOnboardingTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .aspectRatio(1f)
            .minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E1117),
        border = BorderStroke(1.dp, DarkSubtleBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RegionalProtocolsDialog(
    regionCode: String,
    role: ClinicalRole,
    protocols: List<ClinicalProtocol>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Regional Protocols ($regionCode)",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close protocols")
                }
            }
        },
        text = {
            if (protocols.isEmpty()) {
                Text(
                    text = "No regional protocol JSON records found in filesDir/regional_assets/$regionCode/.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.heightIn(max = 420.dp),
                ) {
                    items(protocols.size) { index ->
                        val protocol = protocols[index]
                        val isRestrictedDoc = protocol.audience == "DOC" && role != ClinicalRole.DOC
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = protocol.id,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = protocol.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = protocol.title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = protocol.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isRestrictedDoc) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "MD Supervision Recommended for Prescription Steps",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                protocol.steps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun ConsultationDiarizationDialog(
    profile: ProvisionedClinicProfile?,
    voicePrint: ClinicianVoiceEntity?,
    isOnline: Boolean,
    onDismiss: () -> Unit,
) {
    val clinicianLabel = profile?.clinicianName?.ifBlank { "Clinician" } ?: "Clinician"
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text("Sync & Records")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isOnline) {
                        "Device is online. Local records for $clinicianLabel can sync immediately alongside local on-device voice diarization."
                    } else {
                        "Device is offline. Records and speaker diarization for $clinicianLabel stay safely queued on-device until connectivity returns."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "ACTIVE REFERENCE EMBEDDING",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (voicePrint != null) {
                                "Enrolled: ${DateFormat.getDateTimeInstance().format(Date(voicePrint.enrolledAtTimestamp))}\nWAV Path: ${voicePrint.wavFilePath.substringAfterLast('/')}"
                            } else {
                                "No enrolled voice vector found."
                            },
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun PatientTriageDialog(
    role: ClinicalRole,
    onDismiss: () -> Unit,
) {
    val redFlags = remember(role) {
        if (role == ClinicalRole.DOC) {
            listOf(
                "SpO2 < 92% or severe respiratory distress",
                "Systolic BP < 90 mmHg or altered mental status (AVPU < A)",
                "Hyperpyrexia >= 40°C or persistent seizures",
                "Severe anemia / acute hemorrhage",
            )
        } else {
            listOf(
                "Unable to drink or breastfeed / vomiting everything",
                "Convulsions or lethargy / unconsciousness",
                "Fast breathing or chest indrawing",
                "High fever in infant under 2 months",
            )
        }
    }
    val checkedStates = remember { mutableStateListOf(false, false, false, false) }
    val anyChecked = checkedStates.any { it }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
            )
        },
        title = {
            Text(if (role == ClinicalRole.DOC) "Acute Triage Screening" else "CHW Danger-Sign Checklist")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                redFlags.forEachIndexed { idx, label ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checkedStates[idx],
                            onCheckedChange = { checkedStates[idx] = it },
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (anyChecked) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                ) {
                    Text(
                        text = if (anyChecked) {
                            if (role == ClinicalRole.DOC) {
                                "PRIORITY RED: Initiate emergency stabilization immediately."
                            } else {
                                "URGENT REFERRAL: Refer immediately to assigned regional hospital."
                            }
                        } else {
                            "STANDARD CARE: No emergency red flags selected."
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (anyChecked) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun VoicePrintDetailDialog(
    voicePrint: ClinicianVoiceEntity?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stored Voice Print (Room DB)") },
        text = {
            if (voicePrint == null) {
                Text("No voice print record saved.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Clinician: ${voicePrint.clinicianName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Role: ${voicePrint.role}", style = MaterialTheme.typography.bodyMedium)
                    Text("Facility: ${voicePrint.facilityName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Region: ${voicePrint.regionCode}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "WAV File: ${voicePrint.wavFilePath}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Embedding JSON (preview): ${voicePrint.embeddingJson.take(96)}...",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
