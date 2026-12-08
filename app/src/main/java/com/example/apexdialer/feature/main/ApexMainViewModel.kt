package com.example.apexdialer.feature.main

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.apexdialer.ApexContainer
import com.example.apexdialer.core.calllog.CallAnalyticsSummary
import com.example.apexdialer.core.calllog.CallLogEntry
import com.example.apexdialer.core.calllog.GroupedCallLog
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.contacts.DeviceContact
import com.example.apexdialer.core.contacts.DuplicateContactCluster
import com.example.apexdialer.core.database.entities.*
import com.example.apexdialer.core.datastore.AppPreferences
import com.example.apexdialer.core.datastore.AppThemeMode
import com.example.apexdialer.core.datastore.DialPadStyle
import com.example.apexdialer.core.datastore.LandingTab
import com.example.apexdialer.core.permissions.CapabilityStatus
import com.example.apexdialer.core.security.EncryptedBackupEngine
import com.example.apexdialer.core.telecom.LiveCallUiState
import com.example.apexdialer.core.telecom.SimAccountInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class ApexMainViewModel(
    private val container: ApexContainer
) : ViewModel() {

    private val db = container.database
    private val cDao = db.contactMetaDao()
    private val callDao = db.callMetaDao()
    private val sDao = db.screeningAndRulesDao()
    private val pDao = db.personalizationDao()
    private val sysDao = db.systemMetaDao()
    val prefsRepo = container.preferencesRepository

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    val liveCallState: StateFlow<LiveCallUiState> = container.callStateManager.uiState

    val themes: StateFlow<List<CallThemeEntity>> = pDao.observeThemes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val wallpapers: StateFlow<List<WallpaperAssetEntity>> = pDao.observeWallpapers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gestureConfig: StateFlow<GestureConfigurationEntity> = pDao.observeGestureConfig()
        .map { it ?: GestureConfigurationEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GestureConfigurationEntity())

    val quickResponses: StateFlow<List<QuickResponseEntity>> = pDao.observeQuickResponses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val simPreferences: StateFlow<List<SimPreferenceEntity>> = pDao.observeSimPreferences()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ringtonePreferences: StateFlow<List<RingtonePreferenceEntity>> = pDao.observeRingtonePreferences()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val groups: StateFlow<List<ContactGroupEntity>> = cDao.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<FavoriteContactEntity>> = cDao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val speedDials: StateFlow<List<SpeedDialEntryEntity>> = cDao.observeSpeedDials()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contactThemes: StateFlow<List<ContactThemeEntity>> = cDao.observeContactThemes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contactNotes: StateFlow<List<ContactNoteEntity>> = cDao.observeAllContactNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callNotes: StateFlow<List<CallNoteEntity>> = callDao.observeAllCallNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val businessContacts: StateFlow<List<BusinessContactEntity>> = callDao.observeBusinessContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callOutcomes: StateFlow<List<CallOutcomeEntity>> = callDao.observeCallOutcomes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reminders: StateFlow<List<CallbackReminderEntity>> = callDao.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val blockedNumbers: StateFlow<List<BlockedNumberEntity>> = sDao.observeBlockedNumbers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val spamRecords: StateFlow<List<SpamRecordEntity>> = sDao.observeSpamRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callRules: StateFlow<List<CallRuleEntity>> = sDao.observeCallRules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ruleHistory: StateFlow<List<CallRuleHistoryEntity>> = sDao.observeRuleHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val backupHistory: StateFlow<List<BackupHistoryEntity>> = sysDao.observeBackupHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val diagnosticLogs: StateFlow<List<DiagnosticLogEntity>> = sysDao.observeDiagnosticLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _capabilityStatus = MutableStateFlow(container.roleAndPermissionManager.getCapabilityStatus())
    val capabilityStatus: StateFlow<CapabilityStatus> = _capabilityStatus.asStateFlow()

    private val _simAccounts = MutableStateFlow(container.phoneAccountRepository.getAvailableSimAccounts())
    val simAccounts: StateFlow<List<SimAccountInfo>> = _simAccounts.asStateFlow()

    private val _contacts = MutableStateFlow<List<DeviceContact>>(emptyList())
    val contacts: StateFlow<List<DeviceContact>> = _contacts.asStateFlow()

    private val _duplicates = MutableStateFlow<List<DuplicateContactCluster>>(emptyList())
    val duplicates: StateFlow<List<DuplicateContactCluster>> = _duplicates.asStateFlow()

    private val _recentCalls = MutableStateFlow<List<CallLogEntry>>(emptyList())
    val recentCalls: StateFlow<List<CallLogEntry>> = _recentCalls.asStateFlow()

    private val _groupedCalls = MutableStateFlow<List<GroupedCallLog>>(emptyList())
    val groupedCalls: StateFlow<List<GroupedCallLog>> = _groupedCalls.asStateFlow()

    private val _analyticsDays = MutableStateFlow(30)
    val analyticsDays: StateFlow<Int> = _analyticsDays.asStateFlow()

    val analytics: StateFlow<CallAnalyticsSummary> = combine(_recentCalls, _analyticsDays) { calls, days ->
        container.callHistoryRepository.computeAnalytics(calls, days)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        container.callHistoryRepository.computeAnalytics(emptyList(), 30)
    )

    private val _wallpaperBytes = MutableStateFlow(container.wallpaperStorageManager.calculateStorageBytes())
    val wallpaperBytes: StateFlow<Long> = _wallpaperBytes.asStateFlow()

    private val _hasPin = MutableStateFlow(container.pinLockManager.hasPin())
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshSystemData()
    }

    fun refreshSystemData() {
        _capabilityStatus.value = container.roleAndPermissionManager.getCapabilityStatus()
        _simAccounts.value = container.phoneAccountRepository.getAvailableSimAccounts()
        _wallpaperBytes.value = container.wallpaperStorageManager.calculateStorageBytes()
        _hasPin.value = container.pinLockManager.hasPin()

        viewModelScope.launch {
            val loadedContacts = container.contactRepository.loadAllContacts()
            _contacts.value = loadedContacts
            _duplicates.value = container.contactRepository.detectDuplicates(loadedContacts)

            val loadedCalls = container.callHistoryRepository.loadRecentCalls()
            _recentCalls.value = loadedCalls
            _groupedCalls.value = container.callHistoryRepository.groupConsecutiveCalls(loadedCalls)
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun postStatus(message: String) {
        _statusBanner.value = message
    }

    fun logDiagnostic(level: String, component: String, message: String) {
        viewModelScope.launch(Dispatchers.IO) {
            sysDao.insertDiagnosticLog(
                DiagnosticLogEntity(level = level, component = component, sanitizedMessage = message)
            )
        }
    }

    // ---- Calling & Messaging ----
    fun placeCall(rawNumber: String, simAccountId: String? = null) {
        val chosenSim = simAccountId ?: when (preferences.value.preferredSimMode) {
            "SIM_1" -> _simAccounts.value.getOrNull(0)?.accountId
            "SIM_2" -> _simAccounts.value.getOrNull(1)?.accountId
            else -> null
        }
        val res = container.telecomRepository.placeCall(rawNumber, chosenSim)
        res.onSuccess { msg ->
            logDiagnostic("INFO", "Telecom", "Outgoing call initiated (${PhoneUtils.sanitizeForLogs(rawNumber)})")
            _statusBanner.value = msg
        }.onFailure { err ->
            _statusBanner.value = err.message ?: "Unable to place call"
        }
    }

    fun openSms(number: String, body: String = "") = container.telecomRepository.openSmsComposer(number, body)
    fun openWhatsApp(number: String) {
        if (!container.telecomRepository.openWhatsApp(number)) {
            _statusBanner.value = "Unable to open WhatsApp for this number"
        }
    }

    // ---- Contacts & Favorites ----
    fun createContact(name: String, phone: String, email: String, company: String, jobTitle: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = container.contactRepository.createContact(name, phone, email, company, jobTitle)
            if (result.isSuccess) {
                refreshSystemData()
                _statusBanner.value = "Contact saved"
                onDone()
            } else {
                _statusBanner.value = result.exceptionOrNull()?.message ?: "Unable to save contact"
            }
        }
    }

    fun deleteContact(contactId: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            val result = container.contactRepository.deleteContact(contactId)
            if (result.isSuccess) {
                refreshSystemData()
                _statusBanner.value = "Contact removed"
                onDone()
            } else {
                _statusBanner.value = result.exceptionOrNull()?.message ?: "Permission required to delete contact"
            }
        }
    }

    fun buildVCard(contact: DeviceContact): String = container.contactRepository.buildVCard(contact)

    fun toggleFavorite(contact: DeviceContact) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = contact.normalizedPrimaryNumber
            if (norm.isBlank()) return@launch
            val exists = favorites.value.any { it.normalizedNumber == norm }
            if (exists) {
                cDao.deleteFavoriteByNumber(norm)
            } else {
                cDao.upsertFavorite(
                    FavoriteContactEntity(
                        contactLookupKey = contact.lookupKey,
                        displayName = contact.displayName,
                        normalizedNumber = norm,
                        photoUri = contact.photoUri
                    )
                )
            }
        }
    }

    fun removeFavorite(normalizedNumber: String) {
        viewModelScope.launch(Dispatchers.IO) { cDao.deleteFavoriteByNumber(normalizedNumber) }
    }

    fun assignSpeedDial(digit: Int, contact: DeviceContact) {
        viewModelScope.launch(Dispatchers.IO) {
            cDao.upsertSpeedDial(
                SpeedDialEntryEntity(
                    digit = digit,
                    contactLookupKey = contact.lookupKey,
                    displayName = contact.displayName,
                    normalizedNumber = contact.normalizedPrimaryNumber
                )
            )
        }
    }

    fun clearSpeedDial(digit: Int) {
        viewModelScope.launch(Dispatchers.IO) { cDao.deleteSpeedDial(digit) }
    }

    fun addGroup(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            cDao.upsertGroup(ContactGroupEntity(name = name, colorHex = "#06B6D4"))
        }
    }

    fun assignGroupTheme(group: ContactGroupEntity, themeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            cDao.upsertGroup(group.copy(assignedThemeId = themeId))
        }
    }

    fun saveContactNote(contact: DeviceContact, plainText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val (cipher, isEnc) = container.cryptoManager.encrypt(plainText)
            cDao.upsertContactNote(
                ContactNoteEntity(
                    contactLookupKey = contact.lookupKey,
                    normalizedNumber = contact.normalizedPrimaryNumber,
                    encryptedContent = cipher,
                    isEncrypted = isEnc,
                    hideOnLockScreen = preferences.value.hideNotesOnLockScreen
                )
            )
        }
    }

    fun decryptContactNote(note: ContactNoteEntity): String =
        container.cryptoManager.decrypt(note.encryptedContent, note.isEncrypted)

    // ---- Call History & Notes ----
    fun deleteCallEntry(id: Long) {
        viewModelScope.launch {
            if (container.callHistoryRepository.deleteCallEntry(id)) refreshSystemData()
        }
    }

    fun clearCallHistory() {
        viewModelScope.launch {
            if (container.callHistoryRepository.clearAllCallHistory()) refreshSystemData()
        }
    }

    fun addCallNote(number: String, name: String, plainText: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val (cipher, isEnc) = container.cryptoManager.encrypt(plainText)
            callDao.upsertCallNote(
                CallNoteEntity(
                    normalizedNumber = PhoneUtils.normalizeNumber(number),
                    contactName = name,
                    encryptedContent = cipher,
                    isEncrypted = isEnc
                )
            )
        }
    }

    fun decryptCallNote(note: CallNoteEntity): String =
        container.cryptoManager.decrypt(note.encryptedContent, note.isEncrypted)

    fun setAnalyticsDays(days: Int) {
        _analyticsDays.value = days
    }

    fun exportCallLogCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val csv = container.callHistoryRepository.exportCsv(_recentCalls.value)
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
            }.onSuccess {
                _statusBanner.value = "Call history CSV exported"
            }.onFailure {
                _statusBanner.value = "CSV export failed: ${it.message}"
            }
        }
    }

    // ---- Customization Studios ----
    fun applyGlobalTheme(themeId: String) {
        viewModelScope.launch { prefsRepo.setGlobalThemeId(themeId) }
    }

    fun saveTheme(theme: CallThemeEntity, applyNow: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            pDao.upsertTheme(theme.copy(updatedAt = System.currentTimeMillis()))
            if (applyNow) prefsRepo.setGlobalThemeId(theme.id)
        }
    }

    fun duplicateTheme(source: CallThemeEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val copy = source.copy(
                id = "custom_${System.currentTimeMillis()}",
                name = "${source.name} Copy",
                isBuiltIn = false,
                updatedAt = System.currentTimeMillis()
            )
            pDao.upsertTheme(copy)
            _statusBanner.value = "Duplicated theme '${copy.name}'"
        }
    }

    fun deleteCustomTheme(id: String) {
        viewModelScope.launch(Dispatchers.IO) { pDao.deleteCustomTheme(id) }
    }

    fun selectWallpaper(asset: WallpaperAssetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepo.setActiveWallpaperId(asset.id)
            val currentGlobal = pDao.getThemeById(preferences.value.globalThemeId) ?: return@launch
            val updated = currentGlobal.copy(
                backgroundType = asset.sourceType,
                wallpaperResName = asset.drawableName,
                wallpaperFilePath = asset.filePath,
                backgroundStartHex = asset.colorStartHex,
                backgroundEndHex = asset.colorEndHex,
                blurRadiusDp = asset.blurDp,
                dimOverlayAlpha = asset.overlayOpacity,
                updatedAt = System.currentTimeMillis()
            )
            pDao.upsertTheme(updated)
            _statusBanner.value = "Applied wallpaper '${asset.title}'"
        }
    }

    fun saveWallpaperAsset(asset: WallpaperAssetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            pDao.upsertWallpaper(asset)
            selectWallpaper(asset)
        }
    }

    fun importWallpaperFromPhotoPicker(uri: Uri) {
        viewModelScope.launch {
            val res = container.wallpaperStorageManager.importFromPhotoPickerUri(uri)
            res.onSuccess { path ->
                val asset = WallpaperAssetEntity(
                    id = "gallery_${System.currentTimeMillis()}",
                    title = "My Photo Wallpaper",
                    category = "Gallery",
                    sourceType = "FILE",
                    filePath = path
                )
                pDao.upsertWallpaper(asset)
                selectWallpaper(asset)
                _wallpaperBytes.value = container.wallpaperStorageManager.calculateStorageBytes()
            }.onFailure {
                _statusBanner.value = "Photo import failed: ${it.message}"
            }
        }
    }

    fun clearImportedWallpapers() {
        viewModelScope.launch(Dispatchers.IO) {
            container.wallpaperStorageManager.listStoredWallpapers().forEach { it.delete() }
            wallpapers.value.filter { it.sourceType == "FILE" }.forEach { pDao.deleteWallpaper(it.id) }
            _wallpaperBytes.value = container.wallpaperStorageManager.calculateStorageBytes()
            _statusBanner.value = "Imported wallpaper cache cleared"
        }
    }

    fun saveGestureConfig(config: GestureConfigurationEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            pDao.upsertGestureConfig(config)
            _statusBanner.value = "Gesture preset saved"
        }
    }

    fun assignContactTheme(contact: DeviceContact, themeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            cDao.upsertContactTheme(
                ContactThemeEntity(
                    contactLookupKey = contact.lookupKey,
                    normalizedNumber = contact.normalizedPrimaryNumber,
                    contactDisplayName = contact.displayName,
                    themeId = themeId
                )
            )
            _statusBanner.value = "Assigned theme to ${contact.displayName}"
        }
    }

    fun removeContactTheme(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { cDao.deleteContactTheme(id) }
    }

    // ---- Business CRM, Reminders, Blocking & Smart Rules ----
    fun addBusinessContact(name: String, number: String, company: String, role: String, project: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val norm = PhoneUtils.normalizeNumber(number)
            callDao.upsertBusinessContact(
                BusinessContactEntity(
                    contactLookupKey = norm,
                    displayName = name,
                    normalizedNumber = norm,
                    companyName = company,
                    roleType = role,
                    projectName = project,
                    followUpPending = true
                )
            )
        }
    }

    fun markContactAsBusiness(contact: DeviceContact) {
        addBusinessContact(
            name = contact.displayName,
            number = contact.primaryNumber,
            company = contact.company,
            role = "Client",
            project = contact.jobTitle
        )
        _statusBanner.value = "${contact.displayName} added to Business CRM"
    }

    fun logCallOutcome(number: String, name: String, outcome: String, project: String) {
        viewModelScope.launch(Dispatchers.IO) {
            callDao.insertCallOutcome(
                CallOutcomeEntity(
                    normalizedNumber = PhoneUtils.normalizeNumber(number),
                    contactName = name,
                    outcomeLabel = outcome,
                    projectName = project
                )
            )
        }
    }

    fun deleteBusinessContact(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { callDao.deleteBusinessContact(id) }
    }

    fun createReminder(name: String, number: String, note: String, minutesFromNow: Int, recurrence: String = "NONE") {
        viewModelScope.launch(Dispatchers.IO) {
            val triggerAt = System.currentTimeMillis() + minutesFromNow * 60_000L
            val id = callDao.upsertReminder(
                CallbackReminderEntity(
                    normalizedNumber = PhoneUtils.normalizeNumber(number),
                    contactName = name,
                    note = note,
                    scheduledAt = triggerAt,
                    recurrenceRule = recurrence
                )
            )
            container.reminderScheduler.scheduleReminder(id, name, number, note, triggerAt)
            _statusBanner.value = "Callback reminder scheduled"
        }
    }

    fun toggleReminderCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            callDao.setReminderCompleted(id, completed)
            if (completed) container.reminderScheduler.cancelReminder(id)
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            container.reminderScheduler.cancelReminder(id)
            callDao.deleteReminder(id)
        }
    }

    fun addBlock(pattern: String, matchType: String, reason: String, action: String, tempHours: Int?) {
        viewModelScope.launch(Dispatchers.IO) {
            val normPattern = if (matchType == "EXACT") PhoneUtils.normalizeNumber(pattern) else pattern.trim()
            if (PhoneUtils.isEmergencyNumber(normPattern)) {
                _statusBanner.value = "Emergency numbers cannot be blocked"
                return@launch
            }
            val expires = tempHours?.let { System.currentTimeMillis() + it * 3_600_000L }
            sDao.upsertBlockedNumber(
                BlockedNumberEntity(
                    pattern = normPattern,
                    matchType = matchType,
                    reason = reason,
                    action = action,
                    expiresAt = expires
                )
            )
            _statusBanner.value = "Added block rule for $normPattern"
        }
    }

    fun removeBlock(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { sDao.deleteBlockedNumber(id) }
    }

    fun removeSpam(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { sDao.deleteSpamRecord(id) }
    }

    fun toggleRule(id: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { sDao.setRuleEnabled(id, enabled) }
    }

    fun addRule(name: String, condType: String, condValue: String, actType: String, priority: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            sDao.upsertCallRule(
                CallRuleEntity(
                    name = name,
                    priority = priority,
                    conditionSummary = "$condType: ${condValue.ifBlank { "Any" }}",
                    actionSummary = actType,
                    conditionType = condType,
                    conditionValue = condValue,
                    actionType = actType
                )
            )
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { sDao.deleteCallRule(id) }
    }

    // ---- Preferences, Security, Ringtones, Quick Responses & Encrypted Backup ----
    fun setOnboardingCompleted() = viewModelScope.launch { prefsRepo.setOnboardingCompleted(true) }
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefsRepo.setDynamicColor(enabled) }
    fun setAccentHex(hex: String) = viewModelScope.launch { prefsRepo.setCustomAccent(hex) }
    fun setLandingTab(tab: LandingTab) = viewModelScope.launch { prefsRepo.setLandingTab(tab) }
    fun setDialPadStyle(style: DialPadStyle) = viewModelScope.launch { prefsRepo.setDialPadStyle(style) }
    fun setKeypadSounds(enabled: Boolean) = viewModelScope.launch { prefsRepo.setKeypadSounds(enabled) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHapticFeedback(enabled) }
    fun setPostCallSummary(enabled: Boolean) = viewModelScope.launch { prefsRepo.setPostCallSummary(enabled) }
    fun setCompactLayout(enabled: Boolean) = viewModelScope.launch { prefsRepo.setCompactLayout(enabled) }
    fun setLargeText(enabled: Boolean) = viewModelScope.launch { prefsRepo.setLargeTextMode(enabled) }
    fun setReducedMotion(enabled: Boolean) = viewModelScope.launch { prefsRepo.setReducedMotion(enabled) }
    fun setOneHanded(enabled: Boolean) = viewModelScope.launch { prefsRepo.setOneHandedMode(enabled) }
    fun setVoicemailNumber(num: String) = viewModelScope.launch { prefsRepo.setVoicemailNumber(num) }
    fun setPreferredSimMode(mode: String) = viewModelScope.launch { prefsRepo.setPreferredSimMode(mode) }
    fun setRandomWallpaperRotation(enabled: Boolean) = viewModelScope.launch { prefsRepo.setRandomWallpaperRotation(enabled) }
    fun setBlockUnknown(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBlockUnknown(enabled) }
    fun setBlockPrivate(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBlockPrivate(enabled) }
    fun setBlockInternational(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBlockInternational(enabled) }
    fun setAppLock(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAppLockEnabled(enabled) }
    fun setHideNotesLockScreen(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHideNotesOnLockScreen(enabled) }
    fun setScreenshotProtection(enabled: Boolean) = viewModelScope.launch { prefsRepo.setScreenshotProtection(enabled) }
    fun setMissedNotifs(enabled: Boolean) = viewModelScope.launch { prefsRepo.setMissedCallNotifications(enabled) }
    fun setBlockedNotifs(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBlockedCallNotifications(enabled) }
    fun setRedactNotifs(enabled: Boolean) = viewModelScope.launch { prefsRepo.setPrivacyRedactNotifications(enabled) }

    fun setPin(pin: String) {
        container.pinLockManager.setPin(pin)
        _hasPin.value = true
    }

    fun clearPin() {
        container.pinLockManager.clearPin()
        _hasPin.value = false
    }

    fun verifyPin(pin: String): Boolean = container.pinLockManager.verifyPin(pin)

    fun saveSimPreference(pref: SimPreferenceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            pDao.upsertSimPreference(pref)
            _statusBanner.value = "SIM preference saved"
        }
    }

    fun saveGlobalRingtone(title: String, uri: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = ringtonePreferences.value.firstOrNull { it.targetKey == "GLOBAL" }
            pDao.upsertRingtonePreference(
                RingtonePreferenceEntity(
                    targetKey = "GLOBAL",
                    ringtoneTitle = title,
                    ringtoneUri = uri,
                    vibrationPattern = current?.vibrationPattern ?: "STANDARD",
                    respectSystemDnd = current?.respectSystemDnd ?: true
                )
            )
        }
    }

    fun saveGlobalVibration(pattern: String, respectDnd: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = ringtonePreferences.value.firstOrNull { it.targetKey == "GLOBAL" }
            pDao.upsertRingtonePreference(
                RingtonePreferenceEntity(
                    targetKey = "GLOBAL",
                    ringtoneTitle = current?.ringtoneTitle ?: "System Default Ringtone",
                    ringtoneUri = current?.ringtoneUri,
                    vibrationPattern = pattern,
                    respectSystemDnd = respectDnd
                )
            )
        }
    }

    fun addQuickResponse(message: String) {
        viewModelScope.launch(Dispatchers.IO) {
            pDao.upsertQuickResponse(QuickResponseEntity(message = message, sortOrder = quickResponses.value.size))
        }
    }

    fun deleteQuickResponse(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { pDao.deleteQuickResponse(id) }
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch(Dispatchers.IO) { sysDao.clearDiagnosticLogs() }
    }

    fun exportEncryptedBackup(context: Context, uri: Uri, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("globalThemeId", preferences.value.globalThemeId)
                    put("gestureStyle", gestureConfig.value.style)
                    put("gestureThreshold", gestureConfig.value.activationThreshold.toDouble())
                    put("blockedNumbers", JSONArray().apply {
                        blockedNumbers.value.forEach { b ->
                            put(JSONObject().apply {
                                put("pattern", b.pattern)
                                put("matchType", b.matchType)
                                put("reason", b.reason)
                                put("action", b.action)
                            })
                        }
                    })
                    put("quickResponses", JSONArray().apply {
                        quickResponses.value.forEach { put(it.message) }
                    })
                    put("customThemes", JSONArray().apply {
                        themes.value.filter { !it.isBuiltIn }.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("name", t.name)
                                put("primaryColorHex", t.primaryColorHex)
                                put("secondaryColorHex", t.secondaryColorHex)
                                put("backgroundStartHex", t.backgroundStartHex)
                                put("backgroundEndHex", t.backgroundEndHex)
                                put("gestureStyle", t.gestureStyle)
                            })
                        }
                    })
                }
                val encrypted = EncryptedBackupEngine.encryptArchive(payload.toString(), password)
                val bytes = encrypted.toByteArray(Charsets.UTF_8)
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                sysDao.insertBackupHistory(
                    BackupHistoryEntity(
                        fileName = "apex_backup_${System.currentTimeMillis()}.apexbak",
                        isEncrypted = true,
                        itemSummary = "${blockedNumbers.value.size} blocks, ${quickResponses.value.size} quick replies, ${themes.value.count { !it.isBuiltIn }} custom themes",
                        sizeBytes = bytes.size.toLong()
                    )
                )
            }.onSuccess {
                _statusBanner.value = "Encrypted AES-256 backup saved locally"
            }.onFailure {
                _statusBanner.value = "Backup failed: ${it.message}"
            }
        }
    }

    fun restoreEncryptedBackup(context: Context, uri: Uri, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to read selected backup file")
                val json = EncryptedBackupEngine.decryptArchive(raw, password).getOrThrow()

                json.optString("globalThemeId").takeIf { it.isNotBlank() }?.let { prefsRepo.setGlobalThemeId(it) }
                json.optString("gestureStyle").takeIf { it.isNotBlank() }?.let { style ->
                    val current = pDao.getGestureConfigSync() ?: GestureConfigurationEntity()
                    pDao.upsertGestureConfig(current.copy(style = style))
                }
                val blocks = json.optJSONArray("blockedNumbers")
                if (blocks != null) {
                    for (i in 0 until blocks.length()) {
                        val b = blocks.getJSONObject(i)
                        sDao.upsertBlockedNumber(
                            BlockedNumberEntity(
                                pattern = b.getString("pattern"),
                                matchType = b.optString("matchType", "EXACT"),
                                reason = b.optString("reason", "Restored"),
                                action = b.optString("action", "REJECT")
                            )
                        )
                    }
                }
                val customThemes = json.optJSONArray("customThemes")
                if (customThemes != null) {
                    for (i in 0 until customThemes.length()) {
                        val t = customThemes.getJSONObject(i)
                        pDao.upsertTheme(
                            CallThemeEntity(
                                id = t.getString("id"),
                                name = t.getString("name"),
                                subtitle = "Restored custom theme",
                                isBuiltIn = false,
                                primaryColorHex = t.optString("primaryColorHex", "#2563EB"),
                                secondaryColorHex = t.optString("secondaryColorHex", "#7C3AED"),
                                backgroundStartHex = t.optString("backgroundStartHex", "#0B1120"),
                                backgroundEndHex = t.optString("backgroundEndHex", "#1E293B"),
                                gestureStyle = t.optString("gestureStyle", "VERTICAL_DRAG")
                            )
                        )
                    }
                }
            }.onSuccess {
                _statusBanner.value = "Encrypted backup restored successfully"
            }.onFailure {
                _statusBanner.value = "Restore failed (check password or file): ${it.message}"
            }
        }
    }

    class Factory(private val container: ApexContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ApexMainViewModel(container) as T
        }
    }
}
