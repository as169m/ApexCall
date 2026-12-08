package com.example.apexdialer.feature.simulator

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.database.entities.CallThemeEntity
import com.example.apexdialer.core.database.entities.GestureConfigurationEntity
import com.example.apexdialer.core.database.entities.QuickResponseEntity
import com.example.apexdialer.core.database.entities.WallpaperAssetEntity
import com.example.apexdialer.core.designsystem.ApexColors
import com.example.apexdialer.core.designsystem.ApexSurfaceCard
import com.example.apexdialer.core.telecom.*
import com.example.apexdialer.feature.incall.CallScreenCallbacks
import com.example.apexdialer.feature.incall.FullScreenCallContent
import com.example.apexdialer.feature.incall.GestureStyleType

enum class SimScenario(
    val title: String,
    val callerName: String,
    val number: String,
    val company: String,
    val category: String,
    val badge: String,
    val state: ApexCallState,
    val sim: String = "SIM 1",
    val isSpam: Boolean = false,
    val hasSecondary: Boolean = false,
    val conferenceCount: Int = 0,
    val note: String? = null
) {
    INCOMING("Incoming Call", "Elena Vance", "+1 (415) 890-3341", "Northstar Architecture", "VIP", "Saved Contact", ApexCallState.RINGING, note = "Discuss Q4 blueprint approval"),
    OUTGOING("Outgoing Call", "Marcus Chen", "+1 (650) 412-9082", "Apex Ventures", "Business", "Saved Contact", ApexCallState.DIALING),
    ACTIVE("Active Call", "Dr. Priya Nair", "+1 (212) 555-0194", "Metro Health", "Personal", "Saved Contact", ApexCallState.ACTIVE),
    UNKNOWN("Unknown Caller", "+1 (833) 402-7719", "+1 (833) 402-7719", "", "Unknown", "Unknown Caller", ApexCallState.RINGING),
    SPAM("Local Spam Alert", "Suspected Telemarketer", "+1 (800) 555-0199", "", "Spam", "Suspected Spam (Local)", ApexCallState.RINGING, isSpam = true),
    BUSINESS("Business Client", "David Morales", "+1 (310) 788-4410", "Horizon Logistics", "Client", "Business • Client", ApexCallState.RINGING, sim = "SIM 2", note = "Quotation #408 pending review"),
    FAMILY("Family Contact", "Mom", "+1 (408) 231-8890", "", "Family", "Family Priority", ApexCallState.RINGING),
    CALL_WAITING("Call Waiting", "Elena Vance", "+1 (415) 890-3341", "Northstar Architecture", "VIP", "Saved Contact", ApexCallState.ACTIVE, hasSecondary = true),
    CONFERENCE("Conference Call", "Product Launch Bridge", "+1 (415) 200-8800", "3 Participants", "Office", "Conference", ApexCallState.ACTIVE, conferenceCount = 3)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InteractiveCallSimulatorScreen(
    themes: List<CallThemeEntity>,
    wallpapers: List<WallpaperAssetEntity>,
    gestureConfig: GestureConfigurationEntity,
    quickResponses: List<QuickResponseEntity>,
    onBack: () -> Unit
) {
    var selectedScenario by remember { mutableStateOf(SimScenario.INCOMING) }
    var selectedTheme by remember(themes) { mutableStateOf(themes.firstOrNull()) }
    var selectedStyle by remember(gestureConfig) { mutableStateOf(GestureStyleType.fromKey(gestureConfig.style)) }
    var selectedWallpaper by remember { mutableStateOf<WallpaperAssetEntity?>(null) }
    var simulateLocked by remember { mutableStateOf(false) }
    var launchedPreview by remember { mutableStateOf(false) }

    // Isolated simulated call state (never touches TelecomManager or CallStateManager)
    var simCallState by remember { mutableStateOf(ApexCallState.RINGING) }
    var simMuted by remember { mutableStateOf(false) }
    var simRoute by remember { mutableStateOf(AudioRouteType.EARPIECE) }
    var simConnectedAt by remember { mutableStateOf<Long?>(null) }
    var simToast by remember { mutableStateOf<String?>(null) }

    if (launchedPreview && selectedTheme != null) {
        val activeTheme = selectedTheme!!.copy(gestureStyle = selectedStyle.key)
        val session = CallSession(
            callId = "sim_preview",
            phoneNumber = selectedScenario.number,
            formattedNumber = selectedScenario.number,
            displayName = selectedScenario.callerName,
            category = selectedScenario.category,
            companyName = selectedScenario.company,
            simLabel = selectedScenario.sim,
            callerBadge = selectedScenario.badge,
            isSpamSuspected = selectedScenario.isSpam,
            contactNote = selectedScenario.note,
            hideNoteOnLockScreen = true,
            state = simCallState,
            connectedAtMillis = simConnectedAt,
            capabilities = CallCapabilities(
                canHold = true,
                canMute = true,
                canMergeConference = selectedScenario.hasSecondary,
                canSwapConference = selectedScenario.hasSecondary,
                canAddCall = true,
                isConference = selectedScenario.conferenceCount >= 2
            ),
            conferenceParticipantCount = selectedScenario.conferenceCount,
            resolvedTheme = activeTheme,
            gestureConfig = gestureConfig.copy(style = selectedStyle.key),
            isSimulated = true
        )
        val secondary = if (selectedScenario.hasSecondary) {
            CallSession(
                callId = "sim_secondary",
                phoneNumber = "+1 (650) 412-9082",
                formattedNumber = "+1 (650) 412-9082",
                displayName = "Marcus Chen",
                state = ApexCallState.HOLDING,
                isSimulated = true
            )
        } else null

        Box(modifier = Modifier.fillMaxSize()) {
            FullScreenCallContent(
                session = session,
                secondaryCall = secondary,
                isMuted = simMuted,
                activeAudioRoute = simRoute,
                availableRoutes = listOf(
                    AudioRouteOption("ear", "Earpiece", AudioRouteType.EARPIECE, simRoute == AudioRouteType.EARPIECE),
                    AudioRouteOption("spk", "Speaker", AudioRouteType.SPEAKER, simRoute == AudioRouteType.SPEAKER),
                    AudioRouteOption("bt", "Bluetooth Headset", AudioRouteType.BLUETOOTH, simRoute == AudioRouteType.BLUETOOTH)
                ),
                quickResponses = quickResponses,
                isDeviceLocked = simulateLocked,
                wallpaperOverride = selectedWallpaper,
                callbacks = CallScreenCallbacks(
                    onAnswer = {
                        simCallState = ApexCallState.ACTIVE
                        simConnectedAt = System.currentTimeMillis()
                        simToast = "Preview answered!"
                    },
                    onDecline = {
                        simToast = "Preview declined"
                        launchedPreview = false
                    },
                    onDeclineWithMessage = { msg ->
                        simToast = "Quick response preview: $msg"
                        launchedPreview = false
                    },
                    onSilenceRinger = { simToast = "Ringer silenced (preview)" },
                    onEndCall = {
                        simToast = "Preview call ended"
                        launchedPreview = false
                    },
                    onToggleMute = { simMuted = !simMuted },
                    onSelectAudioRoute = { r, _ -> simRoute = r },
                    onToggleHold = {
                        simCallState = if (simCallState == ApexCallState.HOLDING) ApexCallState.ACTIVE else ApexCallState.HOLDING
                    },
                    onDtmfDigit = { d -> simToast = "DTMF '$d' simulated" },
                    onAddCall = { simToast = "Add call preview triggered" },
                    onMergeCalls = { simToast = "Conference merge simulated" },
                    onSwapCalls = { simToast = "Calls swapped (preview)" },
                    onScheduleReminder = { m -> simToast = "Reminder preview set for +${m}m" },
                    onBlockCaller = {
                        simToast = "Blocked preview caller"
                        launchedPreview = false
                    },
                    onReportSpam = { simToast = "Flagged local spam (preview)" }
                )
            )
            // Floating exit button so users can always exit preview immediately
            FilledTonalIconButton(
                onClick = { launchedPreview = false },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp)
                    .testTag("simulator_exit_btn")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Exit call preview")
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Interactive Call Simulator") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                ApexSurfaceCard(accentGlow = ApexColors.WarningAmber) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Science, contentDescription = null, tint = ApexColors.WarningAmber)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Safe Isolated Preview Sandbox", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Test drag gestures, all 15 call themes, wallpapers, and lock-screen privacy without ever placing a cellular call.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (simToast != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ApexColors.AnswerGreen.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Last preview event: $simToast",
                            modifier = Modifier.padding(12.dp),
                            color = ApexColors.AnswerGreen,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            item {
                Text("1. Choose Call Scenario", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SimScenario.entries) { scenario ->
                        FilterChip(
                            selected = selectedScenario == scenario,
                            onClick = { selectedScenario = scenario },
                            label = { Text(scenario.title) }
                        )
                    }
                }
            }

            item {
                Text("2. Choose Call Theme (${themes.size} available)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(themes) { theme ->
                        FilterChip(
                            selected = selectedTheme?.id == theme.id,
                            onClick = { selectedTheme = theme },
                            label = { Text(theme.name) }
                        )
                    }
                }
            }

            item {
                Text("3. Choose Incoming Gesture Style", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GestureStyleType.entries) { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style.displayName) }
                        )
                    }
                }
            }

            item {
                Text("4. Optional Wallpaper Override", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedWallpaper == null,
                            onClick = { selectedWallpaper = null },
                            label = { Text("Theme Default") }
                        )
                    }
                    items(wallpapers) { wp ->
                        FilterChip(
                            selected = selectedWallpaper?.id == wp.id,
                            onClick = { selectedWallpaper = wp },
                            label = { Text(wp.title) }
                        )
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Simulate Locked Screen", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Verifies private contact notes stay hidden while locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = simulateLocked, onCheckedChange = { simulateLocked = it })
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        simCallState = selectedScenario.state
                        simMuted = false
                        simRoute = AudioRouteType.EARPIECE
                        simConnectedAt = if (selectedScenario.state == ApexCallState.ACTIVE) System.currentTimeMillis() - 42_000L else null
                        launchedPreview = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("launch_call_simulator_btn")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Launch Full-Screen Interactive Preview")
                }
            }
        }
    }
}
