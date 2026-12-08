package com.example.apexdialer.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.entities.DiagnosticLogEntity
import com.example.apexdialer.core.database.entities.QuickResponseEntity
import com.example.apexdialer.core.database.entities.RingtonePreferenceEntity
import com.example.apexdialer.core.datastore.AppPreferences
import com.example.apexdialer.core.designsystem.*
import com.example.apexdialer.core.permissions.CapabilityStatus
import com.example.apexdialer.core.security.EncryptedBackupEngine
import com.example.apexdialer.core.telecom.LiveCallUiState
import com.example.apexdialer.feature.studios.SwitchRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsAndDefaultDialerScreen(
    capabilityStatus: CapabilityStatus,
    onBack: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestCallScreening: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenFullScreenIntentSettings: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Roles & Permissions Health") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ApexSurfaceCard(accentGlow = if (capabilityStatus.isDefaultDialer) ApexColors.AnswerGreen else ApexColors.Primary) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default Phone App (ROLE_DIALER)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Required by Android Telecom to render custom full-screen incoming and active call screens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPillBadge(
                            if (capabilityStatus.isDefaultDialer) "Active" else "Not Set",
                            if (capabilityStatus.isDefaultDialer) ApexColors.AnswerGreen else ApexColors.WarningAmber
                        )
                    }
                    if (!capabilityStatus.isDefaultDialer) {
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onRequestDefaultDialer, modifier = Modifier.testTag("perm_request_dialer_btn")) {
                            Text("Set as Default Phone App")
                        }
                    }
                }
            }

            item {
                ApexSurfaceCard(accentGlow = if (capabilityStatus.isCallScreeningApp) ApexColors.AnswerGreen else ApexColors.Secondary) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Call Screening Role (ROLE_CALL_SCREENING)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Enables local spam, blocklist, and Smart Call Rules filtering before ringing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPillBadge(
                            if (capabilityStatus.isCallScreeningApp) "Active" else "Optional",
                            if (capabilityStatus.isCallScreeningApp) ApexColors.AnswerGreen else ApexColors.Secondary
                        )
                    }
                    if (!capabilityStatus.isCallScreeningApp) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onRequestCallScreening) { Text("Enable Call Screening Role") }
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Runtime Permissions", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    PermissionRow("Place Calls (CALL_PHONE)", capabilityStatus.hasCallPhone)
                    PermissionRow("Phone & SIM State (READ_PHONE_STATE)", capabilityStatus.hasReadPhoneState)
                    PermissionRow("Answer Calls (ANSWER_PHONE_CALLS)", capabilityStatus.hasAnswerCalls)
                    PermissionRow("Contacts Read / Write", capabilityStatus.hasReadContacts && capabilityStatus.hasWriteContacts)
                    PermissionRow("Call History Read / Write", capabilityStatus.hasReadCallLog && capabilityStatus.hasWriteCallLog)
                    PermissionRow("Call Notifications (POST_NOTIFICATIONS)", capabilityStatus.hasNotifications)
                    PermissionRow("Full-Screen Incoming Alerts (Android 14+)", capabilityStatus.canUseFullScreenIntent)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRequestPermissions, modifier = Modifier.weight(1f)) {
                            Text("Grant Permissions")
                        }
                        OutlinedButton(onClick = onOpenFullScreenIntentSettings, modifier = Modifier.weight(1f)) {
                            Text("Alert Settings")
                        }
                    }
                }
            }

            item {
                ApexSurfaceCard(accentGlow = ApexColors.WarningAmber) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.MicOff, contentDescription = null, tint = ApexColors.WarningAmber)
                        Text("Call Recording Capability Status", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    StatusPillBadge("Unavailable on Standard Android 10+", ApexColors.WarningAmber)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        capabilityStatus.callRecordingReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                ApexSurfaceCard {
                    Text("OEM Battery & Lock-Screen Reliability", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "On Samsung One UI, Xiaomi HyperOS/MIUI, OnePlus OxygenOS, Vivo, and Oppo devices, set Battery Usage to Unrestricted so incoming call screens launch instantaneously from lock screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenAppSettings) { Text("Open Android App Info") }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (granted) "Granted" else "Not granted",
            tint = if (granted) ApexColors.AnswerGreen else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemToolScreen(
    mode: String, // ringtones, notifications, quick_responses, storage, diagnostics, about
    prefs: AppPreferences,
    capabilityStatus: CapabilityStatus,
    liveCallState: LiveCallUiState,
    simCount: Int,
    ringtonePrefs: List<RingtonePreferenceEntity>,
    quickResponses: List<QuickResponseEntity>,
    diagnosticLogs: List<DiagnosticLogEntity>,
    wallpaperStorageBytes: Long,
    onBack: () -> Unit,
    onPickRingtone: () -> Unit,
    onSaveVibrationPattern: (String, Boolean) -> Unit,
    onToggleMissedNotifs: (Boolean) -> Unit,
    onToggleBlockedNotifs: (Boolean) -> Unit,
    onToggleRedactNotifs: (Boolean) -> Unit,
    onAddQuickResponse: (String) -> Unit,
    onDeleteQuickResponse: (Long) -> Unit,
    onClearCustomWallpapers: () -> Unit,
    onClearDiagnosticLogs: () -> Unit,
    onOpenSimulator: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val title = when (mode) {
        "ringtones" -> "Ringtones & Vibration"
        "notifications" -> "Notifications & CallStyle"
        "quick_responses" -> "Quick Decline Responses"
        "storage" -> "Storage & Media Manager"
        "diagnostics" -> "Telecom Diagnostics"
        else -> "About Apex Dialer"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (mode) {
                "ringtones" -> {
                    val globalRingtone = ringtonePrefs.firstOrNull { it.targetKey == "GLOBAL" }
                    item {
                        ApexSurfaceCard {
                            Text("Global Call Ringtone", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                globalRingtone?.ringtoneTitle ?: "System Default Ringtone",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = onPickRingtone) {
                                Icon(Icons.Rounded.MusicNote, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Choose System Ringtone")
                            }
                        }
                    }
                    item {
                        val currentPattern = globalRingtone?.vibrationPattern ?: "STANDARD"
                        val respectDnd = globalRingtone?.respectSystemDnd ?: true
                        ApexSurfaceCard {
                            Text("Vibration Pattern", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("STANDARD", "HEARTBEAT", "RAPID", "GENTLE", "SILENT")) { p ->
                                    FilterChip(
                                        selected = currentPattern == p,
                                        onClick = { onSaveVibrationPattern(p, respectDnd) },
                                        label = { Text(p) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            SwitchRow("Respect System Do Not Disturb", respectDnd) {
                                onSaveVibrationPattern(currentPattern, it)
                            }
                        }
                    }
                }

                "notifications" -> {
                    item {
                        ApexSurfaceCard {
                            Text("Call Notification Preferences", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            SwitchRow("Missed Call Notifications with Call Back", prefs.missedCallNotifications, onToggleMissedNotifs)
                            SwitchRow("Blocked Call Alerts", prefs.blockedCallNotifications, onToggleBlockedNotifs)
                            SwitchRow("Redact Caller Details on Lock Screen", prefs.privacyRedactNotifications, onToggleRedactNotifs)
                        }
                    }
                    item {
                        ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                            Text("Android CallStyle Foreground Service", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Incoming and ongoing calls use official NotificationCompat.CallStyle with high-priority full-screen intents when Apex Dialer holds ROLE_DIALER.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                "quick_responses" -> {
                    item {
                        var draft by remember { mutableStateOf("") }
                        ApexSurfaceCard {
                            Text("Add Quick SMS Reject Template", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = draft,
                                    onValueChange = { draft = it },
                                    placeholder = { Text("e.g., In a client call, will ring back shortly.") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    if (draft.isNotBlank()) {
                                        onAddQuickResponse(draft.trim())
                                        draft = ""
                                    }
                                }) { Text("Add") }
                            }
                        }
                    }
                    items(quickResponses, key = { it.id }) { qr ->
                        ApexSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(qr.message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteQuickResponse(qr.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete template")
                                }
                            }
                        }
                    }
                }

                "storage" -> {
                    item {
                        val kb = wallpaperStorageBytes / 1024L
                        ApexSurfaceCard(accentGlow = ApexColors.CyanAccent) {
                            Text("Imported Wallpaper Media Cache", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "$kb KB stored privately inside app internal storage",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                                color = ApexColors.CyanAccent
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Wallpapers selected via Android Photo Picker are downsampled to <=1440px JPEG for instant incoming call rendering without broad storage permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = onClearCustomWallpapers) {
                                Text("Clear Imported Wallpapers")
                            }
                        }
                    }
                }

                "diagnostics" -> {
                    item {
                        ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                            Text("Live Telecom Engine Status", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            DiagRow("Android API Level", "API ${Build.VERSION.SDK_INT} (${Build.MANUFACTURER})")
                            DiagRow("Default Dialer Role", if (capabilityStatus.isDefaultDialer) "GRANTED" else "NOT SET")
                            DiagRow("Call Screening Role", if (capabilityStatus.isCallScreeningApp) "GRANTED" else "NOT SET")
                            DiagRow("Full-Screen Intent", if (capabilityStatus.canUseFullScreenIntent) "ALLOWED" else "RESTRICTED")
                            DiagRow("InCallService Bound", if (liveCallState.isServiceBound) "CONNECTED" else "IDLE")
                            DiagRow("Active SIM Accounts", simCount.toString())
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val report = EncryptedBackupEngine.buildSanitizedDiagnosticsJson(
                                            appVersion = "1.0.0",
                                            androidSdk = Build.VERSION.SDK_INT,
                                            manufacturer = Build.MANUFACTURER,
                                            isDefaultDialer = capabilityStatus.isDefaultDialer,
                                            isCallScreeningRole = capabilityStatus.isCallScreeningApp,
                                            fullScreenIntentAllowed = capabilityStatus.canUseFullScreenIntent,
                                            simCount = simCount,
                                            logs = diagnosticLogs.take(30).map { "[${it.level}] ${it.component}: ${it.sanitizedMessage}" }
                                        )
                                        clipboard.setText(AnnotatedString(report))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Copy Sanitized JSON") }
                                OutlinedButton(onClick = onOpenSimulator, modifier = Modifier.weight(1f)) {
                                    Text("Launch Simulator")
                                }
                            }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Sanitized Event Logs (No PII)", style = MaterialTheme.typography.titleMedium)
                            if (diagnosticLogs.isNotEmpty()) {
                                TextButton(onClick = onClearDiagnosticLogs) { Text("Clear") }
                            }
                        }
                    }
                    if (diagnosticLogs.isEmpty()) {
                        item {
                            ApexSurfaceCard {
                                Text("No diagnostic events logged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(diagnosticLogs.take(40), key = { it.id }) { log ->
                            ApexSurfaceCard {
                                Text("${log.component} • ${PhoneUtils.formatTimestamp(log.createdAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(log.sanitizedMessage, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                else -> {
                    item {
                        ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                            Text("Apex Dialer v1.0.0", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Privacy-first native Android Phone Dialer & Call Experience Suite powered by the official Android Telecom Framework.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(10.dp))
                            StatusPillBadge("100% Offline • Zero Cloud Uploads • Zero Ads", ApexColors.AnswerGreen)
                        }
                    }
                    item {
                        ApexSurfaceCard {
                            Text("Offline Privacy Commitment", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "• Contacts, call history, notes, reminders, themes, and analytics stay strictly on your device.\n" +
                                    "• Private notes are encrypted locally with Android Keystore AES-256-GCM.\n" +
                                    "• Wallpapers use the zero-permission Android Photo Picker.\n" +
                                    "• Emergency calls always hand off directly to Android's system emergency path.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily))
    }
}
