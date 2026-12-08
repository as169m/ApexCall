package com.example.apexdialer.feature.incall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.entities.QuickResponseEntity
import com.example.apexdialer.core.database.entities.WallpaperAssetEntity
import com.example.apexdialer.core.designsystem.*
import com.example.apexdialer.core.telecom.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CallScreenCallbacks(
    val onAnswer: () -> Unit,
    val onDecline: () -> Unit,
    val onDeclineWithMessage: (String) -> Unit,
    val onSilenceRinger: () -> Unit,
    val onEndCall: () -> Unit,
    val onToggleMute: () -> Unit,
    val onSelectAudioRoute: (AudioRouteType, String?) -> Unit,
    val onToggleHold: () -> Unit,
    val onDtmfDigit: (Char) -> Unit,
    val onAddCall: () -> Unit,
    val onMergeCalls: () -> Unit,
    val onSwapCalls: () -> Unit,
    val onScheduleReminder: (Int) -> Unit,
    val onBlockCaller: () -> Unit,
    val onReportSpam: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenCallContent(
    session: CallSession,
    secondaryCall: CallSession?,
    isMuted: Boolean,
    activeAudioRoute: AudioRouteType,
    availableRoutes: List<AudioRouteOption>,
    quickResponses: List<QuickResponseEntity>,
    isDeviceLocked: Boolean,
    reducedMotion: Boolean = false,
    wallpaperOverride: WallpaperAssetEntity? = null,
    callbacks: CallScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val theme = session.resolvedTheme
    val textPrimary = parseHexColor(theme.textPrimaryHex, Color.White)
    val textSecondary = parseHexColor(theme.textSecondaryHex, Color(0xFFCBD5E1))
    val primaryAccent = parseHexColor(theme.primaryColorHex, ApexColors.Primary)

    var showDtmfSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showQuickResponseSheet by remember { mutableStateOf(false) }
    var showReminderSheet by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    var dtmfBuffer by remember { mutableStateOf("") }

    var elapsedSeconds by remember(session.callId, session.connectedAtMillis, session.state) {
        mutableLongStateOf(
            session.connectedAtMillis?.let { ((System.currentTimeMillis() - it) / 1000L).coerceAtLeast(0L) } ?: 0L
        )
    }

    LaunchedEffect(session.state, session.connectedAtMillis) {
        while (session.state == ApexCallState.ACTIVE || session.state == ApexCallState.HOLDING) {
            val base = session.connectedAtMillis ?: System.currentTimeMillis()
            elapsedSeconds = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        CallBackdropRenderer(
            theme = theme,
            wallpaperOverride = wallpaperOverride,
            callerPhotoUri = session.photoUri,
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Simulation banner when in Preview mode
            if (session.isSimulated) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ApexColors.WarningAmber.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, ApexColors.WarningAmber.copy(alpha = 0.7f)),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Text(
                        text = "PREVIEW MODE • SIMULATED CALL",
                        style = MaterialTheme.typography.labelSmall,
                        color = ApexColors.WarningAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // Secondary / Call Waiting Strip
            if (secondaryCall != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = secondaryCall.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (secondaryCall.state == ApexCallState.HOLDING) "On hold" else secondaryCall.state.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        TextButton(onClick = callbacks.onSwapCalls) {
                            Text("Swap", color = Color.White)
                        }
                        if (session.capabilities.canMergeConference) {
                            TextButton(onClick = callbacks.onMergeCalls) {
                                Text("Merge", color = ApexColors.AnswerGreen)
                            }
                        }
                    }
                }
            }

            // Status / SIM / Clock top row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (theme.showSimBadge) {
                    StatusPillBadge(text = session.simLabel, color = primaryAccent)
                }
                if (theme.showCategoryBadge && session.category.isNotBlank()) {
                    StatusPillBadge(
                        text = session.category,
                        color = if (session.isSpamSuspected) ApexColors.DeclineRed else ApexColors.Secondary
                    )
                }
                if (session.conferenceParticipantCount >= 2) {
                    StatusPillBadge(
                        text = "Conference (${session.conferenceParticipantCount})",
                        color = ApexColors.CyanAccent
                    )
                }
                if (theme.showClock) {
                    val nowClock = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
                    StatusPillBadge(text = nowClock, color = textPrimary)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Spam / Caller ID warning pill
            if (session.isSpamSuspected) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ApexColors.DeclineRed.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, ApexColors.DeclineRed),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = ApexColors.DeclineRed, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(session.callerBadge, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            } else {
                Text(
                    text = when (session.state) {
                        ApexCallState.RINGING -> "Incoming call • ${session.callerBadge}"
                        ApexCallState.DIALING -> "Dialing…"
                        ApexCallState.CONNECTING -> "Connecting…"
                        ApexCallState.ACTIVE -> PhoneUtils.formatDuration(elapsedSeconds)
                        ApexCallState.HOLDING -> "On Hold • ${PhoneUtils.formatDuration(elapsedSeconds)}"
                        ApexCallState.DISCONNECTING -> "Ending call…"
                        ApexCallState.DISCONNECTED -> "Call ended"
                        else -> session.state.name
                    },
                    style = if (session.state == ApexCallState.ACTIVE) {
                        MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily)
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    color = textSecondary
                )
            }

            Spacer(Modifier.height(14.dp))

            // Caller Photo Avatar (unless FULL_BLEED or HIDDEN)
            if (theme.avatarShape != "FULL_BLEED" && theme.avatarShape != "HIDDEN") {
                val shape = if (theme.avatarShape == "SQUIRCLE") RoundedCornerShape(28.dp) else CircleShape
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(shape)
                        .background(primaryAccent.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!session.photoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = session.photoUri,
                            contentDescription = "Caller photograph",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ContactMonogramAvatar(
                            name = session.displayName,
                            accentColor = primaryAccent,
                            sizeDp = 104
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // Caller Name & Number
            Text(
                text = session.displayName.ifBlank { session.formattedNumber },
                fontSize = theme.callerNameSizeSp.coerceIn(22f, 44f).sp,
                fontWeight = if (theme.callerNameWeight >= 700) FontWeight.Bold else FontWeight.SemiBold,
                fontFamily = DisplayFontFamily,
                color = textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("call_caller_name")
            )

            if (session.companyName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = session.companyName,
                    style = MaterialTheme.typography.titleSmall,
                    color = primaryAccent,
                    textAlign = TextAlign.Center
                )
            }

            if (theme.showPhoneNumber) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = session.formattedNumber,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily),
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            // Contact Note Banner (strictly hidden on lock screen when configured)
            val canShowNote = !session.contactNote.isNullOrBlank() && !(isDeviceLocked && session.hideNoteOnLockScreen)
            AnimatedVisibility(visible = canShowNote) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth(0.92f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.StickyNote2, contentDescription = null, tint = ApexColors.GoldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = session.contactNote.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Controls by Live Telecom Call State
            if (session.state == ApexCallState.RINGING) {
                // Incoming Quick Actions Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IncomingQuickActionChip(
                        icon = Icons.Rounded.NotificationsOff,
                        label = "Silence",
                        onClick = callbacks.onSilenceRinger
                    )
                    IncomingQuickActionChip(
                        icon = Icons.AutoMirrored.Rounded.Message,
                        label = "Message",
                        onClick = { showQuickResponseSheet = true }
                    )
                    IncomingQuickActionChip(
                        icon = Icons.Rounded.Alarm,
                        label = "Remind",
                        onClick = { showReminderSheet = true }
                    )
                    IncomingQuickActionChip(
                        icon = Icons.Rounded.Block,
                        label = "Block",
                        onClick = { showBlockConfirm = true }
                    )
                }

                IncomingCallGestureControl(
                    config = session.gestureConfig.copy(style = theme.gestureStyle),
                    isCallRinging = session.state == ApexCallState.RINGING,
                    reducedMotion = reducedMotion,
                    onAnswer = callbacks.onAnswer,
                    onDecline = callbacks.onDecline
                )
            } else {
                // Outgoing & Ongoing Call Controls
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Black.copy(alpha = if (theme.glassmorphismEnabled) 0.42f else 0.65f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            InCallActionButton(
                                icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (isMuted) "Unmute" else "Mute",
                                active = isMuted,
                                enabled = session.capabilities.canMute,
                                onClick = callbacks.onToggleMute,
                                tag = "incall_mute_btn"
                            )
                            InCallActionButton(
                                icon = Icons.Rounded.Dialpad,
                                label = "Keypad",
                                active = showDtmfSheet,
                                enabled = session.state == ApexCallState.ACTIVE,
                                onClick = { showDtmfSheet = true },
                                tag = "incall_keypad_btn"
                            )
                            InCallActionButton(
                                icon = when (activeAudioRoute) {
                                    AudioRouteType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    AudioRouteType.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
                                    AudioRouteType.WIRED_HEADSET -> Icons.Rounded.Headset
                                    else -> Icons.Rounded.PhoneInTalk
                                },
                                label = when (activeAudioRoute) {
                                    AudioRouteType.BLUETOOTH -> "Bluetooth"
                                    AudioRouteType.SPEAKER -> "Speaker"
                                    AudioRouteType.WIRED_HEADSET -> "Headset"
                                    else -> "Audio"
                                },
                                active = activeAudioRoute != AudioRouteType.EARPIECE,
                                enabled = true,
                                onClick = { showAudioSheet = true },
                                tag = "incall_audio_btn"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            InCallActionButton(
                                icon = if (session.state == ApexCallState.HOLDING) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                label = if (session.state == ApexCallState.HOLDING) "Resume" else "Hold",
                                active = session.state == ApexCallState.HOLDING,
                                enabled = session.capabilities.canHold && (session.state == ApexCallState.ACTIVE || session.state == ApexCallState.HOLDING),
                                onClick = callbacks.onToggleHold,
                                tag = "incall_hold_btn"
                            )
                            InCallActionButton(
                                icon = Icons.Rounded.AddIcCall,
                                label = "Add Call",
                                active = false,
                                enabled = session.capabilities.canAddCall,
                                onClick = callbacks.onAddCall,
                                tag = "incall_add_btn"
                            )
                            InCallActionButton(
                                icon = if (secondaryCall != null && session.capabilities.canMergeConference) Icons.Rounded.CallMerge else Icons.Rounded.SwapCalls,
                                label = if (secondaryCall != null && session.capabilities.canMergeConference) "Merge" else "Swap",
                                active = false,
                                enabled = secondaryCall != null && (session.capabilities.canMergeConference || session.capabilities.canSwapConference),
                                onClick = {
                                    if (session.capabilities.canMergeConference) callbacks.onMergeCalls() else callbacks.onSwapCalls()
                                },
                                tag = "incall_merge_btn"
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                FilledIconButton(
                    onClick = callbacks.onEndCall,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = parseHexColor(theme.declineColorHex, ApexColors.DeclineRed),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("incall_end_button")
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "End Call", modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Audio Route Selector Sheet
    if (showAudioSheet) {
        ModalBottomSheet(onDismissRequest = { showAudioSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Audio Output Route", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                availableRoutes.forEach { route ->
                    ListItem(
                        headlineContent = { Text(route.label) },
                        leadingContent = {
                            Icon(
                                when (route.type) {
                                    AudioRouteType.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
                                    AudioRouteType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    AudioRouteType.WIRED_HEADSET -> Icons.Rounded.Headset
                                    else -> Icons.Rounded.PhoneInTalk
                                },
                                contentDescription = null
                            )
                        },
                        trailingContent = {
                            if (route.isActive) Icon(Icons.Rounded.Check, contentDescription = "Active", tint = ApexColors.AnswerGreen)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                callbacks.onSelectAudioRoute(route.type, route.id)
                                showAudioSheet = false
                            }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // In-Call DTMF Keypad Sheet
    if (showDtmfSheet) {
        ModalBottomSheet(onDismissRequest = { showDtmfSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = dtmfBuffer.ifEmpty { "DTMF Keypad" },
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily)
                )
                Spacer(Modifier.height(14.dp))
                val rows = listOf(
                    listOf('1', '2', '3'),
                    listOf('4', '5', '6'),
                    listOf('7', '8', '9'),
                    listOf('*', '0', '#')
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { d ->
                            FilledTonalButton(
                                onClick = {
                                    dtmfBuffer += d
                                    callbacks.onDtmfDigit(d)
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(64.dp)
                            ) {
                                Text(d.toString(), fontSize = 22.sp, fontFamily = MonoFontFamily)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Quick Decline Responses Sheet
    if (showQuickResponseSheet) {
        ModalBottomSheet(onDismissRequest = { showQuickResponseSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("Decline with Quick Response", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickResponses) { qr ->
                        Surface(
                            onClick = {
                                showQuickResponseSheet = false
                                callbacks.onDeclineWithMessage(qr.message)
                            },
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(qr.message, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    // Callback Reminder Quick Sheet
    if (showReminderSheet) {
        ModalBottomSheet(onDismissRequest = { showReminderSheet = false }) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Set Callback Reminder", style = MaterialTheme.typography.titleLarge)
                listOf("In 15 minutes" to 15, "In 30 minutes" to 30, "In 1 hour" to 60, "Tomorrow (24h)" to 1440).forEach { (label, mins) ->
                    FilledTonalButton(
                        onClick = {
                            showReminderSheet = false
                            callbacks.onScheduleReminder(mins)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text(label)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Block / Local Spam Confirmation Dialog
    if (showBlockConfirm) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            title = { Text("Block or Report Caller") },
            text = { Text("Block ${session.formattedNumber} locally on this device or flag as local spam? This stays offline and never uploads contacts.") },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        callbacks.onBlockCaller()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.DeclineRed)
                ) { Text("Block & Decline") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBlockConfirm = false
                    callbacks.onReportSpam()
                }) { Text("Report Local Spam") }
            }
        )
    }
}

@Composable
private fun IncomingQuickActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.defaultMinSize(minWidth = 68.dp, minHeight = 52.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f))
        }
    }
}

@Composable
private fun InCallActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = when {
                !enabled -> Color.White.copy(alpha = 0.07f)
                active -> Color.White
                else -> Color.White.copy(alpha = 0.18f)
            },
            modifier = Modifier
                .size(58.dp)
                .testTag(tag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        !enabled -> Color.White.copy(alpha = 0.35f)
                        active -> ApexColors.BackgroundDark
                        else -> Color.White
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = if (enabled) 0.9f else 0.4f)
        )
    }
}

@Composable
fun PostCallSummarySheetContent(
    session: CallSession,
    onSaveOutcome: (outcome: String, note: String, reminderMins: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val outcomes = listOf(
        "New inquiry", "Follow-up required", "Quotation requested", "Quotation submitted",
        "Payment discussion", "Project discussion", "Meeting scheduled", "Support request",
        "Completed", "Not interested"
    )
    var selectedOutcome by remember { mutableStateOf("Follow-up required") }
    var noteText by remember { mutableStateOf("") }
    var selectedReminder by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ApexColors.BackgroundDark)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ContactMonogramAvatar(name = session.displayName, sizeDp = 52)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Post-Call Summary", style = MaterialTheme.typography.labelMedium, color = ApexColors.Primary)
                Text(session.displayName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(session.formattedNumber, style = MaterialTheme.typography.bodySmall, color = ApexColors.TextSecondaryDark)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close summary", tint = Color.White)
            }
        }

        Text("Call Outcome", style = MaterialTheme.typography.titleSmall, color = Color.White)
        FlowRowChips(
            items = outcomes,
            selected = selectedOutcome,
            onSelect = { selectedOutcome = it }
        )

        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Encrypted Call Note") },
            placeholder = { Text("Add private call summary or next action…") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )

        Text("Quick Callback Reminder", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("None" to null, "15m" to 15, "1h" to 60, "Tomorrow" to 1440).forEach { (label, mins) ->
                FilterChip(
                    selected = selectedReminder == mins,
                    onClick = { selectedReminder = mins },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = { onSaveOutcome(selectedOutcome, noteText, selectedReminder) },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("post_call_save_btn"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Save Summary & Close")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowChips(
    items: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { item ->
            FilterChip(
                selected = selected == item,
                onClick = { onSelect(item) },
                label = { Text(item) }
            )
        }
    }
}
