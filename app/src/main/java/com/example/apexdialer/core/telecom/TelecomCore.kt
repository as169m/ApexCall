package com.example.apexdialer.core.telecom

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.ApexDatabase
import com.example.apexdialer.core.database.ApexSeedData
import com.example.apexdialer.core.database.entities.CallThemeEntity
import com.example.apexdialer.core.database.entities.GestureConfigurationEntity
import com.example.apexdialer.core.datastore.AppPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

enum class ApexCallState {
    NEW, CONNECTING, DIALING, RINGING, ACTIVE, HOLDING, DISCONNECTING, DISCONNECTED, AUDIO_PROCESSING, UNKNOWN
}

enum class AudioRouteType { EARPIECE, SPEAKER, BLUETOOTH, WIRED_HEADSET, UNKNOWN }

data class AudioRouteOption(
    val id: String,
    val label: String,
    val type: AudioRouteType,
    val isActive: Boolean
)

data class SimAccountInfo(
    val accountId: String,
    val label: String,
    val slotIndex: Int,
    val accentHex: String,
    val handle: PhoneAccountHandle?
)

data class CallCapabilities(
    val canHold: Boolean = false,
    val canMute: Boolean = true,
    val canMergeConference: Boolean = false,
    val canSwapConference: Boolean = false,
    val canAddCall: Boolean = false,
    val canSeparateConference: Boolean = false,
    val isConference: Boolean = false
)

data class CallSession(
    val callId: String,
    val phoneNumber: String,
    val formattedNumber: String,
    val displayName: String,
    val contactLookupKey: String? = null,
    val photoUri: String? = null,
    val category: String = "Personal",
    val companyName: String = "",
    val simLabel: String = "SIM 1",
    val simAccountId: String? = null,
    val callerBadge: String = "Unknown caller",
    val isSpamSuspected: Boolean = false,
    val contactNote: String? = null,
    val hideNoteOnLockScreen: Boolean = true,
    val state: ApexCallState = ApexCallState.UNKNOWN,
    val connectedAtMillis: Long? = null,
    val capabilities: CallCapabilities = CallCapabilities(),
    val conferenceParticipantCount: Int = 0,
    val resolvedTheme: CallThemeEntity = ApexSeedData.builtInThemes.first(),
    val gestureConfig: GestureConfigurationEntity = GestureConfigurationEntity(),
    val isSimulated: Boolean = false
)

data class LiveCallUiState(
    val activeCalls: List<CallSession> = emptyList(),
    val primaryCall: CallSession? = null,
    val secondaryCall: CallSession? = null,
    val isMuted: Boolean = false,
    val activeAudioRoute: AudioRouteType = AudioRouteType.EARPIECE,
    val availableRoutes: List<AudioRouteOption> = listOf(
        AudioRouteOption("earpiece", "Earpiece", AudioRouteType.EARPIECE, true),
        AudioRouteOption("speaker", "Speaker", AudioRouteType.SPEAKER, false)
    ),
    val lastDisconnectedSession: CallSession? = null,
    val isServiceBound: Boolean = false,
    val lastServiceBoundAt: Long? = null
)

/**
 * Centralized reactive Telecom CallStateManager decoupled from Compose UI lifecycles.
 */
class CallStateManager {
    private val _uiState = MutableStateFlow(LiveCallUiState())
    val uiState: StateFlow<LiveCallUiState> = _uiState.asStateFlow()

    private val telecomCalls = LinkedHashMap<String, Call>()
    private var audioController: CallAudioController? = null

    fun attachAudioController(controller: CallAudioController?) {
        audioController = controller
        _uiState.update {
            it.copy(
                isServiceBound = controller != null,
                lastServiceBoundAt = if (controller != null) System.currentTimeMillis() else it.lastServiceBoundAt
            )
        }
    }

    fun registerTelecomCall(callId: String, call: Call, session: CallSession) {
        telecomCalls[callId] = call
        upsertSession(session)
    }

    fun updateTelecomCallState(callId: String, call: Call, newState: ApexCallState) {
        val caps = extractCapabilities(call)
        val isConf = call.children.isNotEmpty() ||
            (call.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true)
        _uiState.update { state ->
            val updated = state.activeCalls.map { s ->
                if (s.callId == callId) {
                    s.copy(
                        state = newState,
                        connectedAtMillis = if (newState == ApexCallState.ACTIVE && s.connectedAtMillis == null) {
                            System.currentTimeMillis()
                        } else s.connectedAtMillis,
                        capabilities = caps,
                        conferenceParticipantCount = if (isConf) maxOf(2, call.children.size) else 0
                    )
                } else s
            }
            recomputePrimary(state, updated)
        }
    }

    fun enrichSession(
        callId: String,
        displayName: String,
        contactLookupKey: String?,
        photoUri: String?,
        category: String,
        companyName: String,
        callerBadge: String,
        isSpam: Boolean,
        contactNote: String?,
        hideNoteOnLockScreen: Boolean,
        resolvedTheme: CallThemeEntity,
        gestureConfig: GestureConfigurationEntity
    ) {
        _uiState.update { state ->
            val updated = state.activeCalls.map { s ->
                if (s.callId == callId) {
                    s.copy(
                        displayName = displayName,
                        contactLookupKey = contactLookupKey,
                        photoUri = photoUri,
                        category = category,
                        companyName = companyName,
                        callerBadge = callerBadge,
                        isSpamSuspected = isSpam,
                        contactNote = contactNote,
                        hideNoteOnLockScreen = hideNoteOnLockScreen,
                        resolvedTheme = resolvedTheme,
                        gestureConfig = gestureConfig
                    )
                } else s
            }
            recomputePrimary(state, updated)
        }
    }

    fun removeTelecomCall(callId: String) {
        telecomCalls.remove(callId)
        _uiState.update { state ->
            val removed = state.activeCalls.find { it.callId == callId }
            val remaining = state.activeCalls.filterNot { it.callId == callId }
            recomputePrimary(state, remaining).copy(
                lastDisconnectedSession = removed?.copy(state = ApexCallState.DISCONNECTED) ?: state.lastDisconnectedSession
            )
        }
    }

    fun clearPostCallSummary() {
        _uiState.update { it.copy(lastDisconnectedSession = null) }
    }

    fun updateLegacyAudioState(audioState: CallAudioState?) {
        if (audioState == null) return
        val active = mapLegacyRoute(audioState.route)
        val routes = buildList {
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_EARPIECE != 0) {
                add(AudioRouteOption("earpiece", "Earpiece", AudioRouteType.EARPIECE, active == AudioRouteType.EARPIECE))
            }
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_SPEAKER != 0) {
                add(AudioRouteOption("speaker", "Speaker", AudioRouteType.SPEAKER, active == AudioRouteType.SPEAKER))
            }
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH != 0) {
                add(AudioRouteOption("bluetooth", "Bluetooth", AudioRouteType.BLUETOOTH, active == AudioRouteType.BLUETOOTH))
            }
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_WIRED_HEADSET != 0) {
                add(AudioRouteOption("wired", "Headset", AudioRouteType.WIRED_HEADSET, active == AudioRouteType.WIRED_HEADSET))
            }
        }
        _uiState.update {
            it.copy(
                isMuted = audioState.isMuted,
                activeAudioRoute = active,
                availableRoutes = routes.ifEmpty { it.availableRoutes }
            )
        }
    }

    fun updateMuteState(muted: Boolean) {
        _uiState.update { it.copy(isMuted = muted) }
    }

    fun updateCallEndpoints(activeEndpoint: CallEndpoint?, available: List<CallEndpoint>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val activeType = activeEndpoint?.let { mapEndpointType(it.endpointType) } ?: _uiState.value.activeAudioRoute
        val options = available.map { ep ->
            val type = mapEndpointType(ep.endpointType)
            AudioRouteOption(
                id = ep.identifier.toString(),
                label = ep.endpointName.toString().ifBlank { type.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                type = type,
                isActive = activeEndpoint != null && ep.identifier == activeEndpoint.identifier
            )
        }
        _uiState.update {
            it.copy(
                activeAudioRoute = activeType,
                availableRoutes = options.ifEmpty { it.availableRoutes }
            )
        }
    }

    fun getTelecomCall(callId: String): Call? = telecomCalls[callId]

    fun getAudioController(): CallAudioController? = audioController

    private fun upsertSession(session: CallSession) {
        _uiState.update { state ->
            val existing = state.activeCalls.any { it.callId == session.callId }
            val updated = if (existing) {
                state.activeCalls.map { if (it.callId == session.callId) session else it }
            } else {
                state.activeCalls + session
            }
            recomputePrimary(state, updated)
        }
    }

    private fun recomputePrimary(state: LiveCallUiState, list: List<CallSession>): LiveCallUiState {
        val primary = list.firstOrNull { it.state == ApexCallState.RINGING }
            ?: list.firstOrNull { it.state == ApexCallState.ACTIVE }
            ?: list.firstOrNull { it.state == ApexCallState.DIALING || it.state == ApexCallState.CONNECTING }
            ?: list.firstOrNull()
        val secondary = list.firstOrNull { it.callId != primary?.callId }
        return state.copy(activeCalls = list, primaryCall = primary, secondaryCall = secondary)
    }

    companion object {
        fun mapTelecomState(call: Call): ApexCallState {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                call.details.state
            } else {
                @Suppress("DEPRECATION")
                call.state
            }
            return when (raw) {
                Call.STATE_NEW -> ApexCallState.NEW
                Call.STATE_CONNECTING -> ApexCallState.CONNECTING
                Call.STATE_DIALING -> ApexCallState.DIALING
                Call.STATE_RINGING -> ApexCallState.RINGING
                Call.STATE_ACTIVE -> ApexCallState.ACTIVE
                Call.STATE_HOLDING -> ApexCallState.HOLDING
                Call.STATE_DISCONNECTING -> ApexCallState.DISCONNECTING
                Call.STATE_DISCONNECTED -> ApexCallState.DISCONNECTED
                Call.STATE_AUDIO_PROCESSING -> ApexCallState.AUDIO_PROCESSING
                else -> ApexCallState.UNKNOWN
            }
        }

        fun extractCapabilities(call: Call): CallCapabilities {
            val caps = call.details?.callCapabilities ?: 0
            val isConf = call.children.isNotEmpty() || (call.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true)
            return CallCapabilities(
                canHold = (caps and Call.Details.CAPABILITY_HOLD) != 0 || (caps and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0,
                canMute = (caps and Call.Details.CAPABILITY_MUTE) != 0,
                canMergeConference = (caps and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0,
                canSwapConference = (caps and Call.Details.CAPABILITY_SWAP_CONFERENCE) != 0,
                canAddCall = true,
                canSeparateConference = (caps and Call.Details.CAPABILITY_SEPARATE_FROM_CONFERENCE) != 0,
                isConference = isConf
            )
        }

        private fun mapLegacyRoute(route: Int): AudioRouteType = when (route) {
            CallAudioState.ROUTE_SPEAKER -> AudioRouteType.SPEAKER
            CallAudioState.ROUTE_BLUETOOTH -> AudioRouteType.BLUETOOTH
            CallAudioState.ROUTE_WIRED_HEADSET -> AudioRouteType.WIRED_HEADSET
            CallAudioState.ROUTE_EARPIECE -> AudioRouteType.EARPIECE
            else -> AudioRouteType.UNKNOWN
        }

        private fun mapEndpointType(type: Int): AudioRouteType {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return AudioRouteType.EARPIECE
            return when (type) {
                CallEndpoint.TYPE_SPEAKER -> AudioRouteType.SPEAKER
                CallEndpoint.TYPE_BLUETOOTH -> AudioRouteType.BLUETOOTH
                CallEndpoint.TYPE_WIRED_HEADSET -> AudioRouteType.WIRED_HEADSET
                CallEndpoint.TYPE_EARPIECE -> AudioRouteType.EARPIECE
                else -> AudioRouteType.UNKNOWN
            }
        }
    }
}

interface CallAudioController {
    fun updateMute(muted: Boolean)
    fun selectAudioRoute(routeType: AudioRouteType, endpointId: String? = null)
    fun silenceRinger()
}

/**
 * Validates live Telecom call state before executing one-shot call operations.
 */
class CallActionHandler(private val stateManager: CallStateManager) {

    fun answer(callId: String): Boolean {
        val call = stateManager.getTelecomCall(callId) ?: return false
        if (CallStateManager.mapTelecomState(call) != ApexCallState.RINGING) return false
        return runCatching {
            call.answer(VideoProfile.STATE_AUDIO_ONLY)
            true
        }.getOrDefault(false)
    }

    fun reject(callId: String, message: String? = null): Boolean {
        val call = stateManager.getTelecomCall(callId) ?: return false
        if (CallStateManager.mapTelecomState(call) != ApexCallState.RINGING) return false
        return runCatching {
            if (message.isNullOrBlank()) {
                call.reject(false, null)
            } else {
                call.reject(true, message)
            }
            true
        }.getOrDefault(false)
    }

    fun disconnect(callId: String): Boolean {
        val call = stateManager.getTelecomCall(callId) ?: return false
        return runCatching {
            call.disconnect()
            true
        }.getOrDefault(false)
    }

    fun toggleHold(callId: String): Boolean {
        val call = stateManager.getTelecomCall(callId) ?: return false
        val state = CallStateManager.mapTelecomState(call)
        return runCatching {
            if (state == ApexCallState.HOLDING) call.unhold() else call.hold()
            true
        }.getOrDefault(false)
    }

    fun playDtmf(callId: String, digit: Char) {
        val call = stateManager.getTelecomCall(callId) ?: return
        runCatching {
            call.playDtmfTone(digit)
            call.stopDtmfTone()
        }
    }

    fun mergeConference(callId: String) {
        val call = stateManager.getTelecomCall(callId) ?: return
        val caps = CallStateManager.extractCapabilities(call)
        runCatching {
            if (caps.canMergeConference) {
                call.mergeConference()
            } else {
                val other = stateManager.uiState.value.secondaryCall?.let { stateManager.getTelecomCall(it.callId) }
                if (other != null) call.conference(other)
            }
        }
    }

    fun swapCalls(callId: String) {
        val call = stateManager.getTelecomCall(callId) ?: return
        val caps = CallStateManager.extractCapabilities(call)
        runCatching {
            if (caps.canSwapConference) {
                call.swapConference()
            } else {
                val primaryState = CallStateManager.mapTelecomState(call)
                val secondary = stateManager.uiState.value.secondaryCall?.let { stateManager.getTelecomCall(it.callId) }
                if (primaryState == ApexCallState.ACTIVE) call.hold() else call.unhold()
                secondary?.let {
                    if (CallStateManager.mapTelecomState(it) == ApexCallState.HOLDING) it.unhold()
                }
            }
        }
    }

    fun setMuted(muted: Boolean) {
        stateManager.getAudioController()?.updateMute(muted)
    }

    fun selectRoute(type: AudioRouteType, endpointId: String? = null) {
        stateManager.getAudioController()?.selectAudioRoute(type, endpointId)
    }

    fun silenceRinger() {
        stateManager.getAudioController()?.silenceRinger()
    }
}

class PhoneAccountRepository(private val context: Context) {
    fun getAvailableSimAccounts(): List<SimAccountInfo> {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return defaultFallbackSims()
        return runCatching {
            val tm = context.getSystemService(TelecomManager::class.java) ?: return defaultFallbackSims()
            val handles = tm.callCapablePhoneAccounts
            if (handles.isEmpty()) return defaultFallbackSims()
            handles.mapIndexed { idx, handle ->
                val account = tm.getPhoneAccount(handle)
                val label = account?.label?.toString()?.takeIf { it.isNotBlank() } ?: "SIM ${idx + 1}"
                val color = if (idx == 0) "#2563EB" else "#7C3AED"
                SimAccountInfo(
                    accountId = handle.id,
                    label = label,
                    slotIndex = idx,
                    accentHex = color,
                    handle = handle
                )
            }
        }.getOrElse { defaultFallbackSims() }
    }

    private fun defaultFallbackSims(): List<SimAccountInfo> = listOf(
        SimAccountInfo("sim_slot_1", "SIM 1", 0, "#2563EB", null)
    )
}

/**
 * Places outgoing cellular calls via official TelecomManager.placeCall() with graceful ACTION_DIAL fallback.
 */
class TelecomRepository(
    private val context: Context,
    private val phoneAccountRepository: PhoneAccountRepository
) {
    fun placeCall(rawNumber: String, simAccountId: String? = null): Result<String> {
        val normalized = PhoneUtils.normalizeNumber(rawNumber)
        if (normalized.isEmpty()) return Result.failure(IllegalArgumentException("Enter a valid phone number"))
        val uri = Uri.fromParts("tel", normalized, null)

        // Emergency numbers always follow Android system-controlled emergency calling
        if (PhoneUtils.isEmergencyNumber(normalized)) {
            val intent = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return Result.success("Emergency dialer opened")
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (!hasCallPerm) {
            val fallback = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            return Result.success("Opened dialer (CALL_PHONE permission not granted)")
        }

        return runCatching {
            val tm = context.getSystemService(TelecomManager::class.java)
                ?: error("TelecomManager unavailable on this device")
            val extras = Bundle()
            if (!simAccountId.isNullOrBlank()) {
                val handle = phoneAccountRepository.getAvailableSimAccounts()
                    .firstOrNull { it.accountId == simAccountId }?.handle
                if (handle != null) {
                    extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                }
            }
            tm.placeCall(uri, extras)
            "Placing call via Android Telecom"
        }.recoverCatching {
            val fallback = Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            "Handed off to system dialer"
        }
    }

    fun openSmsComposer(phoneNumber: String, prefilledBody: String = "") {
        val uri = Uri.parse("smsto:${Uri.encode(phoneNumber)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (prefilledBody.isNotBlank()) putExtra("sms_body", prefilledBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openWhatsApp(phoneNumber: String): Boolean {
        val digits = phoneNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        val uri = Uri.parse("https://wa.me/$digits")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

/**
 * Resolves call screen theme strictly in documented priority order:
 * 1. Individual contact theme
 * 2. Contact group theme
 * 3. SIM-specific theme
 * 4. Global default theme
 */
class CallThemeResolver(
    private val db: ApexDatabase,
    private val prefsRepo: AppPreferencesRepository
) {
    suspend fun resolveTheme(
        normalizedNumber: String,
        contactLookupKey: String?,
        simAccountId: String?
    ): CallThemeEntity {
        val pDao = db.personalizationDao()
        val cDao = db.contactMetaDao()
        val fallback = ApexSeedData.builtInThemes.first()

        // 1. Individual Contact Theme
        if (normalizedNumber.isNotBlank()) {
            val contactTheme = cDao.getContactThemeByNumber(normalizedNumber)
            if (contactTheme != null) {
                val base = pDao.getThemeById(contactTheme.themeId) ?: fallback
                return base.copy(
                    wallpaperFilePath = contactTheme.incomingPhotoPath ?: base.wallpaperFilePath,
                    backgroundType = if (contactTheme.incomingPhotoPath != null) "FILE" else base.backgroundType,
                    primaryColorHex = contactTheme.customAccentHex ?: base.primaryColorHex,
                    gestureStyle = contactTheme.customGestureStyle ?: base.gestureStyle
                )
            }
        }

        // 2. Contact Group Theme
        if (!contactLookupKey.isNullOrBlank()) {
            val groups = cDao.getGroupsForContact(contactLookupKey)
            val groupThemeId = groups.firstNotNullOfOrNull { it.assignedThemeId }
            if (groupThemeId != null) {
                pDao.getThemeById(groupThemeId)?.let { return it }
            }
        }

        // 3. SIM-Specific Theme
        if (!simAccountId.isNullOrBlank()) {
            val simThemeId = pDao.getSimPreference(simAccountId)?.assignedThemeId
            if (simThemeId != null) {
                pDao.getThemeById(simThemeId)?.let { return it }
            }
        }

        // 4. Global Default Theme
        val prefs = prefsRepo.preferencesFlow.first()
        return pDao.getThemeById(prefs.globalThemeId) ?: fallback
    }
}
