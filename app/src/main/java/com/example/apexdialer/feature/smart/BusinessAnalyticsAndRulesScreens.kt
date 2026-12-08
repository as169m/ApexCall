package com.example.apexdialer.feature.smart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.calllog.CallAnalyticsSummary
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.entities.*
import com.example.apexdialer.core.datastore.AppPreferences
import com.example.apexdialer.core.designsystem.*
import com.example.apexdialer.feature.studios.SwitchRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessDashboardScreen(
    businessContacts: List<BusinessContactEntity>,
    outcomes: List<CallOutcomeEntity>,
    pendingReminders: List<CallbackReminderEntity>,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onAddBusinessContact: (name: String, number: String, company: String, role: String, project: String) -> Unit,
    onLogOutcome: (number: String, name: String, outcome: String, project: String) -> Unit,
    onDeleteBusinessContact: (Long) -> Unit
) {
    var roleFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = businessContacts.filter { roleFilter == "All" || it.roleType.equals(roleFilter, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Business Call CRM") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Rounded.AddBusiness, null) },
                text = { Text("Add Client / Vendor") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        BusinessKpi("Contacts", businessContacts.size.toString(), ApexColors.Primary)
                        BusinessKpi("Follow-Ups", businessContacts.count { it.followUpPending }.toString(), ApexColors.WarningAmber)
                        BusinessKpi("Outcomes", outcomes.size.toString(), ApexColors.AnswerGreen)
                        BusinessKpi("Reminders", pendingReminders.size.toString(), ApexColors.Secondary)
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All", "Client", "Vendor", "Partner", "Lead")) { r ->
                        FilterChip(selected = roleFilter == r, onClick = { roleFilter = r }, label = { Text(r) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    ApexSurfaceCard {
                        Text("No business contacts classified yet", style = MaterialTheme.typography.titleMedium)
                        Text("Add clients, vendors, or leads to track project context, outcomes, and follow-ups privately offline.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(filtered, key = { it.id }) { bc ->
                    ApexSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContactMonogramAvatar(name = bc.displayName, accentColor = ApexColors.Secondary, sizeDp = 44)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(bc.displayName, style = MaterialTheme.typography.titleSmall)
                                    StatusPillBadge(bc.roleType, ApexColors.Primary)
                                }
                                Text(
                                    listOf(bc.companyName, bc.projectName).filter { it.isNotBlank() }.joinToString(" • ").ifEmpty { bc.normalizedNumber },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text("Last outcome: ${bc.lastOutcome}", style = MaterialTheme.typography.labelSmall, color = ApexColors.AnswerGreen)
                            }
                            IconButton(onClick = { onCall(bc.normalizedNumber) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call ${bc.displayName}", tint = ApexColors.AnswerGreen)
                            }
                            IconButton(onClick = { onDeleteBusinessContact(bc.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }

            if (outcomes.isNotEmpty()) {
                item { Text("Recent Call Outcomes", style = MaterialTheme.typography.titleMedium) }
                items(outcomes.take(15)) { o ->
                    ApexSurfaceCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(o.contactName, style = MaterialTheme.typography.titleSmall)
                                if (o.notes.isNotBlank()) Text(o.notes, style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPillBadge(o.outcomeLabel, ApexColors.Secondary)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var number by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("Client") }
        var project by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Business Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Phone *") }, singleLine = true)
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, singleLine = true)
                    OutlinedTextField(value = project, onValueChange = { project = it }, label = { Text("Project / Account") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Client", "Vendor", "Partner", "Lead")) { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && number.isNotBlank()) {
                        onAddBusinessContact(name, number, company, role, project)
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BusinessKpi(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily), color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallbackRemindersScreen(
    reminders: List<CallbackReminderEntity>,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onCreateReminder: (name: String, number: String, note: String, minutesFromNow: Int, recurrence: String) -> Unit,
    onToggleCompleted: (Long, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Callback Reminders") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Rounded.AddAlarm, null) },
                text = { Text("New Reminder") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (reminders.isEmpty()) {
                item {
                    ApexSurfaceCard {
                        Text("No scheduled callbacks", style = MaterialTheme.typography.titleMedium)
                        Text("Schedule quick 15m, 30m, 1h, or recurring follow-ups from incoming calls, call history, or right here.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(reminders, key = { it.id }) { rem ->
                    ApexSurfaceCard(accentGlow = if (rem.isCompleted) null else ApexColors.WarningAmber) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = rem.isCompleted, onCheckedChange = { onToggleCompleted(rem.id, it) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.contactName.ifBlank { rem.normalizedNumber }, style = MaterialTheme.typography.titleSmall)
                                if (rem.note.isNotBlank()) Text(rem.note, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${PhoneUtils.formatTimestamp(rem.scheduledAt)} • ${rem.recurrenceRule}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onCall(rem.normalizedNumber) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call now", tint = ApexColors.AnswerGreen)
                            }
                            IconButton(onClick = { onDeleteReminder(rem.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var number by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var mins by remember { mutableIntStateOf(30) }
        var recurrence by remember { mutableStateOf("NONE") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Schedule Callback Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact Name") }, singleLine = true)
                    OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text("Phone Number *") }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Reminder Note") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("15m" to 15, "30m" to 30, "1h" to 60, "Tomorrow" to 1440)) { (l, m) ->
                            FilterChip(selected = mins == m, onClick = { mins = m }, label = { Text(l) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("NONE", "DAILY", "WEEKLY")) { rec ->
                            FilterChip(selected = recurrence == rec, onClick = { recurrence = rec }, label = { Text(rec) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (number.isNotBlank()) {
                        onCreateReminder(name.ifBlank { number }, number, note, mins, recurrence)
                        showAdd = false
                    }
                }) { Text("Schedule") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallAnalyticsDashboardScreen(
    analytics: CallAnalyticsSummary,
    daysWindow: Int,
    pendingRemindersCount: Int,
    onChangeDaysWindow: (Int) -> Unit,
    onExportCsv: () -> Unit,
    onRequestPermission: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Analytics") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onExportCsv) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = "Export Analytics CSV")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (!analytics.isPermissionAvailable) {
                item {
                    ApexSurfaceCard(accentGlow = ApexColors.WarningAmber) {
                        Text("Incomplete Analytics — Call Log Permission Missing", style = MaterialTheme.typography.titleSmall, color = ApexColors.WarningAmber)
                        Text("Grant READ_CALL_LOG so Apex Dialer can analyze your local device history. No records ever leave your phone.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRequestPermission) { Text("Grant Call Log Permission") }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7 to "7 Days", 30 to "30 Days", 90 to "90 Days").forEach { (d, l) ->
                        FilterChip(selected = daysWindow == d, onClick = { onChangeDaysWindow(d) }, label = { Text(l) })
                    }
                }
            }

            // KPI Grid
            item {
                ApexSurfaceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        BusinessKpi("Total", "${analytics.totalCalls}", ApexColors.Primary)
                        BusinessKpi("Incoming", "${analytics.incomingCalls}", ApexColors.AnswerGreen)
                        BusinessKpi("Outgoing", "${analytics.outgoingCalls}", ApexColors.CyanAccent)
                        BusinessKpi("Missed", "${analytics.missedCalls}", ApexColors.DeclineRed)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        BusinessKpi("Talk Time", PhoneUtils.formatDurationReadable(analytics.totalTalkSeconds), MaterialTheme.colorScheme.onSurface)
                        BusinessKpi("Avg Call", PhoneUtils.formatDurationReadable(analytics.averageDurationSeconds), ApexColors.Secondary)
                        BusinessKpi("Longest", PhoneUtils.formatDurationReadable(analytics.longestCallSeconds), ApexColors.GoldAccent)
                        BusinessKpi("Pending", "$pendingRemindersCount", ApexColors.WarningAmber)
                    }
                }
            }

            // Daily Call Volume Bar Chart (Native Compose Canvas)
            item {
                ApexSurfaceCard {
                    Text("7-Day Call Volume Trend", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    val maxVal = (analytics.dailyVolume7d.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        val barCount = analytics.dailyVolume7d.size.coerceAtLeast(1)
                        val slotW = size.width / barCount
                        val barW = slotW * 0.55f
                        analytics.dailyVolume7d.forEachIndexed { idx, (_, count) ->
                            val h = (count.toFloat() / maxVal) * (size.height - 16f)
                            val x = idx * slotW + (slotW - barW) / 2f
                            drawRoundRect(
                                color = ApexColors.Primary,
                                topLeft = Offset(x, size.height - h.coerceAtLeast(6f)),
                                size = Size(barW, h.coerceAtLeast(6f)),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        analytics.dailyVolume7d.forEach { (day, count) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(day, style = MaterialTheme.typography.labelSmall)
                                Text("$count", style = MaterialTheme.typography.labelSmall, color = ApexColors.Primary)
                            }
                        }
                    }
                }
            }

            // Hourly Activity Heatmap (24 Hours)
            item {
                ApexSurfaceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("24-Hour Activity Heatmap", style = MaterialTheme.typography.titleMedium)
                        StatusPillBadge("Peak: ${analytics.peakHour}:00", ApexColors.Secondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    val peak = (analytics.hourlyCounts.maxOrNull() ?: 1).coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        analytics.hourlyCounts.forEachIndexed { hour, count ->
                            val intensity = (count.toFloat() / peak).coerceIn(0.12f, 1f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ApexColors.Primary.copy(alpha = if (count == 0) 0.1f else intensity))
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("00:00", style = MaterialTheme.typography.labelSmall)
                        Text("06:00", style = MaterialTheme.typography.labelSmall)
                        Text("12:00", style = MaterialTheme.typography.labelSmall)
                        Text("18:00", style = MaterialTheme.typography.labelSmall)
                        Text("23:00", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // SIM Usage & Top Contacts
            item {
                ApexSurfaceCard {
                    Text("SIM Usage & Top Talk Duration", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (analytics.simCounts.isEmpty()) {
                        Text("No SIM usage data in this period.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            analytics.simCounts.forEach { (sim, cnt) ->
                                StatusPillBadge("$sim: $cnt calls", ApexColors.CyanAccent)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    analytics.topContactsByDuration.forEach { (name, secs) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                            Text(PhoneUtils.formatDurationReadable(secs), style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = ApexColors.AnswerGreen)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockingAndSpamScreen(
    prefs: AppPreferences,
    isScreeningRoleHeld: Boolean,
    blockedNumbers: List<BlockedNumberEntity>,
    spamRecords: List<SpamRecordEntity>,
    onBack: () -> Unit,
    onRequestScreeningRole: () -> Unit,
    onToggleBlockUnknown: (Boolean) -> Unit,
    onToggleBlockPrivate: (Boolean) -> Unit,
    onToggleBlockInternational: (Boolean) -> Unit,
    onAddBlock: (pattern: String, matchType: String, reason: String, action: String, tempHours: Int?) -> Unit,
    onRemoveBlock: (Long) -> Unit,
    onRemoveSpam: (Long) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Spam & Call Blocking") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Rounded.Block, null) },
                text = { Text("Block Number / Prefix") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ApexSurfaceCard(accentGlow = if (isScreeningRoleHeld) ApexColors.AnswerGreen else ApexColors.WarningAmber) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, null, tint = if (isScreeningRoleHeld) ApexColors.AnswerGreen else ApexColors.WarningAmber)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isScreeningRoleHeld) "CallScreeningService Active" else "Enable Call Screening Role", style = MaterialTheme.typography.titleSmall)
                            Text("Evaluates blocklists locally in <200ms. Emergency numbers and whitelisted contacts are always allowed.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!isScreeningRoleHeld) {
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onRequestScreeningRole, modifier = Modifier.fillMaxWidth()) { Text("Grant Call Screening Role") }
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Automatic Pattern Filters", style = MaterialTheme.typography.titleMedium)
                    SwitchRow("Silence Unknown Callers", prefs.blockUnknownNumbers, onToggleBlockUnknown)
                    SwitchRow("Block Private / Hidden Numbers", prefs.blockPrivateNumbers, onToggleBlockPrivate)
                    SwitchRow("Silence International Patterns", prefs.blockInternationalNumbers, onToggleBlockInternational)
                }
            }

            item { Text("Blocked Numbers & Prefixes (${blockedNumbers.size})", style = MaterialTheme.typography.titleMedium) }
            items(blockedNumbers, key = { it.id }) { b ->
                ApexSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.pattern, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily))
                            Text("${b.matchType} • ${b.action} • ${b.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemoveBlock(b.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Unblock")
                        }
                    }
                }
            }

            if (spamRecords.isNotEmpty()) {
                item { Text("Local Reported Spam (${spamRecords.size})", style = MaterialTheme.typography.titleMedium) }
                items(spamRecords, key = { it.id }) { s ->
                    ApexSurfaceCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.normalizedNumber, style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily))
                                Text("${s.label} • Source: ${s.reportSource}", style = MaterialTheme.typography.bodySmall, color = ApexColors.DeclineRed)
                            }
                            IconButton(onClick = { onRemoveSpam(s.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove spam flag")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var pattern by remember { mutableStateOf("") }
        var matchType by remember { mutableStateOf("EXACT") }
        var reason by remember { mutableStateOf("Unwanted caller") }
        var action by remember { mutableStateOf("REJECT") }
        var tempHours by remember { mutableStateOf<Int?>(null) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Local Block Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("Number or Prefix (e.g. +1800)") }, singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("EXACT", "PREFIX")) { t -> FilterChip(selected = matchType == t, onClick = { matchType = t }, label = { Text(t) }) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("REJECT", "SILENCE", "DISALLOW")) { a -> FilterChip(selected = action == a, onClick = { action = a }, label = { Text(a) }) }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Permanent" to null, "24h Temp" to 24, "7d Temp" to 168)) { (l, h) ->
                            FilterChip(selected = tempHours == h, onClick = { tempHours = h }, label = { Text(l) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pattern.isNotBlank()) {
                        onAddBlock(pattern.trim(), matchType, reason, action, tempHours)
                        showAddDialog = false
                    }
                }) { Text("Block") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartCallRulesScreen(
    rules: List<CallRuleEntity>,
    history: List<CallRuleHistoryEntity>,
    onBack: () -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onAddRule: (name: String, condType: String, condValue: String, actType: String, priority: Int) -> Unit,
    onDeleteRule: (Long) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart Call Rules") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("New Rule") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Text("Automation Rules (Lower priority runs first)", style = MaterialTheme.typography.titleMedium) }
            items(rules, key = { it.id }) { rule ->
                ApexSurfaceCard(accentGlow = if (rule.isEnabled) ApexColors.Primary else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPillBadge("P${rule.priority}", ApexColors.Secondary)
                                Text(rule.name, style = MaterialTheme.typography.titleSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("IF ${rule.conditionSummary} → ${rule.actionSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = rule.isEnabled, onCheckedChange = { onToggleRule(rule.id, it) })
                        IconButton(onClick = { onDeleteRule(rule.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule")
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item { Text("Execution History", style = MaterialTheme.typography.titleMedium) }
                items(history.take(20)) { h ->
                    ApexSurfaceCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(h.ruleName, style = MaterialTheme.typography.titleSmall)
                                Text("${h.callerLabel} • ${PhoneUtils.formatTimestamp(h.executedAt)}", style = MaterialTheme.typography.labelSmall)
                            }
                            StatusPillBadge(h.actionTaken, ApexColors.Primary)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var condType by remember { mutableStateOf("CONTACT_GROUP") }
        var condValue by remember { mutableStateOf("Clients") }
        var actType by remember { mutableStateOf("SILENCE") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Create Smart Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule Name") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("CONTACT_GROUP", "UNKNOWN_CALLER", "TIME_WINDOW", "NUMBER_PREFIX")) { c ->
                            FilterChip(selected = condType == c, onClick = { condType = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = condValue, onValueChange = { condValue = it }, label = { Text("Condition Value (e.g. Family, 22:00-07:00)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("ALLOW", "SILENCE", "REJECT")) { a ->
                            FilterChip(selected = actType == a, onClick = { actType = a }, label = { Text(a) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddRule(name.trim(), condType, condValue.trim(), actType, 10)
                        showAdd = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
