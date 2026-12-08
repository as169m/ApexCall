package com.example.apexdialer.feature.incall

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.apexdialer.ApexApplication
import com.example.apexdialer.core.database.entities.*
import com.example.apexdialer.core.datastore.AppPreferences
import com.example.apexdialer.core.designsystem.ApexDialerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Dedicated full-screen CallActivity for live Android Telecom calls.
 * Supports locked screen & screen-off wake without bypassing lock-screen security or being blocked by app PIN lock.
 */
class CallActivity : ComponentActivity() {

    private val container get() = (applicationContext as ApexApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWindow()

        setContent {
            val prefs by container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(AppPreferences())
            val liveState by container.callStateManager.uiState.collectAsStateWithLifecycle()
            val quickResponses by container.database.personalizationDao().observeQuickResponses()
                .collectAsStateWithLifecycle(emptyList())

            val keyguard = remember { getSystemService(KeyguardManager::class.java) }
            val isLocked = keyguard?.isKeyguardLocked == true

            ApexDialerTheme(
                themeMode = prefs.appThemeMode,
                useDynamicColor = prefs.useDynamicColor,
                customAccentHex = prefs.customAccentHex,
                largeText = prefs.largeTextMode
            ) {
                val primary = liveState.primaryCall
                val disconnected = liveState.lastDisconnectedSession

                when {
                    primary != null -> {
                        FullScreenCallContent(
                            session = primary,
                            secondaryCall = liveState.secondaryCall,
                            isMuted = liveState.isMuted,
                            activeAudioRoute = liveState.activeAudioRoute,
                            availableRoutes = liveState.availableRoutes,
                            quickResponses = quickResponses,
                            isDeviceLocked = isLocked,
                            reducedMotion = prefs.reducedMotion,
                            callbacks = CallScreenCallbacks(
                                onAnswer = { container.callActionHandler.answer(primary.callId) },
                                onDecline = { container.callActionHandler.reject(primary.callId) },
                                onDeclineWithMessage = { msg ->
                                    val handled = container.callActionHandler.reject(primary.callId, msg)
                                    if (!handled) {
                                        container.telecomRepository.openSmsComposer(primary.phoneNumber, msg)
                                    }
                                },
                                onSilenceRinger = { container.callActionHandler.silenceRinger() },
                                onEndCall = { container.callActionHandler.disconnect(primary.callId) },
                                onToggleMute = { container.callActionHandler.setMuted(!liveState.isMuted) },
                                onSelectAudioRoute = { type, id -> container.callActionHandler.selectRoute(type, id) },
                                onToggleHold = { container.callActionHandler.toggleHold(primary.callId) },
                                onDtmfDigit = { digit -> container.callActionHandler.playDtmf(primary.callId, digit) },
                                onAddCall = {
                                    startActivity(Intent(this@CallActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    })
                                },
                                onMergeCalls = { container.callActionHandler.mergeConference(primary.callId) },
                                onSwapCalls = { container.callActionHandler.swapCalls(primary.callId) },
                                onScheduleReminder = { mins -> scheduleQuickReminder(primary.phoneNumber, primary.displayName, mins) },
                                onBlockCaller = {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        container.database.screeningAndRulesDao().upsertBlockedNumber(
                                            BlockedNumberEntity(
                                                pattern = primary.phoneNumber,
                                                displayName = primary.displayName,
                                                reason = "Blocked during incoming call"
                                            )
                                        )
                                    }
                                    container.callActionHandler.reject(primary.callId)
                                },
                                onReportSpam = {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        container.database.screeningAndRulesDao().upsertSpamRecord(
                                            SpamRecordEntity(normalizedNumber = primary.phoneNumber)
                                        )
                                    }
                                }
                            )
                        )
                    }
                    disconnected != null && prefs.showPostCallSummary && !isLocked -> {
                        PostCallSummarySheetContent(
                            session = disconnected,
                            onSaveOutcome = { outcome, note, reminderMins ->
                                lifecycleScope.launch(Dispatchers.IO) {
                                    container.database.callMetaDao().insertCallOutcome(
                                        CallOutcomeEntity(
                                            normalizedNumber = disconnected.phoneNumber,
                                            contactName = disconnected.displayName,
                                            outcomeLabel = outcome,
                                            followUpRequired = reminderMins != null,
                                            notes = note
                                        )
                                    )
                                    if (note.isNotBlank()) {
                                        val (cipher, enc) = container.cryptoManager.encrypt(note)
                                        container.database.callMetaDao().upsertCallNote(
                                            CallNoteEntity(
                                                normalizedNumber = disconnected.phoneNumber,
                                                contactName = disconnected.displayName,
                                                encryptedContent = cipher,
                                                isEncrypted = enc
                                            )
                                        )
                                    }
                                    if (reminderMins != null) {
                                        scheduleQuickReminder(disconnected.phoneNumber, disconnected.displayName, reminderMins)
                                    }
                                }
                                container.callStateManager.clearPostCallSummary()
                                finish()
                            },
                            onDismiss = {
                                container.callStateManager.clearPostCallSummary()
                                finish()
                            }
                        )
                    }
                    else -> {
                        LaunchedEffect(Unit) { finish() }
                    }
                }
            }
        }
    }

    private fun scheduleQuickReminder(number: String, name: String, mins: Int) {
        lifecycleScope.launch(Dispatchers.IO) {
            val triggerAt = System.currentTimeMillis() + mins * 60_000L
            val id = container.database.callMetaDao().upsertReminder(
                CallbackReminderEntity(
                    normalizedNumber = number,
                    contactName = name,
                    note = "Call back requested",
                    scheduledAt = triggerAt
                )
            )
            container.reminderScheduler.scheduleReminder(id, name, number, "Call back requested", triggerAt)
        }
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
