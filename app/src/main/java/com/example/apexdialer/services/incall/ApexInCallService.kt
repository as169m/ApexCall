package com.example.apexdialer.services.incall

import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import com.example.apexdialer.ApexApplication
import com.example.apexdialer.core.common.PhoneUtils
import com.example.apexdialer.core.database.ApexSeedData
import com.example.apexdialer.core.database.entities.CallMetadataEntity
import com.example.apexdialer.core.database.entities.DiagnosticLogEntity
import com.example.apexdialer.core.database.entities.GestureConfigurationEntity
import com.example.apexdialer.core.telecom.*
import com.example.apexdialer.feature.incall.CallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Production Android Telecom InCallService handling real incoming, outgoing, and active cellular calls.
 */
class ApexInCallService : InCallService(), CallAudioController {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callIds = HashMap<Call, String>()
    private val callbacks = HashMap<Call, Call.Callback>()
    private var availableEndpointsCache: List<CallEndpoint> = emptyList()

    private val container get() = (applicationContext as ApexApplication).container

    override fun onCreate() {
        super.onCreate()
        container.callStateManager.attachAudioController(this)
        serviceScope.launch(Dispatchers.IO) {
            container.database.systemMetaDao().insertDiagnosticLog(
                DiagnosticLogEntity(
                    level = "INFO",
                    component = "ApexInCallService",
                    sanitizedMessage = "InCallService bound to Android Telecom Framework"
                )
            )
        }
    }

    override fun onDestroy() {
        callbacks.forEach { (call, cb) -> runCatching { call.unregisterCallback(cb) } }
        callbacks.clear()
        callIds.clear()
        container.callStateManager.attachAudioController(null)
        container.callNotificationManager.cancelCallNotification()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val callId = UUID.randomUUID().toString()
        callIds[call] = callId

        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val normalized = PhoneUtils.normalizeNumber(rawNumber)
        val formatted = PhoneUtils.formatDisplayNumber(rawNumber)
        val callerDisplayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: formatted
        val simAccountId = call.details?.accountHandle?.id
        val state = CallStateManager.mapTelecomState(call)

        // Immediately publish lightweight default session so call controls render with zero blocking latency
        val initialSession = CallSession(
            callId = callId,
            phoneNumber = normalized,
            formattedNumber = formatted,
            displayName = callerDisplayName,
            simAccountId = simAccountId,
            simLabel = if (simAccountId?.endsWith("2") == true) "SIM 2" else "SIM 1",
            state = state,
            capabilities = CallStateManager.extractCapabilities(call),
            resolvedTheme = ApexSeedData.builtInThemes.first(),
            gestureConfig = GestureConfigurationEntity()
        )
        container.callStateManager.registerTelecomCall(callId, call, initialSession)

        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, newState: Int) {
                val mapped = CallStateManager.mapTelecomState(call)
                container.callStateManager.updateTelecomCallState(callId, call, mapped)
                updateNotificationForCurrentCalls()
                if (mapped == ApexCallState.DISCONNECTED) {
                    recordLocalCallSummary(callId, call)
                }
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) {
                val mapped = CallStateManager.mapTelecomState(call)
                container.callStateManager.updateTelecomCallState(callId, call, mapped)
            }

            override fun onChildrenChanged(call: Call, children: List<Call>) {
                val mapped = CallStateManager.mapTelecomState(call)
                container.callStateManager.updateTelecomCallState(callId, call, mapped)
            }
        }
        callbacks[call] = callback
        call.registerCallback(callback)

        // Post notification & launch full-screen CallActivity immediately
        updateNotificationForCurrentCalls()
        launchCallActivity()

        // Asynchronously enrich contact info, local caller ID, encrypted notes, and 4-tier CallTheme
        serviceScope.launch(Dispatchers.IO) {
            enrichCallAsync(callId, rawNumber, normalized, simAccountId)
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        callbacks.remove(call)?.let { runCatching { call.unregisterCallback(it) } }
        val callId = callIds.remove(call) ?: return
        container.callStateManager.removeTelecomCall(callId)
        updateNotificationForCurrentCalls()
    }

    @Deprecated("Deprecated in API 34; kept for Android 7–13 compatibility")
    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            container.callStateManager.updateLegacyAudioState(audioState)
            updateNotificationForCurrentCalls()
        }
    }

    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            container.callStateManager.updateCallEndpoints(callEndpoint, availableEndpointsCache)
            updateNotificationForCurrentCalls()
        }
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            availableEndpointsCache = availableEndpoints
            container.callStateManager.updateCallEndpoints(currentCallEndpoint, availableEndpoints)
        }
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        container.callStateManager.updateMuteState(isMuted)
        updateNotificationForCurrentCalls()
    }

    override fun updateMute(muted: Boolean) {
        runCatching { setMuted(muted) }
        container.callStateManager.updateMuteState(muted)
    }

    override fun selectAudioRoute(routeType: AudioRouteType, endpointId: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val targetType = when (routeType) {
                AudioRouteType.SPEAKER -> CallEndpoint.TYPE_SPEAKER
                AudioRouteType.BLUETOOTH -> CallEndpoint.TYPE_BLUETOOTH
                AudioRouteType.WIRED_HEADSET -> CallEndpoint.TYPE_WIRED_HEADSET
                else -> CallEndpoint.TYPE_EARPIECE
            }
            val endpoint = availableEndpointsCache.firstOrNull {
                (endpointId != null && it.identifier.toString() == endpointId) || it.endpointType == targetType
            }
            if (endpoint != null) {
                requestCallEndpointChange(endpoint, mainExecutor) { }
            }
        } else {
            val legacyRoute = when (routeType) {
                AudioRouteType.SPEAKER -> CallAudioState.ROUTE_SPEAKER
                AudioRouteType.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
                AudioRouteType.WIRED_HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
                else -> CallAudioState.ROUTE_EARPIECE
            }
            @Suppress("DEPRECATION")
            setAudioRoute(legacyRoute)
        }
    }

    override fun silenceRinger() {
        runCatching {
            val tm = getSystemService(android.telecom.TelecomManager::class.java)
            @Suppress("DEPRECATION")
            tm?.silenceRinger()
        }
    }

    private suspend fun enrichCallAsync(
        callId: String,
        rawNumber: String,
        normalized: String,
        simAccountId: String?
    ) {
        val deviceContact = container.contactRepository.lookupContactByNumber(rawNumber)
        val localMeta = container.database.contactMetaDao().getMetadataByNumber(normalized)
        val businessMeta = container.database.callMetaDao().getBusinessContactByNumber(normalized)
        val spamRecord = container.database.screeningAndRulesDao().getSpamByNumber(normalized)
        val latestNote = container.database.contactMetaDao().getLatestNoteForNumber(normalized)
        val prefs = container.preferencesRepository.preferencesFlow.first()

        val resolvedTheme = container.callThemeResolver.resolveTheme(
            normalizedNumber = normalized,
            contactLookupKey = deviceContact?.lookupKey ?: localMeta?.contactLookupKey,
            simAccountId = simAccountId
        )
        val gestureConfig = container.database.personalizationDao().getGestureConfigSync()
            ?: GestureConfigurationEntity()

        val decryptedNote = latestNote?.takeIf { it.showOnCallScreen }?.let {
            container.cryptoManager.decrypt(it.encryptedContent, it.isEncrypted)
        }

        val displayName = deviceContact?.displayName
            ?: localMeta?.displayName?.takeIf { it.isNotBlank() }
            ?: businessMeta?.displayName?.takeIf { it.isNotBlank() }
            ?: PhoneUtils.formatDisplayNumber(rawNumber)

        val category = businessMeta?.roleType ?: localMeta?.category ?: "Personal"
        val company = businessMeta?.companyName?.takeIf { it.isNotBlank() }
            ?: localMeta?.companyName?.takeIf { it.isNotBlank() }
            ?: deviceContact?.company.orEmpty()

        val badge = when {
            spamRecord != null -> "Suspected Spam (Local)"
            businessMeta != null -> "Business • ${businessMeta.roleType}"
            deviceContact != null -> "Saved Contact"
            localMeta != null -> localMeta.category
            else -> "Unknown Caller"
        }

        container.callStateManager.enrichSession(
            callId = callId,
            displayName = displayName,
            contactLookupKey = deviceContact?.lookupKey ?: localMeta?.contactLookupKey,
            photoUri = deviceContact?.photoUri,
            category = category,
            companyName = company,
            callerBadge = badge,
            isSpam = spamRecord != null,
            contactNote = decryptedNote,
            hideNoteOnLockScreen = prefs.hideNotesOnLockScreen,
            resolvedTheme = resolvedTheme,
            gestureConfig = gestureConfig
        )
        updateNotificationForCurrentCalls()
    }

    private fun updateNotificationForCurrentCalls() {
        val state = container.callStateManager.uiState.value
        val primary = state.primaryCall
        if (primary == null || primary.state == ApexCallState.DISCONNECTED) {
            container.callNotificationManager.cancelCallNotification()
        } else {
            container.callNotificationManager.showCallNotification(
                session = primary,
                isMuted = state.isMuted,
                isSpeaker = state.activeAudioRoute == AudioRouteType.SPEAKER
            )
        }
    }

    private fun launchCallActivity() {
        val intent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(intent) }
    }

    private fun recordLocalCallSummary(callId: String, call: Call) {
        val session = container.callStateManager.uiState.value.activeCalls.find { it.callId == callId } ?: return
        val duration = session.connectedAtMillis?.let { ((System.currentTimeMillis() - it) / 1000L).coerceAtLeast(0L) } ?: 0L
        val type = when {
            call.details?.callDirection == Call.Details.DIRECTION_INCOMING && duration == 0L -> "MISSED"
            call.details?.callDirection == Call.Details.DIRECTION_INCOMING -> "INCOMING"
            else -> "OUTGOING"
        }
        serviceScope.launch(Dispatchers.IO) {
            container.database.callMetaDao().insertCallMetadata(
                CallMetadataEntity(
                    normalizedNumber = session.phoneNumber,
                    contactName = session.displayName,
                    callType = type,
                    durationSeconds = duration,
                    simSlotLabel = session.simLabel,
                    category = if (session.category == "Personal") "Personal" else "Business"
                )
            )
            if (type == "MISSED") {
                val prefs = container.preferencesRepository.preferencesFlow.first()
                if (prefs.missedCallNotifications) {
                    container.callNotificationManager.showMissedCallNotification(
                        session.displayName,
                        session.formattedNumber
                    )
                }
            }
        }
    }
}
