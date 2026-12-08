package com.example.apexdialer.feature.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.database.entities.BackupHistoryEntity
import com.example.apexdialer.core.database.entities.CallThemeEntity
import com.example.apexdialer.core.database.entities.SimPreferenceEntity
import com.example.apexdialer.core.datastore.AppPreferences
import com.example.apexdialer.core.datastore.AppThemeMode
import com.example.apexdialer.core.datastore.DialPadStyle
import com.example.apexdialer.core.datastore.LandingTab
import com.example.apexdialer.core.designsystem.*
import com.example.apexdialer.core.permissions.CapabilityStatus
import com.example.apexdialer.core.telecom.SimAccountInfo
import com.example.apexdialer.feature.studios.SwitchRow

@Composable
fun SettingsHubScreen(
    capabilityStatus: CapabilityStatus,
    onNavigate: (String) -> Unit
) {
    val sections: List<Pair<String, List<Triple<String, ImageVector, String>>>> = listOf(
        "Calling & System Roles" to listOf(
            Triple("Default Dialer & Permissions", Icons.Rounded.VerifiedUser, "permissions_dashboard"),
            Triple("Dual SIM & Calling Accounts", Icons.Rounded.SimCard, "sim_management"),
            Triple("Interactive Call Simulator", Icons.Rounded.Science, "simulator"),
            Triple("Quick Decline Responses", Icons.Rounded.Quickreply, "quick_responses")
        ),
        "Appearance & Call Experience" to listOf(
            Triple("Call Screen Themes (15+)", Icons.Rounded.Palette, "theme_gallery"),
            Triple("Wallpaper Studio & Editor", Icons.Rounded.Wallpaper, "wallpaper_studio"),
            Triple("Answer / Decline Gestures", Icons.Rounded.SwipeUp, "gesture_studio"),
            Triple("Contact-Specific Themes", Icons.Rounded.Portrait, "contact_themes"),
            Triple("General, Dialpad & Accessibility", Icons.Rounded.Tune, "general_settings")
        ),
        "Smart Tools & Protection" to listOf(
            Triple("Blocking & Local Spam Filter", Icons.Rounded.Shield, "blocking"),
            Triple("Smart Call Automation Rules", Icons.Rounded.AutoFixHigh, "smart_rules"),
            Triple("Business Call CRM", Icons.Rounded.BusinessCenter, "business_dashboard"),
            Triple("Callback Reminders", Icons.Rounded.Alarm, "reminders"),
            Triple("Call Analytics", Icons.Rounded.BarChart, "analytics")
        ),
        "Sound, Privacy & Data" to listOf(
            Triple("Ringtones & Vibration", Icons.Rounded.MusicNote, "ringtones"),
            Triple("Notifications & CallStyle", Icons.Rounded.NotificationsActive, "notification_settings"),
            Triple("Security, PIN Lock & Privacy", Icons.Rounded.Lock, "security_settings"),
            Triple("Encrypted Backup & Restore", Icons.Rounded.Backup, "backup_restore"),
            Triple("Storage & Media Manager", Icons.Rounded.Storage, "storage_management"),
            Triple("Telecom Diagnostics & Logs", Icons.Rounded.BugReport, "diagnostics"),
            Triple("About, Compliance & Privacy Policy", Icons.Rounded.Info, "about")
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings & Control Center", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            ApexSurfaceCard(
                accentGlow = if (capabilityStatus.isDefaultDialer) ApexColors.AnswerGreen else ApexColors.WarningAmber,
                onClick = { onNavigate("permissions_dashboard") },
                modifier = Modifier.testTag("settings_health_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (capabilityStatus.isDefaultDialer) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (capabilityStatus.isDefaultDialer) ApexColors.AnswerGreen else ApexColors.WarningAmber
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (capabilityStatus.isDefaultDialer) "Default Phone App Active" else "Default Phone Role Pending",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "${capabilityStatus.corePermissionsGrantedCount}/6 core capabilities active • 100% offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }

        sections.forEach { (header, itemsList) ->
            item {
                Text(header, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            item {
                ApexSurfaceCard {
                    itemsList.forEachIndexed { idx, (label, icon, route) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigate(route) }
                                .padding(vertical = 11.dp, horizontal = 4.dp)
                                .testTag("settings_item_$route"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (idx < itemsList.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralSettingsScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onThemeMode: (AppThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onAccentHex: (String) -> Unit,
    onLandingTab: (LandingTab) -> Unit,
    onDialPadStyle: (DialPadStyle) -> Unit,
    onKeypadSounds: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onPostCallSummary: (Boolean) -> Unit,
    onCompactLayout: (Boolean) -> Unit,
    onLargeText: (Boolean) -> Unit,
    onReducedMotion: (Boolean) -> Unit,
    onOneHanded: (Boolean) -> Unit,
    onVoicemailNumber: (String) -> Unit
) {
    var voicemailDraft by remember(prefs.voicemailNumber) { mutableStateOf(prefs.voicemailNumber) }
    val accents = listOf("#2563EB", "#7C3AED", "#06B6D4", "#22C55E", "#F59E0B", "#EC4899")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("General & Accessibility") },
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
                ApexSurfaceCard {
                    Text("App Theme Mode", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppThemeMode.entries) { mode ->
                            FilterChip(
                                selected = prefs.appThemeMode == mode,
                                onClick = { onThemeMode(mode) },
                                label = { Text(mode.name) }
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(8.dp))
                        SwitchRow("Material You Dynamic Color", prefs.useDynamicColor, onDynamicColor)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        accents.forEach { hex ->
                            Surface(
                                onClick = { onAccentHex(hex) },
                                shape = CircleShape,
                                color = parseHexColor(hex),
                                border = if (prefs.customAccentHex.equals(hex, ignoreCase = true)) {
                                    androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)
                                } else null,
                                modifier = Modifier.size(36.dp)
                            ) {}
                        }
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Dial Pad & Navigation", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Default Startup Tab", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LandingTab.entries) { tab ->
                            FilterChip(selected = prefs.defaultLandingTab == tab, onClick = { onLandingTab(tab) }, label = { Text(tab.name) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Dial Pad Layout Style", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DialPadStyle.entries) { style ->
                            FilterChip(selected = prefs.dialPadStyle == style, onClick = { onDialPadStyle(style) }, label = { Text(style.name) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SwitchRow("DTMF Keypad Dial Tones", prefs.keypadSoundsEnabled, onKeypadSounds)
                    SwitchRow("Tactile Haptic Feedback", prefs.hapticFeedbackEnabled, onHaptics)
                    SwitchRow("Post-Call Summary & Notes Sheet", prefs.showPostCallSummary, onPostCallSummary)
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Accessibility & Ergonomics", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    SwitchRow("Large Text Mode", prefs.largeTextMode, onLargeText)
                    SwitchRow("Reduced Motion (Disable Heavy Animations)", prefs.reducedMotion, onReducedMotion)
                    SwitchRow("One-Handed Bottom Reach", prefs.oneHandedMode, onOneHanded)
                    SwitchRow("Compact List Density", prefs.compactLayout, onCompactLayout)
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Voicemail Number (Speed Dial Key 1)", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = voicemailDraft,
                            onValueChange = { voicemailDraft = it },
                            placeholder = { Text("e.g., *86 or carrier voicemail") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onVoicemailNumber(voicemailDraft.trim()) }) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySettingsScreen(
    prefs: AppPreferences,
    hasPin: Boolean,
    onBack: () -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleHideNotesLockScreen: (Boolean) -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit
) {
    var pinDraft by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Security & Privacy") },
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
                ApexSurfaceCard(accentGlow = ApexColors.AnswerGreen) {
                    Text("Offline Keystore Protection", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Private call and contact notes are encrypted locally with hardware-backed AES-256-GCM. App Lock NEVER blocks incoming calls, active call controls, or emergency numbers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                ApexSurfaceCard {
                    Text("App Lock PIN", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    SwitchRow("Enable App Lock on Launch", prefs.appLockEnabled && hasPin) { enabled ->
                        if (enabled && !hasPin) {
                            statusMsg = "Set a 4-6 digit PIN below first."
                        } else {
                            onToggleAppLock(enabled)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinDraft = it },
                        label = { Text(if (hasPin) "Change PIN (4-6 digits)" else "Create PIN (4-6 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("security_pin_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (pinDraft.length >= 4) {
                                    onSetPin(pinDraft)
                                    onToggleAppLock(true)
                                    pinDraft = ""
                                    statusMsg = "PIN saved with PBKDF2-HMAC-SHA256."
                                } else {
                                    statusMsg = "PIN must be at least 4 digits."
                                }
                            },
                            modifier = Modifier.testTag("save_pin_button")
                        ) {
                            Text(if (hasPin) "Update PIN" else "Save PIN")
                        }
                        if (hasPin) {
                            OutlinedButton(onClick = {
                                onClearPin()
                                onToggleAppLock(false)
                                statusMsg = "PIN removed."
                            }) {
                                Text("Remove PIN")
                            }
                        }
                    }
                    if (statusMsg != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(statusMsg!!, style = MaterialTheme.typography.labelMedium, color = ApexColors.Primary)
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Call & Screen Privacy", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    SwitchRow("Hide private notes on Lock Screen", prefs.hideNotesOnLockScreen, onToggleHideNotesLockScreen)
                    SwitchRow("Screenshot Protection (FLAG_SECURE)", prefs.screenshotProtection, onToggleScreenshotProtection)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestoreScreen(
    history: List<BackupHistoryEntity>,
    statusMessage: String?,
    onBack: () -> Unit,
    onExportEncrypted: (String) -> Unit,
    onImportEncrypted: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var localWarning by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Encrypted Backup & Restore") },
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
                ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                    Text("AES-256-GCM Local Archives", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Exports custom themes, gesture settings, quick responses, smart rules, blocked numbers, speed dials, and business CRM metadata via Storage Access Framework. No cloud upload is ever performed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Archive Password (min 6 characters)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("backup_password_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (password.length < 6) {
                                    localWarning = "Enter at least 6 characters for AES-256 encryption."
                                } else {
                                    localWarning = null
                                    onExportEncrypted(password)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("export_backup_btn")
                        ) {
                            Icon(Icons.Rounded.FileUpload, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = {
                                if (password.length < 6) {
                                    localWarning = "Enter the archive password to decrypt and restore."
                                } else {
                                    localWarning = null
                                    onImportEncrypted(password)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("import_backup_btn")
                        ) {
                            Icon(Icons.Rounded.FileDownload, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    (localWarning ?: statusMessage)?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = ApexColors.CyanAccent)
                    }
                }
            }

            item { Text("Backup History", style = MaterialTheme.typography.titleMedium) }
            if (history.isEmpty()) {
                item {
                    ApexSurfaceCard {
                        Text("No local archives recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(history, key = { it.id }) { entry ->
                    ApexSurfaceCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.fileName, style = MaterialTheme.typography.titleSmall)
                                Text(entry.itemSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPillBadge(if (entry.isEncrypted) "AES-256" else "JSON", ApexColors.AnswerGreen)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimManagementScreen(
    simAccounts: List<SimAccountInfo>,
    simPreferences: List<SimPreferenceEntity>,
    themes: List<CallThemeEntity>,
    preferredSimMode: String,
    onBack: () -> Unit,
    onChangePreferredMode: (String) -> Unit,
    onSaveSimPreference: (SimPreferenceEntity) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dual SIM & Calling Accounts") },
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
                ApexSurfaceCard {
                    Text("Default Outgoing SIM Behavior", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ASK" to "Ask Every Time", "SIM_1" to "Always SIM 1", "SIM_2" to "Always SIM 2").forEach { (id, label) ->
                            FilterChip(selected = preferredSimMode == id, onClick = { onChangePreferredMode(id) }, label = { Text(label) })
                        }
                    }
                }
            }

            items(simAccounts) { sim ->
                val existing = simPreferences.firstOrNull { it.accountId == sim.accountId }
                var customName by remember(sim.accountId, existing?.customName) {
                    mutableStateOf(existing?.customName ?: sim.label)
                }
                ApexSurfaceCard(accentGlow = parseHexColor(existing?.accentColorHex ?: sim.accentHex)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Slot ${sim.slotIndex + 1} • ${sim.label}", style = MaterialTheme.typography.titleMedium)
                        StatusPillBadge("Active", ApexColors.AnswerGreen)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Custom SIM Label (e.g., Personal, Work)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("SIM-Specific Call Theme (Priority #3)", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(themes.take(8)) { theme ->
                            FilterChip(
                                selected = existing?.assignedThemeId == theme.id,
                                onClick = {
                                    onSaveSimPreference(
                                        SimPreferenceEntity(
                                            accountId = sim.accountId,
                                            slotIndex = sim.slotIndex,
                                            customName = customName.ifBlank { sim.label },
                                            accentColorHex = existing?.accentColorHex ?: sim.accentHex,
                                            assignedThemeId = theme.id,
                                            isDefaultOutgoing = existing?.isDefaultOutgoing ?: (sim.slotIndex == 0)
                                        )
                                    )
                                },
                                label = { Text(theme.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onSaveSimPreference(
                                SimPreferenceEntity(
                                    accountId = sim.accountId,
                                    slotIndex = sim.slotIndex,
                                    customName = customName.ifBlank { sim.label },
                                    accentColorHex = existing?.accentColorHex ?: sim.accentHex,
                                    assignedThemeId = existing?.assignedThemeId,
                                    isDefaultOutgoing = existing?.isDefaultOutgoing ?: (sim.slotIndex == 0)
                                )
                            )
                        }
                    ) {
                        Text("Save SIM Label")
                    }
                }
            }
        }
    }
}

@Composable
fun PinLockOverlay(
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    onOpenEmergencyDialer: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ApexColors.BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = ApexColors.Primary, modifier = Modifier.size(48.dp))
            Text("Apex Dialer Locked", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
                "Enter your PIN to access call history and notes.\nIncoming & emergency calls are never blocked.",
                style = MaterialTheme.typography.bodySmall,
                color = ApexColors.TextSecondaryDark,
                textAlign = TextAlign.Center
            )
            Text(
                text = "•".repeat(input.length).ifEmpty { "Enter PIN" },
                style = MaterialTheme.typography.headlineMedium,
                color = if (error) ApexColors.DeclineRed else Color.White
            )

            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("CLR", "0", "OK"))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { key ->
                        Surface(
                            onClick = {
                                error = false
                                when (key) {
                                    "CLR" -> input = ""
                                    "OK" -> {
                                        if (onVerifyPin(input)) onUnlocked() else {
                                            error = true
                                            input = ""
                                        }
                                    }
                                    else -> if (input.length < 6) input += key
                                }
                            },
                            shape = CircleShape,
                            color = ApexColors.ElevatedDark,
                            modifier = Modifier.size(68.dp).testTag("pin_key_$key")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(key, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            TextButton(onClick = onOpenEmergencyDialer) {
                Icon(Icons.Rounded.Emergency, null, tint = ApexColors.DeclineRed)
                Spacer(Modifier.width(6.dp))
                Text("Emergency Call", color = ApexColors.DeclineRed)
            }
        }
    }
}
