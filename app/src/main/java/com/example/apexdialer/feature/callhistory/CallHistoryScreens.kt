package com.example.apexdialer.feature.callhistory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.calllog.CallLogEntry
import com.example.apexdialer.core.calllog.CallRecordType
import com.example.apexdialer.core.calllog.GroupedCallLog
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.entities.BusinessContactEntity
import com.example.apexdialer.core.database.entities.CallNoteEntity
import com.example.apexdialer.core.designsystem.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallHistoryScreen(
    groupedLogs: List<GroupedCallLog>,
    hasCallLogPermission: Boolean,
    businessContacts: List<BusinessContactEntity>,
    onRequestPermission: () -> Unit,
    onCallBack: (String, String?) -> Unit,
    onOpenDetails: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onOpenWhatsApp: (String) -> Unit,
    onBlockNumber: (String, String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onClearAll: () -> Unit,
    onExportCsv: () -> Unit,
    onScheduleReminder: (String, String, Int) -> Unit,
    onAddNote: (String, String, String) -> Unit
) {
    val filters = listOf(
        "All", "Incoming", "Outgoing", "Missed", "Rejected", "Blocked",
        "Unknown", "SIM 1", "SIM 2", "Personal", "Business"
    )
    var selectedFilter by remember { mutableStateOf("All") }
    var expandedGroupKey by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var noteDialogTarget by remember { mutableStateOf<CallLogEntry?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val businessNumbers = remember(businessContacts) { businessContacts.map { it.normalizedNumber }.toSet() }

    val filteredGroups = remember(groupedLogs, selectedFilter, businessNumbers) {
        groupedLogs.filter { group ->
            val e = group.latest
            when (selectedFilter) {
                "Incoming" -> e.type == CallRecordType.INCOMING
                "Outgoing" -> e.type == CallRecordType.OUTGOING
                "Missed" -> e.type == CallRecordType.MISSED
                "Rejected" -> e.type == CallRecordType.REJECTED
                "Blocked" -> e.type == CallRecordType.BLOCKED
                "Unknown" -> e.cachedName.isNullOrBlank()
                "SIM 1" -> e.simLabel == "SIM 1"
                "SIM 2" -> e.simLabel == "SIM 2"
                "Business" -> e.normalizedNumber in businessNumbers
                "Personal" -> e.normalizedNumber !in businessNumbers
                else -> true
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent Calls", style = MaterialTheme.typography.headlineMedium)
            Row {
                IconButton(onClick = onExportCsv) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = "Export Call History CSV")
                }
                IconButton(onClick = { showClearConfirm = true }) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear Call History")
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filters) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (!hasCallLogPermission) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                ApexSurfaceCard(accentGlow = ApexColors.WarningAmber) {
                    Text("Call Log Permission Needed", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Grant READ_CALL_LOG permission to synchronize your Android call history without creating duplicate records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Grant Call Log Permission")
                    }
                }
            }
        } else if (filteredGroups.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Text("No calls match \"$selectedFilter\"", style = MaterialTheme.typography.titleMedium)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredGroups, key = { it.key }) { group ->
                    val entry = group.latest
                    val expanded = expandedGroupKey == group.key
                    val title = entry.cachedName ?: PhoneUtils.formatDisplayNumber(entry.number)
                    ApexSurfaceCard(onClick = { expandedGroupKey = if (expanded) null else group.key }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ContactMonogramAvatar(name = title, sizeDp = 44)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (group.count > 1) "$title (${group.count})" else title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = when (entry.type) {
                                            CallRecordType.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
                                            CallRecordType.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                                            CallRecordType.MISSED -> Icons.AutoMirrored.Rounded.CallMissed
                                            else -> Icons.Rounded.Block
                                        },
                                        contentDescription = entry.type.name,
                                        tint = if (entry.type == CallRecordType.MISSED) ApexColors.DeclineRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        "${PhoneUtils.formatTimestamp(entry.timestamp)} • ${PhoneUtils.formatDurationReadable(entry.durationSeconds)} • ${entry.simLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onCallBack(entry.number, entry.simAccountId) }) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call back", tint = ApexColors.AnswerGreen)
                            }
                        }

                        if (expanded) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                            if (group.count > 1) {
                                group.entries.forEach { child ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(PhoneUtils.formatTimestamp(child.timestamp), style = MaterialTheme.typography.labelSmall)
                                        Text("${child.type.name} • ${PhoneUtils.formatDurationReadable(child.durationSeconds)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    AssistChip(onClick = { onOpenDetails(entry.normalizedNumber) }, label = { Text("Details") }, leadingIcon = { Icon(Icons.Rounded.Info, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { onSendSms(entry.number) }, label = { Text("SMS") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Message, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { onOpenWhatsApp(entry.number) }, label = { Text("WhatsApp") }, leadingIcon = { Icon(Icons.Rounded.Forum, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { noteDialogTarget = entry; noteDraft = "" }, label = { Text("Add Note") }, leadingIcon = { Icon(Icons.Rounded.StickyNote2, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { onScheduleReminder(entry.normalizedNumber, title, 30) }, label = { Text("Remind 30m") }, leadingIcon = { Icon(Icons.Rounded.Alarm, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { clipboard.setText(AnnotatedString(entry.number)) }, label = { Text("Copy") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { onBlockNumber(entry.normalizedNumber, title) }, label = { Text("Block") }, leadingIcon = { Icon(Icons.Rounded.Block, null, Modifier.size(16.dp)) })
                                }
                                item {
                                    AssistChip(onClick = { onDeleteEntry(entry.id) }, label = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(16.dp)) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear System Call History?") },
            text = { Text("This deletes entries from the Android system call log. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { showClearConfirm = false; onClearAll() },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.DeclineRed)
                ) { Text("Clear History") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }

    if (noteDialogTarget != null) {
        val t = noteDialogTarget!!
        AlertDialog(
            onDismissRequest = { noteDialogTarget = null },
            title = { Text("Add Encrypted Call Note") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Note for ${t.cachedName ?: t.number}") },
                    minLines = 3
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (noteDraft.isNotBlank()) onAddNote(t.normalizedNumber, t.cachedName ?: t.number, noteDraft)
                    noteDialogTarget = null
                }) { Text("Save Encrypted") }
            },
            dismissButton = { TextButton(onClick = { noteDialogTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallDetailsScreen(
    normalizedNumber: String,
    entries: List<CallLogEntry>,
    notes: List<CallNoteEntity>,
    decryptNote: (CallNoteEntity) -> String,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onBlock: (String, String) -> Unit,
    onAddNote: (String, String, String) -> Unit,
    onAddReminder: (String, String, Int) -> Unit
) {
    val displayName = entries.firstOrNull()?.cachedName ?: PhoneUtils.formatDisplayNumber(normalizedNumber)
    var draft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
            item {
                ApexSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ContactMonogramAvatar(name = displayName, sizeDp = 56)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(displayName, style = MaterialTheme.typography.titleLarge)
                            Text(PhoneUtils.formatDisplayNumber(normalizedNumber), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onCall(normalizedNumber) }, modifier = Modifier.weight(1f)) { Text("Call") }
                        FilledTonalButton(onClick = { onSendSms(normalizedNumber) }, modifier = Modifier.weight(1f)) { Text("SMS") }
                        OutlinedButton(onClick = { onBlock(normalizedNumber, displayName) }) { Text("Block") }
                    }
                }
            }

            item {
                ApexSurfaceCard {
                    Text("Encrypted Notes & Callback", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Attach private encrypted note…") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (draft.isNotBlank()) {
                                onAddNote(normalizedNumber, displayName, draft)
                                draft = ""
                            }
                        }) { Text("Save Note") }
                        FilledTonalButton(onClick = { onAddReminder(normalizedNumber, displayName, 60) }) {
                            Text("Remind in 1h")
                        }
                    }
                    notes.forEach { n ->
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text(decryptNote(n), style = MaterialTheme.typography.bodyMedium)
                        Text(PhoneUtils.formatTimestamp(n.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item { Text("Call Log Timeline (${entries.size})", style = MaterialTheme.typography.titleMedium) }
            items(entries) { e ->
                ApexSurfaceCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(e.type.name, style = MaterialTheme.typography.titleSmall)
                            Text(PhoneUtils.formatTimestamp(e.timestamp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(PhoneUtils.formatDurationReadable(e.durationSeconds), style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily))
                            Text(e.simLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
