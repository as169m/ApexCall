package com.example.apexdialer.feature.dashboard

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apexdialer.core.calllog.CallLogEntry
import com.example.apexdialer.core.calllog.CallRecordType
import com.example.apexdialer.core.common.CountryDialCodes
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.contacts.DeviceContact
import com.example.apexdialer.core.database.entities.FavoriteContactEntity
import com.example.apexdialer.core.database.entities.SpeedDialEntryEntity
import com.example.apexdialer.core.datastore.AppPreferences
import com.example.apexdialer.core.datastore.DialPadStyle
import com.example.apexdialer.core.designsystem.*
import com.example.apexdialer.core.permissions.CapabilityStatus
import com.example.apexdialer.core.telecom.SimAccountInfo

@Composable
fun HomeDashboardScreen(
    prefs: AppPreferences,
    capabilityStatus: CapabilityStatus,
    simAccounts: List<SimAccountInfo>,
    favorites: List<FavoriteContactEntity>,
    contacts: List<DeviceContact>,
    recentCalls: List<CallLogEntry>,
    pendingRemindersCount: Int,
    onSearchQuery: (String) -> Unit,
    onPlaceCall: (String, String?) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onNavigate: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("All") } // All, Personal, Business

    val todayStart = remember { System.currentTimeMillis() - 86_400_000L }
    val todayCalls = remember(recentCalls) { recentCalls.filter { it.timestamp >= todayStart } }
    val missedToday = remember(todayCalls) { todayCalls.count { it.type == CallRecordType.MISSED } }
    val talkSecondsToday = remember(todayCalls) { todayCalls.sumOf { it.durationSeconds } }

    val matchingContacts = remember(searchQuery, contacts) {
        if (searchQuery.isBlank()) emptyList()
        else contacts.filter { PhoneUtils.matchesT9(it.displayName, it.primaryNumber, searchQuery) }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Search Bar + Profile Avatar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Apex Dialer", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (capabilityStatus.isDefaultDialer) "Default Phone Active" else "Tap to enable Default Phone",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (capabilityStatus.isDefaultDialer) ApexColors.AnswerGreen else ApexColors.WarningAmber
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = { onNavigate("sim_management") },
                        modifier = Modifier.testTag("home_sim_shortcut")
                    ) {
                        Icon(Icons.Rounded.SimCard, contentDescription = "SIM Settings")
                    }
                    Surface(
                        onClick = { onNavigate("diagnostics") },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Person, contentDescription = "Profile & Status", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    onSearchQuery(it)
                },
                placeholder = { Text("Search contacts, T9 digits, or companies…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input")
            )
        }

        if (matchingContacts.isNotEmpty()) {
            item {
                ApexSurfaceCard {
                    Text("Search Results", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    matchingContacts.forEach { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigate("contact_details/${contact.id}") }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContactMonogramAvatar(name = contact.displayName, sizeDp = 40)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(contact.primaryNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onPlaceCall(contact.primaryNumber, null) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call", tint = ApexColors.AnswerGreen)
                            }
                        }
                    }
                }
            }
        }

        // Default Dialer Banner when not yet active
        if (!capabilityStatus.isDefaultDialer) {
            item {
                ApexSurfaceCard(
                    accentGlow = ApexColors.Primary,
                    onClick = onRequestDefaultDialer,
                    modifier = Modifier.testTag("default_dialer_banner")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = ApexColors.Primary.copy(alpha = 0.2f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PhoneForwarded, contentDescription = null, tint = ApexColors.Primary)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Custom Call Screens", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Set Apex Dialer as Default Phone App to replace the system incoming & outgoing call UI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        // Today's Call Summary Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(ApexColors.Primary.copy(alpha = 0.26f), ApexColors.Secondary.copy(alpha = 0.22f))
                        )
                    )
                    .clickable { onNavigate("analytics") }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Call Pulse", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        StatusPillBadge(text = "${simAccounts.size} SIM Active", color = ApexColors.CyanAccent)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SummaryMetric("Calls", todayCalls.size.toString(), MaterialTheme.colorScheme.onSurface)
                        SummaryMetric("Missed", missedToday.toString(), if (missedToday > 0) ApexColors.DeclineRed else ApexColors.AnswerGreen)
                        SummaryMetric("Talk Time", PhoneUtils.formatDurationReadable(talkSecondsToday), ApexColors.Primary)
                        SummaryMetric("Reminders", pendingRemindersCount.toString(), ApexColors.WarningAmber)
                    }
                }
            }
        }

        // Studio & Smart Tools Quick Hub
        item {
            Text("Studios & Smart Modules", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val quickTools = listOf(
                Triple("Call Simulator", Icons.Rounded.Science, "simulator"),
                Triple("Call Themes", Icons.Rounded.Palette, "theme_gallery"),
                Triple("Wallpapers", Icons.Rounded.Wallpaper, "wallpaper_studio"),
                Triple("Gestures", Icons.Rounded.SwipeUp, "gesture_studio"),
                Triple("Business CRM", Icons.Rounded.BusinessCenter, "business_dashboard"),
                Triple("Analytics", Icons.Rounded.BarChart, "analytics"),
                Triple("Smart Rules", Icons.Rounded.AutoFixHigh, "smart_rules"),
                Triple("Spam & Block", Icons.Rounded.Shield, "blocking"),
                Triple("Reminders", Icons.Rounded.Alarm, "reminders"),
                Triple("Speed Dial", Icons.Rounded.Speed, "speed_dial")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickTools) { (label, icon, route) ->
                    Surface(
                        onClick = { onNavigate(route) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .width(108.dp)
                            .testTag("home_tool_$route")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Favorite Contacts Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Favorites & Quick Dial", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { onNavigate("favorites") }) { Text("See All") }
            }
            if (favorites.isEmpty() && contacts.isEmpty()) {
                ApexSurfaceCard {
                    Text(
                        "Pin favorite contacts or grant Contacts permission to see one-tap photo shortcuts here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(favorites.take(8)) { fav ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(74.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onPlaceCall(fav.normalizedNumber, fav.preferredSimId) }
                                .padding(6.dp)
                        ) {
                            ContactMonogramAvatar(name = fav.displayName, sizeDp = 52)
                            Spacer(Modifier.height(6.dp))
                            Text(fav.displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (favorites.isEmpty()) {
                        items(contacts.take(6)) { c ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPlaceCall(c.primaryNumber, null) }
                                    .padding(6.dp)
                            ) {
                                ContactMonogramAvatar(name = c.displayName, sizeDp = 52)
                                Spacer(Modifier.height(6.dp))
                                Text(c.displayName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Personal / Business Filter & Recent Calls preview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Activity", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Personal", "Business").forEach { mode ->
                        FilterChip(selected = filterMode == mode, onClick = { filterMode = mode }, label = { Text(mode) })
                    }
                }
            }
        }

        if (recentCalls.isEmpty()) {
            item {
                ApexSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("No recent calls yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Place a call from the Keypad or launch the Interactive Call Simulator to preview full-screen themes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(recentCalls.take(6)) { call ->
                ApexSurfaceCard(onClick = { onNavigate("call_details/${call.normalizedNumber}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ContactMonogramAvatar(name = call.cachedName ?: call.number, sizeDp = 42)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(call.cachedName ?: PhoneUtils.formatDisplayNumber(call.number), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    imageVector = when (call.type) {
                                        CallRecordType.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
                                        CallRecordType.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                                        CallRecordType.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
                                        else -> Icons.Rounded.Block
                                    },
                                    contentDescription = call.type.name,
                                    tint = if (call.type == CallRecordType.MISSED) ApexColors.DeclineRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "${PhoneUtils.formatTimestamp(call.timestamp)} • ${call.simLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onPlaceCall(call.number, call.simAccountId) }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call back", tint = ApexColors.AnswerGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily), color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalDialPadScreen(
    initialNumber: String = "",
    prefs: AppPreferences,
    simAccounts: List<SimAccountInfo>,
    contacts: List<DeviceContact>,
    recentCalls: List<CallLogEntry>,
    speedDials: List<SpeedDialEntryEntity>,
    onPlaceCall: (String, String?) -> Unit,
    onChangeStyle: (DialPadStyle) -> Unit,
    onAddToContacts: (String) -> Unit
) {
    var dialed by remember(initialNumber) { mutableStateOf(initialNumber) }
    var showCountrySheet by remember { mutableStateOf(false) }
    var showLayoutSheet by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 65) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGen?.release() } }
    }

    val t9Matches = remember(dialed, contacts) {
        if (dialed.isBlank()) emptyList()
        else contacts.filter { PhoneUtils.matchesT9(it.displayName, it.primaryNumber, dialed) }.take(4)
    }
    val recentMatches = remember(dialed, recentCalls) {
        if (dialed.isBlank()) recentCalls.take(2)
        else recentCalls.filter { it.normalizedNumber.contains(PhoneUtils.normalizeNumber(dialed)) }.distinctBy { it.normalizedNumber }.take(2)
    }

    val playFeedback: (String) -> Unit = { key ->
        if (prefs.hapticFeedbackEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (prefs.keypadSoundsEnabled) {
            val tone = when (key) {
                "0" -> ToneGenerator.TONE_DTMF_0
                "1" -> ToneGenerator.TONE_DTMF_1
                "2" -> ToneGenerator.TONE_DTMF_2
                "3" -> ToneGenerator.TONE_DTMF_3
                "4" -> ToneGenerator.TONE_DTMF_4
                "5" -> ToneGenerator.TONE_DTMF_5
                "6" -> ToneGenerator.TONE_DTMF_6
                "7" -> ToneGenerator.TONE_DTMF_7
                "8" -> ToneGenerator.TONE_DTMF_8
                "9" -> ToneGenerator.TONE_DTMF_9
                "*" -> ToneGenerator.TONE_DTMF_S
                "#" -> ToneGenerator.TONE_DTMF_P
                else -> -1
            }
            if (tone >= 0) runCatching { toneGen?.startTone(tone, 90) }
        }
    }

    val keyHeight = when (prefs.dialPadStyle) {
        DialPadStyle.COMPACT -> 54.dp
        DialPadStyle.ACCESSIBILITY -> 76.dp
        else -> 64.dp
    }
    val keyShape = when (prefs.dialPadStyle) {
        DialPadStyle.ROUNDED -> RoundedCornerShape(24.dp)
        DialPadStyle.MINIMAL -> RoundedCornerShape(10.dp)
        DialPadStyle.CLASSIC -> CircleShape
        else -> RoundedCornerShape(20.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Bottom
    ) {
        // Top utility strip: Country Code, Paste/Copy, Layout selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { showCountrySheet = true },
                label = { Text("Country +") },
                leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = {
                    val clip = clipboard.getText()?.text.orEmpty()
                    val clean = PhoneUtils.normalizeNumber(clip)
                    if (clean.isNotEmpty()) dialed += clean
                }) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste phone number")
                }
                if (dialed.isNotEmpty()) {
                    IconButton(onClick = { clipboard.setText(AnnotatedString(dialed)) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy phone number")
                    }
                    IconButton(onClick = { onAddToContacts(dialed) }) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = "Save to contacts")
                    }
                }
                IconButton(onClick = { showLayoutSheet = true }) {
                    Icon(Icons.Rounded.GridView, contentDescription = "Dial pad layout")
                }
            }
        }

        // T9 Contact & Recent Suggestions
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(t9Matches) { contact ->
                Surface(
                    onClick = { dialed = contact.primaryNumber },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ContactMonogramAvatar(name = contact.displayName, sizeDp = 36)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(contact.primaryNumber, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onPlaceCall(contact.primaryNumber, null) }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call ${contact.displayName}", tint = ApexColors.AnswerGreen)
                        }
                    }
                }
            }
            if (t9Matches.isEmpty()) {
                items(recentMatches) { r ->
                    Surface(
                        onClick = { dialed = r.number },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(r.cachedName ?: PhoneUtils.formatDisplayNumber(r.number), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(r.simLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Formatted Phone Number Display
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (dialed.isEmpty()) "Enter number" else PhoneUtils.formatDisplayNumber(dialed),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                color = if (dialed.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dialpad_number_display")
            )
            if (dialed.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = { dialed = dialed.dropLast(1) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                dialed = ""
                            }
                        )
                        .testTag("dialpad_backspace_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace, long-press to clear")
                }
            }
        }

        // Numeric Keypad Grid
        val rows = listOf(
            listOf("1" to "VM", "2" to "ABC", "3" to "DEF"),
            listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
            listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
            listOf("*" to "", "0" to "+", "#" to "")
        )

        val padContainerColor = when (prefs.dialPadStyle) {
            DialPadStyle.AMOLED -> Color.Black
            DialPadStyle.MINIMAL -> Color.Transparent
            DialPadStyle.GLASSMORPHISM -> MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
            else -> MaterialTheme.colorScheme.surface
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { (digit, letters) ->
                        Surface(
                            shape = keyShape,
                            color = padContainerColor,
                            border = if (prefs.dialPadStyle == DialPadStyle.MINIMAL) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(keyHeight)
                                .clip(keyShape)
                                .combinedClickable(
                                    onClick = {
                                        playFeedback(digit)
                                        dialed += digit
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        when (digit) {
                                            "0" -> dialed += "+"
                                            "1" -> if (prefs.voicemailNumber.isNotBlank()) onPlaceCall(prefs.voicemailNumber, null)
                                            else -> {
                                                val d = digit.toIntOrNull()
                                                val sd = speedDials.firstOrNull { it.digit == d }
                                                if (sd != null) onPlaceCall(sd.normalizedNumber, sd.preferredSimId)
                                            }
                                        }
                                    }
                                )
                                .testTag("dialpad_key_$digit")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = digit,
                                    fontSize = if (prefs.dialPadStyle == DialPadStyle.ACCESSIBILITY) 30.sp else 25.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = DisplayFontFamily
                                )
                                if (letters.isNotEmpty()) {
                                    Text(
                                        text = letters,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Call Action Buttons (Dual SIM 1 & SIM 2 when multiple PhoneAccounts available)
        if (simAccounts.size >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                simAccounts.take(2).forEachIndexed { idx, sim ->
                    Button(
                        onClick = { if (dialed.isNotBlank()) onPlaceCall(dialed, sim.accountId) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (idx == 0) ApexColors.AnswerGreen else ApexColors.Primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("dialpad_call_sim_${idx + 1}")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(sim.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else {
            Button(
                onClick = { if (dialed.isNotBlank()) onPlaceCall(dialed, simAccounts.firstOrNull()?.accountId) },
                colors = ButtonDefaults.buttonColors(containerColor = ApexColors.AnswerGreen, contentColor = Color.White),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("dialpad_call_btn")
            ) {
                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text("Call", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    if (showCountrySheet) {
        ModalBottomSheet(onDismissRequest = { showCountrySheet = false }) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text("Select Country Code", style = MaterialTheme.typography.titleLarge) }
                items(CountryDialCodes.all) { c ->
                    ListItem(
                        headlineContent = { Text(c.name) },
                        trailingContent = { Text(c.dialCode, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.clickable {
                            dialed = c.dialCode + dialed.removePrefix("+")
                            showCountrySheet = false
                        }
                    )
                }
            }
        }
    }

    if (showLayoutSheet) {
        ModalBottomSheet(onDismissRequest = { showLayoutSheet = false }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dial Pad Layout Style", style = MaterialTheme.typography.titleLarge)
                DialPadStyle.entries.forEach { style ->
                    ListItem(
                        headlineContent = { Text(style.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        trailingContent = { RadioButton(selected = prefs.dialPadStyle == style, onClick = { onChangeStyle(style); showLayoutSheet = false }) },
                        modifier = Modifier.clickable { onChangeStyle(style); showLayoutSheet = false }
                    )
                }
            }
        }
    }
}
