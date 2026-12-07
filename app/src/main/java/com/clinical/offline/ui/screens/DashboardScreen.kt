package com.clinical.offline.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.clinical.offline.ai.ActiveModelPaths
import com.clinical.offline.data.local.ClinicianVoiceEntity
import com.clinical.offline.provisioning.ClinicalProtocol
import com.clinical.offline.security.ClinicalRole
import com.clinical.offline.security.ProvisionedClinicProfile
import com.clinical.offline.ui.components.RoleBadgePill
import com.example.ui.theme.JetBrainsMonoFamily
import java.text.DateFormat
import java.util.Date

private enum class DashboardSheet {
    CONSULTATION,
    PROTOCOLS,
    TRIAGE,
    VOICE_PROFILE,
    MODEL_HEALTH,
}

@OptIn(ExperimentalMaterial3Api::class)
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

    val role = profile?.role ?: ClinicalRole.CHW
    val isDoctor = role == ClinicalRole.DOC
    val regionCode = profile?.regionCode ?: "OFFLINE"
    val voiceReady = voicePrint != null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalHospital,
                                contentDescription = "Facility emblem",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = profile?.clinicianName?.ifBlank { "Clinician" } ?: "Clinician",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                RoleBadgePill(role = role, useShortBadge = true)
                            }
                            Text(
                                text = profile?.facilityName ?: "Offline Health Facility",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onLockScreenClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lock_screen_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock Screen",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            val columnCount = when {
                maxWidth >= 900.dp -> 3
                maxWidth >= 600.dp -> 2
                else -> 1
            }

            val actionCards = buildList {
                add(
                    ActionCardSpec(
                        tag = "action_new_consultation",
                        title = "New Consultation (Live Diarization)",
                        subtitle = if (isDoctor) {
                            "Record clinical encounter with speaker-separated MD & patient notes."
                        } else {
                            "Capture household visit dialogue with automated CHW voice tagging."
                        },
                        badge = if (voiceReady) "Voice Print Active" else "Mic Ready",
                        icon = Icons.Default.RecordVoiceOver,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { activeSheet = DashboardSheet.CONSULTATION },
                    )
                )
                add(
                    ActionCardSpec(
                        tag = "action_regional_protocols",
                        title = "Regional Treatment Protocols",
                        subtitle = "Offline clinical guidelines loaded from $regionCode (${protocols.size} protocols available).",
                        badge = regionCode,
                        icon = Icons.Default.MedicalInformation,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = { activeSheet = DashboardSheet.PROTOCOLS },
                    )
                )
                add(
                    ActionCardSpec(
                        tag = "action_patient_triage",
                        title = if (isDoctor) "Patient Triage & Differential" else "Community Patient Triage",
                        subtitle = if (isDoctor) {
                            "Structured acuity scoring, red-flag vitals, and inpatient admission criteria."
                        } else {
                            "IMCI danger-sign screening and urgent facility referral checklist."
                        },
                        badge = role.badgeLabel,
                        icon = Icons.Default.HealthAndSafety,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = { activeSheet = DashboardSheet.TRIAGE },
                    )
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                // Active Region & Storage Banner
                item {
                    ActiveRegionStorageBanner(
                        regionCode = regionCode,
                        activeRegionalDirs = activeRegionalDirs,
                        prunedCount = profile?.prunedRegionsCount ?: 0,
                        voiceReady = voiceReady,
                        modelPaths = modelPaths,
                        onInspectVoicePrint = { activeSheet = DashboardSheet.VOICE_PROFILE },
                        onInspectModelHealth = { activeSheet = DashboardSheet.MODEL_HEALTH },
                    )
                }

                // Clinical Action Grid header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isDoctor) "Physician Clinical Workspace" else "Community Health Field Workspace",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "100% Offline Mode",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }

                // Adaptive Grid Rows
                val rows = actionCards.chunked(columnCount)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        rowItems.forEach { card ->
                            ClinicalActionCard(
                                spec = card,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columnCount - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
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
                onDismiss = { activeSheet = null },
            )
        }
        DashboardSheet.PROTOCOLS -> {
            RegionalProtocolsDialog(
                regionCode = regionCode,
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
        DashboardSheet.MODEL_HEALTH -> {
            ModelHealthDialog(
                modelPaths = modelPaths,
                onDismiss = { activeSheet = null },
            )
        }
        null -> Unit
    }
}

@Composable
private fun ActiveRegionStorageBanner(
    regionCode: String,
    activeRegionalDirs: List<String>,
    prunedCount: Int,
    voiceReady: Boolean,
    modelPaths: ActiveModelPaths?,
    onInspectVoicePrint: () -> Unit,
    onInspectModelHealth: () -> Unit,
) {
    val modelsReady = modelPaths?.isReady == true
    val missingCount = modelPaths?.missingFiles?.size ?: 0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("region_storage_banner"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = "Regional storage status",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Active Region Package: $regionCode",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val dirSummary = if (activeRegionalDirs.isNotEmpty()) {
                            "Mounted directories: ${activeRegionalDirs.joinToString(", ")}"
                        } else {
                            "Regional package verified"
                        }
                        val purgeText = if (prunedCount > 0) {
                            " • $prunedCount non-matching package(s) purged"
                        } else {
                            " • Non-matching regional packages purged"
                        }
                        Text(
                            text = dirSummary + purgeText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onInspectModelHealth,
                        shape = RoundedCornerShape(50),
                        color = if (modelsReady) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("model_health_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (modelsReady) Icons.Default.Memory else Icons.Default.Warning,
                                contentDescription = "Model health status",
                                tint = if (modelsReady) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (modelsReady) "Models Ready" else "Models Missing ($missingCount)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (modelsReady) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                        }
                    }

                    Surface(
                        onClick = onInspectVoicePrint,
                        shape = RoundedCornerShape(50),
                        color = if (voiceReady) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("diarization_ready_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (voiceReady) Icons.Default.CheckCircle else Icons.Default.GraphicEq,
                                contentDescription = "Voice print status",
                                tint = if (voiceReady) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (voiceReady) "Diarization Ready" else "Voice Pending",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (voiceReady) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelHealthDialog(
    modelPaths: ActiveModelPaths?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Memory,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("External AI Model Health") },
        text = {
            if (modelPaths == null) {
                Text("Model path status has not been resolved yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (modelPaths.isReady) {
                            "Status: READY (all required external models found)"
                        } else {
                            "Status: MISSING ${modelPaths.missingFiles.size} file(s)"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (modelPaths.isReady) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    Text(
                        text = "Root: ${modelPaths.modelsRootPath}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "VAD: ${modelPaths.sileroVadPath.substringAfterLast('/')}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Speaker (CAM++): ${modelPaths.campPlusPath.substringAfterLast('/')}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "LLM (Gemma 4): ${modelPaths.gemmaBasePath.substringAfterLast('/')}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "LoRA Adapter: ${modelPaths.activeLoraAdapterPath?.substringAfterLast('/') ?: "None active"}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (modelPaths.missingFiles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Missing under models/:\n• ${modelPaths.missingFiles.joinToString("\n• ")}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        },
    )
}

private data class ActionCardSpec(
    val tag: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val accentColor: Color,
    val onClick: () -> Unit,
)

@Composable
private fun ClinicalActionCard(
    spec: ActionCardSpec,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        onClick = spec.onClick,
        modifier = modifier
            .heightIn(min = 188.dp)
            .minimumInteractiveComponentSize()
            .testTag(spec.tag),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(spec.accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.title,
                        tint = spec.accentColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Badge(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        text = spec.badge,
                        fontFamily = JetBrainsMonoFamily,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = spec.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = spec.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    items(protocols) { protocol ->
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
            Text("Live Speaker Diarization Ready")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Offline consultation capture uses the enrolled acoustic voice print for $clinicianLabel to label clinician vs. patient turns locally on-device.",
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
