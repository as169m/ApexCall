package com.example.apexdialer.feature.contacts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.contacts.DeviceContact
import com.example.apexdialer.core.contacts.DuplicateContactCluster
import com.example.apexdialer.core.database.entities.*
import com.example.apexdialer.core.designsystem.*

@Composable
fun ContactsListScreen(
    contacts: List<DeviceContact>,
    groups: List<ContactGroupEntity>,
    duplicatesCount: Int,
    hasContactsPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenContact: (Long) -> Unit,
    onAddContact: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenGroups: () -> Unit,
    onCall: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedLetter by remember { mutableStateOf<String?>(null) }

    val filtered = remember(contacts, query, selectedLetter) {
        contacts.filter { c ->
            val qMatch = query.isBlank() ||
                PhoneUtils.matchesT9(c.displayName, c.primaryNumber, query) ||
                c.company.contains(query, ignoreCase = true)
            val lMatch = selectedLetter == null || c.displayName.startsWith(selectedLetter!!, ignoreCase = true)
            qMatch && lMatch
        }
    }

    val letters = remember(contacts) {
        contacts.mapNotNull { it.displayName.firstOrNull()?.uppercaseChar()?.toString() }.distinct().sorted()
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddContact,
                modifier = Modifier.testTag("contacts_add_fab")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Add Contact")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Contacts (${contacts.size})", style = MaterialTheme.typography.headlineMedium)
                Row {
                    IconButton(onClick = onOpenGroups) {
                        Icon(Icons.Rounded.Groups, contentDescription = "Contact Groups")
                    }
                    IconButton(onClick = onOpenDuplicates) {
                        BadgedBox(badge = { if (duplicatesCount > 0) Badge { Text("$duplicatesCount") } }) {
                            Icon(Icons.Rounded.MergeType, contentDescription = "Duplicate Contacts")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, T9, number, or company…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )

            if (letters.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(selected = selectedLetter == null, onClick = { selectedLetter = null }, label = { Text("All") })
                    }
                    items(letters) { l ->
                        FilterChip(selected = selectedLetter == l, onClick = { selectedLetter = l }, label = { Text(l) })
                    }
                }
            }

            if (!hasContactsPermission) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                        Text("Contacts Permission Required", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("Apex Dialer reads ContactsContract locally for T9 search, caller ID, and custom per-contact call themes.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) { Text("Grant Contacts Permission") }
                    }
                }
            } else if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No contacts found", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { c ->
                        ApexSurfaceCard(onClick = { onOpenContact(c.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ContactMonogramAvatar(name = c.displayName, sizeDp = 44)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        buildString {
                                            append(c.primaryNumber)
                                            if (c.company.isNotBlank()) append(" • ${c.company}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onCall(c.primaryNumber) }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Call ${c.displayName}", tint = ApexColors.AnswerGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    contact: DeviceContact?,
    isFavorite: Boolean,
    notes: List<ContactNoteEntity>,
    decryptNote: (ContactNoteEntity) -> String,
    vCardText: String,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onSms: (String) -> Unit,
    onWhatsApp: (String) -> Unit,
    onToggleFavorite: (DeviceContact) -> Unit,
    onMarkBusiness: (DeviceContact) -> Unit,
    onAssignTheme: (DeviceContact) -> Unit,
    onSaveNote: (DeviceContact, String) -> Unit,
    onDeleteContact: (Long) -> Unit
) {
    var noteDraft by remember { mutableStateOf("") }
    var showQrDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contact Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (contact != null) {
                        IconButton(onClick = { onToggleFavorite(contact) }) {
                            Icon(
                                if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) ApexColors.GoldAccent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { showQrDialog = true }) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = "Share QR & vCard")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete contact")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (contact == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Contact not available")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item {
                    ApexSurfaceCard {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            ContactMonogramAvatar(name = contact.displayName, sizeDp = 76)
                            Spacer(Modifier.height(10.dp))
                            Text(contact.displayName, style = MaterialTheme.typography.headlineSmall)
                            if (contact.company.isNotBlank() || contact.jobTitle.isNotBlank()) {
                                Text(
                                    listOf(contact.jobTitle, contact.company).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { onCall(contact.primaryNumber) }) {
                                    Icon(Icons.Rounded.Call, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Call")
                                }
                                FilledTonalButton(onClick = { onSms(contact.primaryNumber) }) { Text("SMS") }
                                FilledTonalButton(onClick = { onWhatsApp(contact.primaryNumber) }) { Text("WhatsApp") }
                            }
                        }
                    }
                }

                item {
                    ApexSurfaceCard {
                        Text("Phone Numbers", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        contact.phoneNumbers.forEach { lp ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lp.number, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = MonoFontFamily))
                                    Text(lp.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onCall(lp.number) }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Dial", tint = ApexColors.AnswerGreen)
                                }
                            }
                        }
                    }
                }

                item {
                    ApexSurfaceCard {
                        Text("Personalization & CRM", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { onAssignTheme(contact) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Palette, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call Theme")
                            }
                            FilledTonalButton(onClick = { onMarkBusiness(contact) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.BusinessCenter, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Mark Business")
                            }
                        }
                    }
                }

                item {
                    ApexSurfaceCard {
                        Text("Encrypted Private Notes", style = MaterialTheme.typography.titleMedium)
                        Text("Protected by Android Keystore AES-256-GCM and hidden on locked screens.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            placeholder = { Text("Add private contact note…") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (noteDraft.isNotBlank()) {
                                onSaveNote(contact, noteDraft)
                                noteDraft = ""
                            }
                        }) { Text("Save Encrypted Note") }
                        notes.forEach { n ->
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Text(decryptNote(n), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog) {
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("vCard & QR Contact Payload") },
            text = { Text(vCardText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)) },
            confirmButton = { TextButton(onClick = { showQrDialog = false }) { Text("Close") } }
        )
    }

    if (showDeleteConfirm && contact != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${contact.displayName}?") },
            text = { Text("Apex Dialer never deletes contacts silently. Confirm permanent removal from Android Contacts.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDeleteContact(contact.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.DeclineRed)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddContactScreen(
    prefilledNumber: String = "",
    onBack: () -> Unit,
    onSave: (name: String, phone: String, email: String, company: String, jobTitle: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember(prefilledNumber) { mutableStateOf(prefilledNumber) }
    var email by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var jobTitle by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Contact") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text("Job Designation") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { if (name.isNotBlank() && phone.isNotBlank()) onSave(name, phone, email, company, jobTitle) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Save to Android Contacts")
            }
        }
    }
}

@Composable
fun FavoritesAndSpeedDialScreen(
    favorites: List<FavoriteContactEntity>,
    speedDials: List<SpeedDialEntryEntity>,
    contacts: List<DeviceContact>,
    onCall: (String, String?) -> Unit,
    onSms: (String) -> Unit,
    onWhatsApp: (String) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onAssignSpeedDial: (Int, DeviceContact) -> Unit,
    onClearSpeedDial: (Int) -> Unit,
    onAddFavorite: (DeviceContact) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var pickContactForSlot by remember { mutableStateOf<Int?>(null) }
    var showAddFavPicker by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Favorites & Speed Dial", style = MaterialTheme.typography.headlineMedium)
            FilledTonalIconButton(onClick = { showAddFavPicker = true }) {
                Icon(Icons.Rounded.Star, contentDescription = "Pin Favorite")
            }
        }

        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(selected = tab == 0, onClick = { tab = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Favorites (${favorites.size})") }
            SegmentedButton(selected = tab == 1, onClick = { tab = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Speed Dial 2–9") }
        }
        Spacer(Modifier.height(12.dp))

        if (tab == 0) {
            if (favorites.isEmpty()) {
                ApexSurfaceCard {
                    Text("No pinned favorites yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap the star button above to pin favorite contacts for large one-tap photo cards.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(154.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favorites, key = { it.normalizedNumber }) { fav ->
                        ApexSurfaceCard(onClick = { onCall(fav.normalizedNumber, fav.preferredSimId) }) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                ContactMonogramAvatar(name = fav.displayName, sizeDp = 56)
                                Spacer(Modifier.height(8.dp))
                                Text(fav.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(fav.normalizedNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { onCall(fav.normalizedNumber, fav.preferredSimId) }) {
                                        Icon(Icons.Rounded.Call, contentDescription = "Call", tint = ApexColors.AnswerGreen)
                                    }
                                    IconButton(onClick = { onSms(fav.normalizedNumber) }) {
                                        Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = "SMS")
                                    }
                                    IconButton(onClick = { onRemoveFavorite(fav.normalizedNumber) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items((2..9).toList()) { digit ->
                    val entry = speedDials.firstOrNull { it.digit == digit }
                    ApexSurfaceCard(onClick = {
                        if (entry != null) onCall(entry.normalizedNumber, entry.preferredSimId)
                        else pickContactForSlot = digit
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("$digit", style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry?.displayName ?: "Unassigned Slot", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    entry?.normalizedNumber ?: "Long-press $digit on dial pad after assigning",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (entry != null) {
                                IconButton(onClick = { onClearSpeedDial(digit) }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear slot $digit")
                                }
                            } else {
                                TextButton(onClick = { pickContactForSlot = digit }) { Text("Assign") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickContactForSlot != null || showAddFavPicker) {
        AlertDialog(
            onDismissRequest = { pickContactForSlot = null; showAddFavPicker = false },
            title = { Text(if (pickContactForSlot != null) "Assign Speed Dial #${pickContactForSlot}" else "Pin Favorite Contact") },
            text = {
                if (contacts.isEmpty()) {
                    Text("No device contacts available. Add a contact or grant Contacts permission first.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(contacts.take(40)) { c ->
                            ListItem(
                                headlineContent = { Text(c.displayName) },
                                supportingContent = { Text(c.primaryNumber) },
                                modifier = Modifier.clickable {
                                    val slot = pickContactForSlot
                                    if (slot != null) onAssignSpeedDial(slot, c) else onAddFavorite(c)
                                    pickContactForSlot = null
                                    showAddFavPicker = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickContactForSlot = null; showAddFavPicker = false }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateContactsScreen(
    clusters: List<DuplicateContactCluster>,
    onBack: () -> Unit,
    onOpenContact: (Long) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Duplicate Detection") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ApexSurfaceCard(accentGlow = ApexColors.Primary) {
                    Text("Safe Review Only", style = MaterialTheme.typography.titleSmall)
                    Text("Apex Dialer detects duplicates locally and never merges or deletes contacts automatically.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (clusters.isEmpty()) {
                item { Text("No duplicate contacts detected.", style = MaterialTheme.typography.titleMedium) }
            } else {
                items(clusters) { cluster ->
                    ApexSurfaceCard {
                        Text("${cluster.reason} (${cluster.contacts.size})", style = MaterialTheme.typography.titleSmall, color = ApexColors.WarningAmber)
                        Spacer(Modifier.height(6.dp))
                        cluster.contacts.forEach { c ->
                            ListItem(
                                headlineContent = { Text(c.displayName) },
                                supportingContent = { Text(c.primaryNumber) },
                                trailingContent = { TextButton(onClick = { onOpenContact(c.id) }) { Text("Inspect") } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactGroupsScreen(
    groups: List<ContactGroupEntity>,
    themes: List<CallThemeEntity>,
    onBack: () -> Unit,
    onAddGroup: (String) -> Unit,
    onAssignGroupTheme: (ContactGroupEntity, String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contact Groups & Themes") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New Group Name") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(onClick = { if (newName.isNotBlank()) { onAddGroup(newName.trim()); newName = "" } }) { Text("Add") }
                }
            }
            items(groups) { g ->
                var expanded by remember { mutableStateOf(false) }
                val assigned = themes.firstOrNull { it.id == g.assignedThemeId }?.name ?: "Global Default"
                ApexSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPillBadge(text = g.name, color = parseHexColor(g.colorHex))
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { expanded = !expanded }) { Text("Theme: $assigned") }
                    }
                    if (expanded) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(themes.take(10)) { t ->
                                FilterChip(
                                    selected = g.assignedThemeId == t.id,
                                    onClick = { onAssignGroupTheme(g, t.id); expanded = false },
                                    label = { Text(t.name) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
